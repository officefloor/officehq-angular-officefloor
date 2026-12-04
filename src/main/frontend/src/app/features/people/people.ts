import { ApplicationRef, Component, ElementRef, computed, effect, inject, signal, untracked } from '@angular/core';
import { Observable, forkJoin } from 'rxjs';
import { Session, errorText } from '../../core/session';
import { csvField, downloadCsv } from '../../core/csv';
import { Consolidated, PEOPLE_READ, PeopleApi, Person, StatementResult, conflictCurrent } from './people-api';
import { Claim, ClaimsApi, HoldSpan, byListed, counts, countedCents, formatCents, heldBy, isDeferred, outOfClaimed, isOpen, isPendingLate, isReviewLate, statusAt, tagList, toCents } from '../claims/claims-api';
import { PersonClaims } from '../claims/person-claims';
import { PersonPlans, PlanGenerate } from '../plans/plans';
import { ClaimSelection } from '../claims/claim-selection';
import { Rate, RatesApi, gradeOn, withRate } from '../rates/rates-api';
import { SharePart, addDays, capDate, cappedCents, claimDueCents, personAgedCents, personDueCents, personOverdue, personSplitCents, sharePartsByPerson, withSharePart } from '../claims/claim-due';
import { Period, PeriodsApi, periodOf, withPeriod } from '../periods/periods-api';
import { PeriodTotal, Periods } from '../periods/periods';
import { OpeningImport } from '../periods/opening-import';
import { Rollover } from '../periods/rollover';
import { Holidays } from '../holidays/holidays';
import { Grades } from '../grades/grades';
import { SheetGrades } from '../grades/sheet-grades';
import { AuditViewer } from '../audit/audit-viewer';
import { ActivityView } from '../audit/activity';
import { VoidReasonsList } from '../void-reasons/void-reasons';
import { NotesList } from '../notes/notes';
import { Templates } from '../templates/templates';
import { VoidReasons } from '../void-reasons/void-reasons-api';
import { Settings } from '../settings/settings';
import { Rates } from '../rates/rates';
import { SheetHeader } from '../header/sheet-header';
import { Pools } from '../pools/pools';
import { Crews } from '../crews/crews';
import { SheetCompare } from '../compare/sheet-compare';
import { CrewsApi, crewDueCents } from '../crews/crews-api';
import { MyRoleApi } from '../settings/my-role-api';
import { SETTINGS_READ, SettingsApi } from '../settings/settings-api';
import { PoolsApi } from '../pools/pools-api';
import { formatCents as formatBigCents, heldOnIds, personCutCents, poolCuts } from '../pools/pool-cuts';

/** The statuses the summary counts, in order; PENDING is listed but no claim takes it yet, so it shows 0. */
const CLAIM_STATUSES = ['DRAFT', 'OPEN', 'PENDING', 'SETTLED', 'VOID', 'REVIEW'] as const;

// The sheet's people, in list order (by position; the up and down buttons swap neighbours), with one form to add a person or edit one.
const SORT_KEYS = ['added', 'name', 'grade', 'due-total'] as const;
type SortKey = (typeof SORT_KEYS)[number];

@Component({
  selector: 'app-people',
  imports: [PersonClaims, PersonPlans, PlanGenerate, Rates, Periods, OpeningImport, Rollover, Holidays, Grades, AuditViewer, ActivityView, VoidReasonsList, NotesList, Templates, Settings, SheetHeader, Pools, Crews, SheetCompare],
  template: `
    <app-sheet-header
      [peopleCount]="people().length"
      [statusCounts]="statusSummary()"
      [dueTotal]="dueTotal()"
      [overdueTotal]="overdueTotal()"
      [myDueTotal]="myFigures().due"
      [myOverdueTotal]="myFigures().overdue"
      [myCrewDueTotal]="myCrewDueTotal()"
      [myReviewsCount]="myReviewsCount()"
      [watchedDueTotal]="watchedDueTotal()"
    />
    <app-settings />
    <app-rates [rates]="rates()" (saved)="rateSaved($event)" (reloaded)="rates.set($event)" />
    <app-periods [totals]="periodTotals()" (added)="periodAdded($event)" (closed)="periodAdded($event)" (reopened)="periodAdded($event)" />
    <app-holidays />
    <app-grades />
    <app-void-reasons />
    <app-notes />
    <app-templates />
    <app-pools [people]="people()" />
    <app-crews [people]="people()" [dueCents]="dueCentsById()" />
    <app-audit-viewer />
    <app-activity />
    <section aria-labelledby="people-heading">
      <h2 id="people-heading">People</h2>
      <form data-testid="person-form" (submit)="submit($event)">
        <label for="person-form-name">Name</label>
        <input
          id="person-form-name"
          data-testid="person-form-name"
          [value]="name()"
          (input)="name.set(asValue($event)); error.set(null)"
        />
        <label for="person-form-grade">Grade</label>
        <select
          id="person-form-grade"
          data-testid="person-form-grade"
          [value]="grade()"
          (change)="grade.set(asValue($event)); error.set(null)"
        >
          @for (g of grades(); track g) {
            <option [value]="g" [selected]="g === grade()">{{ g }}</option>
          }
        </select>
        <label for="person-form-grade-from">Grade from (yyyy-mm-dd)</label>
        <input
          id="person-form-grade-from"
          data-testid="person-form-grade-from"
          inputmode="numeric"
          placeholder="yyyy-mm-dd"
          [value]="gradeFrom()"
          (input)="gradeFrom.set(asValue($event)); error.set(null)"
        />
        <label for="person-form-terms">Terms (business days; blank: none)</label>
        <input
          id="person-form-terms"
          data-testid="person-form-terms"
          inputmode="numeric"
          [value]="terms()"
          (input)="terms.set(asValue($event)); error.set(null)"
        />
        <label for="person-form-terms-from">Terms from (yyyy-mm-dd; blank: from the beginning of time)</label>
        <input
          id="person-form-terms-from"
          data-testid="person-form-terms-from"
          inputmode="numeric"
          placeholder="yyyy-mm-dd"
          [value]="termsFrom()"
          (input)="termsFrom.set(asValue($event)); error.set(null)"
        />
        <label for="person-form-contact">Contact (blank: none)</label>
        <input
          id="person-form-contact"
          data-testid="person-form-contact"
          [value]="contact()"
          (input)="contact.set(asValue($event)); error.set(null)"
        />
        <label for="person-form-tags">Tags (comma separated)</label>
        <input
          id="person-form-tags"
          data-testid="person-form-tags"
          [value]="personTags()"
          (input)="personTags.set(asValue($event)); error.set(null)"
        />
        <button type="submit" data-testid="person-form-submit">
          {{ editingId() === null ? 'Add person' : 'Save person' }}
        </button>
        @if (editingId() !== null) {
          <button type="button" data-testid="person-form-cancel" (click)="reset()">Cancel</button>
        }
        @if (error(); as err) {
          <p role="alert" data-testid="person-form-error">{{ err }}</p>
        }
      </form>
      <form data-testid="quick-form" aria-label="Quick add a claim" (submit)="quickSubmit($event)">
        <label for="quick-name">Quick add: name</label>
        <input
          id="quick-name"
          data-testid="quick-name"
          [value]="quickName()"
          (input)="quickName.set(asValue($event)); quickError.set(null)"
        />
        <label for="quick-amount">Amount</label>
        <input
          id="quick-amount"
          data-testid="quick-amount"
          inputmode="decimal"
          [value]="quickAmount()"
          (input)="quickAmount.set(asValue($event)); quickError.set(null)"
        />
        <button type="submit" data-testid="quick-submit">Quick add claim</button>
        @if (quickError(); as err) {
          <p role="alert" data-testid="quick-error">{{ err }}</p>
        }
      </form>
      <form data-testid="import-form" aria-label="Import people" (submit)="importSubmit($event)">
        <label for="import-people">Import people (one per line: name,grade,terms,contact; terms and contact may be left out; a blank grade takes the default grade)</label>
        <textarea
          id="import-people"
          data-testid="import-people"
          rows="4"
          [value]="importText()"
          (input)="importText.set(asValue($event)); importError.set(null)"
        ></textarea>
        <button type="submit" data-testid="import-submit">Import people</button>
        @if (importAdded() !== null) {
          <span role="status">Added: <strong data-testid="import-added">{{ importAdded() }}</strong>
            Updated: <strong data-testid="import-updated">{{ importUpdated() }}</strong></span>
        }
        @if (importError(); as err) {
          <p role="alert" data-testid="import-error">{{ err }}</p>
        }
      </form>
      <app-plan-generate (madeClaim)="claimSaved($event)" />
      <app-opening-import (imported)="openingsImported($event)" />
      <app-rollover (rolled)="openingsImported($event)" />
      <form data-testid="paste-form" aria-label="Paste claims" (submit)="pasteSubmit($event)">
        <label for="paste-claims">Paste claims (one per line: name,amount,date,note; end the note with " #ref" to give a reference)</label>
        <textarea
          id="paste-claims"
          data-testid="paste-claims"
          rows="4"
          [value]="pasteText()"
          (input)="pasteText.set(asValue($event)); pasteError.set(null)"
        ></textarea>
        <button type="submit" data-testid="paste-submit">Add and open pasted claims</button>
        @if (pasteAdded() !== null) {
          <span role="status">Lines through: <strong data-testid="paste-added">{{ pasteAdded() }}</strong></span>
        }
        @if (pasteError(); as err) {
          <p role="alert" data-testid="paste-error">{{ err }}</p>
        }
      </form>
      <p>Claimed total: <strong data-testid="rollup-claimed-total">{{ claimedTotal() }}</strong></p>
      <p>Due total: <strong data-testid="rollup-due-total">{{ dueTotal() }}</strong></p>
      <p>Settled total: <strong data-testid="rollup-settled-total">{{ split().settled }}</strong></p>
      <p>Open total: <strong data-testid="rollup-open-total">{{ split().open }}</strong></p>
      <p>Overdue: <strong data-testid="rollup-overdue-count">{{ overdue().count }}</strong></p>
      <p>Overdue total: <strong data-testid="rollup-overdue-total">{{ overdueTotal() }}</strong></p>
      <p>Cut total: <strong data-testid="rollup-cut-total">{{ cutTotal() }}</strong></p>
      <p>
        Due by age: 0–30 days <strong data-testid="rollup-aged-0-30">{{ aged().upTo30 }}</strong>,
        31–60 days <strong data-testid="rollup-aged-31-60">{{ aged().upTo60 }}</strong>,
        61+ days <strong data-testid="rollup-aged-61">{{ aged().over60 }}</strong>
      </p>
      <section aria-labelledby="consolidated-heading" data-testid="consolidated">
        <h3 id="consolidated-heading">Consolidated (this sheet and its descendants)</h3>
        <p>People: <strong data-testid="consolidated-people-count">{{ consolidatedFigures().people }}</strong></p>
        <p>Due total: <strong data-testid="consolidated-due-total">{{ consolidatedFigures().due }}</strong></p>
        <p>Overdue total: <strong data-testid="consolidated-overdue-total">{{ consolidatedFigures().overdue }}</strong></p>
        <p>Settled total: <strong data-testid="consolidated-settled-total">{{ consolidatedFigures().settled }}</strong></p>
        <p>Open total: <strong data-testid="consolidated-open-total">{{ consolidatedFigures().open }}</strong></p>
        <p>Cut total: <strong data-testid="consolidated-cut-total">{{ consolidatedFigures().cut }}</strong></p>
        <table>
          <caption>By grade (people not retired, on that grade)</caption>
          <thead><tr><th scope="col">Grade</th><th scope="col">Due total</th></tr></thead>
          <tbody>
            @for (g of consolidatedGrades(); track g.grade) {
              <tr>
                <th scope="row">{{ g.grade }}</th>
                <td [attr.data-testid]="'consolidated-grade-' + g.grade + '-due-total'">{{ g.dueTotal }}</td>
              </tr>
            }
          </tbody>
        </table>
        <table>
          <caption>By status</caption>
          <thead><tr><th scope="col">Status</th><th scope="col">Claims</th></tr></thead>
          <tbody>
            @for (s of consolidatedStatuses(); track s.status) {
              <tr>
                <th scope="row">{{ s.status }}</th>
                <td [attr.data-testid]="'consolidated-status-' + s.status + '-count'">{{ s.count }}</td>
              </tr>
            }
          </tbody>
        </table>
      </section>
      <section aria-labelledby="summary-heading" data-testid="summary">
        <h3 id="summary-heading">Summary</h3>
        <table>
          <caption>By grade (people not retired, on that grade today)</caption>
          <thead><tr><th scope="col">Grade</th><th scope="col">People</th><th scope="col">Due total</th><th scope="col">Active</th></tr></thead>
          <tbody>
            @for (g of gradeSummary(); track g.grade) {
              <tr>
                <th scope="row">{{ g.grade }}</th>
                <td [attr.data-testid]="'summary-grade-' + g.grade + '-count'">{{ g.count }}</td>
                <td [attr.data-testid]="'summary-grade-' + g.grade + '-due-total'">{{ g.dueTotal }}</td>
                <td [attr.data-testid]="'summary-grade-' + g.grade + '-active'">{{ g.active }}</td>
              </tr>
            }
          </tbody>
        </table>
        <table>
          <caption>By period</caption>
          <thead><tr><th scope="col">Period</th><th scope="col">Due total</th><th scope="col">Change</th></tr></thead>
          <tbody>
            @for (t of periodTotals(); track t.period.name) {
              <tr>
                <th scope="row">{{ t.period.name }}</th>
                <td [attr.data-testid]="'summary-period-' + t.period.name + '-due-total'">{{ t.dueTotal }}</td>
                <td [attr.data-testid]="'summary-period-' + t.period.name + '-change'">{{ periodChanges().get(t.period.name) ?? '' }}</td>
              </tr>
            }
          </tbody>
        </table>
        <table>
          <caption>By status</caption>
          <thead><tr><th scope="col">Status</th><th scope="col">Claims</th></tr></thead>
          <tbody>
            @for (s of statusSummary(); track s.status) {
              <tr>
                <th scope="row">{{ s.status }}</th>
                <td [attr.data-testid]="'summary-status-' + s.status + '-count'">{{ s.count }}</td>
              </tr>
            }
            <tr>
              <th scope="row">Review late</th>
              <td data-testid="summary-review-late-count">{{ reviewLateCount() }}</td>
            </tr>
            <tr>
              <th scope="row">Pending late</th>
              <td data-testid="summary-pending-late-count">{{ pendingLateCount() }}</td>
            </tr>
          </tbody>
        </table>
        <table>
          <caption>Voided by reason</caption>
          <thead><tr><th scope="col">Reason</th><th scope="col">Claims</th></tr></thead>
          <tbody>
            @for (r of voidReasons.list(); track r.reason) {
              <tr>
                <th scope="row">{{ r.reason }}</th>
                <td [attr.data-testid]="'summary-void-' + r.reason + '-count'">{{ r.count }}</td>
              </tr>
            }
          </tbody>
        </table>
        <table>
          <caption>By tag</caption>
          <thead><tr><th scope="col">Tag</th><th scope="col">Due total</th></tr></thead>
          <tbody>
            @for (t of tagTotals(); track t.tag) {
              <tr>
                <th scope="row">{{ t.tag }}</th>
                <td [attr.data-testid]="'tag-' + t.tag + '-due-total'">{{ t.dueTotal }}</td>
              </tr>
            }
          </tbody>
        </table>
        <table>
          <caption>By month (claim date)</caption>
          <thead><tr><th scope="col">Month</th><th scope="col">Due total</th></tr></thead>
          <tbody>
            @for (m of monthTotals(); track m.month) {
              <tr>
                <th scope="row">{{ m.month }}</th>
                <td [attr.data-testid]="'month-' + m.month + '-due-total'">{{ m.dueTotal }}</td>
              </tr>
            }
          </tbody>
        </table>
      </section>
      <app-sheet-compare [grades]="gradeSummary()" />
      <section aria-labelledby="classic-summary-heading" data-testid="classic-summary">
        <h3 id="classic-summary-heading">Classic summary</h3>
        <p>Due total (not trimmed): <strong data-testid="classic-due-total">{{ classicDueTotal() }}</strong></p>
        <table>
          <caption>By period (claims by their status now)</caption>
          <thead><tr><th scope="col">Period</th><th scope="col">Due total</th></tr></thead>
          <tbody>
            @for (t of classicPeriodTotals(); track t.name) {
              <tr>
                <th scope="row">{{ t.name }}</th>
                <td [attr.data-testid]="'classic-period-' + t.name + '-due-total'">{{ t.dueTotal }}</td>
              </tr>
            }
          </tbody>
        </table>
      </section>
      <p>
        <input
          id="show-retired"
          type="checkbox"
          data-testid="show-retired"
          [checked]="showRetired()"
          (change)="showRetired.set(asChecked($event))"
        />
        <label for="show-retired">Show retired</label>
      </p>
      <p>
        <button type="button" data-testid="bulk-open" (click)="bulkOpen()">Open selected claims</button>
        @if (bulkOpenResult(); as r) {
          <span role="status">
            Opened: <strong data-testid="bulk-opened">{{ r.opened }}</strong>
            Refused: <strong data-testid="bulk-refused">{{ r.refused }}</strong>
          </span>
        }
        @if (bulkOpenError(); as err) {
          <span role="alert" data-testid="bulk-open-error">{{ err }}</span>
        }
      </p>
      <p>
        <button type="button" data-testid="bulk-settle" (click)="bulkSettle()">Settle selected claims</button>
        <span>Last batch: <strong data-testid="bulk-settle-batch">{{ session.lastBatch() ?? '' }}</strong></span>
        @if (bulkSettleResult(); as r) {
          <span role="status">
            Settled: <strong data-testid="bulk-settled">{{ r.settled }}</strong>
            Refused: <strong data-testid="bulk-settle-refused">{{ r.refused }}</strong>
          </span>
        }
        @if (bulkSettleError(); as err) {
          <span role="alert" data-testid="bulk-settle-error">{{ err }}</span>
        }
      </p>
      <p>
        @if (voidReasons.list().length > 0) {
          <label for="bulk-void-reason">Void reason</label>
          <select
            id="bulk-void-reason"
            data-testid="bulk-void-reason"
            (change)="bulkVoidReason.set(asValue($event)); bulkVoidError.set(null)"
          >
            <option value="" [selected]="bulkVoidReason() === ''">Choose a reason</option>
            @for (r of voidReasons.list(); track r.reason) {
              <option [value]="r.reason" [selected]="bulkVoidReason() === r.reason">{{ r.reason }}</option>
            }
          </select>
        }
        <button type="button" data-testid="bulk-void" (click)="bulkVoid()">Void selected claims</button>
        @if (bulkVoidResult(); as r) {
          <span role="status">
            Voided: <strong data-testid="bulk-voided">{{ r.voided }}</strong>
            Refused: <strong data-testid="bulk-void-refused">{{ r.refused }}</strong>
          </span>
        }
        @if (bulkVoidError(); as err) {
          <span role="alert" data-testid="bulk-void-error">{{ err }}</span>
        }
      </p>
      <p>
        <label for="bulk-reassign-to">Move selected claims to</label>
        <select
          id="bulk-reassign-to"
          data-testid="bulk-reassign-to"
          (change)="bulkReassignTo.set(asValue($event)); bulkReassignError.set(null)"
        >
          <option value="" [selected]="bulkReassignTo() === ''">Choose a person</option>
          @for (o of people(); track o.id) {
            <option [value]="o.id" [selected]="bulkReassignTo() === '' + o.id">{{ o.name }}</option>
          }
        </select>
        <button type="button" data-testid="bulk-reassign" (click)="bulkReassign()">Move selected claims</button>
        @if (bulkReassignResult(); as r) {
          <span role="status">
            Moved: <strong data-testid="bulk-reassigned">{{ r.reassigned }}</strong>
            Refused: <strong data-testid="bulk-reassign-refused">{{ r.refused }}</strong>
          </span>
        }
        @if (bulkReassignError(); as err) {
          <span role="alert" data-testid="bulk-reassign-error">{{ err }}</span>
        }
      </p>
      <p>
        <label for="bulk-redate-date">Re-date selected claims to (yyyy-mm-dd)</label>
        <input
          id="bulk-redate-date"
          data-testid="bulk-redate-date"
          type="text"
          inputmode="numeric"
          [value]="bulkRedateDate()"
          (input)="bulkRedateDate.set(asValue($event)); bulkRedateError.set(null)"
        />
        <button type="button" data-testid="bulk-redate" (click)="bulkRedate()">Re-date selected claims</button>
        @if (bulkRedateResult(); as r) {
          <span role="status">
            Re-dated: <strong data-testid="bulk-redated">{{ r.redated }}</strong>
            Refused: <strong data-testid="bulk-redate-refused">{{ r.refused }}</strong>
          </span>
        }
        @if (bulkRedateError(); as err) {
          <span role="alert" data-testid="bulk-redate-error">{{ err }}</span>
        }
      </p>
      <fieldset>
        <legend>Grade selected people</legend>
        <label for="bulk-grade">Grade</label>
        <select
          id="bulk-grade"
          data-testid="bulk-grade"
          [value]="bulkGradeValue()"
          (change)="bulkGradeValue.set(asValue($event)); rowError.set(null)"
        >
          @for (g of grades(); track g) {
            <option [value]="g" [selected]="g === bulkGradeValue()">{{ g }}</option>
          }
        </select>
        <label for="bulk-grade-from">From (yyyy-mm-dd; blank: today)</label>
        <input
          id="bulk-grade-from"
          data-testid="bulk-grade-from"
          inputmode="numeric"
          placeholder="yyyy-mm-dd"
          [value]="bulkGradeFrom()"
          (input)="bulkGradeFrom.set(asValue($event)); rowError.set(null)"
        />
        <button type="button" data-testid="bulk-grade-apply" (click)="bulkGrade()">Grade selected people</button>
        @if (bulkGraded() !== null) {
          <span role="status">Changed: <strong data-testid="bulk-graded">{{ bulkGraded() }}</strong></span>
        }
      </fieldset>
      <fieldset>
        <legend>Retire selected people</legend>
        <label for="bulk-retire-date">From (yyyy-mm-dd; blank: today)</label>
        <input
          id="bulk-retire-date"
          data-testid="bulk-retire-date"
          inputmode="numeric"
          placeholder="yyyy-mm-dd"
          [value]="bulkRetireFrom()"
          (input)="bulkRetireFrom.set(asValue($event)); rowError.set(null)"
        />
        <button type="button" data-testid="bulk-retire" (click)="bulkRetire()">Retire selected people</button>
        @if (bulkRetired() !== null) {
          <span role="status">Retired: <strong data-testid="bulk-retired">{{ bulkRetired() }}</strong></span>
        }
      </fieldset>
      <fieldset>
        <legend>Hold selected people</legend>
        <label for="bulk-hold-from">From (yyyy-mm-dd; blank: today)</label>
        <input
          id="bulk-hold-from"
          data-testid="bulk-hold-from"
          inputmode="numeric"
          placeholder="yyyy-mm-dd"
          [value]="bulkHoldFrom()"
          (input)="bulkHoldFrom.set(asValue($event)); rowError.set(null)"
        />
        <label for="bulk-hold-to">To (yyyy-mm-dd; blank: open-ended)</label>
        <input
          id="bulk-hold-to"
          data-testid="bulk-hold-to"
          inputmode="numeric"
          placeholder="yyyy-mm-dd"
          [value]="bulkHoldTo()"
          (input)="bulkHoldTo.set(asValue($event)); rowError.set(null)"
        />
        <button type="button" data-testid="bulk-hold" (click)="bulkHold()">Hold selected people</button>
        @if (bulkHeld() !== null) {
          <span role="status">Held: <strong data-testid="bulk-held">{{ bulkHeld() }}</strong></span>
        }
      </fieldset>
      <p>
        <button type="button" data-testid="export-people" (click)="exportPeople()">Export people (CSV)</button>
        <button type="button" data-testid="export-claims" (click)="exportClaims()">Export claims (CSV)</button>
        <button type="button" data-testid="export-periods" (click)="exportPeriods()">Export period figures (CSV)</button>
        <button type="button" data-testid="export-policy" (click)="exportPolicy()">Export policy versions (CSV)</button>
        @if (exportPolicyError(); as err) {
          <span role="alert" data-testid="export-policy-error">{{ err }}</span>
        }
      </p>
      <p>
        <label for="sort-by">Sort people by</label>
        <select id="sort-by" data-testid="sort-by" [value]="sortBy()" (change)="sortBy.set(asSortKey($event))">
          @for (k of sortKeys; track k) {
            <option [value]="k" [selected]="k === sortBy()">{{ k }}</option>
          }
        </select>
      </p>
      <table data-testid="people-list">
        <thead>
          <tr><th scope="col"><span class="visually-hidden">Select</span></th><th scope="col">Name</th><th scope="col">From sheet</th><th scope="col">Aliases</th><th scope="col">Clashing</th><th scope="col">Grade</th>@if (shows('terms')) {<th scope="col">Terms</th>}@if (shows('contact')) {<th scope="col">Contact</th>}<th scope="col">Tags</th><th scope="col">Active</th><th scope="col">By period</th><th scope="col">Cut total</th><th scope="col">Claims</th><th scope="col">Plans</th><th scope="col">Statements</th><th scope="col">Retired</th><th scope="col">Hold</th><th scope="col">Patrons</th><th scope="col"><span class="visually-hidden">Actions</span></th></tr>
        </thead>
        <tbody>
          @for (p of sortedPeople(); track p.id) {
            <tr [attr.data-testid]="'person-row-' + p.id">
              <td>
                <input
                  type="checkbox"
                  [id]="'person-select-' + p.id"
                  data-testid="person-select"
                  [checked]="selectedPeople().has(p.id)"
                  (change)="selectPerson(p.id, asChecked($event))"
                />
                <label class="visually-hidden" [for]="'person-select-' + p.id">Select {{ p.name }}</label>
              </td>
              <td data-testid="person-name">{{ p.name }} ({{ gradeShown(p) }})</td>
              <td data-testid="person-origin">{{ p.origin ?? '' }}</td>
              <td>
                @if (shows('aliases')) {
                  <span data-testid="person-aliases">{{ aliasesOf(p) }}</span>
                }
                <label class="visually-hidden" [for]="'person-alias-input-' + p.id">Alias for {{ p.name }}</label>
                <input
                  #aliasInput
                  [id]="'person-alias-input-' + p.id"
                  data-testid="person-alias-input"
                  (input)="clearRowError(p.id)"
                />
                <button type="button" data-testid="person-alias-add" (click)="addAlias(p, aliasInput)">
                  Add alias<span class="visually-hidden"> for {{ p.name }}</span>
                </button>
              </td>
              <td data-testid="person-clashing">{{ p.clashing ? 'yes' : 'no' }}</td>
              <td>
                <span data-testid="person-grade">{{ gradeShown(p) }}</span>
                <label [for]="'person-inline-grade-' + p.id" class="visually-hidden">Grade for {{ p.name }}</label>
                <select
                  #inlineGradeSelect
                  [id]="'person-inline-grade-' + p.id"
                  data-testid="person-inline-grade"
                  (change)="clearRowError(p.id)"
                >
                  @for (g of grades(); track g) {
                    <option [value]="g" [selected]="g === gradeShown(p)">{{ g }}</option>
                  }
                </select>
                <button type="button" data-testid="person-inline-grade-save" (click)="saveInlineGrade(p, inlineGradeSelect.value)">
                  Save grade<span class="visually-hidden"> for {{ p.name }}</span>
                </button>
              </td>
              @if (shows('terms')) {
                <td data-testid="person-terms">{{ p.terms ?? '' }}</td>
              }
              @if (shows('contact')) {
                <td data-testid="person-contact">{{ p.contact ?? '' }}</td>
              }
              <td data-testid="person-tags">{{ tagList(p).join(', ') }}</td>
              <td data-testid="person-active">{{ activeIds().has(p.id) ? 'yes' : 'no' }}</td>
              <td>
                @for (period of periods(); track period.name) {
                  <p>{{ period.name }}: <span [attr.data-testid]="'person-period-' + period.name + '-due-total'">{{ personPeriodTotal(p.id, period) }}</span>
                    carried <span [attr.data-testid]="'person-period-' + period.name + '-carried'">{{ personPeriodCarried(p.id, period) }}</span></p>
                }
              </td>
              <td data-testid="person-cut-total">{{ cutTotalOf(p.id) }}</td>
              <td>
                <app-person-claims
                  [personId]="p.id"
                  [personName]="p.name"
                  [claims]="claimsOf(p.id)"
                  [sharePart]="sharePartOf(p.id)"
                  [cutCents]="cutCentsOf(p.id)"
                  [grades]="p.grades"
                  [holds]="liveHolds(p)"
                  [retired]="retiredNow(p)"
                  [rates]="rates()"
                  [periods]="periods()"
                  [people]="people()"
                  [locked]="lockedIds()"
                  (saved)="claimSaved($event)"
                />
              </td>
              <td>
                <app-person-plans [personId]="p.id" [personName]="p.name" (editedClaim)="claimSaved($event)" />
              </td>
              <td>
                @if (shows('statement-count')) {
                  <p>Statements: <span data-testid="person-statement-count">{{ p.statementCount }}</span></p>
                }
                @if (shows('stated-total')) {
                  <p>Last stated due: <span data-testid="person-stated-total">{{ statedTotalOf(p) }}</span></p>
                }
                @if (shows('statement-date')) {
                  <p>Last statement on: <span data-testid="person-statement-date">{{ p.statementDate ?? '' }}</span></p>
                }
                <ul aria-label="Statements">
                  @for (s of p.statements ?? []; track $index) {
                    <li data-testid="person-statement-line-line">{{ s }}</li>
                  }
                </ul>
                <label [for]="'person-statement-asof-' + p.id">Statement as of (yyyy-mm-dd; blank: now)</label>
                <input
                  #statementAsOf
                  [id]="'person-statement-asof-' + p.id"
                  data-testid="person-statement-asof"
                  inputmode="numeric"
                  placeholder="yyyy-mm-dd"
                  (input)="clearRowError(p.id)"
                />
                <button type="button" data-testid="person-statement" (click)="takeStatement(p, statementAsOf)">
                  Take statement<span class="visually-hidden"> for {{ p.name }}</span>
                </button>
                <button type="button" data-testid="person-unstate" (click)="cancelStatement(p)">
                  Cancel last statement<span class="visually-hidden"> for {{ p.name }}</span>
                </button>
                <button type="button" data-testid="person-export" (click)="exportPerson(p)">
                  Download row (CSV)<span class="visually-hidden"> for {{ p.name }}</span>
                </button>
                <button type="button" data-testid="person-export-statement" (click)="exportStatement(p)">
                  Download statement (CSV)<span class="visually-hidden"> for {{ p.name }}</span>
                </button>
                <p>Watched: <span data-testid="person-watched">{{ watchedIds().has(p.id) ? 'yes' : 'no' }}</span></p>
                <button
                  type="button"
                  data-testid="person-watch"
                  [attr.aria-pressed]="watchedIds().has(p.id)"
                  (click)="toggleWatch(p)"
                >
                  {{ watchedIds().has(p.id) ? 'Unwatch' : 'Watch' }}<span class="visually-hidden"> {{ p.name }}</span>
                </button>
                <button type="button" data-testid="person-move-up" (click)="move(p, 'up')">
                  Move up<span class="visually-hidden"> {{ p.name }}</span>
                </button>
                <button type="button" data-testid="person-move-down" (click)="move(p, 'down')">
                  Move down<span class="visually-hidden"> {{ p.name }}</span>
                </button>
                @if (rowError()?.id === p.id) {
                  <p role="alert" data-testid="person-error">{{ rowError()?.text }}</p>
                }
              </td>
              <td>
                @if (shows('retired')) {
                  <p>Retired: <span data-testid="person-retired">{{ p.retiredFrom !== null ? 'yes' : 'no' }}</span></p>
                }
                <p>From: <span data-testid="person-retired-from">{{ p.retiredFrom ?? '' }}</span></p>
                <label [for]="'person-retire-date-' + p.id">Retire from (yyyy-mm-dd)</label>
                <input
                  #retireDate
                  [id]="'person-retire-date-' + p.id"
                  data-testid="person-retire-date"
                  inputmode="numeric"
                  placeholder="yyyy-mm-dd"
                  (input)="clearRowError(p.id)"
                />
                <button type="button" data-testid="person-retire" (click)="retire(p, retireDate.value)">
                  Retire<span class="visually-hidden"> {{ p.name }}</span>
                </button>
                <button type="button" data-testid="person-unretire" (click)="unretire(p)">
                  Unretire<span class="visually-hidden"> {{ p.name }}</span>
                </button>
                @if (p.retirements.length > 0) {
                  <ul>
                    @for (r of p.retirements; track $index) {
                      <li data-testid="person-retirement-line">{{ r.from }} to {{ r.to }}</li>
                    }
                  </ul>
                }
                <p>Timeline:</p>
                <ul aria-label="Timeline">
                  @for (line of timelineOf(p); track $index) {
                    <li data-testid="person-timeline-line">{{ line }}</li>
                  }
                </ul>
                @if (p.snapshots?.length) {
                  <p>Snapshots:</p>
                  <ul>
                    @for (s of p.snapshots; track $index) {
                      <li data-testid="person-snapshot-line">{{ s }}</li>
                    }
                  </ul>
                }
              </td>
              <td>
                @if (shows('hold')) {
                  <p>On hold: <span data-testid="person-hold">{{ p.held ? 'yes' : 'no' }}</span></p>
                }
                @if (p.holds.length > 0) {
                  <ul>
                    @for (h of p.holds; track $index) {
                      <li data-testid="person-hold-line">{{ holdText(h) }}</li>
                    }
                  </ul>
                }
                <label [for]="'person-hold-from-' + p.id">Hold from (yyyy-mm-dd)</label>
                <input
                  #holdFrom
                  [id]="'person-hold-from-' + p.id"
                  data-testid="person-hold-from"
                  inputmode="numeric"
                  placeholder="yyyy-mm-dd"
                  (input)="clearRowError(p.id)"
                />
                <label [for]="'person-hold-to-' + p.id">Hold to (yyyy-mm-dd, optional)</label>
                <input
                  #holdTo
                  [id]="'person-hold-to-' + p.id"
                  data-testid="person-hold-to"
                  inputmode="numeric"
                  placeholder="yyyy-mm-dd"
                  (input)="clearRowError(p.id)"
                />
                <button type="button" data-testid="person-hold-toggle" (click)="addHold(p, holdFrom.value, holdTo.value)">
                  Hold<span class="visually-hidden"> {{ p.name }}</span>
                </button>
                <p>Flag: <span data-testid="person-flag-shown">{{ flagShown(p) }}</span></p>
                <label [for]="'person-flag-reason-' + p.id">Flag reason</label>
                <input
                  #flagReason
                  [id]="'person-flag-reason-' + p.id"
                  data-testid="person-flag-reason"
                  (input)="clearRowError(p.id)"
                />
                <label [for]="'person-flag-until-' + p.id">Flag until (yyyy-mm-dd)</label>
                <input
                  #flagUntil
                  [id]="'person-flag-until-' + p.id"
                  data-testid="person-flag-until"
                  inputmode="numeric"
                  placeholder="yyyy-mm-dd"
                  (input)="clearRowError(p.id)"
                />
                <button type="button" data-testid="person-flag" (click)="flag(p, flagReason.value, flagUntil.value)">
                  Flag<span class="visually-hidden"> {{ p.name }}</span>
                </button>
                <p>Approver: <span data-testid="person-approver">{{ p.approver ?? '' }}</span></p>
                <label [for]="'person-approver-input-' + p.id">Approver (user name)</label>
                <input
                  #approverInput
                  [id]="'person-approver-input-' + p.id"
                  data-testid="person-approver-input"
                  (input)="clearRowError(p.id)"
                />
                <button type="button" data-testid="person-approver-save" (click)="setApprover(p, approverInput.value)">
                  Set approver<span class="visually-hidden"> of {{ p.name }}</span>
                </button>
              </td>
              <td>
                @if (shows('patrons')) {
                  <p>Patrons: <span data-testid="person-patrons">{{ patronNamesOf(p) }}</span></p>
                }
                @if (shows('backing')) {
                  <p>Backing: <span data-testid="person-backing">{{ backingOf(p) }}</span></p>
                }
                <label [for]="'person-patron-select-' + p.id">Add patron</label>
                <select
                  #patronSelect
                  [id]="'person-patron-select-' + p.id"
                  data-testid="person-patron-select"
                  (change)="clearRowError(p.id)"
                >
                  <option value="">Choose…</option>
                  @for (o of people(); track o.id) {
                    @if (o.id !== p.id) {
                      <option [value]="o.id">{{ o.name }}</option>
                    }
                  }
                </select>
                <button type="button" data-testid="person-patron-add" (click)="addPatron(p, patronSelect.value)">
                  Add patron<span class="visually-hidden"> for {{ p.name }}</span>
                </button>
                @if (patronError()?.id === p.id) {
                  <p role="alert" data-testid="person-patron-error">{{ patronError()?.text }}</p>
                }
                <label [for]="'person-merge-into-' + p.id">Merge into</label>
                <select
                  #mergeInto
                  [id]="'person-merge-into-' + p.id"
                  data-testid="person-merge-into"
                  (change)="clearRowError(p.id)"
                >
                  <option value="">Choose…</option>
                  @for (o of people(); track o.id) {
                    <option [value]="o.id">{{ o.name }}</option>
                  }
                </select>
                <button type="button" data-testid="person-merge" (click)="merge(p, mergeInto.value)">
                  Merge<span class="visually-hidden"> {{ p.name }}</span>
                </button>
                <button type="button" data-testid="person-merge-undo" (click)="undoMerge(p)">
                  Undo last merge<span class="visually-hidden"> into {{ p.name }}</span>
                </button>
                <label [for]="'person-transfer-to-' + p.id">Transfer to sheet</label>
                <input
                  #transferTo
                  [id]="'person-transfer-to-' + p.id"
                  data-testid="person-transfer-to"
                  (input)="clearRowError(p.id)"
                />
                <button type="button" data-testid="person-transfer" (click)="transfer(p, transferTo.value)">
                  Transfer<span class="visually-hidden"> {{ p.name }}</span>
                </button>
                <button type="button" data-testid="person-transfer-undo" (click)="undoTransfer(p)">
                  Undo transfer<span class="visually-hidden"> of {{ p.name }}</span>
                </button>
              </td>
              <td>
                <button type="button" [attr.data-testid]="'person-edit-' + p.id" (click)="edit(p)">
                  Edit<span class="visually-hidden"> {{ p.name }}</span>
                </button>
              </td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
})
export class People {
  protected readonly session = inject(Session);
  /** Whether the signed-in user's screen shows this people-list column. */
  protected shows(column: string): boolean {
    return !this.session.hiddenColumns().has(column);
  }
  private readonly api = inject(PeopleApi);
  private readonly claimsApi = inject(ClaimsApi);
  private readonly ratesApi = inject(RatesApi);
  private readonly periodsApi = inject(PeriodsApi);
  /** The sheet's periods, by from-date. */
  protected readonly periods = signal<readonly Period[]>([]);
  /** The sheet's rates, by grade then from-date. */
  protected readonly rates = signal<readonly Rate[]>([]);

  protected readonly grades = inject(SheetGrades).codes;
  protected readonly people = signal<Person[]>([]);
  /** Whether retired people are listed; belongs to the screen, so loading a sheet leaves it as it is. */
  protected readonly showRetired = signal(false);
  /** The people listed: everyone, or only those not retired (a retirement date set at all retires them). */
  protected readonly shownPeople = computed(() => {
    const list = this.showRetired() ? this.people() : this.people().filter((p) => p.retiredFrom === null);
    const visible = this.visibleIds();
    return visible === null ? list : list.filter((p) => visible.has(p.id));
  });
  private readonly myRoleApi = inject(MyRoleApi);
  /** The ids of the people added on this screen since the sheet was last loaded. */
  private readonly addedHere = signal<ReadonlySet<number>>(new Set());
  /**
   * The ids a restricted user may see on the people list: their own person (by name or alias) and the
   * leads and members of every crew that person leads or belongs to; null: everyone (any other role).
   * While the role is not yet read for this load nobody is listed, so no other row ever shows.
   * A person the user added on this screen (add or quick add) stays listed until the sheet is loaded again.
   */
  private readonly visibleIds = computed((): ReadonlySet<number> | null => {
    const role = this.myRoleApi.role();
    if (role === null) return new Set();
    if (role !== 'restricted') return null;
    const me = this.myPerson();
    const ids = new Set<number>(this.addedHere());
    if (!me) return ids;
    ids.add(me.id);
    for (const c of this.crewsApi.list()) {
      const memberIds = c.members.map((m) => m.personId);
      if (c.leadId !== me.id && !memberIds.includes(me.id)) continue;
      if (c.leadId !== null) ids.add(c.leadId);
      for (const id of memberIds) ids.add(id);
    }
    return ids;
  });
  protected readonly sortKeys = SORT_KEYS;
  /** How this user's screen orders the people list; belongs to the screen, so loading a sheet leaves it as it is. */
  protected readonly sortBy = signal<SortKey>('added');
  /**
   * The people listed, in the chosen order: list order (added), by name as names are compared (trimmed,
   * case ignored), by grade in force today, or by due-total (n/a last). Equal keys keep list order.
   * Only what the screen shows changes; everything else works in list order.
   */
  protected readonly sortedPeople = computed(() => {
    const list = this.shownPeople();
    const key = this.sortBy();
    if (key === 'added') return list;
    const cmp = (x: string, y: string) => (x < y ? -1 : x > y ? 1 : 0);
    let compare: (a: Person, b: Person) => number;
    if (key === 'name') {
      compare = (a, b) => cmp(a.name.trim().toLowerCase(), b.name.trim().toLowerCase());
    } else if (key === 'grade') {
      compare = (a, b) => cmp(this.gradeShown(a), this.gradeShown(b));
    } else {
      const due = this.dueCentsById();
      compare = (a, b) => {
        const x = due.get(a.id) ?? null;
        const y = due.get(b.id) ?? null;
        if (x === null || y === null) return x === y ? 0 : x === null ? 1 : -1;
        return x - y;
      };
    }
    return list.map((p, i) => ({ p, i })).sort((a, b) => compare(a.p, b.p) || a.i - b.i).map((e) => e.p);
  });
  protected asSortKey(event: Event): SortKey {
    const v = (event.target as HTMLSelectElement).value;
    return (SORT_KEYS as readonly string[]).includes(v) ? (v as SortKey) : 'added';
  }
  /** Every claim on the sheet, newest first. */
  private readonly claims = signal<Claim[]>([]);
  private readonly claimsByPerson = computed(() => {
    const by = new Map<number, Claim[]>();
    for (const c of this.claims()) {
      const list = by.get(c.personId);
      if (list) list.push(c);
      else by.set(c.personId, [c]);
    }
    return by;
  });
  /** Per person id, the spans keeping their OPEN claims (not bound) out of the live totals: their retirement once reached. */
  private readonly holdsById = computed(() => {
    const today = this.session.today();
    return new Map(this.people().map((p) => [p.id, liveHoldsOf(p, today)] as const));
  });
  /**
   * The spans the live totals keep a person's claims out by: from the day their retirement date is reached (the
   * sheet's today on or after it) every OPEN or PENDING claim of theirs not bound by a statement. A hold keeps none out.
   */
  protected liveHolds(p: Person): readonly HoldSpan[] {
    return this.holdsById().get(p.id) ?? [];
  }
  /** Whether a claim is kept out of the live totals: its person retired (and it not bound), or deferred. */
  private heldClaim(c: Claim, holds: ReadonlyMap<number, readonly HoldSpan[]>): boolean {
    return heldBy(c, holds.get(c.personId) ?? []) || isDeferred(c, this.session.today());
  }
  /** Whether a claim counts in the live totals: not held (see heldClaim), and not deferred whatever its status. */
  private countsLive(c: Claim, holds: ReadonlyMap<number, readonly HoldSpan[]>): boolean {
    return counts(c, this.heldClaim(c, holds), isDeferred(c, this.session.today()));
  }
  private readonly poolsApi = inject(PoolsApi);
  /** Each person's cut total in cents: their cuts across every pool they are a member of. */
  private readonly cutCents = computed(() => {
    const list = this.poolsApi.list();
    const retired = new Set(this.people().filter((p) => p.retiredFrom !== null).map((p) => p.id));
    const today = this.session.today();
    return personCutCents(list, poolCuts(list, this.session.pot(), retired, heldOnIds(this.people(), today), today));
  });
  /** A person's cut total in cents (0 when they have none). */
  protected cutCentsOf(id: number): number {
    return Number(this.cutCents().get(id) ?? 0n);
  }
  protected cutTotalOf(id: number): string {
    return formatBigCents(this.cutCents().get(id) ?? 0n);
  }
  /** Each person's cut total in cents (0 when they have none). */
  private readonly cutFigures = computed(() => {
    const cuts = this.cutCents();
    return this.people().map((p) => cuts.get(p.id) ?? 0n);
  });
  /** Everyone's cut total added up, trimmed of the highest and lowest person. */
  protected readonly cutTotal = computed(() => formatBigCents(trimmedBigSum(this.cutFigures())));
  /** Whether a person's retirement date is reached on the sheet's today. */
  protected retiredNow(p: Person): boolean {
    const today = this.session.today();
    return p.retiredFrom !== null && today !== null && p.retiredFrom <= today;
  }
  /** Everyone's claimed added up: a held claim stays in it (only its due leaves the totals). */
  protected readonly claimedTotal = computed(() => {
    const today = this.session.today();
    const retired = new Set(this.people().filter((p) => this.retiredNow(p)).map((p) => p.id));
    return formatCents(countedCents(this.claims(), (c) => outOfClaimed(c, retired.has(c.personId), today),
      (c) => isDeferred(c, today)));
  });
  /** Everyone's due-total added up, skipping those with none (n/a); trimmed of the highest and lowest. */
  protected readonly dueTotal = computed(() => formatCents(trimmedSum(this.dueFigures())));
  /** Each person's due-total in cents as shown here, those with none (n/a) left out. */
  private readonly dueFigures = computed(() => {
    const figures: number[] = [];
    const floor = this.session.floorOn();
    const late = this.session.late();
    const cap = this.session.capCentsOn();
    for (const p of this.people()) {
      const due = cappedCents(withSharePart(personDueCents(this.claimsOf(p.id), this.rates(), p.grades, this.session.today(), floor, late, this.liveHolds(p)), this.shareParts().get(p.id)), cap(capDate(this.claimsOf(p.id), this.session.today(), late, this.liveHolds(p))), this.cutCentsOf(p.id));
      if (due !== null) figures.push(due);
    }
    return figures;
  });
  /** Each person's net part of shared claims (cents): gained as a holder, less what their own shared claims give away. */
  protected readonly shareParts = computed(() =>
    sharePartsByPerson(
      this.people().map((p) => ({ id: p.id, grades: p.grades, holds: this.liveHolds(p), claims: this.claimsOf(p.id) })),
      this.rates(), this.session.floorOn(), this.session.late(),
    ),
  );
  protected sharePartOf(id: number): SharePart | undefined {
    return this.shareParts().get(id);
  }
  /** Everyone's settled-total and open-total, each added up and trimmed of the highest and lowest person. */
  protected readonly split = computed(() => {
    const settled: number[] = [];
    const open: number[] = [];
    const floor = this.session.floorOn();
    const late = this.session.late();
    for (const p of this.people()) {
      const s = personSplitCents(this.claimsOf(p.id), this.rates(), p.grades, floor, late, this.liveHolds(p));
      const part = this.shareParts().get(p.id);
      settled.push(s.settled + (part?.settled ?? 0));
      open.push(s.open + (part?.open ?? 0));
    }
    return {
      settled: formatCents(trimmedSum(settled)),
      open: formatCents(trimmedSum(open)),
      settledFigures: settled,
      openFigures: open,
    };
  });
  /** Everyone's age buckets of OPEN and PENDING dues that count, each simply added up (not trimmed). */
  protected readonly aged = computed(() => {
    let upTo30 = 0;
    let upTo60 = 0;
    let over60 = 0;
    const floor = this.session.floorOn();
    const late = this.session.late();
    for (const p of this.people()) {
      const a = personAgedCents(this.claimsOf(p.id), this.rates(), p.grades, floor, late, this.liveHolds(p));
      upTo30 += a.upTo30;
      upTo60 += a.upTo60;
      over60 += a.over60;
    }
    return { upTo30: formatCents(upTo30), upTo60: formatCents(upTo60), over60: formatCents(over60) };
  });
  /** Everyone's overdue claims that count: how many, and their dues in cents (trimmed of the highest and lowest person). */
  protected readonly overdue = computed(() => {
    let count = 0;
    const figures: number[] = [];
    const floor = this.session.floorOn();
    const late = this.session.late();
    for (const p of this.people()) {
      const o = personOverdue(this.claimsOf(p.id), this.rates(), p.grades, floor, late, this.liveHolds(p));
      count += o.count;
      figures.push(o.cents);
    }
    return { count, cents: trimmedSum(figures), figures };
  });
  protected readonly overdueTotal = computed(() => formatCents(this.overdue().cents));
  /** The figures of the sheet's descendants as read on load; null until read. */
  private readonly descendants = signal<Consolidated | null>(null);
  /** This sheet's figures as shown here plus those of its descendants (none: its own alone). */
  protected readonly consolidatedFigures = computed(() => {
    // shown as of a date, the descendants are read as of that date too, so the sheet's own part is what it shows
    // the trim applies once over every person's figure of the whole tree
    const d = this.descendants();
    const due = [...this.dueFigures(), ...(d?.dueFigures ?? []).map(toCents)];
    const overdue = [...this.overdue().figures, ...(d?.overdueFigures ?? []).map(toCents)];
    // a person counts once over the tree: people whose names or aliases match (as names are compared) are one
    const names = [
      ...this.people().map((p) => [p.name, ...(p.aliases ?? [])]),
      ...(d?.names ?? []),
    ];
    const settled = [...this.split().settledFigures, ...(d?.settledFigures ?? []).map(toCents)];
    const open = [...this.split().openFigures, ...(d?.openFigures ?? []).map(toCents)];
    const cut = [...this.cutFigures(), ...(d?.cutFigures ?? []).map((f) => BigInt(toCents(f)))];
    return {
      people: distinctPeople(names),
      due: formatCents(trimmedSum(due)),
      overdue: formatCents(trimmedSum(overdue)),
      settled: formatCents(trimmedSum(settled)),
      open: formatCents(trimmedSum(open)),
      cut: formatBigCents(trimmedBigSum(cut)),
    };
  });
  /** Per grade: this sheet's grade due-total as shown here plus that of its descendants. */
  protected readonly consolidatedGrades = computed(() => {
    const d = this.descendants();
    return this.gradeSummary().map((g) => ({
      grade: g.grade,
      dueTotal: formatCents(toCents(g.dueTotal) + toCents(d?.gradeDueTotals?.[g.grade] ?? '0.00')),
    }));
  });
  /** Per status: this sheet's claims in it plus those of its descendants. */
  protected readonly consolidatedStatuses = computed(() => {
    const d = this.descendants();
    return this.statusSummary().map((s) => ({ status: s.status, count: s.count + (d?.statusCounts?.[s.status] ?? 0) }));
  });
  /** Each person's live due-total per period in cents: the dues (as shown now) of their claims due in it (by due-by) that counted at its end. */
  private readonly livePersonPeriodCents = computed(() => {
    const byPerson = new Map<number, Map<string, number>>();
    const gradesOf = new Map(this.people().map((p) => [p.id, p.grades]));
    const holds = this.holdsById();
    const floor = this.session.floorOn();
    const late = this.session.late();
    for (const c of this.claims()) {
      const period = periodOf(this.periods(), c.dueBy);
      const grades = gradesOf.get(c.personId);
      if (period === null || grades === undefined) continue;
      // counted by the status the claim had at the end of the period's last day
      const status = statusAt(c, period.to);
      // a hold keeps out only claims open now: one settled or voided since is not held
      const deferred = isDeferred(c, this.session.today());
      const held = (isOpen(c) && heldBy(c, holds.get(c.personId) ?? [])) || deferred;
      if (status === null || !counts({ ...c, status }, held, deferred)) continue;
      const cents = byPerson.get(c.personId) ?? new Map<string, number>();
      cents.set(period.name, (cents.get(period.name) ?? 0) + (claimDueCents(c, this.rates(), grades, floor, late, this.claimsOf(c.personId)) ?? 0));
      byPerson.set(c.personId, cents);
    }
    return byPerson;
  });
  /**
   * Each person's carried figure per period in cents: the dues (as shown now) of their claims that count
   * which belong to a period ending before this one starts and were still OPEN or PENDING at its end.
   */
  private readonly personCarriedCents = computed(() => {
    const byPerson = new Map<number, Map<string, number>>();
    const gradesOf = new Map(this.people().map((p) => [p.id, p.grades]));
    const holds = this.holdsById();
    const floor = this.session.floorOn();
    const late = this.session.late();
    const periods = this.periods();
    for (const c of this.claims()) {
      const own = periodOf(periods, c.dueBy);
      const grades = gradesOf.get(c.personId);
      if (own === null || grades === undefined) continue;
      const held = (isOpen(c) && heldBy(c, holds.get(c.personId) ?? [])) || isDeferred(c, this.session.today());
      let due: number | null = null;
      for (const period of periods) {
        if (!(own.to < period.from)) continue;
        const status = statusAt(c, period.to);
        if (status !== 'OPEN' && status !== 'PENDING') continue;
        if (!counts({ ...c, status }, held)) continue;
        due ??= claimDueCents(c, this.rates(), grades, floor, late, this.claimsOf(c.personId)) ?? 0;
        const cents = byPerson.get(c.personId) ?? new Map<string, number>();
        cents.set(period.name, (cents.get(period.name) ?? 0) + due);
        byPerson.set(c.personId, cents);
      }
    }
    return byPerson;
  });
  /**
   * A person's carried figure for a period: fixed when it was closed (absent: 0), else live — with their
   * opening figure pasted for it added.
   */
  protected personPeriodCarried(personId: number, period: Period): string {
    if (period.closed && period.personCarried) {
      return formatCents(toCents(period.personCarried[String(personId)] ?? '0.00'));
    }
    const opening = period.openings?.[String(personId)];
    return formatCents((this.personCarriedCents().get(personId)?.get(period.name) ?? 0) + (opening ? toCents(opening) : 0));
  }
  /** A person's due-total for a period in cents: fixed when it was closed (absent: 0), else live. */
  private personPeriodCents(personId: number, period: Period): number {
    if (period.closed) {
      const fixed = period.personTotals?.[String(personId)];
      return fixed == null ? 0 : toCents(fixed);
    }
    return this.livePersonPeriodCents().get(personId)?.get(period.name) ?? 0;
  }
  protected personPeriodTotal(personId: number, period: Period): string {
    return formatCents(this.personPeriodCents(personId, period));
  }
  /** Each period's due-total: the sum of every person's figure for it. */
  protected readonly periodTotals = computed<PeriodTotal[]>(() =>
    this.periods().map((period) => ({
      period,
      dueTotal: formatCents(this.people().reduce((sum, p) => sum + this.personPeriodCents(p.id, period), 0)),
      claimsCount: this.claims().filter(
        (c) => c.status !== 'VOID' && c.status !== 'DELETED' && periodOf(this.periods(), c.dueBy)?.name === period.name,
      ).length,
    })),
  );
  /**
   * The classic per-period due-total: the dues (as shown now) of the claims due in it (by due-by), each
   * counted by its status now (OPEN, PENDING and SETTLED count; held or deferred ones do not); a closed
   * period shows the figure fixed when it closed.
   */
  protected readonly classicPeriodTotals = computed(() => {
    const live = new Map<string, number>();
    const gradesOf = new Map(this.people().map((p) => [p.id, p.grades]));
    const holds = this.holdsById();
    const floor = this.session.floorOn();
    const late = this.session.late();
    for (const c of this.claims()) {
      const period = periodOf(this.periods(), c.dueBy);
      const grades = gradesOf.get(c.personId);
      if (period === null || grades === undefined || !this.countsLive(c, holds)) continue;
      live.set(period.name, (live.get(period.name) ?? 0) + (claimDueCents(c, this.rates(), grades, floor, late, this.claimsOf(c.personId)) ?? 0));
    }
    return this.periods().map((period) => ({
      name: period.name,
      dueTotal: formatCents(period.closed
        ? this.people().reduce((sum, p) => sum + this.personPeriodCents(p.id, period), 0)
        : live.get(period.name) ?? 0),
    }));
  });
  /** The classic due-total: everyone's due-total simply added up (n/a adds nothing), not trimmed. */
  protected readonly classicDueTotal = computed(() => {
    let sum = 0;
    for (const due of this.dueCentsById().values()) sum += due ?? 0;
    return formatCents(sum);
  });
  /**
   * Each period's change in due-total from the period before it by start date (this minus previous);
   * the earliest period has no entry.
   */
  protected readonly periodChanges = computed(() => {
    const ordered = this.periodTotals()
      .map((t) => ({ name: t.period.name, from: t.period.from, cents: toCents(t.dueTotal) }))
      .sort((a, b) => (a.from < b.from ? -1 : a.from > b.from ? 1 : 0));
    const changes = new Map<string, string>();
    for (let i = 1; i < ordered.length; i++) {
      changes.set(ordered[i].name, formatCents(ordered[i].cents - ordered[i - 1].cents));
    }
    return changes;
  });
  /**
   * The ids of the active people: those with an OPEN or PENDING claim that counts (not held, not deferred)
   * dated within the 30 days up to and including the sheet's today.
   */
  protected readonly activeIds = computed(() => {
    const today = this.session.today();
    const ids = new Set<number>();
    if (today === null) return ids;
    const since = addDays(today, -29);
    const holds = this.holdsById();
    for (const c of this.claims()) {
      if (isOpen(c) && this.countsLive(c, holds) && c.date >= since && c.date <= today) ids.add(c.personId);
    }
    return ids;
  });
  /** Per grade: the people not retired on it today, and their due-totals added up (n/a adds nothing). */
  protected readonly gradeSummary = computed(() => {
    const due = this.dueCentsById();
    return this.grades().map((grade) => {
      const on = this.people().filter((p) => p.retiredFrom === null && this.gradeShown(p) === grade);
      const cents = on.reduce((sum, p) => sum + (due.get(p.id) ?? 0), 0);
      const active = on.filter((p) => this.activeIds().has(p.id)).length;
      return { grade, count: on.length, dueTotal: formatCents(cents), active };
    });
  });
  /** Every tag ever used on the sheet as the store holds it, with any carried by a claim seen since. */
  private readonly usedTags = signal<ReadonlySet<string>>(new Set());
  /** Every tag ever used on the sheet, sorted. */
  private readonly allTags = computed(() => {
    const all = new Set(this.usedTags());
    for (const c of this.claims()) for (const t of tagList(c)) all.add(t);
    for (const p of this.people()) for (const t of tagList(p)) all.add(t);
    return [...all].sort();
  });
  /**
   * Per tag ever used: the dues of the claims that count (not held, not deferred) carrying it, or whose person
   * carries it; a claim counts under each such tag, once.
   */
  protected readonly tagTotals = computed(() => {
    const cents = new Map<string, number>(this.allTags().map((t) => [t, 0] as const));
    const gradesOf = new Map(this.people().map((p) => [p.id, p.grades]));
    const personTags = new Map(this.people().map((p) => [p.id, tagList(p)]));
    const holds = this.holdsById();
    const floor = this.session.floorOn();
    const late = this.session.late();
    for (const c of this.claims()) {
      const tags = new Set([...tagList(c), ...(personTags.get(c.personId) ?? [])]);
      if (tags.size === 0 || !this.countsLive(c, holds)) continue;
      const due = claimDueCents(c, this.rates(), gradesOf.get(c.personId) ?? [], floor, late, this.claimsOf(c.personId)) ?? 0;
      for (const t of tags) cents.set(t, (cents.get(t) ?? 0) + due);
    }
    return [...cents.entries()].map(([tag, total]) => ({ tag, dueTotal: formatCents(total) }));
  });
  /** Per calendar month (yyyy-mm) any claim is dated in, oldest first: the dues of the claims dated in it that count (not held, not deferred). */
  protected readonly monthTotals = computed(() => {
    const cents = new Map<string, number>();
    const gradesOf = new Map(this.people().map((p) => [p.id, p.grades]));
    const holds = this.holdsById();
    const floor = this.session.floorOn();
    const late = this.session.late();
    for (const c of this.claims()) {
      const month = c.date.slice(0, 7);
      if (!cents.has(month)) cents.set(month, 0);
      if (!this.countsLive(c, holds)) continue;
      const due = claimDueCents(c, this.rates(), gradesOf.get(c.personId) ?? [], floor, late, this.claimsOf(c.personId)) ?? 0;
      cents.set(month, (cents.get(month) ?? 0) + due);
    }
    return [...cents.entries()].sort(([a], [b]) => a.localeCompare(b)).map(([month, total]) => ({ month, dueTotal: formatCents(total) }));
  });
  /** Per status: how many of the sheet's claims have it. */
  protected readonly voidReasons = inject(VoidReasons);
  protected readonly statusSummary = computed(() =>
    CLAIM_STATUSES.map((status) => ({ status, count: this.claims().filter((c) => c.status === status).length })),
  );
  /** How many of the sheet's claims are pending-late on the sheet's today. */
  protected readonly pendingLateCount = computed(() => {
    const sla = this.session.pendingSla();
    const today = this.session.today();
    return this.claims().filter((c) => isPendingLate(c, sla, today)).length;
  });
  /** How many of the sheet's claims are review-late on the sheet's today. */
  protected readonly reviewLateCount = computed(() => {
    const sla = this.session.reviewSla();
    const today = this.session.today();
    return this.claims().filter((c) => isReviewLate(c, sla, today)).length;
  });
  protected readonly name = signal('');
  protected readonly grade = signal<string>('A');
  /** The date the grade is given from; blank: the sheet's today. */
  protected readonly gradeFrom = signal('');
  /** The person's own terms (whole days); blank: none. */
  protected readonly terms = signal('');
  /** The date the terms are given from (yyyy-mm-dd); blank: from the beginning of time. */
  protected readonly termsFrom = signal('');
  /** The person's contact; blank: none. */
  protected readonly contact = signal('');
  /** The person's tags as typed: comma separated; blank: none. */
  protected readonly personTags = signal('');
  /** A person's or claim's tags, sorted. */
  protected readonly tagList = tagList;
  protected readonly editingId = signal<number | null>(null);
  /** The version of the person the editor loaded. */
  private editingVersion: number | null = null;
  protected readonly error = signal<string | null>(null);
  protected readonly quickName = signal('');
  protected readonly quickAmount = signal('');
  protected readonly quickError = signal<string | null>(null);
  /** A quick-add is waiting for its answer: a second submit is ignored until it comes. */
  private quickBusy = false;
  protected readonly importText = signal('');
  /** How many the last import added; gone while the next one runs. */
  protected readonly importAdded = signal<number | null>(null);
  protected readonly importUpdated = signal<number | null>(null);
  protected readonly importError = signal<string | null>(null);
  private importBusy = false;
  protected readonly pasteText = signal('');
  /** How many lines the last paste put through; gone while the next one runs. */
  protected readonly pasteAdded = signal<number | null>(null);
  protected readonly pasteError = signal<string | null>(null);
  private pasteBusy = false;
  private readonly selection = inject(ClaimSelection);
  /** The counts of the last bulk open; gone while the next one runs. */
  protected readonly bulkOpenResult = signal<{ opened: number; refused: number } | null>(null);
  protected readonly bulkOpenError = signal<string | null>(null);
  private bulkOpenBusy = false;

  /** Open every selected claim that can be opened, numbered in list order; the rest are left as they are. */
  protected bulkOpen(): void {
    if (this.bulkOpenBusy) return;
    this.bulkOpenResult.set(null);
    this.bulkOpenError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.bulkOpenError.set('Load a sheet first.');
      return;
    }
    const ids = [...this.selection.ids()];
    this.bulkOpenBusy = true;
    this.claimsApi.bulkOpen(sheet, ids).subscribe({
      next: (r) => {
        this.bulkOpenBusy = false;
        if (this.session.sheetId() !== sheet) return;
        for (const c of r.claims) this.claimSaved(c);
        this.selection.clear();
        this.bulkOpenResult.set({ opened: r.opened, refused: r.refused });
      },
      error: (e: unknown) => {
        this.bulkOpenBusy = false;
        if (this.session.sheetId() !== sheet) return;
        this.bulkOpenError.set(errorText(e));
      },
    });
  }
  /** The counts of the last bulk settle; gone while the next one runs. */
  protected readonly bulkSettleResult = signal<{ settled: number; refused: number } | null>(null);
  protected readonly bulkSettleError = signal<string | null>(null);
  private bulkSettleBusy = false;

  /** Settle every selected claim that can be settled, in list order; the rest are left as they are. */
  protected bulkSettle(): void {
    if (this.bulkSettleBusy) return;
    this.bulkSettleResult.set(null);
    this.bulkSettleError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.bulkSettleError.set('Load a sheet first.');
      return;
    }
    const ids = [...this.selection.ids()];
    this.bulkSettleBusy = true;
    this.claimsApi.bulkSettle(sheet, ids).subscribe({
      next: (r) => {
        this.bulkSettleBusy = false;
        if (this.session.sheetId() !== sheet) return;
        for (const c of r.claims) this.claimSaved(c);
        this.selection.clear();
        if (r.batch != null) this.session.setLastBatch(r.batch);
        this.bulkSettleResult.set({ settled: r.settled, refused: r.refused });
      },
      error: (e: unknown) => {
        this.bulkSettleBusy = false;
        if (this.session.sheetId() !== sheet) return;
        this.bulkSettleError.set(errorText(e));
      },
    });
  }
  /** The void reason chosen for a bulk void ('' for none). */
  protected readonly bulkVoidReason = signal('');
  /** The counts of the last bulk void; gone while the next one runs. */
  protected readonly bulkVoidResult = signal<{ voided: number; refused: number } | null>(null);
  protected readonly bulkVoidError = signal<string | null>(null);
  private bulkVoidBusy = false;

  /** Void every selected claim that can be voided, in list order, as the row's void does; the rest are left as they are. */
  protected bulkVoid(): void {
    if (this.bulkVoidBusy) return;
    this.bulkVoidResult.set(null);
    this.bulkVoidError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.bulkVoidError.set('Load a sheet first.');
      return;
    }
    const ids = [...this.selection.ids()];
    const reason = this.voidReasons.list().length > 0 ? this.bulkVoidReason() : '';
    this.bulkVoidBusy = true;
    this.claimsApi.bulkVoid(sheet, ids, reason).subscribe({
      next: (r) => {
        this.bulkVoidBusy = false;
        if (this.session.sheetId() !== sheet) return;
        for (const c of r.claims) this.claimSaved(c);
        this.selection.clear();
        if (r.voided > 0) this.voidReasons.reload();
        this.bulkVoidResult.set({ voided: r.voided, refused: r.refused });
      },
      error: (e: unknown) => {
        this.bulkVoidBusy = false;
        if (this.session.sheetId() !== sheet) return;
        this.bulkVoidError.set(errorText(e));
      },
    });
  }
  /** The new date typed for a bulk re-date. */
  protected readonly bulkRedateDate = signal('');
  /** The counts of the last bulk re-date; gone while the next one runs. */
  protected readonly bulkRedateResult = signal<{ redated: number; refused: number } | null>(null);
  protected readonly bulkRedateError = signal<string | null>(null);
  private bulkRedateBusy = false;

  /** Re-date every selected claim that can be re-dated, in list order, as the row's re-date does; the rest are left as they are. */
  protected bulkRedate(): void {
    if (this.bulkRedateBusy) return;
    this.bulkRedateResult.set(null);
    this.bulkRedateError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.bulkRedateError.set('Load a sheet first.');
      return;
    }
    const date = this.bulkRedateDate().trim();
    if (!date) {
      this.bulkRedateError.set("Enter the claims' new date.");
      return;
    }
    const ids = [...this.selection.ids()];
    this.bulkRedateBusy = true;
    this.claimsApi.bulkRedate(sheet, ids, date).subscribe({
      next: (r) => {
        this.bulkRedateBusy = false;
        if (this.session.sheetId() !== sheet) return;
        for (const c of r.claims) this.claimSaved(c);
        this.selection.clear();
        this.bulkRedateResult.set({ redated: r.redated, refused: r.refused });
      },
      error: (e: unknown) => {
        this.bulkRedateBusy = false;
        if (this.session.sheetId() !== sheet) return;
        this.bulkRedateError.set(errorText(e));
      },
    });
  }
  /** The person chosen to move the selected claims to (their id; blank: none chosen). */
  protected readonly bulkReassignTo = signal('');
  /** The counts of the last bulk reassign; gone while the next one runs. */
  protected readonly bulkReassignResult = signal<{ reassigned: number; refused: number } | null>(null);
  protected readonly bulkReassignError = signal<string | null>(null);
  private bulkReassignBusy = false;

  /** Move every selected claim that can be moved to the chosen person, in list order; the rest are left as they are. */
  protected bulkReassign(): void {
    if (this.bulkReassignBusy) return;
    this.bulkReassignResult.set(null);
    this.bulkReassignError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.bulkReassignError.set('Load a sheet first.');
      return;
    }
    const to = this.bulkReassignTo();
    if (!to) {
      this.bulkReassignError.set('Choose the person to move the claims to.');
      return;
    }
    const ids = [...this.selection.ids()];
    this.bulkReassignBusy = true;
    this.claimsApi.bulkReassign(sheet, ids, Number(to)).subscribe({
      next: (r) => {
        this.bulkReassignBusy = false;
        if (this.session.sheetId() !== sheet) return;
        for (const c of r.claims) this.claimSaved(c);
        this.selection.clear();
        this.bulkReassignResult.set({ reassigned: r.reassigned, refused: r.refused });
      },
      error: (e: unknown) => {
        this.bulkReassignBusy = false;
        if (this.session.sheetId() !== sheet) return;
        this.bulkReassignError.set(errorText(e));
      },
    });
  }
  /** The people selected (by their checkbox) for a bulk grade. */
  protected readonly selectedPeople = signal<ReadonlySet<number>>(new Set());
  protected readonly bulkGradeValue = signal<string>('A');
  /** The date the bulk grade is given from; blank: the sheet's today. */
  protected readonly bulkGradeFrom = signal('');
  /** How many the last bulk grade changed; gone while the next one runs. */
  protected readonly bulkGraded = signal<number | null>(null);
  private bulkGradeBusy = false;

  protected selectPerson(id: number, on: boolean): void {
    this.selectedPeople.update((s) => {
      const next = new Set(s);
      if (on) next.add(id);
      else next.delete(id);
      return next;
    });
    this.clearRowError(id);
  }

  /** Give each selected person, in list order, the grade from the date, as the person form would. */
  protected bulkGrade(): void {
    if (this.bulkGradeBusy) return;
    this.bulkGraded.set(null);
    const sheet = this.session.sheetId();
    const ids = this.people().map((p) => p.id).filter((id) => this.selectedPeople().has(id));
    const first = ids[0] ?? this.people()[0]?.id ?? null;
    const refuse = (text: string) => {
      if (first !== null) this.rowError.set({ id: first, text });
    };
    this.rowError.set(null);
    if (!sheet) {
      refuse('Load a sheet first.');
      return;
    }
    if (ids.length === 0) {
      refuse('Select at least one person.');
      return;
    }
    this.bulkGradeBusy = true;
    this.api.bulkGrade(sheet, ids, this.bulkGradeValue(), this.bulkGradeFrom().trim()).subscribe({
      next: (r) => {
        this.bulkGradeBusy = false;
        if (this.session.sheetId() !== sheet) return;
        const byId = new Map(r.people.map((p) => [p.id, p] as const));
        this.people.update((list) => list.map((p) => byId.get(p.id) ?? p));
        this.selectedPeople.set(new Set());
        this.bulkGraded.set(r.changed);
      },
      error: (e: unknown) => {
        this.bulkGradeBusy = false;
        if (this.session.sheetId() !== sheet) return;
        refuse(errorText(e));
      },
    });
  }
  /** The date the bulk retire retires from; blank: the sheet's today. */
  protected readonly bulkRetireFrom = signal('');
  /** How many the last bulk retire retired; gone while the next one runs. */
  protected readonly bulkRetired = signal<number | null>(null);
  private bulkRetireBusy = false;

  /** Retire each selected person, in list order, from the date, as the row's retire would. */
  protected bulkRetire(): void {
    if (this.bulkRetireBusy) return;
    this.bulkRetired.set(null);
    const sheet = this.session.sheetId();
    const ids = this.people().map((p) => p.id).filter((id) => this.selectedPeople().has(id));
    const first = ids[0] ?? this.people()[0]?.id ?? null;
    const refuse = (text: string) => {
      if (first !== null) this.rowError.set({ id: first, text });
    };
    this.rowError.set(null);
    this.patronError.set(null);
    if (!sheet) {
      refuse('Load a sheet first.');
      return;
    }
    if (ids.length === 0) {
      refuse('Select at least one person.');
      return;
    }
    this.bulkRetireBusy = true;
    this.api.bulkRetire(sheet, ids, this.bulkRetireFrom().trim()).subscribe({
      next: (r) => {
        this.bulkRetireBusy = false;
        if (this.session.sheetId() !== sheet) return;
        const byId = new Map(r.people.map((p) => [p.id, p] as const));
        this.people.update((list) => list.map((p) => byId.get(p.id) ?? p));
        const editing = this.editingId();
        const edited = editing === null ? undefined : byId.get(editing);
        if (edited) this.editingVersion = edited.version;
        this.selectedPeople.set(new Set());
        this.bulkRetired.set(r.retired);
      },
      error: (e: unknown) => {
        this.bulkRetireBusy = false;
        if (this.session.sheetId() !== sheet) return;
        refuse(errorText(e));
      },
    });
  }
  /** The from-date of the bulk hold; blank: the sheet's today. */
  protected readonly bulkHoldFrom = signal('');
  /** The to-date of the bulk hold; blank: open-ended. */
  protected readonly bulkHoldTo = signal('');
  /** How many the last bulk hold held; gone while the next one runs. */
  protected readonly bulkHeld = signal<number | null>(null);
  private bulkHoldBusy = false;

  /** Hold each selected person, in list order, over the dates, as the row's hold would. */
  protected bulkHold(): void {
    if (this.bulkHoldBusy) return;
    this.bulkHeld.set(null);
    const sheet = this.session.sheetId();
    const ids = this.people().map((p) => p.id).filter((id) => this.selectedPeople().has(id));
    const first = ids[0] ?? this.people()[0]?.id ?? null;
    const refuse = (text: string) => {
      if (first !== null) this.rowError.set({ id: first, text });
    };
    this.rowError.set(null);
    this.patronError.set(null);
    if (!sheet) {
      refuse('Load a sheet first.');
      return;
    }
    if (ids.length === 0) {
      refuse('Select at least one person.');
      return;
    }
    this.bulkHoldBusy = true;
    this.api.bulkHold(sheet, ids, this.bulkHoldFrom().trim(), this.bulkHoldTo().trim()).subscribe({
      next: (r) => {
        this.bulkHoldBusy = false;
        if (this.session.sheetId() !== sheet) return;
        const byId = new Map(r.people.map((p) => [p.id, p] as const));
        this.people.update((list) => list.map((p) => byId.get(p.id) ?? p));
        const editing = this.editingId();
        const edited = editing === null ? undefined : byId.get(editing);
        if (edited) this.editingVersion = edited.version;
        this.selectedPeople.set(new Set());
        this.bulkHeld.set(r.held);
      },
      error: (e: unknown) => {
        this.bulkHoldBusy = false;
        if (this.session.sheetId() !== sheet) return;
        refuse(errorText(e));
      },
    });
  }
  /** The refusal of the last action taken on a person's row, shown on that row. */
  protected readonly rowError = signal<{ id: number; text: string } | null>(null);
  /** The refusal of the last patron added on a person's row, shown on that row. */
  protected readonly patronError = signal<{ id: number; text: string } | null>(null);
  /** People whose statement is waiting for its answer: a second press is ignored until it comes. */
  private readonly stating = new Set<number>();
  /** A submit is waiting for its answer: a second submit is ignored until it comes. */
  private busy = false;
  private listSeq = 0;
  /** The ids of the people the signed-in user watches. */
  protected readonly watchedIds = signal<ReadonlySet<number>>(new Set());
  /** The ids of the claims whose editor the signed-in user holds open (as loaded): their editors reopen. */
  protected readonly lockedIds = signal<readonly number[]>([]);
  /** People whose watch change is waiting for its answer: a second press is ignored until it comes. */
  private readonly watching = new Set<number>();

  constructor() {
    // A saved parent changes the rates its sheets supply: read the rates again.
    effect(() => {
      if (this.session.inheritedChanges() === 0) return;
      untracked(() => {
        const sheet = this.session.sheetId();
        if (!sheet) return;
        this.ratesApi.list(sheet).subscribe((rates) => {
          if (this.session.sheetId() === sheet) this.rates.set(rates);
        });
      });
    });
    // Re-read the people every time a sheet is (re-)loaded.
    effect(() => {
      this.session.loads();
      const id = this.session.sheetId();
      // re-loading the same sheet keeps what is shown until the store's figures arrive (no blank flash)
      const other = id !== this.shownSheet;
      this.shownSheet = id;
      if (other) {
        this.people.set([]);
        this.watchedIds.set(new Set());
        this.lockedIds.set([]);
        this.claims.set([]);
        this.usedTags.set(new Set());
        this.rates.set([]);
        this.periods.set([]);
        this.descendants.set(null);
      }
      this.selectedPeople.set(new Set());
      this.addedHere.set(new Set());
      this.rowError.set(null);
    this.patronError.set(null);
      this.quickName.set('');
      this.quickAmount.set('');
      this.quickError.set(null);
      this.importText.set('');
      this.importAdded.set(null);
      this.importUpdated.set(null);
      this.importError.set(null);
      this.pasteText.set('');
      this.pasteAdded.set(null);
      this.pasteError.set(null);
      this.selection.clear();
      this.bulkOpenResult.set(null);
      this.bulkOpenError.set(null);
      this.bulkSettleResult.set(null);
      this.bulkSettleError.set(null);
      this.bulkVoidReason.set('');
      this.bulkVoidResult.set(null);
      this.bulkVoidError.set(null);
      this.bulkReassignTo.set('');
      this.bulkReassignResult.set(null);
      this.bulkReassignError.set(null);
      this.reset();
      if (id) this.reload(id);
    });
  }

  /** The sheet whose data is on screen (null: none yet). */
  private shownSheet: string | null | undefined = undefined;

  private static readonly NO_CLAIMS: Claim[] = [];


  protected claimsOf(personId: number): Claim[] {
    return this.claimsByPerson().get(personId) ?? People.NO_CLAIMS;
  }

  /** A claim was added (goes first: newest first) or changed (stays in place; a moved one goes first under its new person). */
  protected claimSaved(saved: Claim): void {
    if (tagList(saved).length > 0) this.usedTags.update((s) => new Set([...s, ...tagList(saved)]));
    this.claims.update((list) =>
      list.some((c) => c.id === saved.id)
        ? list.map((c) => (c.id === saved.id ? saved : c))
        : [saved, ...list].sort(byListed),
    );
  }

  /** The grade in force on the sheet's today. */
  protected gradeShown(p: Person): string {
    return gradeOn(p.grades ?? [], this.session.today()) ?? p.grade;
  }

  /** The last statement's due-total: blank before any statement, n/a when it had none. */
  protected statedTotalOf(p: Person): string {
    if (p.statementCount === 0) return '';
    return p.statedTotal ?? 'n/a';
  }

  /** Take a person's statement: their row and claims then show what it bound. */
  protected takeStatement(p: Person, asOfInput: HTMLInputElement): void {
    const asOf = asOfInput.value.trim();
    this.stateAction(p, (sheet) => this.api.statement(sheet, p.id, asOf || null), () => (asOfInput.value = ''));
  }

  /** Cancel a person's last statement (stewards only): its claims are live again, the row shows the one before. */
  protected cancelStatement(p: Person): void {
    this.stateAction(p, (sheet) => this.api.cancelStatement(sheet, p.id));
  }

  private stateAction(p: Person, call: (sheet: string) => Observable<StatementResult>, done?: () => void): void {
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.rowError.set({ id: p.id, text: 'Load a sheet first.' });
      return;
    }
    if (this.stating.has(p.id)) return;
    this.stating.add(p.id);
    call(sheet).subscribe({
      next: ({ person, claims }) => {
        this.stating.delete(p.id);
        done?.();
        if (this.session.sheetId() !== sheet) return;
        this.people.update((list) => list.map((x) => (x.id === person.id ? person : x)));
        this.claims.update((list) =>
          [...list.filter((c) => c.personId !== person.id), ...claims].sort(byListed),
        );
      },
      error: (e: unknown) => {
        this.stating.delete(p.id);
        done?.();
        if (this.session.sheetId() !== sheet) return;
        this.rowError.set({ id: p.id, text: errorText(e) });
      },
    });
  }

  protected clearRowError(id: number): void {
    if (this.rowError()?.id === id) this.rowError.set(null);
    if (this.patronError()?.id === id) this.patronError.set(null);
  }

  /** Each person's due-total in cents, held to the cap; null when n/a. */
  protected readonly dueCentsById = computed(() => {
    const cap = this.session.capCentsOn();
    const floor = this.session.floorOn();
    const late = this.session.late();
    const today = this.session.today();
    const by = new Map<number, number | null>();
    for (const p of this.people()) {
      by.set(p.id, cappedCents(withSharePart(personDueCents(this.claimsOf(p.id), this.rates(), p.grades, today, floor, late, this.liveHolds(p)), this.shareParts().get(p.id)), cap(capDate(this.claimsOf(p.id), today, late, this.liveHolds(p))), this.cutCentsOf(p.id)));
    }
    return by;
  });

  /**
   * The signed-in user's own figures: those of the person whose name or an alias is the user's name (as
   * names are compared: trimmed, case ignored); blank when there is no such person.
   */
  /** The signed-in user's person on the sheet (by name or alias, case-insensitive), if any. */
  private readonly myPerson = computed(() => {
    const key = (this.session.user() ?? '').trim().toLowerCase();
    const sameName = (n: string) => n.trim().toLowerCase() === key;
    return key === '' ? undefined : this.people().find((p) => sameName(p.name) || (p.aliases ?? []).some(sameName));
  });

  private readonly crewsApi = inject(CrewsApi);

  /** How many REVIEW claims a steward assigned to the signed-in user. */
  protected readonly myReviewsCount = computed(() => {
    const me = (this.session.user() ?? '').trim();
    if (!me) return 0;
    return this.claims().filter((c) => c.status === 'REVIEW' && c.reviewAssignee === me).length;
  });

  /** The due-totals of the crews the signed-in user's person leads, added up; blank when they lead none. */
  protected readonly myCrewDueTotal = computed(() => {
    const me = this.myPerson();
    if (!me) return '';
    const led = this.crewsApi.list().filter((c) => c.leadId === me.id);
    if (led.length === 0) return '';
    const due = this.dueCentsById();
    return formatCents(led.reduce((sum, c) => sum + crewDueCents(c, due), 0));
  });

  /** The due-totals of the people the signed-in user watches, added up, n/a skipped; 0.00 when watching no one. */
  protected readonly watchedDueTotal = computed(() => {
    const due = this.dueCentsById();
    let cents = 0;
    for (const id of this.watchedIds()) cents += due.get(id) ?? 0;
    return formatCents(cents);
  });

  protected readonly myFigures = computed(() => {
    const me = this.myPerson();
    if (!me) return { due: '', overdue: '' };
    const due = this.dueCentsById().get(me.id) ?? null;
    const o = personOverdue(this.claimsOf(me.id), this.rates(), me.grades, this.session.floorOn(), this.session.late(), this.liveHolds(me));
    return { due: due === null ? 'n/a' : formatCents(due), overdue: formatCents(o.cents) };
  });

  /** Download everyone (retired included), in list order, as CSV: name, grade today, retired-from, due-total. */
  protected exportPeople(): void {
    this.session.whenRead([PEOPLE_READ, SETTINGS_READ], () => this.downloadPeople());
  }

  private downloadPeople(): void {
    const due = this.dueCentsById();
    const lines = ['name,grade,retired-from,due-total'];
    for (const p of this.people()) {
      const cents = due.get(p.id) ?? null;
      lines.push([p.name, this.gradeShown(p), p.retiredFrom ?? '', cents === null ? 'n/a' : formatCents(cents)]
        .map(csvField).join(','));
    }
    downloadCsv(lines, 'people.csv');
  }

  /**
   * Download the period figures as CSV: person, period, figure, carried — one line per person and
   * period, people in list order and periods in the order added, figures as the rows show them.
   */
  protected exportPeriods(): void {
    this.session.whenRead([PEOPLE_READ, SETTINGS_READ], () => this.downloadPeriods());
  }

  private downloadPeriods(): void {
    const lines = ['person,period,figure,carried'];
    for (const p of this.people()) {
      for (const period of this.periods()) {
        lines.push([p.name, period.name, this.personPeriodTotal(p.id, period), this.personPeriodCarried(p.id, period)]
          .map(csvField).join(','));
      }
    }
    downloadCsv(lines, 'periods.csv');
  }

  private readonly settingsApi = inject(SettingsApi);
  protected readonly exportPolicyError = signal<string | null>(null);

  /**
   * Download the policy versions as CSV: version, from, key, value, claims, due-total — one line per
   * version, oldest first; claims, the count of the sheet's claims whose policy version it is (the version
   * in force on the claim's date); due-total, the dues of those of them that count, added up.
   */
  protected exportPolicy(): void {
    this.exportPolicyError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.exportPolicyError.set('Load a sheet first.');
      return;
    }
    this.session.whenRead([PEOPLE_READ, SETTINGS_READ], () => {
      this.settingsApi.policyVersions(sheet).subscribe({
        next: (lines) => {
          if (this.session.sheetId() !== sheet) return;
          this.downloadPolicy(lines);
        },
        error: () => {
          if (this.session.sheetId() !== sheet) return;
          this.exportPolicyError.set('Could not read the policy versions.');
        },
      });
    });
  }

  private downloadPolicy(policyLines: readonly string[]): void {
    const versions = policyLines.map((line) => {
      const parts = line.split(' ');
      const version = Number(parts[0]);
      const from = parts[1] === 'start' ? null : parts[1];
      const claims = parts[parts.length - 1];
      const setting = parts.slice(2, parts.length - 1).join(' ');
      const eq = setting.indexOf('=');
      return { version, from, key: setting.slice(0, eq), value: setting.slice(eq + 1), claims };
    });
    const policyOn = (date: string) => versions.filter((v) => v.from === null || v.from <= date).length;
    const floor = this.session.floorOn();
    const late = this.session.late();
    const holds = this.holdsById();
    const gradesOf = new Map(this.people().map((p) => [p.id, p.grades] as const));
    const due = new Map<number, number>();
    for (const c of this.claims()) {
      if (!this.countsLive(c, holds)) continue;
      const v = policyOn(c.date);
      const cents = claimDueCents(c, this.rates(), gradesOf.get(c.personId) ?? [], floor, late, this.claimsOf(c.personId)) ?? 0;
      due.set(v, (due.get(v) ?? 0) + cents);
    }
    const lines = ['version,from,key,value,claims,due-total'];
    for (const v of versions) {
      lines.push([String(v.version), v.from ?? '', v.key, v.value, v.claims, formatCents(due.get(v.version) ?? 0)]
        .map(csvField).join(','));
    }
    downloadCsv(lines, 'policy-versions.csv');
  }

  /**
   * Download every claim as CSV: person, number, date, amount, due, status, period — people in list
   * order (retired included), each person's claims oldest first, figures as the screen shows them.
   */
  protected exportClaims(): void {
    this.session.whenRead([PEOPLE_READ, SETTINGS_READ], () => this.downloadClaims());
  }

  private downloadClaims(): void {
    const floor = this.session.floorOn();
    const late = this.session.late();
    const lines = ['person,number,date,amount,due,status,period'];
    for (const p of this.people()) {
      const claims = this.claimsOf(p.id);
      for (const c of [...claims].reverse()) {
        const due = claimDueCents(c, this.rates(), p.grades, floor, late, claims);
        lines.push([p.name, c.number ?? '', c.date, c.amount,
          due === null ? 'n/a' : formatCents(due), c.status, periodOf(this.periods(), c.dueBy)?.name ?? '']
          .map(csvField).join(','));
      }
    }
    downloadCsv(lines, 'claims.csv');
  }

  /**
   * Download a person's statement as CSV: number, date, amount, figure, status — one line per claim of
   * theirs bound by their last statement, oldest first, with the bound figure as the claim shows it.
   */
  /** The row cells a person's row download holds, in order. */
  private static readonly ROW_CELLS = [
    'person-name', 'person-grade', 'person-claimed', 'person-due-total', 'person-statement-count',
    'person-overdue-total', 'person-hold', 'person-retired', 'person-aliases', 'person-score',
  ] as const;

  private readonly appRef = inject(ApplicationRef);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);

  /** Download a person's row as CSV: cell,value — one line per cell, each as the row shows it. */
  protected exportPerson(p: Person): void {
    this.session.whenRead([PEOPLE_READ, SETTINGS_READ], () => this.downloadPersonRow(p.id));
  }

  private downloadPersonRow(personId: number): void {
    this.appRef.tick(); // make sure the row shows the latest read before it is copied
    const row = this.host.nativeElement.querySelector(`[data-testid="person-row-${personId}"]`);
    if (!row) return;
    const lines = ['cell,value'];
    for (const cell of People.ROW_CELLS) {
      const value = row.querySelector(`[data-testid="${cell}"]`)?.textContent?.trim() ?? '';
      lines.push([cell, value].map(csvField).join(','));
    }
    downloadCsv(lines, `person-${personId}.csv`);
  }

  protected exportStatement(p: Person): void {
    this.session.whenRead([PEOPLE_READ, SETTINGS_READ], () => this.downloadStatement(p.id));
  }

  private downloadStatement(personId: number): void {
    const p = this.people().find((x) => x.id === personId);
    if (!p) return;
    const floor = this.session.floorOn();
    const late = this.session.late();
    const claims = this.claimsOf(p.id);
    const lines = ['number,date,amount,figure,status'];
    for (const c of [...claims].reverse()) {
      if (!c.stated) continue;
      const due = claimDueCents(c, this.rates(), p.grades, floor, late, claims);
      lines.push([c.number ?? '', c.date, c.amount, due === null ? 'n/a' : formatCents(due), c.status]
        .map(csvField).join(','));
    }
    downloadCsv(lines, `statement-${csvSafeName(p.name)}.csv`);
  }

  /**
   * A person's patrons' shares in hundredths, in the order named: 100.00 split equally, each share
   * rounded half to even, the remainder to the first-named patron.
   */
  private patronShares(p: Person): { id: number; share: number }[] {
    const ids = p.patronIds ?? [];
    if (ids.length === 0) return [];
    const each = divHalfEven(10000, ids.length);
    const first = 10000 - each * (ids.length - 1);
    return ids.map((id, i) => ({ id, share: i === 0 ? first : each }));
  }

  /** A person's patrons as "<name> <share>", sorted by name, comma and space separated. */
  protected patronNamesOf(p: Person): string {
    const byId = new Map(this.people().map((x) => [x.id, x]));
    return this.patronShares(p)
      .map(({ id, share }) => ({ patron: byId.get(id), share }))
      .filter((x): x is { patron: Person; share: number } => x.patron !== undefined)
      .sort((a, b) => a.patron.name.localeCompare(b.patron.name))
      .map((x) => `${x.patron.name} (${this.gradeShown(x.patron)}) ${formatCents(x.share)}`)
      .join(', ');
  }

  /**
   * A person's backing: over their patrons, each patron's settled figures (their SETTLED claims dated
   * within the 90 days up to and including the sheet's today, each at its frozen figure) times their
   * share divided by 100, the sum rounded half to even (0.00 with none).
   */
  protected backingOf(p: Person): string {
    const today = this.session.today();
    if (today === null) return formatCents(0);
    const since = addDays(today, -89);
    const floor = this.session.floorOn();
    const late = this.session.late();
    const byId = new Map(this.people().map((x) => [x.id, x]));
    // cents times hundredths of a share: ten-thousandths of a cent
    let weighted = 0;
    for (const { id, share } of this.patronShares(p)) {
      const patron = byId.get(id);
      const claims = this.claimsOf(id);
      let figure = 0;
      for (const c of claims) {
        if (c.status !== 'SETTLED' || c.date < since || c.date > today) continue;
        figure += c.due !== null
          ? toCents(c.due)
          : (claimDueCents(c, this.rates(), patron?.grades ?? [], floor, late, claims) ?? 0);
      }
      weighted += figure * share;
    }
    const total = divHalfEven(weighted, 10000);
    return formatCents(total);
  }

  /** A person's aliases, sorted as names are compared, comma and space separated. */
  protected aliasesOf(p: Person): string {
    return [...(p.aliases ?? [])]
      .sort((a, b) => {
        const x = a.toLowerCase();
        const y = b.toLowerCase();
        return x < y ? -1 : x > y ? 1 : 0;
      })
      .join(', ');
  }

  /** People whose alias add is waiting for its answer: a second press is ignored until it comes. */
  private readonly aliasAdding = new Set<number>();

  /** Give a person an alias; a blank one is refused on the row. */
  protected addAlias(p: Person, input: HTMLInputElement): void {
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.rowError.set({ id: p.id, text: 'Load a sheet first.' });
      return;
    }
    const alias = input.value.trim();
    if (!alias) {
      this.rowError.set({ id: p.id, text: 'Enter an alias.' });
      return;
    }
    if (this.aliasAdding.has(p.id)) return;
    this.aliasAdding.add(p.id);
    this.api.addAlias(sheet, p.id, alias).subscribe({
      next: (person) => {
        this.aliasAdding.delete(p.id);
        if (this.session.sheetId() !== sheet) return;
        input.value = '';
        this.people.update((list) => list.map((x) => (x.id === person.id ? person : x)));
      },
      error: (e: unknown) => {
        this.aliasAdding.delete(p.id);
        if (this.session.sheetId() !== sheet) return;
        this.rowError.set({ id: p.id, text: errorText(e) });
      },
    });
  }

  /** People whose patron add is waiting for its answer: a second press is ignored until it comes. */
  private readonly patronAdding = new Set<number>();

  /** Name another person on the sheet as a person's patron. */
  protected addPatron(p: Person, patronId: string): void {
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.patronError.set({ id: p.id, text: 'Load a sheet first.' });
      return;
    }
    if (!patronId) {
      this.patronError.set({ id: p.id, text: 'Choose a patron.' });
      return;
    }
    if (this.patronAdding.has(p.id)) return;
    this.patronAdding.add(p.id);
    this.api.addPatron(sheet, p.id, Number(patronId)).subscribe({
      next: (person) => {
        this.patronAdding.delete(p.id);
        if (this.session.sheetId() !== sheet) return;
        this.people.update((list) => list.map((x) => (x.id === person.id ? person : x)));
        if (this.editingId() === person.id) this.editingVersion = person.version;
      },
      error: (e: unknown) => {
        this.patronAdding.delete(p.id);
        if (this.session.sheetId() !== sheet) return;
        this.patronError.set({ id: p.id, text: errorText(e) });
      },
    });
  }

  /** People whose merge is waiting for its answer: a second press is ignored until it comes. */
  private readonly merging = new Set<number>();

  /** Merge a person into another (a steward only): their row goes, the sheet is read again. */
  protected merge(p: Person, intoId: string): void {
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.rowError.set({ id: p.id, text: 'Load a sheet first.' });
      return;
    }
    if (!intoId) {
      this.rowError.set({ id: p.id, text: 'Choose the person to merge into.' });
      return;
    }
    if (this.merging.has(p.id)) return;
    this.merging.add(p.id);
    this.api.merge(sheet, p.id, Number(intoId)).subscribe({
      next: () => {
        this.merging.delete(p.id);
        if (this.session.sheetId() !== sheet) return;
        // the row goes when the sheet is read again, together with the claims it hands on
        this.reload(sheet);
      },
      error: (e: unknown) => {
        this.merging.delete(p.id);
        if (this.session.sheetId() !== sheet) return;
        this.rowError.set({ id: p.id, text: errorText(e) });
      },
    });
  }

  /** Undo the last merge into the person (whoever made it, the same sheet-today): the merged person is back. */
  protected undoMerge(p: Person): void {
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.rowError.set({ id: p.id, text: 'Load a sheet first.' });
      return;
    }
    if (this.merging.has(p.id)) return;
    this.merging.add(p.id);
    this.api.undoMerge(sheet, p.id).subscribe({
      next: () => {
        this.merging.delete(p.id);
        if (this.session.sheetId() !== sheet) return;
        // the merged person's row comes back when the sheet is read again, with their claims
        this.reload(sheet);
      },
      error: (e: unknown) => {
        this.merging.delete(p.id);
        if (this.session.sheetId() !== sheet) return;
        this.rowError.set({ id: p.id, text: errorText(e) });
      },
    });
  }

  /** People whose transfer is waiting for its answer: a second press is ignored until it comes. */
  private readonly transferring = new Set<number>();

  /** Transfer a person to another sheet by id (a steward only): their row goes, the sheet is read again. */
  protected transfer(p: Person, toSheet: string): void {
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.rowError.set({ id: p.id, text: 'Load a sheet first.' });
      return;
    }
    const to = toSheet.trim();
    if (!to) {
      this.rowError.set({ id: p.id, text: 'Enter the id of the sheet to transfer to.' });
      return;
    }
    if (this.transferring.has(p.id)) return;
    this.transferring.add(p.id);
    this.api.transfer(sheet, p.id, to).subscribe({
      next: () => {
        this.transferring.delete(p.id);
        if (this.session.sheetId() !== sheet) return;
        // the row goes when the sheet is read again, together with everyone's links to them
        this.reload(sheet);
      },
      error: (e: unknown) => {
        this.transferring.delete(p.id);
        if (this.session.sheetId() !== sheet) return;
        this.rowError.set({ id: p.id, text: errorText(e) });
      },
    });
  }

  /** Undo the transfer that brought the person here (a steward, the day they arrived): their row goes. */
  protected undoTransfer(p: Person): void {
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.rowError.set({ id: p.id, text: 'Load a sheet first.' });
      return;
    }
    if (this.transferring.has(p.id)) return;
    this.transferring.add(p.id);
    this.api.undoTransfer(sheet, p.id).subscribe({
      next: () => {
        this.transferring.delete(p.id);
        if (this.session.sheetId() !== sheet) return;
        this.reload(sheet);
      },
      error: (e: unknown) => {
        this.transferring.delete(p.id);
        if (this.session.sheetId() !== sheet) return;
        this.rowError.set({ id: p.id, text: errorText(e) });
      },
    });
  }

  /** People whose retirement is waiting for its answer: a second press is ignored until it comes. */
  private readonly retiring = new Set<number>();

  /** Retire a person from a date (blank: the sheet's today). */
  /** Save the grade chosen on the person's row from the sheet's today, as the person form would. */
  protected saveInlineGrade(p: Person, grade: string): void {
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.rowError.set({ id: p.id, text: 'Load a sheet first.' });
      return;
    }
    if (this.inlineGrading.has(p.id)) return;
    this.inlineGrading.add(p.id);
    const input = {
      name: p.name,
      grade,
      gradeFrom: '',
      terms: p.terms === null || p.terms === undefined ? '' : String(p.terms),
      contact: p.contact ?? '',
      tags: tagList(p).join(', '),
      version: p.version,
    };
    this.api.update(sheet, p.id, input).subscribe({
      next: (person) => {
        this.inlineGrading.delete(p.id);
        if (this.session.sheetId() !== sheet) return;
        this.people.update((list) => list.map((x) => (x.id === person.id ? person : x)));
        if (this.editingId() === person.id) this.editingVersion = person.version;
      },
      error: (e: unknown) => {
        this.inlineGrading.delete(p.id);
        if (this.session.sheetId() !== sheet) return;
        const current = conflictCurrent(e);
        if (current) this.people.update((list) => list.map((x) => (x.id === current.id ? current : x)));
        this.rowError.set({ id: p.id, text: errorText(e) });
      },
    });
  }
  /** People whose row grade save is waiting for its answer: a second press is ignored until it comes. */
  private readonly inlineGrading = new Set<number>();

  protected retire(p: Person, from: string): void {
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.rowError.set({ id: p.id, text: 'Load a sheet first.' });
      return;
    }
    if (this.retiring.has(p.id)) return;
    this.retiring.add(p.id);
    this.api.retire(sheet, p.id, from.trim()).subscribe({
      next: (person) => {
        this.retiring.delete(p.id);
        if (this.session.sheetId() !== sheet) return;
        this.people.update((list) => list.map((x) => (x.id === person.id ? person : x)));
        if (this.editingId() === person.id) this.editingVersion = person.version;
      },
      error: (e: unknown) => {
        this.retiring.delete(p.id);
        if (this.session.sheetId() !== sheet) return;
        this.rowError.set({ id: p.id, text: errorText(e) });
      },
    });
  }

  /** Unretire a retired person on the sheet's today; anyone not retired is refused on the row. */
  protected unretire(p: Person): void {
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.rowError.set({ id: p.id, text: 'Load a sheet first.' });
      return;
    }
    if (this.retiring.has(p.id)) return;
    this.retiring.add(p.id);
    this.api.unretire(sheet, p.id).subscribe({
      next: (person) => {
        this.retiring.delete(p.id);
        if (this.session.sheetId() !== sheet) return;
        this.people.update((list) => list.map((x) => (x.id === person.id ? person : x)));
        if (this.editingId() === person.id) this.editingVersion = person.version;
      },
      error: (e: unknown) => {
        this.retiring.delete(p.id);
        if (this.session.sheetId() !== sheet) return;
        this.rowError.set({ id: p.id, text: errorText(e) });
      },
    });
  }

  /** People whose move is waiting for its answer: a second press is ignored until it comes. */
  private readonly moving = new Set<number>();

  /** Swap a person with the one above or below: the list shows the people in their new order. */
  protected move(p: Person, direction: 'up' | 'down'): void {
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.rowError.set({ id: p.id, text: 'Load a sheet first.' });
      return;
    }
    if (this.moving.has(p.id)) return;
    this.moving.add(p.id);
    this.api.move(sheet, p.id, direction).subscribe({
      next: (people) => {
        this.moving.delete(p.id);
        if (this.session.sheetId() !== sheet) return;
        this.people.set(people);
      },
      error: (e: unknown) => {
        this.moving.delete(p.id);
        if (this.session.sheetId() !== sheet) return;
        this.rowError.set({ id: p.id, text: errorText(e) });
      },
    });
  }

  /** Start or stop the signed-in user watching a person. */
  protected toggleWatch(p: Person): void {
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.rowError.set({ id: p.id, text: 'Load a sheet first.' });
      return;
    }
    if (this.watching.has(p.id)) return;
    this.watching.add(p.id);
    this.api.watch(sheet, p.id, !this.watchedIds().has(p.id)).subscribe({
      next: (r) => {
        this.watching.delete(p.id);
        if (this.session.sheetId() !== sheet) return;
        this.watchedIds.update((s) => {
          const next = new Set(s);
          if (r.watched) next.add(r.personId);
          else next.delete(r.personId);
          return next;
        });
      },
      error: (e: unknown) => {
        this.watching.delete(p.id);
        if (this.session.sheetId() !== sheet) return;
        this.rowError.set({ id: p.id, text: errorText(e) });
      },
    });
  }

  /** People whose hold change is waiting for its answer: a second press is ignored until it comes. */
  private readonly holding = new Set<number>();

  /**
   * A person's timeline: one line per dated thing about them, by date; on one date their grade changes, then
   * claims, then holds, then retirements, then unretirements. Their first grade (from the start)
   * and a hold kept from the start have no date and are left out. Lines of one kind on one date go by their text.
   */
  protected timelineOf(p: Person): string[] {
    const items: { date: string; rank: number; seq: number; text: string }[] = [];
    let seq = 0;
    const add = (date: string | null, rank: number, text: string) => {
      if (date) items.push({ date, rank, seq: seq++, text: `${date} ${text}` });
    };
    for (const g of p.grades ?? []) add(g.from, 0, `grade ${g.grade}`);
    for (const c of this.claimsOf(p.id)) add(c.date, 1, `claim ${c.amount} ${c.status}`);
    for (const h of p.holds ?? []) add(h.from, 2, h.to ? `hold to ${h.to}` : 'hold');
    for (const r of p.retirements ?? []) add(r.from, 3, 'retired');
    add(p.retiredFrom, 3, 'retired');
    for (const r of p.retirements ?? []) add(r.to, 4, 'unretired');
    items.sort((a, b) => (a.date < b.date ? -1 : a.date > b.date ? 1 : a.rank - b.rank || (a.text < b.text ? -1 : a.text > b.text ? 1 : a.seq - b.seq)));
    return items.map((i) => i.text);
  }

  /** A hold as shown in its line: its from-date (blank: from the start) to its to-date (blank: open-ended). */
  protected holdText(h: HoldSpan): string {
    return `${h.from ?? 'start'} to ${h.to ?? 'open'}`;
  }

  /** Add a hold on a person from a date (blank: the sheet's today) to an optional date. */
  /** The flag's reason while it is in force (the sheet's today on or before its until-date); else nothing. */
  protected flagShown(p: Person): string {
    const today = this.session.today();
    return p.flagReason && p.flagUntil && today && today <= p.flagUntil ? p.flagReason : '';
  }

  private readonly flagging = new Set<number>();

  protected flag(p: Person, reason: string, until: string): void {
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.rowError.set({ id: p.id, text: 'Load a sheet first.' });
      return;
    }
    if (reason.trim() === '') {
      this.rowError.set({ id: p.id, text: 'Enter a reason for the flag.' });
      return;
    }
    if (this.flagging.has(p.id)) return;
    this.flagging.add(p.id);
    this.api.flag(sheet, p.id, reason.trim(), until.trim()).subscribe({
      next: (person) => {
        this.flagging.delete(p.id);
        if (this.session.sheetId() !== sheet) return;
        this.people.update((list) => list.map((x) => (x.id === person.id ? person : x)));
        if (this.editingId() === person.id) this.editingVersion = person.version;
      },
      error: (e: unknown) => {
        this.flagging.delete(p.id);
        if (this.session.sheetId() !== sheet) return;
        this.rowError.set({ id: p.id, text: errorText(e) });
      },
    });
  }

  private readonly settingApprover = new Set<number>();

  /** Set the user who may approve or reject the person's PENDING claims (blank: none). */
  protected setApprover(p: Person, user: string): void {
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.rowError.set({ id: p.id, text: 'Load a sheet first.' });
      return;
    }
    if (this.settingApprover.has(p.id)) return;
    this.settingApprover.add(p.id);
    this.api.setApprover(sheet, p.id, user.trim()).subscribe({
      next: (person) => {
        this.settingApprover.delete(p.id);
        if (this.session.sheetId() !== sheet) return;
        this.people.update((list) => list.map((x) => (x.id === person.id ? person : x)));
        if (this.editingId() === person.id) this.editingVersion = person.version;
      },
      error: (e: unknown) => {
        this.settingApprover.delete(p.id);
        if (this.session.sheetId() !== sheet) return;
        this.rowError.set({ id: p.id, text: errorText(e) });
      },
    });
  }

  protected addHold(p: Person, from: string, to: string): void {
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.rowError.set({ id: p.id, text: 'Load a sheet first.' });
      return;
    }
    if (this.holding.has(p.id)) return;
    this.holding.add(p.id);
    this.api.hold(sheet, p.id, from.trim(), to.trim()).subscribe({
      next: (person) => {
        this.holding.delete(p.id);
        if (this.session.sheetId() !== sheet) return;
        this.people.update((list) => list.map((x) => (x.id === person.id ? person : x)));
        if (this.editingId() === person.id) this.editingVersion = person.version;
      },
      error: (e: unknown) => {
        this.holding.delete(p.id);
        if (this.session.sheetId() !== sheet) return;
        this.rowError.set({ id: p.id, text: errorText(e) });
      },
    });
  }

  protected asChecked(event: Event): boolean {
    return (event.target as HTMLInputElement).checked;
  }

  protected periodAdded(added: Period): void {
    this.periods.update((list) => withPeriod(list, added));
  }

  protected rateSaved(saved: Rate): void {
    this.rates.update((list) => withRate(list, saved));
    // a forward-only rate changes which rates the claims already on the sheet see: read the rates again
    const sheet = this.session.sheetId();
    if (!sheet) return;
    this.ratesApi.list(sheet).subscribe((rates) => {
      if (this.session.sheetId() === sheet) this.rates.set(rates);
    });
  }

  protected asValue(event: Event): string {
    return (event.target as HTMLInputElement | HTMLSelectElement).value;
  }

  protected edit(p: Person): void {
    this.rowError.set(null);
    this.patronError.set(null);
    this.editingId.set(p.id);
    this.editingVersion = p.version;
    this.name.set(p.name);
    this.grade.set(this.gradeShown(p));
    this.gradeFrom.set('');
    this.terms.set(p.terms === null || p.terms === undefined ? '' : String(p.terms));
    this.termsFrom.set('');
    this.contact.set(p.contact ?? '');
    this.personTags.set(tagList(p).join(', '));
    this.error.set(null);
  }

  protected reset(): void {
    this.editingId.set(null);
    this.editingVersion = null;
    this.name.set('');
    this.grade.set('A');
    this.gradeFrom.set('');
    this.terms.set('');
    this.termsFrom.set('');
    this.contact.set('');
    this.personTags.set('');
    this.error.set(null);
  }

  protected submit(event: Event): void {
    event.preventDefault();
    if (this.busy) return;
    this.error.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.error.set('Load a sheet first.');
      return;
    }
    const input = { name: this.name(), grade: this.grade(), gradeFrom: this.gradeFrom().trim(), terms: this.terms().trim(), termsFrom: this.termsFrom().trim(), contact: this.contact().trim(), tags: this.personTags() };
    if (!input.name.trim()) {
      this.error.set('Enter a name.');
      return;
    }
    const editing = this.editingId();
    const call =
      editing === null
        ? this.api.add(sheet, input)
        : this.api.update(sheet, editing, { ...input, version: this.editingVersion ?? undefined });
    this.busy = true;
    call.subscribe({
      next: (saved) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        this.people.update((list) =>
          editing === null ? [...list, saved] : list.map((p) => (p.id === saved.id ? saved : p)),
        );
        if (editing === null) this.addedHere.update((ids) => new Set([...ids, saved.id]));
        this.reset();
      },
      error: (e: unknown) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        const current = conflictCurrent(e);
        if (current) {
          // Someone else saved this person first: show what is stored now.
          this.people.update((list) => list.map((p) => (p.id === current.id ? current : p)));
          if (this.editingId() === current.id) {
            this.editingVersion = current.version;
            this.name.set(current.name);
            this.grade.set(this.gradeShown(current));
            this.terms.set(current.terms === null || current.terms === undefined ? '' : String(current.terms));
            this.contact.set(current.contact ?? '');
            this.personTags.set(tagList(current).join(', '));
          }
        } else if (editing !== null && this.editingId() === editing) {
          // A refused edit wrote nothing: close the editor so the form is ready to add again.
          this.reset();
        }
        this.error.set(errorText(e));
      },
    });
  }

  /** Quick-add: one change on the server (the person, if new, and their claim) or nothing at all. */
  protected quickSubmit(event: Event): void {
    event.preventDefault();
    if (this.quickBusy) return;
    this.quickError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.quickError.set('Load a sheet first.');
      return;
    }
    this.quickBusy = true;
    this.api.quickAdd(sheet, { name: this.quickName(), amount: this.quickAmount() }).subscribe({
      next: ({ person, claim }) => {
        this.quickBusy = false;
        if (this.session.sheetId() !== sheet) return;
        this.people.update((list) =>
          list.some((p) => p.id === person.id)
            ? list.map((p) => (p.id === person.id ? person : p))
            : [...list, person],
        );
        this.addedHere.update((ids) => new Set([...ids, person.id]));
        this.claimSaved(claim);
        this.quickName.set('');
        this.quickAmount.set('');
      },
      error: (e: unknown) => {
        this.quickBusy = false;
        if (this.session.sheetId() !== sheet) return;
        this.quickError.set(errorText(e));
      },
    });
  }

  /** Opening balances went through: read the sheet's periods again for their opening figures. */
  protected openingsImported(sheet: string): void {
    this.periodsApi.list(sheet).subscribe({
      next: (periods) => {
        if (this.session.sheetId() === sheet) this.periods.set(periods);
      },
    });
  }

  /** Import: a person per line, all added or none (the refusal shows on the box). */
  protected importSubmit(event: Event): void {
    event.preventDefault();
    if (this.importBusy) return;
    this.importAdded.set(null);
    this.importUpdated.set(null);
    this.importError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.importError.set('Load a sheet first.');
      return;
    }
    this.importBusy = true;
    this.api.importPeople(sheet, this.importText()).subscribe({
      next: (r) => {
        this.importBusy = false;
        if (this.session.sheetId() !== sheet) return;
        this.people.update((list) => {
          const byId = new Map(r.people.map((p) => [p.id, p]));
          const kept = list.map((p) => byId.get(p.id) ?? p);
          const known = new Set(list.map((p) => p.id));
          return [...kept, ...r.people.filter((p) => !known.has(p.id))];
        });
        this.importText.set('');
        this.importAdded.set(r.added);
        this.importUpdated.set(r.updated);
      },
      error: (e: unknown) => {
        this.importBusy = false;
        if (this.session.sheetId() !== sheet) return;
        this.importError.set(errorText(e));
      },
    });
  }

  /** Paste: an OPEN claim per line (a matching DRAFT updated and opened), all or none (the refusal shows on the box). */
  protected pasteSubmit(event: Event): void {
    event.preventDefault();
    if (this.pasteBusy) return;
    this.pasteAdded.set(null);
    this.pasteError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.pasteError.set('Load a sheet first.');
      return;
    }
    this.pasteBusy = true;
    this.api.paste(sheet, this.pasteText()).subscribe({
      next: (r) => {
        this.pasteBusy = false;
        if (this.session.sheetId() !== sheet) return;
        for (const c of r.claims) this.claimSaved(c);
        this.pasteText.set('');
        this.pasteAdded.set(r.added);
      },
      error: (e: unknown) => {
        this.pasteBusy = false;
        if (this.session.sheetId() !== sheet) return;
        this.pasteError.set(errorText(e));
      },
    });
  }

  private reload(sheet: string): void {
    const seq = ++this.listSeq;
    const load = untracked(() => this.session.loads());
    forkJoin({
      people: this.api.list(sheet),
      claims: this.claimsApi.list(sheet),
      rates: this.ratesApi.list(sheet),
      periods: this.periodsApi.list(sheet),
      watches: this.api.watches(sheet),
      locks: this.claimsApi.locks(sheet),
      tags: this.claimsApi.tags(sheet),
      consolidated: this.api.consolidated(sheet),
    }).subscribe({
      next: ({ people, claims, rates, periods, watches, locks, tags, consolidated }) => {
        if (seq !== this.listSeq) return;
        this.descendants.set(consolidated);
        this.usedTags.set(new Set(tags));
        this.watchedIds.set(new Set(watches));
        this.lockedIds.set(locks);
        this.rates.set(rates);
        this.periods.set(periods);
        this.claims.set(claims);
        this.people.set(people);
        this.session.markRead(PEOPLE_READ, load);
      },
      error: (e: unknown) => {
        if (seq === this.listSeq) this.error.set(errorText(e));
        if (seq === this.listSeq) this.session.markRead(PEOPLE_READ, load);
      },
    });
  }
}

/** Save the CSV lines, each ended by a line feed, as a download under the given file name. */
/**
 * How many distinct people the name lists (each a person's name then aliases) stand for: lists sharing a name
 * (as names are compared: trimmed, case ignored), directly or through others, are one person.
 */
function distinctPeople(lists: readonly (readonly string[])[]): number {
  const parent = lists.map((_, i) => i);
  const find = (i: number): number => {
    while (parent[i] !== i) {
      parent[i] = parent[parent[i]];
      i = parent[i];
    }
    return i;
  };
  const owner = new Map<string, number>();
  lists.forEach((names, i) => {
    for (const n of names) {
      const key = n.trim().toLowerCase();
      if (key === '') continue;
      const at = owner.get(key);
      if (at === undefined) owner.set(key, i);
      else parent[find(i)] = find(at);
    }
  });
  return lists.filter((_, i) => find(i) === i).length;
}

/** The sum of the figures, leaving out the single highest and single lowest when there are three or more. */
function trimmedSum(figures: readonly number[]): number {
  const sum = figures.reduce((a, b) => a + b, 0);
  return figures.length >= 3 ? sum - Math.max(...figures) - Math.min(...figures) : sum;
}

/** As trimmedSum, over figures in whole cents as bigint. */
function trimmedBigSum(figures: readonly bigint[]): bigint {
  const sum = figures.reduce((a, b) => a + b, 0n);
  if (figures.length < 3) return sum;
  const max = figures.reduce((a, b) => (b > a ? b : a));
  const min = figures.reduce((a, b) => (b < a ? b : a));
  return sum - max - min;
}

/**
 * The spans that keep a person's claims out of the live totals: once their retirement date is reached on the
 * sheet's today, one over every date. Their holds count in every total (they only take their pool cuts).
 */
function liveHoldsOf(p: Person, today: string | null): readonly HoldSpan[] {
  const retired = p.retiredFrom !== null && today !== null && p.retiredFrom <= today;
  return retired ? [{ from: null, to: null }] : [];
}

/** a / b (b > 0, both whole) rounded half to even. */
function divHalfEven(a: number, b: number): number {
  const q = Math.floor(a / b);
  const r = a - q * b;
  if (r * 2 > b || (r * 2 === b && q % 2 !== 0)) return q + 1;
  return q;
}

/** A person's name made safe for a file name. */
function csvSafeName(name: string): string {
  return name.replace(/[^A-Za-z0-9_-]+/g, '_') || 'person';
}
