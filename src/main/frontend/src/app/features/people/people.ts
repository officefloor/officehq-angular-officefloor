import { HttpErrorResponse } from '@angular/common/http';
import { Component, WritableSignal, computed, effect, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { ColumnsService, PEOPLE_COLUMNS } from '../../core/columns.service';
import { SheetService } from '../../core/sheet.service';
import { DescendantFigures, PersonFigures, Grade, PeopleService, Person, StatementResult, gradeOn, leftOutLive, retiredOn } from '../../core/people.service';
import { GradesService } from '../../core/grades.service';
import { AsOf } from '../../core/as-of';
import { StoreReads } from '../../core/reads';
import { Claim, ClaimsService, Late, claimDueCents, countsAsOf, countsClaimed, countsLive, formatCents, hasFrozenDue, isCorrection, isOpen, isOverdue, isReviewLate, isPendingLate, sharePartCents, holderPartCents, keepsSettledDue, roundsHalfUp, statusAsOf, tagsOf, toCents } from '../../core/claims.service';
import { Rate, RatesService, rateOn } from '../../core/rates.service';
import { PersonClaims } from './person-claims';
import { PersonPlans } from '../plans/person-plans';
import { PlansService } from '../../core/plans.service';
import { Periods } from '../periods/periods';
import { Crews, crewDueTotal } from '../crews/crews';
import { CrewsService } from '../../core/crews.service';
import { Pools, poolViews } from '../pools/pools';
import { PoolsService } from '../../core/pools.service';
import { PeriodsService, periodOf } from '../../core/periods.service';
import { SettingsService } from '../../core/settings.service';

/** A CSV value: wrapped in double quotes (inner quotes doubled) when it holds a comma, quote or line break. */
function csvField(value: string): string {
  return /[",\r\n]/.test(value) ? '"' + value.replace(/"/g, '""') + '"' : value;
}

/** The claim statuses the summary counts, in order. */
const SUMMARY_STATUSES: readonly string[] = ['DRAFT', 'OPEN', 'PENDING', 'SETTLED', 'VOID', 'REVIEW'];

// The people on the loaded sheet: a form to add a person or edit one, and the list in the order
// they were added, each with their claims and what they have claimed. Re-reads the list from the store whenever the sheet is (re)loaded.
type SortKey = 'added' | 'name' | 'grade' | 'due-total';

@Component({
  selector: 'app-people',
  imports: [PersonClaims, PersonPlans, Periods, Pools, Crews],
  template: `
    <header aria-label="Sheet counters" data-testid="header">
      <p>
        People: <strong data-testid="header-people-count">{{ people().length }}</strong>
        @for (s of statusSummary(); track s.status) {
          · {{ s.status }}: <strong [attr.data-testid]="'header-claims-' + s.status + '-count'">{{ s.count }}</strong>
        }
        · Due-total: <strong data-testid="header-due-total">{{ dueTotal() }}</strong>
        · Overdue-total: <strong data-testid="header-overdue-total">{{ overdueTotals().total }}</strong>
      </p>
      <p aria-label="Your own figures">
        Mine — Due-total: <strong data-testid="my-due-total">{{ myFigures()?.due ?? '' }}</strong>
        · Overdue-total: <strong data-testid="my-overdue-total">{{ myFigures()?.overdue ?? '' }}</strong>
        · Crew due-total: <strong data-testid="my-crew-due-total">{{ myCrewDueTotal() }}</strong>
        · Reviews assigned: <strong data-testid="my-reviews-count">{{ myReviewsCount() }}</strong>
        · Watched due-total: <strong data-testid="watched-due-total">{{ watchedDueTotal() }}</strong>
      </p>
      <p aria-label="Steward's dashboard" data-testid="dash">
        Steward — Pending: <strong data-testid="dash-pending-count">{{ dashboard()?.pending ?? '' }}</strong>
        · Review: <strong data-testid="dash-review-count">{{ dashboard()?.review ?? '' }}</strong>
        · Overdue: <strong data-testid="dash-overdue-count">{{ dashboard()?.overdue ?? '' }}</strong>
      </p>
      <p aria-label="Consolidated over this sheet and the sheets below it">
        Consolidated — People: <strong data-testid="consolidated-people-count">{{ consolidated().people }}</strong>
        · Due-total: <strong data-testid="consolidated-due-total">{{ consolidated().dueTotal }}</strong>
        · Overdue-total: <strong data-testid="consolidated-overdue-total">{{ consolidated().overdueTotal }}</strong>
        · Settled-total: <strong data-testid="consolidated-settled-total">{{ consolidated().settledTotal }}</strong>
        · Open-total: <strong data-testid="consolidated-open-total">{{ consolidated().openTotal }}</strong>
        · Cut total: <strong data-testid="consolidated-cut-total">{{ consolidated().cutTotal }}</strong>
        @for (g of consolidated().grades; track g.grade) {
          · Grade {{ g.grade }} due-total:
          <strong [attr.data-testid]="'consolidated-grade-' + g.grade + '-due-total'">{{ g.due }}</strong>
        }
        @for (s of consolidated().statuses; track s.status) {
          · {{ s.status }}: <strong [attr.data-testid]="'consolidated-status-' + s.status + '-count'">{{ s.count }}</strong>
        }
      </p>
    </header>
    <app-periods [dueTotals]="periodDue()" [claimCounts]="periodClaimCounts()" />
    <app-pools [people]="people()" />
    <app-crews [people]="people()" [due]="due()" />
    <section aria-labelledby="people-heading">
      <h2 id="people-heading">People</h2>
      <form (submit)="submit($event)" aria-label="Person">
        <label for="person-form-name">Name</label>
        <input
          id="person-form-name"
          data-testid="person-form-name"
          [value]="name()"
          (input)="name.set(value($event)); error.set(null)"
        />
        <label for="person-form-grade">Grade</label>
        <select
          id="person-form-grade"
          data-testid="person-form-grade"
          [value]="grade()"
          (change)="grade.set(asGrade($event)); error.set(null)"
        >
          @for (g of grades(); track g) {
            <option [value]="g" [selected]="g === grade()">{{ g }}</option>
          }
        </select>
        <label for="person-form-grade-from">Grade from</label>
        <input
          id="person-form-grade-from"
          type="date"
          data-testid="person-form-grade-from"
          [value]="gradeFrom()"
          (input)="gradeFrom.set(value($event)); error.set(null)"
        />
        <label for="person-form-terms">Terms (days)</label>
        <input
          id="person-form-terms"
          inputmode="numeric"
          data-testid="person-form-terms"
          [value]="terms()"
          (input)="terms.set(value($event)); error.set(null)"
        />
        <label for="person-form-terms-from">Terms from</label>
        <input
          id="person-form-terms-from"
          type="date"
          data-testid="person-form-terms-from"
          [value]="termsFrom()"
          (input)="termsFrom.set(value($event)); error.set(null)"
        />
        <label for="person-form-contact">Contact</label>
        <input
          id="person-form-contact"
          data-testid="person-form-contact"
          [value]="contact()"
          (input)="contact.set(value($event)); error.set(null)"
        />
        <label for="person-form-tags">Tags (comma separated)</label>
        <input
          id="person-form-tags"
          data-testid="person-form-tags"
          [value]="personTags()"
          (input)="personTags.set(value($event)); error.set(null)"
        />
        <button type="submit" data-testid="person-form-submit">
          {{ editingId() ? 'Save' : 'Add person' }}
        </button>
        @if (editingId()) {
          <button type="button" data-testid="person-form-cancel" (click)="cancel()">Cancel</button>
        }
      </form>
      @if (error(); as err) {
        <p role="alert" data-testid="person-form-error">{{ err }}</p>
      }
      <form (submit)="quickAdd($event)" aria-label="Quick add a claim">
        <label for="quick-name">Name</label>
        <input
          id="quick-name"
          data-testid="quick-name"
          [value]="quickName()"
          (input)="quickName.set(value($event)); quickError.set(null)"
        />
        <label for="quick-amount">Amount</label>
        <input
          id="quick-amount"
          data-testid="quick-amount"
          inputmode="decimal"
          [value]="quickAmount()"
          (input)="quickAmount.set(value($event)); quickError.set(null)"
        />
        <button type="submit" data-testid="quick-submit">Quick add claim</button>
      </form>
      @if (quickError(); as err) {
        <p role="alert" data-testid="quick-error">{{ err }}</p>
      }
      <form (submit)="pasteClaims($event)" aria-label="Paste claims">
        <label for="paste-claims">Paste claims (one per line: name,amount,date,note)</label>
        <textarea
          id="paste-claims"
          data-testid="paste-claims"
          rows="4"
          [value]="pasteText()"
          (input)="pasteText.set(value($event)); pasteError.set(null)"
        ></textarea>
        <button type="submit" data-testid="paste-submit" [disabled]="pasteBusy()">Add and open pasted claims</button>
        @if (pasteAdded() !== null) {
          <span role="status">Lines through <strong data-testid="paste-added">{{ pasteAdded() }}</strong></span>
        }
      </form>
      @if (pasteError(); as err) {
        <p role="alert" data-testid="paste-error">{{ err }}</p>
      }
      <p aria-label="Plans">
        <button type="button" data-testid="plan-generate" [disabled]="planGenerateBusy()" (click)="generatePlans()">
          Generate plan claims
        </button>
        @if (planGenerated() !== null) {
          <span role="status">Made <strong data-testid="plan-generated-count">{{ planGenerated() }}</strong></span>
        }
      </p>
      @if (planGenerateError(); as err) {
        <p role="alert" data-testid="plan-generate-error">{{ err }}</p>
      }
      <form (submit)="importPeople($event)" aria-label="Import people">
        <label for="import-people">Import people (one per line: name,grade,terms,contact; a blank grade is the default grade)</label>
        <textarea
          id="import-people"
          data-testid="import-people"
          rows="4"
          [value]="importText()"
          (input)="importText.set(value($event)); importError.set(null)"
        ></textarea>
        <button type="submit" data-testid="import-submit" [disabled]="importBusy()">Import people</button>
        @if (importAdded() !== null) {
          <span role="status">Added <strong data-testid="import-added">{{ importAdded() }}</strong>, updated
            <strong data-testid="import-updated">{{ importUpdated() }}</strong></span>
        }
      </form>
      @if (importError(); as err) {
        <p role="alert" data-testid="import-error">{{ err }}</p>
      }
      @if (listError(); as err) {
        <p role="alert" data-testid="people-error">{{ err }}</p>
      }
      <p>
        <input
          id="show-retired"
          type="checkbox"
          data-testid="show-retired"
          [checked]="showRetired()"
          (change)="showRetired.set(checked($event))"
        />
        <label for="show-retired">Show retired</label>
        <label for="sort-by">Sort by</label>
        <select id="sort-by" data-testid="sort-by" [value]="sortKey()" (change)="setSortKey($event)">
          <option value="added">added</option>
          <option value="name">name</option>
          <option value="grade">grade</option>
          <option value="due-total">due-total</option>
        </select>
      </p>
      <p>
        <button type="button" data-testid="export-people" (click)="exportCsv()">Export people (CSV)</button>
        <button type="button" data-testid="export-claims" (click)="exportClaimsCsv()">Export claims (CSV)</button>
        <button type="button" data-testid="export-periods" (click)="exportPeriodsCsv()">Export period figures (CSV)</button>
      </p>
      <section aria-label="Duplicate claims">
        <button type="button" data-testid="dups-show" (click)="dupsShown.set(true)">Show duplicate claims</button>
        @if (dupsShown()) {
          <ul>
            @for (line of dupLines(); track $index) {
              <li data-testid="dup-line">{{ line }}</li>
            } @empty {
              <li>No duplicate claims.</li>
            }
          </ul>
        }
      </section>
      <p>
        <button type="button" data-testid="bulk-open" [disabled]="bulkOpenBusy()" (click)="bulkOpen()">
          Open selected claims
        </button>
        @if (bulkOpenResult(); as r) {
          <span role="status">
            Opened <strong data-testid="bulk-opened">{{ r.opened }}</strong>,
            refused <strong data-testid="bulk-refused">{{ r.refused }}</strong>
          </span>
        }
        @if (bulkOpenError(); as err) {
          <span role="alert" data-testid="bulk-open-error">{{ err }}</span>
        }
      </p>
      <p>
        <button type="button" data-testid="bulk-settle" [disabled]="bulkSettleBusy()" (click)="bulkSettle()">
          Settle selected claims
        </button>
        <span class="bulk-settle-batch">last batch <span data-testid="bulk-settle-batch">{{ sheets.current()?.lastBatch ?? '' }}</span></span>
        @if (bulkSettleResult(); as r) {
          <span role="status">
            Settled <strong data-testid="bulk-settled">{{ r.settled }}</strong>,
            refused <strong data-testid="bulk-settle-refused">{{ r.refused }}</strong>
          </span>
        }
        @if (bulkSettleError(); as err) {
          <span role="alert" data-testid="bulk-settle-error">{{ err }}</span>
        }
      </p>
      <p>
        <label for="bulk-reassign-to">Move selected claims to</label>
        <select
          id="bulk-reassign-to"
          data-testid="bulk-reassign-to"
          [value]="bulkReassignTo()"
          (change)="bulkReassignTo.set(value($event)); bulkReassignError.set(null)"
        >
          <option value="" [selected]="bulkReassignTo() === ''">Choose a person</option>
          @for (o of people(); track o.id) {
            <option [value]="o.id" [selected]="bulkReassignTo() === o.id">{{ o.name }}</option>
          }
        </select>
        <button type="button" data-testid="bulk-reassign" [disabled]="bulkReassignBusy()" (click)="bulkReassign()">
          Move selected claims
        </button>
        @if (bulkReassignResult(); as r) {
          <span role="status">
            Moved <strong data-testid="bulk-reassigned">{{ r.reassigned }}</strong>,
            refused <strong data-testid="bulk-reassign-refused">{{ r.refused }}</strong>
          </span>
        }
        @if (bulkReassignError(); as err) {
          <span role="alert" data-testid="bulk-reassign-error">{{ err }}</span>
        }
      </p>
      <p>
        <label for="bulk-redate-date">Re-date selected claims to</label>
        <input
          id="bulk-redate-date"
          type="date"
          data-testid="bulk-redate-date"
          [value]="bulkRedateDate()"
          (input)="bulkRedateDate.set(value($event)); bulkRedateError.set(null)"
        />
        <button type="button" data-testid="bulk-redate" [disabled]="bulkRedateBusy()" (click)="bulkRedate()">
          Re-date selected claims
        </button>
        @if (bulkRedateResult(); as r) {
          <span role="status">
            Re-dated <strong data-testid="bulk-redated">{{ r.redated }}</strong>,
            refused <strong data-testid="bulk-redate-refused">{{ r.refused }}</strong>
          </span>
        }
        @if (bulkRedateError(); as err) {
          <span role="alert" data-testid="bulk-redate-error">{{ err }}</span>
        }
      </p>
      <p>
        @if (voidReasonChoices().length) {
          <label for="bulk-void-reason">Void reason for selected claims</label>
          <select
            id="bulk-void-reason"
            data-testid="bulk-void-reason"
            [value]="bulkVoidReason()"
            (change)="bulkVoidReason.set(value($event)); bulkVoidError.set(null)"
          >
            <option value="">No reason</option>
            @for (r of voidReasonChoices(); track r) {
              <option [value]="r" [selected]="bulkVoidReason() === r">{{ r }}</option>
            }
          </select>
        }
        <button type="button" data-testid="bulk-void" [disabled]="bulkVoidBusy()" (click)="bulkVoid()">
          Void selected claims
        </button>
        @if (bulkVoidResult(); as r) {
          <span role="status">
            Voided <strong data-testid="bulk-voided">{{ r.voided }}</strong>,
            refused <strong data-testid="bulk-void-refused">{{ r.refused }}</strong>
          </span>
        }
        @if (bulkVoidError(); as err) {
          <span role="alert" data-testid="bulk-void-error">{{ err }}</span>
        }
      </p>
      <form (submit)="bulkGrade($event)" aria-label="Grade selected people">
        <label for="bulk-grade">Grade for selected people</label>
        <select
          id="bulk-grade"
          data-testid="bulk-grade"
          [value]="bulkGradeValue()"
          (change)="bulkGradeValue.set(asGrade($event)); bulkGradeError.set(null)"
        >
          @for (g of grades(); track g) {
            <option [value]="g" [selected]="g === bulkGradeValue()">{{ g }}</option>
          }
        </select>
        <label for="bulk-grade-from">From</label>
        <input
          id="bulk-grade-from"
          type="date"
          data-testid="bulk-grade-from"
          [value]="bulkGradeFrom()"
          (input)="bulkGradeFrom.set(value($event)); bulkGradeError.set(null)"
        />
        <button type="submit" data-testid="bulk-grade-apply" [disabled]="bulkGradeBusy()">Grade selected people</button>
        @if (bulkGraded() !== null) {
          <span role="status">Changed <strong data-testid="bulk-graded">{{ bulkGraded() }}</strong></span>
        }
        @if (bulkGradeError(); as err) {
          <span role="alert" data-testid="person-error">{{ err }}</span>
        }
      </form>
      <form (submit)="bulkRetire($event)" aria-label="Retire selected people">
        <label for="bulk-retire-date">Retire selected people from</label>
        <input
          id="bulk-retire-date"
          type="date"
          data-testid="bulk-retire-date"
          [value]="bulkRetireDate()"
          (input)="bulkRetireDate.set(value($event)); bulkRetireError.set(null)"
        />
        <button type="submit" data-testid="bulk-retire" [disabled]="bulkRetireBusy()">Retire selected people</button>
        @if (bulkRetired() !== null) {
          <span role="status">Retired <strong data-testid="bulk-retired">{{ bulkRetired() }}</strong></span>
        }
        @if (bulkRetireError(); as err) {
          <span role="alert" data-testid="person-error">{{ err }}</span>
        }
      </form>
      <form (submit)="bulkHold($event)" aria-label="Hold selected people">
        <label for="bulk-hold-from">Hold selected people from</label>
        <input
          id="bulk-hold-from"
          type="date"
          data-testid="bulk-hold-from"
          [value]="bulkHoldFrom()"
          (input)="bulkHoldFrom.set(value($event)); bulkHoldError.set(null)"
        />
        <label for="bulk-hold-to">to</label>
        <input
          id="bulk-hold-to"
          type="date"
          data-testid="bulk-hold-to"
          [value]="bulkHoldTo()"
          (input)="bulkHoldTo.set(value($event)); bulkHoldError.set(null)"
        />
        <button type="submit" data-testid="bulk-hold" [disabled]="bulkHoldBusy()">Hold selected people</button>
        @if (bulkHeld() !== null) {
          <span role="status">Held <strong data-testid="bulk-held">{{ bulkHeld() }}</strong></span>
        }
        @if (bulkHoldError(); as err) {
          <span role="alert" data-testid="person-error">{{ err }}</span>
        }
      </form>
      <form class="inline" aria-label="Compare snapshots" (submit)="$event.preventDefault(); compareSnapshots()">
        <label for="snapshot-from">Snapshot from</label>
        <input id="snapshot-from" type="date" data-testid="snapshot-from" [value]="snapshotFrom()"
          (input)="snapshotFrom.set(value($event))" />
        <label for="snapshot-to">Snapshot to</label>
        <input id="snapshot-to" type="date" data-testid="snapshot-to" [value]="snapshotTo()"
          (input)="snapshotTo.set(value($event))" />
        <button type="submit" data-testid="snapshot-compare">Compare snapshots</button>
      </form>
      <form class="inline" aria-label="Compare with another sheet" (submit)="$event.preventDefault(); compareSheet()">
        <label for="compare-sheet">Compare with sheet</label>
        <input id="compare-sheet" type="text" data-testid="compare-sheet" [value]="compareSheetId()"
          (input)="compareSheetId.set(value($event))" />
        <button type="submit" data-testid="compare">Compare sheets</button>
      </form>
      @if (compareLines().length > 0) {
        <ul aria-label="Sheet comparison">
          @for (line of compareLines(); track $index) {
            <li data-testid="compare-line">{{ line }}</li>
          }
        </ul>
      }
      @if (snapshotLines().length > 0) {
        <ul aria-label="Snapshot comparison">
          @for (line of snapshotLines(); track $index) {
            <li data-testid="snapshot-line">{{ line }}</li>
          }
        </ul>
      }
      <p>Claimed in total: <strong data-testid="rollup-claimed-total">{{ claimedTotal() }}</strong></p>
      <p>Due in total: <strong data-testid="rollup-due-total">{{ dueTotal() }}</strong></p>
      <p>Settled in total: <strong data-testid="rollup-settled-total">{{ settledOpenTotals().settled }}</strong></p>
      <p>Open in total: <strong data-testid="rollup-open-total">{{ settledOpenTotals().open }}</strong></p>
      <p>Overdue claims: <strong data-testid="rollup-overdue-count">{{ overdueTotals().count }}</strong></p>
      <p>Overdue in total: <strong data-testid="rollup-overdue-total">{{ overdueTotals().total }}</strong></p>
      <p>Cut in total: <strong data-testid="rollup-cut-total">{{ formatCents(cutTotal()) }}</strong></p>
      <p>
        Open due by age:
        0 to 30 days <strong data-testid="rollup-aged-0-30">{{ formatCents(agedTotals()[0]) }}</strong>
        · 31 to 60 days <strong data-testid="rollup-aged-31-60">{{ formatCents(agedTotals()[1]) }}</strong>
        · 61 or more days <strong data-testid="rollup-aged-61">{{ formatCents(agedTotals()[2]) }}</strong>
      </p>
      @if (tagDue().length) {
        <table class="tag-totals">
          <caption>Due by tag</caption>
          <thead>
            <tr><th scope="col">Tag</th><th scope="col">Due-total</th></tr>
          </thead>
          <tbody>
            @for (t of tagDue(); track t.tag) {
              <tr>
                <th scope="row">{{ t.tag }}</th>
                <td [attr.data-testid]="'tag-' + t.tag + '-due-total'">{{ t.total }}</td>
              </tr>
            }
          </tbody>
        </table>
      }
      @if (monthDue().length) {
        <table class="month-totals">
          <caption>Due by month</caption>
          <thead>
            <tr><th scope="col">Month</th><th scope="col">Due-total</th></tr>
          </thead>
          <tbody>
            @for (m of monthDue(); track m.month) {
              <tr>
                <th scope="row">{{ m.month }}</th>
                <td [attr.data-testid]="'month-' + m.month + '-due-total'">{{ m.total }}</td>
              </tr>
            }
          </tbody>
        </table>
      }
      <section aria-label="Summary" data-testid="summary">
        <h3>Summary</h3>
        <table>
          <caption>By grade (today, retired excluded)</caption>
          <thead>
            <tr><th scope="col">Grade</th><th scope="col">People</th><th scope="col">Due-total</th><th scope="col">Active</th></tr>
          </thead>
          <tbody>
            @for (g of gradeSummary(); track g.grade) {
              <tr>
                <th scope="row">{{ g.grade }}</th>
                <td [attr.data-testid]="'summary-grade-' + g.grade + '-count'">{{ g.count }}</td>
                <td [attr.data-testid]="'summary-grade-' + g.grade + '-due-total'">{{ g.due }}</td>
                <td [attr.data-testid]="'summary-grade-' + g.grade + '-active'">{{ g.active }}</td>
              </tr>
            }
          </tbody>
        </table>
        <table>
          <caption>By period</caption>
          <thead>
            <tr><th scope="col">Period</th><th scope="col">Due-total</th><th scope="col">Change</th></tr>
          </thead>
          <tbody>
            @for (p of periodSummary(); track p.name) {
              <tr>
                <th scope="row">{{ p.name }}</th>
                <td [attr.data-testid]="'summary-period-' + p.name + '-due-total'">{{ p.due }}</td>
                <td [attr.data-testid]="'summary-period-' + p.name + '-change'">{{ p.change }}</td>
              </tr>
            }
          </tbody>
        </table>
        <table>
          <caption>By status</caption>
          <thead>
            <tr><th scope="col">Status</th><th scope="col">Claims</th></tr>
          </thead>
          <tbody>
            @for (s of statusSummary(); track s.status) {
              <tr>
                <th scope="row">{{ s.status }}</th>
                <td [attr.data-testid]="'summary-status-' + s.status + '-count'">{{ s.count }}</td>
              </tr>
            }
          </tbody>
        <p>Review late: <strong data-testid="summary-review-late-count">{{ reviewLateCount() }}</strong></p>
        </table>
        <p>Pending late: <strong data-testid="summary-pending-late-count">{{ pendingLateCount() }}</strong></p>
        @if (voidReasonSummary().length) {
          <table>
            <caption>Voided by reason</caption>
            <thead>
              <tr><th scope="col">Reason</th><th scope="col">Claims</th></tr>
            </thead>
            <tbody>
              @for (v of voidReasonSummary(); track v.reason) {
                <tr>
                  <th scope="row">{{ v.reason }}</th>
                  <td [attr.data-testid]="'summary-void-' + v.reason + '-count'">{{ v.count }}</td>
                </tr>
              }
            </tbody>
          </table>
        }
      </section>
      <section aria-label="Classic summary" data-testid="classic-summary">
        <h3>Classic summary</h3>
        <table>
          <caption>By period (claims counted by their status now)</caption>
          <thead>
            <tr><th scope="col">Period</th><th scope="col">Due-total</th></tr>
          </thead>
          <tbody>
            @for (p of classicPeriodSummary(); track p.name) {
              <tr>
                <th scope="row">{{ p.name }}</th>
                <td [attr.data-testid]="'classic-period-' + p.name + '-due-total'">{{ p.due }}</td>
              </tr>
            }
          </tbody>
        </table>
        <p>Due in total (not trimmed): <strong data-testid="classic-due-total">{{ classicDueTotal() }}</strong></p>
      </section>
      <fieldset data-testid="columns-chooser">
        <legend>Columns shown</legend>
        @for (c of peopleColumns; track c.key) {
          <label>
            <input
              type="checkbox"
              [attr.data-testid]="'column-' + c.key"
              [checked]="columns.shown(c.key)"
              (change)="setColumn(c.key, checked($event))"
            />
            {{ c.label }}
          </label>
        }
        @if (columns.error(); as err) {
          <p role="alert" data-testid="columns-error">{{ err }}</p>
        }
      </fieldset>
      <table data-testid="people-list">
        <thead>
          <tr>
            <th scope="col"><span class="visually-hidden">Select</span></th>
            <th scope="col">Name</th>
            <th scope="col">Grade</th>
            @if (columns.shown('terms')) {
              <th scope="col">Terms</th>
            }
            @if (columns.shown('contact')) {
              <th scope="col">Contact</th>
            }
            <th scope="col">Tags</th>
            <th scope="col">From sheet</th>
            <th scope="col">Active</th>
            @if (columns.shown('claimed')) {
              <th scope="col">Claimed</th>
            }
            @if (columns.shown('due-total')) {
              <th scope="col">Due</th>
            }
            <th scope="col">Snapshots</th>
            <th scope="col">Settled</th>
            <th scope="col">Open</th>
            <th scope="col">Open claims</th>
            <th scope="col">Settled claims</th>
            <th scope="col">Score</th>
            <th scope="col">Band</th>
            @for (pd of periods.periods(); track pd.name) {
              <th scope="col">Due in {{ pd.name }}</th>
              <th scope="col">Carried into {{ pd.name }}</th>
            }
            <th scope="col">Aged 0–30</th>
            <th scope="col">Aged 31–60</th>
            <th scope="col">Aged 61+</th>
            @if (columns.shown('overdue-count')) {
              <th scope="col">Overdue</th>
            }
            @if (columns.shown('overdue-total')) {
              <th scope="col">Overdue due</th>
            }
            @if (columns.shown('statement-count')) {
              <th scope="col">Statements</th>
            }
            @if (columns.shown('stated-total')) {
              <th scope="col">Last stated</th>
            }
            @if (columns.shown('statement-date')) {
              <th scope="col">Stated on</th>
            }
            <th scope="col">Statement lines</th>
            @if (columns.shown('retired')) {
              <th scope="col">Retired</th>
            }
            <th scope="col">Retired from</th>
            <th scope="col">Timeline</th>
            @if (columns.shown('hold')) {
              <th scope="col">On hold</th>
            }
            <th scope="col">Watched</th>
            @if (columns.shown('patrons')) {
              <th scope="col">Patrons</th>
            }
            @if (columns.shown('aliases')) {
              <th scope="col">Aliases</th>
            }
            <th scope="col">Clashing</th>
            @if (columns.shown('backing')) {
              <th scope="col">Backing</th>
            }
            @if (columns.shown('excess')) {
              <th scope="col">Excess</th>
            }
            <th scope="col">Cut total</th>
            <th scope="col">Plans</th>
            <th scope="col">Claims</th>
            <th scope="col"><span class="visually-hidden">Actions</span></th>
          </tr>
        </thead>
        <tbody>
          @for (p of sortedPeople(); track p.id) {
            <tr [attr.data-testid]="'person-row-' + p.id">
              <td>
                <input
                  type="checkbox"
                  data-testid="person-select"
                  [attr.aria-label]="'Select ' + p.name"
                  [checked]="selectedPeople().has(p.id)"
                  (change)="togglePerson(p.id, checked($event))"
                />
              </td>
              <td data-testid="person-name">{{ p.name }} ({{ gradeToday(p) }})</td>
              <td data-testid="person-grade">{{ gradeToday(p) }}</td>
              @if (columns.shown('terms')) {
                <td data-testid="person-terms">{{ p.terms }}</td>
              }
              @if (columns.shown('contact')) {
                <td data-testid="person-contact">{{ p.contact }}</td>
              }
              <td data-testid="person-tags">{{ p.tags }}</td>
              <td data-testid="person-origin">{{ p.origin }}</td>
              <td data-testid="person-active">{{ active().has(p.id) ? 'yes' : 'no' }}</td>
              @if (columns.shown('claimed')) {
                <td data-testid="person-claimed">{{ claimed().get(p.id) ?? '0.00' }}</td>
              }
              @if (columns.shown('due-total')) {
                <td data-testid="person-due-total">{{ due().get(p.id) ?? 'n/a' }}</td>
              }
              <td>
                @if (p.snapshots.length > 0) {
                  <ul aria-label="Snapshots">
                    @for (line of p.snapshots; track $index) {
                      <li data-testid="person-snapshot-line">{{ line }}</li>
                    }
                  </ul>
                }
              </td>
              <td data-testid="person-settled-total">{{ formatCents(settledOpen().get(p.id)?.settled ?? 0) }}</td>
              <td data-testid="person-open-total">{{ formatCents(settledOpen().get(p.id)?.open ?? 0) }}</td>
              <td data-testid="person-claims-OPEN-count">{{ openSettledCounts().get(p.id)?.open ?? 0 }}</td>
              <td data-testid="person-claims-SETTLED-count">{{ openSettledCounts().get(p.id)?.settled ?? 0 }}</td>
              <td data-testid="person-score">{{ score().get(p.id) ?? '0' }}</td>
              <td data-testid="person-band">{{ band().get(p.id) ?? '' }}</td>
              @for (pd of periods.periods(); track pd.name) {
                <td [attr.data-testid]="'person-period-' + pd.name + '-due-total'">
                  {{ personPeriodDue().get(pd.name)?.get(p.id) ?? '0.00' }}
                </td>
                <td [attr.data-testid]="'person-period-' + pd.name + '-carried'">
                  {{ personPeriodCarried().get(pd.name)?.get(p.id) ?? '0.00' }}
                </td>
              }
              <td data-testid="person-aged-0-30">{{ formatCents(aged().get(p.id)?.[0] ?? 0) }}</td>
              <td data-testid="person-aged-31-60">{{ formatCents(aged().get(p.id)?.[1] ?? 0) }}</td>
              <td data-testid="person-aged-61">{{ formatCents(aged().get(p.id)?.[2] ?? 0) }}</td>
              @if (columns.shown('overdue-count')) {
                <td data-testid="person-overdue-count">{{ overdue().get(p.id)?.count ?? 0 }}</td>
              }
              @if (columns.shown('overdue-total')) {
                <td data-testid="person-overdue-total">{{ formatCents(overdue().get(p.id)?.cents ?? 0) }}</td>
              }
              @if (columns.shown('statement-count')) {
                <td data-testid="person-statement-count">{{ p.statementCount }}</td>
              }
              @if (columns.shown('stated-total')) {
                <td data-testid="person-stated-total">{{ p.statedTotal }}</td>
              }
              @if (columns.shown('statement-date')) {
                <td data-testid="person-statement-date">{{ p.statementDate }}</td>
              }
              <td>
                @if (p.statementLines.length > 0) {
                  <ul aria-label="Statements">
                    @for (line of p.statementLines; track $index) {
                      <li data-testid="person-statement-line-line">{{ line }}</li>
                    }
                  </ul>
                }
              </td>
              @if (columns.shown('retired')) {
                <td data-testid="person-retired">{{ p.retired ? 'yes' : 'no' }}</td>
              }
              <td>
                <span data-testid="person-retired-from">{{ p.retiredFrom }}</span>
                @if (p.pastRetirements.length > 0) {
                  <ul aria-label="Past retirements">
                    @for (r of p.pastRetirements; track $index) {
                      <li data-testid="person-retirement-line">{{ r.from }} to {{ r.to }}</li>
                    }
                  </ul>
                }
              </td>
              <td>
                @if ((timeline().get(p.id) ?? []).length > 0) {
                  <ul aria-label="Timeline">
                    @for (line of timeline().get(p.id) ?? []; track $index) {
                      <li data-testid="person-timeline-line">{{ line }}</li>
                    }
                  </ul>
                }
              </td>
              @if (columns.shown('hold')) {
                <td>
                  <span data-testid="person-hold">{{ p.held ? 'yes' : 'no' }}</span>
                  @if (p.holds.length > 0) {
                    <ul>
                      @for (h of p.holds; track $index) {
                        <li data-testid="person-hold-line">{{ h.from ?? '…' }} to {{ h.to ?? 'open' }}</li>
                      }
                    </ul>
                  }
                </td>
              }
              <td>
                <span data-testid="person-watched">{{ watched().has(p.id) ? 'yes' : 'no' }}</span>
                <button
                  type="button"
                  data-testid="person-watch"
                  [attr.aria-pressed]="watched().has(p.id)"
                  [attr.aria-label]="(watched().has(p.id) ? 'Stop watching ' : 'Watch ') + p.name"
                  [disabled]="watchBusy() === p.id"
                  (click)="toggleWatch(p)"
                >
                  {{ watched().has(p.id) ? 'Unwatch' : 'Watch' }}
                </button>
              </td>
              @if (columns.shown('patrons')) {
                <td data-testid="person-patrons">{{ patronNames().get(p.id) ?? '' }}</td>
              }
              @if (columns.shown('aliases')) {
                <td data-testid="person-aliases">{{ aliasNames().get(p.id) ?? '' }}</td>
              }
              <td data-testid="person-clashing">{{ p.clashing ? 'yes' : 'no' }}</td>
              @if (columns.shown('backing')) {
                <td data-testid="person-backing">{{ backing().get(p.id) ?? '0.00' }}</td>
              }
              @if (columns.shown('excess')) {
                <td data-testid="person-excess">{{ excess().get(p.id) ?? '0.00' }}</td>
              }
              <td data-testid="person-cut-total">{{ formatCents(cutTotals().get(p.id) ?? 0) }}</td>
              <td>
                <app-person-plans [person]="p" (amountChanged)="planAmountChanged()" />
              </td>
              <td>
                <app-person-claims
                  [person]="p"
                  [claims]="claimsByPerson().get(p.id) ?? []"
                  [ratesOn]="ratesOn().get(p.id) ?? noRates"
                  [selected]="selectedClaims()"
                  (toggled)="toggleClaim($event.id, $event.checked)"
                  [people]="people()"
                  (saved)="claimSaved($event)"
                  (moved)="claimMoved($event)"
                />
              </td>
              <td>
                <button
                  type="button"
                  [attr.data-testid]="'person-edit-' + p.id"
                  [attr.aria-label]="'Edit ' + p.name"
                  (click)="rowError.set(null); patronError.set(null); edit(p)"
                >
                  Edit
                </button>
                <label [for]="'person-inline-grade-' + p.id">Grade</label>
                <select
                  [id]="'person-inline-grade-' + p.id"
                  data-testid="person-inline-grade"
                  (change)="setInlineGrade(p.id, asGrade($event))"
                >
                  @for (g of grades(); track g) {
                    <option [value]="g" [selected]="g === (inlineGrades().get(p.id) ?? gradeToday(p))">{{ g }}</option>
                  }
                </select>
                <button
                  type="button"
                  data-testid="person-inline-grade-save"
                  [attr.aria-label]="'Save grade for ' + p.name"
                  [disabled]="inlineGradeBusy() === p.id"
                  (click)="saveInlineGrade(p)"
                >
                  Save grade
                </button>
                <label [for]="'person-statement-asof-' + p.id">Statement as of</label>
                <input
                  [id]="'person-statement-asof-' + p.id"
                  type="date"
                  data-testid="person-statement-asof"
                  [value]="statementAsOfs().get(p.id) ?? ''"
                  (input)="setStatementAsOf(p.id, value($event))"
                />
                <button
                  type="button"
                  data-testid="person-statement"
                  [attr.aria-label]="'Take statement for ' + p.name"
                  [disabled]="statementBusy() === p.id"
                  (click)="statement(p)"
                >
                  Statement
                </button>
                <button
                  type="button"
                  data-testid="person-export"
                  [attr.aria-label]="'Download row for ' + p.name + ' as CSV'"
                  (click)="exportPersonCsv(p)"
                >
                  Row CSV
                </button>
                <button
                  type="button"
                  data-testid="person-export-statement"
                  [attr.aria-label]="'Download statement for ' + p.name + ' as CSV'"
                  (click)="exportStatementCsv(p)"
                >
                  Statement CSV
                </button>
                <button
                  type="button"
                  data-testid="person-unstate"
                  [attr.aria-label]="'Cancel last statement for ' + p.name"
                  [disabled]="statementBusy() === p.id"
                  (click)="unstate(p)"
                >
                  Cancel statement
                </button>
                <button
                  type="button"
                  data-testid="person-move-up"
                  [attr.aria-label]="'Move ' + p.name + ' up'"
                  [disabled]="moveBusy() !== null"
                  (click)="move(p, 'up')"
                >
                  Up
                </button>
                <button
                  type="button"
                  data-testid="person-move-down"
                  [attr.aria-label]="'Move ' + p.name + ' down'"
                  [disabled]="moveBusy() !== null"
                  (click)="move(p, 'down')"
                >
                  Down
                </button>
                <label [for]="'person-retire-date-' + p.id">Retire from</label>
                <input
                  [id]="'person-retire-date-' + p.id"
                  type="date"
                  data-testid="person-retire-date"
                  [value]="retireDates().get(p.id) ?? ''"
                  (input)="setRetireDate(p.id, value($event))"
                />
                <button
                  type="button"
                  data-testid="person-retire"
                  [attr.aria-label]="'Retire ' + p.name"
                  [disabled]="retireBusy() === p.id"
                  (click)="retire(p)"
                >
                  Retire
                </button>
                <button
                  type="button"
                  data-testid="person-unretire"
                  [attr.aria-label]="'Unretire ' + p.name"
                  [disabled]="retireBusy() === p.id"
                  (click)="unretire(p)"
                >
                  Unretire
                </button>
                <label [for]="'person-hold-from-' + p.id">Hold from</label>
                <input
                  [id]="'person-hold-from-' + p.id"
                  type="date"
                  data-testid="person-hold-from"
                  [value]="holdFroms().get(p.id) ?? ''"
                  (input)="setHoldDate(holdFroms, p.id, value($event))"
                />
                <label [for]="'person-hold-to-' + p.id">Hold to</label>
                <input
                  [id]="'person-hold-to-' + p.id"
                  type="date"
                  data-testid="person-hold-to"
                  [value]="holdTos().get(p.id) ?? ''"
                  (input)="setHoldDate(holdTos, p.id, value($event))"
                />
                <button
                  type="button"
                  data-testid="person-hold-toggle"
                  [attr.aria-label]="'Hold ' + p.name"
                  [disabled]="holdBusy() === p.id"
                  (click)="hold(p)"
                >
                  Hold
                </button>
                <span data-testid="person-flag-shown" [attr.aria-label]="'Flag on ' + p.name">{{ p.flag }}</span>
                <label [for]="'person-flag-reason-' + p.id">Flag reason</label>
                <input
                  [id]="'person-flag-reason-' + p.id"
                  type="text"
                  data-testid="person-flag-reason"
                  [value]="flagReasons().get(p.id) ?? ''"
                  (input)="setHoldDate(flagReasons, p.id, value($event))"
                />
                <label [for]="'person-flag-until-' + p.id">Flag until</label>
                <input
                  [id]="'person-flag-until-' + p.id"
                  type="date"
                  data-testid="person-flag-until"
                  [value]="flagUntils().get(p.id) ?? ''"
                  (input)="setHoldDate(flagUntils, p.id, value($event))"
                />
                <button
                  type="button"
                  data-testid="person-flag"
                  [attr.aria-label]="'Flag ' + p.name"
                  [disabled]="flagBusy() === p.id"
                  (click)="flag(p)"
                >
                  Flag
                </button>
                <span data-testid="person-approver" [attr.aria-label]="'Approver of ' + p.name">{{ p.approver }}</span>
                <label [for]="'person-approver-input-' + p.id">Approver</label>
                <input
                  [id]="'person-approver-input-' + p.id"
                  type="text"
                  data-testid="person-approver-input"
                  [value]="approverInputs().get(p.id) ?? ''"
                  (input)="setHoldDate(approverInputs, p.id, value($event))"
                />
                <button
                  type="button"
                  data-testid="person-approver-save"
                  [attr.aria-label]="'Set the approver of ' + p.name"
                  [disabled]="approverBusy() === p.id"
                  (click)="setApprover(p)"
                >
                  Set approver
                </button>
                <label [for]="'person-patron-select-' + p.id">Patron</label>
                <select
                  [id]="'person-patron-select-' + p.id"
                  data-testid="person-patron-select"
                  [value]="patronChoices().get(p.id) ?? ''"
                  (change)="setPatronChoice(p.id, value($event))"
                >
                  <option value="">Choose a person</option>
                  @for (o of people(); track o.id) {
                    <option [value]="o.id">{{ o.name }}</option>
                  }
                </select>
                <button
                  type="button"
                  data-testid="person-patron-add"
                  [attr.aria-label]="'Add patron for ' + p.name"
                  [disabled]="patronBusy() === p.id"
                  (click)="addPatron(p)"
                >
                  Add patron
                </button>
                <label [for]="'person-merge-into-' + p.id">Merge into</label>
                <select
                  [id]="'person-merge-into-' + p.id"
                  data-testid="person-merge-into"
                  [value]="mergeChoices().get(p.id) ?? ''"
                  (change)="setMergeChoice(p.id, value($event))"
                >
                  <option value="">Choose a person</option>
                  @for (o of people(); track o.id) {
                    <option [value]="o.id">{{ o.name }}</option>
                  }
                </select>
                <button
                  type="button"
                  data-testid="person-merge"
                  [attr.aria-label]="'Merge ' + p.name + ' into the chosen person'"
                  [disabled]="mergeBusy() === p.id"
                  (click)="merge(p)"
                >
                  Merge
                </button>
                <button
                  type="button"
                  data-testid="person-merge-undo"
                  [attr.aria-label]="'Undo the last merge into ' + p.name"
                  [disabled]="mergeBusy() === p.id"
                  (click)="mergeUndo(p)"
                >
                  Undo merge
                </button>
                <label [for]="'person-transfer-to-' + p.id">Transfer to sheet</label>
                <input
                  [id]="'person-transfer-to-' + p.id"
                  type="text"
                  data-testid="person-transfer-to"
                  [value]="transferInputs().get(p.id) ?? ''"
                  (input)="setTransferInput(p.id, value($event))"
                />
                <button
                  type="button"
                  data-testid="person-transfer"
                  [attr.aria-label]="'Transfer ' + p.name + ' to the sheet entered'"
                  [disabled]="transferBusy() === p.id"
                  (click)="transfer(p)"
                >
                  Transfer
                </button>
                <button
                  type="button"
                  data-testid="person-transfer-undo"
                  [attr.aria-label]="'Undo the transfer that brought ' + p.name + ' here'"
                  [disabled]="transferBusy() === p.id"
                  (click)="transferUndo(p)"
                >
                  Undo transfer
                </button>
                <label [for]="'person-alias-input-' + p.id">Alias</label>
                <input
                  [id]="'person-alias-input-' + p.id"
                  type="text"
                  data-testid="person-alias-input"
                  [value]="aliasInputs().get(p.id) ?? ''"
                  (input)="setAliasInput(p.id, value($event))"
                />
                <button
                  type="button"
                  data-testid="person-alias-add"
                  [attr.aria-label]="'Add alias for ' + p.name"
                  [disabled]="aliasBusy() === p.id"
                  (click)="addAlias(p)"
                >
                  Add alias
                </button>
                @if (patronError()?.id === p.id) {
                  <span role="alert" data-testid="person-patron-error">{{ patronError()?.message }}</span>
                }
                @if (rowError()?.id === p.id) {
                  <span role="alert" data-testid="person-error">{{ rowError()?.message }}</span>
                }
              </td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
})
export class People {
  private readonly session = inject(Session);
  protected readonly columns = inject(ColumnsService);
  protected readonly peopleColumns = PEOPLE_COLUMNS;

  protected setColumn(key: string, show: boolean): void {
    const user = this.session.user();
    if (user) void this.columns.set(user, key, show);
  }
  protected readonly sheets = inject(SheetService);
  private readonly service = inject(PeopleService);
  private readonly claimsService = inject(ClaimsService);
  private readonly pools = inject(PoolsService);
  private readonly plans = inject(PlansService);
  protected readonly rates = inject(RatesService);
  protected readonly periods = inject(PeriodsService);
  private readonly settings = inject(SettingsService);
  private loadSeq = 0;

  /** The sheet's grades, in order. */
  protected readonly grades = inject(GradesService).codes;
  protected readonly people = signal<Person[]>([]);
  /** Whether retired people are listed; off when the screen opens, kept across sheet loads. */
  protected readonly showRetired = signal(false);
  /** The people listed: everyone, or (show retired off) those not retired. Totals count everyone. */
  protected readonly shownPeople = computed(() => {
    const seen = this.restrictedSeen();
    const list = seen ? this.people().filter((p) => seen.has(p.id)) : this.people();
    return this.showRetired() ? list : list.filter((p) => !p.retired);
  });
  /**
   * For a restricted user (assigned the restricted role, and not a steward by delegation on the sheet's today): the
   * ids of the people they may see on the list — their own person and everyone in the crews that person leads or
   * belongs to. Null for any other user (the list shows everyone). Only the list is narrowed; every figure is over all.
   */
  private readonly restrictedSeen = computed<ReadonlySet<string> | null>(() => {
    const user = this.session.user();
    if (!user) return null;
    if (!this.settings.roles().some((r) => r.name === user && r.role === 'restricted')) return null;
    if (this.isSteward()) return null;
    // People this user added on this screen stay listed until the sheet is loaded again.
    const seen = new Set<string>(this.addedHere());
    const me = this.me();
    if (!me) return seen;
    seen.add(me.id);
    for (const c of this.crews.crews()) {
      const ids = [c.lead?.personId, ...(c.members ?? []).map((m) => m.personId)].filter((id): id is string => !!id);
      if (ids.includes(me.id)) ids.forEach((id) => seen.add(id));
    }
    return seen;
  });
  /** The ids of the people this user added on this screen since the sheet was loaded. */
  private readonly addedHere = signal<ReadonlySet<string>>(new Set());
  /** How this user's screen orders the list; the screen only — list order itself is unchanged. */
  protected readonly sortKey = signal<SortKey>('added');
  /** The people listed, in the order the screen is sorted; equal keys keep list order. */
  protected readonly sortedPeople = computed(() => this.sortPeople(this.shownPeople()));
  /** Everyone the user may see on the list, retired or not, in the chosen order (figures cover the retired too). */
  private readonly sortedVisiblePeople = computed(() => {
    const seen = this.restrictedSeen();
    return this.sortPeople(seen ? this.people().filter((p) => seen.has(p.id)) : this.people());
  });
  private sortPeople(list: Person[]): Person[] {
    const sort = this.sortKey();
    if (sort === 'added') return list;
    const keyed = list.map((p, i) => ({ p, i }));
    let cmp: (a: Person, b: Person) => number;
    if (sort === 'name') {
      const key = (n: string) => n.trim().toLowerCase();
      cmp = (a, b) => {
        const x = key(a.name);
        const y = key(b.name);
        return x < y ? -1 : x > y ? 1 : 0;
      };
    } else if (sort === 'grade') {
      cmp = (a, b) => {
        const order = this.grades();
        return order.indexOf(this.gradeToday(a)) - order.indexOf(this.gradeToday(b));
      };
    } else {
      const due = this.dueCentsByPerson();
      cmp = (a, b) => {
        const x = due.get(a.id);
        const y = due.get(b.id);
        if (x === undefined || y === undefined) return x === undefined ? (y === undefined ? 0 : 1) : -1;
        return x - y;
      };
    }
    return keyed.sort((a, b) => cmp(a.p, b.p) || a.i - b.i).map((k) => k.p);
  }
  protected setSortKey(event: Event): void {
    const v = (event.target as HTMLSelectElement).value;
    this.sortKey.set(v === 'name' || v === 'grade' || v === 'due-total' ? v : 'added');
  }
  /** The retirement date typed on each person's row. */
  protected readonly retireDates = signal<ReadonlyMap<string, string>>(new Map());
  /** The as-of date typed beside each person's statement button (blank: the statement is taken now). */
  protected readonly statementAsOfs = signal<ReadonlyMap<string, string>>(new Map());
  /** The person being retired. */
  protected readonly retireBusy = signal<string | null>(null);
  /** The patron chosen on each person's row (a person id). */
  protected readonly patronChoices = signal<ReadonlyMap<string, string>>(new Map());
  /** The person a patron is being added for. */
  protected readonly patronBusy = signal<string | null>(null);
  /** The alias typed on each person's row. */
  protected readonly aliasInputs = signal<ReadonlyMap<string, string>>(new Map());
  /** The person an alias is being added for. */
  protected readonly aliasBusy = signal<string | null>(null);
  /** The person chosen on each person's row to merge them into (a person id). */
  protected readonly mergeChoices = signal<ReadonlyMap<string, string>>(new Map());
  /** The person being merged into another. */
  protected readonly mergeBusy = signal<string | null>(null);
  /** The sheet id entered on each person's row to transfer them to. */
  protected readonly transferInputs = signal<ReadonlyMap<string, string>>(new Map());
  /** The person being transferred to another sheet. */
  protected readonly transferBusy = signal<string | null>(null);
  /** A refused patron add, on its person's row. */
  protected readonly patronError = signal<{ id: string; message: string } | null>(null);
  /** The person being put on hold. */
  protected readonly holdBusy = signal<string | null>(null);
  /** The hold from-date typed on each person's row (blank: the sheet's today). */
  protected readonly holdFroms = signal<ReadonlyMap<string, string>>(new Map());
  /** The hold to-date typed on each person's row (blank: no end). */
  protected readonly holdTos = signal<ReadonlyMap<string, string>>(new Map());
  /** The person whose approver is being set. */
  protected readonly approverBusy = signal<string | null>(null);
  /** The approver typed on each person's row. */
  protected readonly approverInputs = signal<ReadonlyMap<string, string>>(new Map());
  /** The person being flagged. */
  protected readonly flagBusy = signal<string | null>(null);
  /** The flag reason typed on each person's row. */
  protected readonly flagReasons = signal<ReadonlyMap<string, string>>(new Map());
  /** The flag until-date typed on each person's row. */
  protected readonly flagUntils = signal<ReadonlyMap<string, string>>(new Map());
  /** The ids of the people the signed-in user watches. */
  protected readonly watched = signal<ReadonlySet<string>>(new Set());
  /** The person being watched or unwatched. */
  protected readonly watchBusy = signal<string | null>(null);
  /** Every claim on the sheet, newest first. */
  protected readonly claims = signal<Claim[]>([]);
  /** Whether the duplicate claims are shown. */
  protected readonly dupsShown = signal(false);
  /**
   * The duplicate claims: per person, date and amount with two or more claims (VOID and DELETED left out),
   * one "<name> <date> <amount> x<count>" line each; people in list order, then by date, then by amount.
   */
  protected readonly dupLines = computed(() => {
    const byPerson = this.claimsByPerson();
    const lines: string[] = [];
    for (const p of this.people()) {
      const groups = new Map<string, { date: string; cents: number; count: number }>();
      for (const c of byPerson.get(p.id) ?? []) {
        if (c.status === 'VOID' || c.status === 'DELETED') continue;
        const cents = toCents(c.amount);
        const key = `${c.date}|${cents}`;
        const g = groups.get(key);
        if (g) g.count++;
        else groups.set(key, { date: c.date, cents, count: 1 });
      }
      [...groups.values()]
        .filter((g) => g.count >= 2)
        .sort((a, b) => (a.date < b.date ? -1 : a.date > b.date ? 1 : a.cents - b.cents))
        .forEach((g) => lines.push(`${p.name} ${g.date} ${formatCents(g.cents)} x${g.count}`));
    }
    return lines;
  });
  protected readonly claimsByPerson = computed(() => {
    const by = new Map<string, Claim[]>();
    for (const c of this.claims()) {
      const list = by.get(c.personId);
      if (list) list.push(c);
      else by.set(c.personId, [c]);
    }
    return by;
  });
  /**
   * Each person's timeline (by id): one line per dated thing about them, in date order; on one date their grade
   * changes, then claims, then holds, then retirements, then unretirements, each kind in the order of its lines.
   */
  protected readonly timeline = computed(() => {
    const kinds = ['grade', 'claim', 'hold', 'retired', 'unretired'] as const;
    const by = new Map<string, string[]>();
    for (const p of this.people()) {
      const items: { date: string; rank: number; text: string }[] = [];
      const push = (date: string | null | undefined, kind: (typeof kinds)[number], rest: string) => {
        if (date) items.push({ date, rank: kinds.indexOf(kind), text: `${date} ${kind}${rest}` });
      };
      for (const g of p.grades) push(g.from, 'grade', ` ${g.grade}`);
      for (const c of this.claimsByPerson().get(p.id) ?? []) push(c.date, 'claim', ` ${formatCents(toCents(c.amount))} ${c.status}`);
      for (const h of p.holds) push(h.from, 'hold', h.to ? ` to ${h.to}` : '');
      for (const r of p.pastRetirements) {
        push(r.from, 'retired', '');
        push(r.to, 'unretired', '');
      }
      push(p.retiredFrom, 'retired', '');
      items.sort((a, b) => (a.date < b.date ? -1 : a.date > b.date ? 1 : a.rank - b.rank || (a.text < b.text ? -1 : a.text > b.text ? 1 : 0)));
      by.set(p.id, items.map((i) => i.text));
    }
    return by;
  });
  /** Each person (by id), to tell whether a hold covers a claim's date. */
  private readonly personById = computed(() => new Map(this.people().map((p) => [p.id, p])));
  /** Whether the person's open claims dated on the date leave the live totals: retired by today (a hold leaves nothing out). */
  private leftOutLive(personId: string, date: string, today: string): boolean {
    const p = this.personById().get(personId);
    return p !== undefined && leftOutLive(p, date, today);
  }
  /** Whether the person's retirement date is reached by the sheet's today. */
  private retiredNow(personId: string, today: string): boolean {
    const p = this.personById().get(personId);
    return p !== undefined && retiredOn(p, today);
  }
  private readonly claimedCents = computed(() => {
    const by = new Map<string, number>();
    const today = this.sheets.current()?.today ?? '';
    // Claimed leaves out corrections: only the amounts of claims that count and correct no other. A hold leaves claimed alone.
    for (const c of this.claims()) if (!isCorrection(c) && countsClaimed(c, this.retiredNow(c.personId, today), today)) by.set(c.personId, (by.get(c.personId) ?? 0) + toCents(c.amount));
    return by;
  });
  /** Each person's claimed, with two decimals. */
  protected readonly claimed = computed(() => {
    const out = new Map<string, string>();
    for (const [id, cents] of this.claimedCents()) out.set(id, formatCents(cents));
    return out;
  });
  protected readonly claimedTotal = computed(() => {
    const ids = new Set(this.people().map((p) => p.id));
    let total = 0;
    for (const [id, cents] of this.claimedCents()) if (ids.has(id)) total += cents;
    return formatCents(total);
  });
  /**
   * Each person's due-total in whole cents: the sum of the due figures of their claims that count
   * (a claim without a figure adds nothing; 0 with none). Absent (n/a) when their grade has no rate
   * in force on the sheet's today, unless a settled claim keeps a figure.
   */
  /** What makes the late charge on the loaded sheet as of its today. */
  private readonly late = computed<Late>(() => ({
    today: this.sheets.current()?.today ?? '',
    pct: this.settings.latePctOn(),
    policy: this.settings.policyDate() || (this.sheets.current()?.today ?? ''),
    mode: this.settings.roundingOn(),
    grace: this.graceOf(),
  }));
  /** The grace days of a claim: those of its person's grade in force on its date, in force on that date. */
  private readonly graceOf = computed(() => {
    const graceOn = this.settings.graceOn();
    const people = new Map(this.people().map((p) => [p.id, p]));
    return (c: Claim) => {
      const p = people.get(c.personId);
      return p ? graceOn(gradeOn(p, c.date), c.date) : 0;
    };
  });
  /**
   * How shared claims move each person's figures, in whole cents: for each claim that counts (as its own person's
   * claims count) each holder's part (the amount times their share and their own grade's rate on the claim's date;
   * a settled claim's parts frozen as its fixed due times the share) is added to the holder and taken from the claim's own person — in the
   * due-total, and in the settled-total or open-total by the claim's status. People with no shared claim are absent.
   */
  private readonly shareParts = computed(() => {
    const rates = this.rates.byGrade();
    const floor = this.settings.floorCentsOn();
    const late = this.late();
    const today = this.sheets.current()?.today ?? '';
    const byId = new Map(this.people().map((p) => [p.id, p] as const));
    const by = new Map<string, { total: number; settled: number; open: number }>();
    const add = (id: string, cents: number, c: Claim) => {
      const f = by.get(id) ?? { total: 0, settled: 0, open: 0 };
      f.total += cents;
      if (c.status === 'SETTLED') f.settled += cents;
      else if (isOpen(c)) f.open += cents;
      by.set(id, f);
    };
    for (const c of this.claims()) {
      const owner = byId.get(c.personId);
      if (!owner || !c.shares?.length || !countsLive(c, (d) => leftOutLive(owner, d, today), today)) continue;
      const due = claimDueCents(c, rates.get(gradeOn(owner, c.date)) ?? [], floor, late);
      if (due === null) continue;
      for (const h of c.shares) {
        if (!byId.has(h.personId)) continue;
        const holder = byId.get(h.personId)!;
        // a settled claim keeps its parts as frozen (of its fixed due); else each part follows the holder's own grade
        const part = keepsSettledDue(c) && c.settledDue
          ? sharePartCents(due, h.share)
          : holderPartCents(toCents(c.amount), h.share, rateOn(rates.get(gradeOn(holder, c.date)) ?? [], c.date, c.id), roundsHalfUp(c, late));
        add(h.personId, part, c);
        add(owner.id, -part, c);
      }
    }
    return by;
  });
  private readonly uncappedCentsByPerson = computed(() => {
    const parts = this.shareParts();
    const rates = this.rates.byGrade();
    const floor = this.settings.floorCentsOn();
    const late = this.late();
    const today = this.sheets.current()?.today ?? '';
    const claims = this.claimsByPerson();
    const by = new Map<string, number>();
    for (const p of this.people()) {
      const on = (date: string) => rates.get(gradeOn(p, date)) ?? [];
      const counted = (claims.get(p.id) ?? []).filter((c) => countsLive(c, (d) => leftOutLive(p, d, today), today));
      // n/a when the grade in force today has no rate today, unless a claim keeps a fixed figure or
      // was priced at another grade the person held on its date, or (dated by today) at a rate that has since ended
      const todayGrade = gradeOn(p, today);
      const otherGradeFigure = (c: Claim) =>
        gradeOn(p, c.date) !== todayGrade && claimDueCents(c, on(c.date), floor, late) !== null;
      const endedRateFigure = (c: Claim) => c.date <= today && claimDueCents(c, on(c.date), floor, late) !== null;
      if (
        rateOn(on(today), today) === null &&
        !counted.some((c) => hasFrozenDue(c) || otherGradeFigure(c) || endedRateFigure(c))
      ) {
        // a holder with no due-total of their own gets their part of the claims shared with them
        const part = parts.get(p.id)?.total ?? 0;
        if (part > 0) by.set(p.id, part);
        continue;
      }
      let total = 0;
      for (const c of counted) total += claimDueCents(c, on(c.date), floor, late) ?? 0;
      by.set(p.id, total + (parts.get(p.id)?.total ?? 0));
    }
    return by;
  });
  /**
   * Each person's cap in whole cents: the cap in force on the date of their latest claim that counts (null for no
   * cap, or no claim that counts).
   */
  private readonly capCentsByPerson = computed(() => {
    const capOn = this.settings.capCentsOn();
    const today = this.sheets.current()?.today ?? '';
    const claims = this.claimsByPerson();
    const by = new Map<string, number | null>();
    for (const p of this.people()) {
      let latest: string | null = null;
      for (const c of claims.get(p.id) ?? []) {
        if (!c.date || !countsLive(c, (d) => leftOutLive(p, d, today), today)) continue;
        if (latest === null || c.date > latest) latest = c.date;
      }
      by.set(p.id, capOn(latest));
    }
    return by;
  });
  /**
   * Each person's due-total in whole cents, held to their cap less their cut total, not below 0.00 (the cap
   * covers the due-total plus the cut total; n/a is not capped).
   */
  private readonly dueCentsByPerson = computed(() => {
    const caps = this.capCentsByPerson();
    const cuts = this.cutTotals();
    const by = new Map<string, number>();
    for (const [id, cents] of this.uncappedCentsByPerson()) {
      const cap = caps.get(id) ?? null;
      const room = cap === null ? null : Math.max(0, cap - (cuts.get(id) ?? 0));
      by.set(id, room !== null && cents > room ? room : cents);
    }
    return by;
  });
  /**
   * Each person's excess: how much of their due-total their cap held back (the cap covers the due-total plus the cut
   * total, so the due-total's room is the cap less the cut total, not below 0.00); 0.00 otherwise.
   */
  protected readonly excess = computed(() => {
    const caps = this.capCentsByPerson();
    const cuts = this.cutTotals();
    const out = new Map<string, string>();
    for (const [id, cents] of this.uncappedCentsByPerson()) {
      const cap = caps.get(id) ?? null;
      const over = cap === null ? 0 : cents - Math.max(0, cap - (cuts.get(id) ?? 0));
      out.set(id, formatCents(Math.max(0, over)));
    }
    return out;
  });
  /** Each person's due-total, with two decimals; absent (n/a) when their grade has no rate. */
  protected readonly due = computed(() => {
    const out = new Map<string, string>();
    for (const [id, cents] of this.dueCentsByPerson()) out.set(id, formatCents(cents));
    return out;
  });
  /** Each person's aliases, sorted as names are compared, comma and space separated. */
  protected readonly aliasNames = computed(() => {
    const key = (n: string) => n.trim().toLowerCase();
    const out = new Map<string, string>();
    for (const p of this.people()) {
      const list = [...(p.aliases ?? [])];
      list.sort((a, b) => (key(a) < key(b) ? -1 : key(a) > key(b) ? 1 : 0));
      out.set(p.id, list.join(', '));
    }
    return out;
  });
  /** Each person's patrons as <name> (<grade in force today>) <share>, sorted by name, comma and space separated. */
  protected readonly patronNames = computed(() => {
    const byId = new Map(this.people().map((p) => [p.id, p] as const));
    const out = new Map<string, string>();
    for (const p of this.people()) {
      const list: { name: string; grade: Grade; share: string }[] = [];
      (p.patronIds ?? []).forEach((id, i) => {
        const patron = byId.get(id);
        if (patron?.name) list.push({ name: patron.name, grade: this.gradeToday(patron), share: p.patronShares?.[i] ?? '' });
      });
      list.sort((a, b) => (a.name < b.name ? -1 : a.name > b.name ? 1 : 0));
      out.set(p.id, list.map((e) => `${e.name} (${e.grade}) ${e.share}`).join(', '));
    }
    return out;
  });
  /**
   * Each person's backing: over their patrons, the patron's figure (the settled figures of their SETTLED claims
   * dated within the 90 days up to and including the sheet's today, each at its frozen figure) times the patron's
   * share divided by 100, added up and rounded half to even to the cent; 0.00 with none.
   */
  protected readonly backing = computed(() => {
    const today = this.sheets.current()?.today ?? '';
    const claims = this.claimsByPerson();
    const from = today ? new Date(Date.parse(today) - 89 * 86_400_000).toISOString().slice(0, 10) : '';
    const settledCents = new Map<string, number>();
    for (const p of this.people()) {
      let total = 0;
      for (const c of claims.get(p.id) ?? []) {
        if (c.status !== 'SETTLED' || !c.settledDue || !today || c.date < from || c.date > today) continue;
        total += toCents(c.settledDue);
      }
      settledCents.set(p.id, total);
    }
    const out = new Map<string, string>();
    for (const p of this.people()) {
      // cents x share-in-hundredths: exact, in units of 1/10000 of a cent
      let total = 0n;
      (p.patronIds ?? []).forEach((id, i) => {
        total += BigInt(settledCents.get(id) ?? 0) * BigInt(toCents(p.patronShares?.[i] ?? '0'));
      });
      out.set(p.id, formatCents(Number(roundHalfEven(total, 10_000n))));
    }
    return out;
  });
  /** The signed-in user's watched total: the due-totals of the people they watch added up (n/a adds nothing); 0.00 when none. */
  protected readonly watchedDueTotal = computed(() => {
    const due = this.dueCentsByPerson();
    let total = 0;
    for (const id of this.watched()) total += due.get(id) ?? 0;
    return formatCents(total);
  });
  /** The sheet's due-total: everyone's due-total added up, skipping n/a, trimmed (see {@link trimmedSum}). */
  protected readonly dueTotal = computed(() => formatCents(trimmedSum([...this.dueCentsByPerson().values()])));
  /**
   * Each person's overdue claims: how many of their claims that count are overdue (OPEN, due by a
   * date before the sheet's today) and the due of those in whole cents (a claim without a figure adds nothing).
   */
  protected readonly overdue = computed(() => {
    const rates = this.rates.byGrade();
    const floor = this.settings.floorCentsOn();
    const late = this.late();
    const today = this.sheets.current()?.today ?? '';
    const claims = this.claimsByPerson();
    const by = new Map<string, { count: number; cents: number }>();
    for (const p of this.people()) {
      let count = 0;
      let cents = 0;
      for (const c of claims.get(p.id) ?? []) {
        if (!countsLive(c, (d) => leftOutLive(p, d, today), today) || !isOverdue(c, today, late.grace?.(c) ?? 0)) continue;
        count++;
        cents += claimDueCents(c, rates.get(gradeOn(p, c.date)) ?? [], floor, late) ?? 0;
      }
      by.set(p.id, { count, cents });
    }
    return by;
  });
  /**
   * Each person's open due by age, in whole cents: the due of their OPEN and PENDING claims that count,
   * split by the days from the claim's date to the sheet's today — 0 to 30, 31 to 60, 61 or more
   * (a claim dated after today is 0 to 30; a claim without a figure adds nothing).
   */
  protected readonly aged = computed(() => {
    const rates = this.rates.byGrade();
    const floor = this.settings.floorCentsOn();
    const late = this.late();
    const today = this.sheets.current()?.today ?? '';
    const todayMs = Date.parse(today);
    const claims = this.claimsByPerson();
    const by = new Map<string, [number, number, number]>();
    for (const p of this.people()) {
      const buckets: [number, number, number] = [0, 0, 0];
      for (const c of claims.get(p.id) ?? []) {
        if (!isOpen(c) || !countsLive(c, (d) => leftOutLive(p, d, today), today)) continue;
        const days = Math.round((todayMs - Date.parse(c.date)) / 86_400_000);
        const bucket = !(days > 30) ? 0 : days <= 60 ? 1 : 2;
        buckets[bucket] += claimDueCents(c, rates.get(gradeOn(p, c.date)) ?? [], floor, late) ?? 0;
      }
      by.set(p.id, buckets);
    }
    return by;
  });
  /**
   * Each person's settled-total and open-total in whole cents: the due of their SETTLED claims that count
   * (at their frozen figures, corrections included) and of their OPEN and PENDING claims that count
   * (held, deferred and retired-and-excluded claims left out, as from the due-total). Together they make
   * the untrimmed due-total before the cap.
   */
  protected readonly settledOpen = computed(() => {
    const rates = this.rates.byGrade();
    const floor = this.settings.floorCentsOn();
    const late = this.late();
    const today = this.sheets.current()?.today ?? '';
    const claims = this.claimsByPerson();
    const by = new Map<string, { settled: number; open: number; scoreSettled: number }>();
    for (const p of this.people()) {
      let settled = 0;
      let open = 0;
      let scoreSettled = 0;
      for (const c of claims.get(p.id) ?? []) {
        if (!countsLive(c, (d) => leftOutLive(p, d, today), today)) continue;
        const cents = claimDueCents(c, rates.get(gradeOn(p, c.date)) ?? [], floor, late) ?? 0;
        if (c.status === 'SETTLED') {
          settled += cents;
          if (!c.corrects) scoreSettled += cents; // the score leaves out corrections
        } else if (isOpen(c)) open += cents;
      }
      const part = this.shareParts().get(p.id);
      by.set(p.id, { settled: settled + (part?.settled ?? 0), open: open + (part?.open ?? 0), scoreSettled });
    }
    return by;
  });
  /**
   * Each person's score: their settled figures (the due of their SETTLED claims that count and correct
   * nothing — corrections are left out) divided by 100,
   * minus 5 for every overdue claim of theirs that counts, rounded half to even to a whole number.
   */
  protected readonly score = computed(() => {
    const settledOpen = this.settledOpen();
    const overdue = this.overdue();
    const out = new Map<string, string>();
    for (const p of this.people()) {
      // in cents: settled / 100 (to units) / 100 → settled / 10000; each overdue claim takes 5 whole points
      const n = BigInt(settledOpen.get(p.id)?.scoreSettled ?? 0) - 50_000n * BigInt(overdue.get(p.id)?.count ?? 0);
      out.set(p.id, roundHalfEven(n, 10_000n).toString());
    }
    return out;
  });
  /**
   * Each person's band while both score thresholds are set: HIGH at or above the high threshold, MID at or
   * above the mid one, else LOW. Empty while either threshold is blank.
   */
  protected readonly band = computed(() => {
    const out = new Map<string, string>();
    const mid = (this.settings.settings()?.scoreMid ?? '').trim();
    const high = (this.settings.settings()?.scoreHigh ?? '').trim();
    if (mid === '' || high === '') return out;
    const m = BigInt(mid);
    const h = BigInt(high);
    for (const [id, s] of this.score()) {
      const n = BigInt(s);
      out.set(id, n >= h ? 'HIGH' : n >= m ? 'MID' : 'LOW');
    }
    return out;
  });
  /** Every tag ever used on a claim of the sheet, as the store last listed them. */
  protected readonly tagsUsed = signal<readonly string[]>([]);
  /**
   * For every tag ever used on the sheet (sorted), the due of the claims that count which carry it, added up
   * (a claim with two tags counts in both; a claim without a figure adds nothing). A claim counts for a tag
   * when it or its person carries it, once; every tag a person carries is listed too.
   */
  protected readonly tagDue = computed(() => {
    const rates = this.rates.byGrade();
    const floor = this.settings.floorCentsOn();
    const late = this.late();
    const today = this.sheets.current()?.today ?? '';
    const claims = this.claimsByPerson();
    const by = new Map<string, number>();
    for (const t of this.tagsUsed()) by.set(t, 0);
    for (const c of this.claims()) for (const t of tagsOf(c)) if (!by.has(t)) by.set(t, 0);
    for (const p of this.people()) for (const t of personTagsOf(p)) if (!by.has(t)) by.set(t, 0);
    for (const p of this.people()) {
      const own = personTagsOf(p);
      for (const c of claims.get(p.id) ?? []) {
        const tags = [...new Set([...tagsOf(c), ...own])];
        if (!tags.length || !countsLive(c, (d) => leftOutLive(p, d, today), today)) continue;
        const cents = claimDueCents(c, rates.get(gradeOn(p, c.date)) ?? [], floor, late) ?? 0;
        for (const t of tags) by.set(t, (by.get(t) ?? 0) + cents);
      }
    }
    return [...by.keys()]
      .sort((a, b) => (a < b ? -1 : a > b ? 1 : 0))
      .map((tag) => ({ tag, total: formatCents(by.get(tag) ?? 0) }));
  });
  /**
   * For every calendar month (yyyy-mm, sorted) any claim of the sheet is dated in, the due of the claims
   * dated in that month that count, added up (a claim without a figure adds nothing).
   */
  protected readonly monthDue = computed(() => {
    const rates = this.rates.byGrade();
    const floor = this.settings.floorCentsOn();
    const late = this.late();
    const today = this.sheets.current()?.today ?? '';
    const claims = this.claimsByPerson();
    const by = new Map<string, number>();
    for (const c of this.claims()) if (c.date) by.set(c.date.slice(0, 7), 0);
    for (const p of this.people()) {
      for (const c of claims.get(p.id) ?? []) {
        if (!c.date || !countsLive(c, (d) => leftOutLive(p, d, today), today)) continue;
        const cents = claimDueCents(c, rates.get(gradeOn(p, c.date)) ?? [], floor, late) ?? 0;
        const m = c.date.slice(0, 7);
        by.set(m, (by.get(m) ?? 0) + cents);
      }
    }
    return [...by.keys()].sort().map((month) => ({ month, total: formatCents(by.get(month) ?? 0) }));
  });
  /**
   * Each person's cut total, in cents: their cut, as shown, in every pool they are a member of, added up (a pool that
   * shows no cuts adds nothing).
   */
  protected readonly cutTotals = computed(() => {
    const totals = new Map<string, number>();
    const views = poolViews(this.pools.pools(), this.people(), this.settings.pot(), this.sheets.current()?.today ?? '');
    for (const v of views) {
      for (const m of v.pool.members) {
        if (m.pool) continue;
        const cut = v.cuts[m.personId];
        if (cut === undefined) continue;
        totals.set(m.personId, (totals.get(m.personId) ?? 0) + toCents(cut));
      }
    }
    return totals;
  });
  /** The sheet's cut total, in cents: everyone's cut total (0.00 for none) added up, trimmed (see {@link trimmedSum}). */
  protected readonly cutTotal = computed(() => {
    const cuts = this.cutTotals();
    return trimmedSum(this.people().map((p) => cuts.get(p.id) ?? 0));
  });
  /** The sheet's open due by age, in whole cents: everyone's age buckets added up (not trimmed). */
  protected readonly agedTotals = computed(() => {
    const totals: [number, number, number] = [0, 0, 0];
    for (const b of this.aged().values()) {
      totals[0] += b[0];
      totals[1] += b[1];
      totals[2] += b[2];
    }
    return totals;
  });
  /** The sheet's settled-total and open-total: everyone's figure added up, trimmed (see {@link trimmedSum}). */
  /** Each person's count of their claims whose status is OPEN, and of those whose status is SETTLED. */
  protected readonly openSettledCounts = computed(() => {
    const by = new Map<string, { open: number; settled: number }>();
    for (const [personId, claims] of this.claimsByPerson()) {
      by.set(personId, {
        open: claims.filter((c) => c.status === 'OPEN').length,
        settled: claims.filter((c) => c.status === 'SETTLED').length,
      });
    }
    return by;
  });
  protected readonly settledOpenTotals = computed(() => {
    const figures = [...this.settledOpen().values()];
    return {
      settled: formatCents(trimmedSum(figures.map((f) => f.settled))),
      open: formatCents(trimmedSum(figures.map((f) => f.open))),
    };
  });
  /**
   * The signed-in user's person: the one whose name or alias is the user's name (as names are compared:
   * trimmed, case-insensitive); null when there is no such person.
   */
  private readonly me = computed(() => {
    const key = (n: string) => n.trim().toLowerCase();
    const user = key(this.session.user() ?? '');
    if (!user) return null;
    return this.people().find((p) => key(p.name) === user || (p.aliases ?? []).some((a) => key(a) === user)) ?? null;
  });
  /** How many REVIEW claims on the sheet are assigned to the signed-in user to review. */
  protected readonly myReviewsCount = computed(() => {
    const user = (this.session.user() ?? '').trim();
    return this.claims().filter((c) => c.status === 'REVIEW' && (c.reviewAssigned ?? '') === user && user !== '').length;
  });
  private readonly crews = inject(CrewsService);
  /**
   * The signed-in user's crew total: the due-totals of the crews their person leads, added up;
   * empty when the user's person leads no crew (or there is no such person).
   */
  protected readonly myCrewDueTotal = computed(() => {
    const me = this.me();
    if (!me) return '';
    const led = this.crews.crews().filter((c) => c.lead.personId === me.id);
    if (led.length === 0) return '';
    return formatCents(led.reduce((sum, c) => sum + toCents(crewDueTotal(c, this.due())), 0));
  });
  /**
   * The signed-in user's own figures: the due-total and overdue-total of the person whose name or alias is the
   * user's name (as names are compared: trimmed, case-insensitive); null when there is no such person.
   */
  protected readonly myFigures = computed(() => {
    const me = this.me();
    if (!me) return null;
    return {
      due: this.due().get(me.id) ?? 'n/a',
      overdue: formatCents(this.overdue().get(me.id)?.cents ?? 0),
    };
  });
  /** The sheet's overdue count (everyone's added up) and overdue-total (trimmed, see {@link trimmedSum}). */
  protected readonly overdueTotals = computed(() => {
    let count = 0;
    const figures: number[] = [];
    for (const o of this.overdue().values()) {
      count += o.count;
      figures.push(o.cents);
    }
    return { count, total: formatCents(trimmedSum(figures)) };
  });
  /**
   * Whether the signed-in user is a steward on the loaded sheet (as it stood on the as-of date while one is set): the
   * role assigned to them, or a delegation of the steward role to them covering the sheet's today — the store's rule.
   */
  protected readonly isSteward = computed(() => {
    const user = this.session.user();
    const today = this.sheets.current()?.realToday ?? '';
    if (!user) return false;
    if (this.settings.roles().some((r) => r.name === user && r.role === 'steward')) return true;
    return !!today && this.settings.delegations().some((d) => d.user === user && d.from <= today && today <= d.to);
  });
  /**
   * The steward's dashboard over the sheet and all its descendants: how many claims are PENDING, how many are in
   * REVIEW, and how many of the claims that count are overdue; null (the cells empty) for a user who is not a steward.
   * A sheet with no children (or before its descendants' figures are read) counts its own.
   */
  protected readonly dashboard = computed(() => {
    if (!this.isSteward()) return null;
    const below = this.descendantFigures();
    // While the sheet is shown as of a date, its own counts come from the store as it stood then, like the rest of the tree.
    if (this.asOf.date() !== null && below !== null) {
      return {
        pending: (below.ownStatusCounts?.['PENDING'] ?? 0) + (below.statusCounts?.['PENDING'] ?? 0),
        review: (below.ownStatusCounts?.['REVIEW'] ?? 0) + (below.statusCounts?.['REVIEW'] ?? 0),
        overdue: (below.ownOverdueCount ?? 0) + (below.overdueCount ?? 0),
      };
    }
    const claims = this.claims();
    return {
      pending: claims.filter((c) => c.status === 'PENDING').length + (below?.statusCounts?.['PENDING'] ?? 0),
      review: claims.filter((c) => c.status === 'REVIEW').length + (below?.statusCounts?.['REVIEW'] ?? 0),
      overdue: this.overdueTotals().count + (below?.overdueCount ?? 0),
    };
  });
  /** The figures of the sheets below this one, added up, as the store last gave them (null: none read yet). */
  protected readonly descendantFigures = signal<DescendantFigures | null>(null);
  private readonly asOf = inject(AsOf);
  private readonly reads = inject(StoreReads);
  /**
   * The consolidated figures over this sheet and all its descendants: the people (people whose names or
   * aliases match, as names are compared, counted once), and the due-total, overdue-total, settled-total, open-total
   * and cut total trimmed once over
   * every person of the tree. A sheet with no children shows its own.
   */
  protected readonly consolidated = computed(() => {
    const below = this.descendantFigures();
    // While the sheet is shown as of a date, every sheet of the tree (its own too) is read by the store as it stood then.
    const live = this.asOf.date() !== null && below !== null;
    // Every person of the tree: the sheet's own (as it stands now, or as of the date) and the descendants'.
    let persons: TreePerson[];
    if (live) {
      persons = (below.ownPersons ?? []).map(toTreePerson);
    } else {
      const due = this.dueCentsByPerson();
      const overdue = this.overdue();
      const settledOpen = this.settledOpen();
      const cuts = this.cutTotals();
      persons = this.people().map((p) => ({
        names: [p.name, ...(p.aliases ?? [])],
        due: due.get(p.id) ?? null,
        overdue: overdue.get(p.id)?.cents ?? 0,
        settled: settledOpen.get(p.id)?.settled ?? 0,
        open: settledOpen.get(p.id)?.open ?? 0,
        cut: cuts.get(p.id) ?? 0,
      }));
    }
    persons = persons.concat((below?.persons ?? []).map(toTreePerson));
    const ownGrades = new Map(this.gradeSummary().map((g) => [g.grade as string, toCents(g.due)]));
    const ownStatuses = new Map(this.statusSummary().map((s) => [s.status as string, s.count]));
    const grades = this.grades().map((grade) => {
      const own = live ? toCents(below.ownGradeDueTotals?.[grade] ?? '0.00') : (ownGrades.get(grade) ?? 0);
      return { grade, due: formatCents(own + toCents(below?.gradeDueTotals?.[grade] ?? '0.00')) };
    });
    const statuses = SUMMARY_STATUSES.map((status) => {
      const own = live ? (below.ownStatusCounts?.[status] ?? 0) : (ownStatuses.get(status) ?? 0);
      return { status, count: own + (below?.statusCounts?.[status] ?? 0) };
    });
    return {
      grades,
      statuses,
      people: countDistinctPeople(persons.map((p) => p.names)),
      // trimmed once over every person of the tree
      dueTotal: formatCents(trimmedSum(persons.flatMap((p) => (p.due === null ? [] : [p.due])))),
      overdueTotal: formatCents(trimmedSum(persons.map((p) => p.overdue))),
      settledTotal: formatCents(trimmedSum(persons.map((p) => p.settled))),
      openTotal: formatCents(trimmedSum(persons.map((p) => p.open))),
      cutTotal: formatCents(trimmedSum(persons.map((p) => p.cut))),
    };
  });
  protected readonly formatCents = formatCents;

  /** The people as CSV: every person in list order, retired included, with today's grade,
   *  their retired-from date (or nothing) and their due-total as shown. */
  protected peopleCsv(): string {
    const due = this.due();
    const lines = ['name,grade,retired-from,due-total'];
    for (const p of this.people()) {
      lines.push([p.name, this.gradeToday(p), p.retiredFrom, due.get(p.id) ?? 'n/a'].map(csvField).join(','));
    }
    return lines.map((l) => l + '\n').join('');
  }

  /**
   * The claims as CSV: people in list order (retired ones included, shown or not), each person's
   * claims oldest first, with the figures as their rows show them.
   */
  protected claimsCsv(): string {
    const byPerson = this.claimsByPerson();
    const rates = this.ratesOn();
    const floor = this.settings.floorCentsOn();
    const late = this.late();
    const periods = this.periods.periods();
    const lines = ['person,number,date,amount,due,status,period'];
    for (const p of this.people()) {
      const on = rates.get(p.id) ?? this.noRates;
      for (const c of [...(byPerson.get(p.id) ?? [])].reverse()) {
        const cents = claimDueCents(c, on(c.date), floor, late);
        const period = periodOf(periods, c.dueBy || c.date)?.name ?? '';
        lines.push(
          [p.name, String(c.number ?? ''), c.date, c.amount, cents === null ? 'n/a' : formatCents(cents), c.status, period]
            .map(csvField)
            .join(','),
        );
      }
    }
    return lines.map((l) => l + '\n').join('');
  }

  /**
   * The person's statement as CSV: each claim of theirs their last statement bound, oldest first,
   * with the bound figure as the claim's row shows it.
   */
  protected statementCsv(p: Person): string {
    const on = this.ratesOn().get(p.id) ?? this.noRates;
    const floor = this.settings.floorCentsOn();
    const late = this.late();
    const lines = ['number,date,amount,figure,status'];
    for (const c of [...(this.claimsByPerson().get(p.id) ?? [])].reverse()) {
      if (!c.stated) continue;
      const cents = claimDueCents(c, on(c.date), floor, late);
      lines.push(
        [String(c.number ?? ''), c.date, c.amount, cents === null ? 'n/a' : formatCents(cents), c.status].map(csvField).join(','),
      );
    }
    return lines.map((l) => l + '\n').join('');
  }

  /** The person's row as CSV: a header line, then one line per cell with the value as the row shows it. */
  protected personCsv(p: Person): string {
    const cells: [string, string][] = [
      ['person-name', p.name + ' (' + this.gradeToday(p) + ')'],
      ['person-grade', String(this.gradeToday(p))],
      ['person-claimed', this.claimed().get(p.id) ?? '0.00'],
      ['person-due-total', this.due().get(p.id) ?? 'n/a'],
      ['person-statement-count', String(p.statementCount)],
      ['person-overdue-total', this.formatCents(this.overdue().get(p.id)?.cents ?? 0)],
      ['person-hold', p.held ? 'yes' : 'no'],
      ['person-retired', p.retired ? 'yes' : 'no'],
      ['person-aliases', this.aliasNames().get(p.id) ?? ''],
      ['person-score', String(this.score().get(p.id) ?? '0')],
    ];
    const lines = ['cell,value', ...cells.map(([k, v]) => [k, v].map(csvField).join(','))];
    return lines.map((l) => l + '\n').join('');
  }

  /** Download the person's row as a CSV file, once the screen's reads (as of its date) are in. */
  protected async exportPersonCsv(p: Person): Promise<void> {
    await this.reads.idle();
    this.download(this.personCsv(p), 'person-' + p.name + '.csv');
  }

  /** Download the person's statement as a CSV file, once the screen's reads (as of its date) are in. */
  protected async exportStatementCsv(p: Person): Promise<void> {
    await this.reads.idle();
    this.download(this.statementCsv(p), 'statement-' + p.name + '.csv');
  }

  /** Download the claims as a CSV file, once the screen's reads (as of its date) are in. */
  protected async exportClaimsCsv(): Promise<void> {
    await this.reads.idle();
    this.download(this.claimsCsv(), 'claims.csv');
  }

  /** Download the people as a CSV file, once the screen's reads (as of its date) are in. */
  protected async exportCsv(): Promise<void> {
    await this.reads.idle();
    this.download(this.peopleCsv(), 'people.csv');
  }

  /** The period figures as CSV: one line per person (in list order) and period (in the order added),
   *  with the due figure and carried figure as the person's row shows them. */
  protected periodsCsv(): string {
    const due = this.personPeriodDue();
    const carried = this.personPeriodCarried();
    const periods = this.periods.periods();
    const lines = ['person,period,figure,carried'];
    for (const p of this.people()) {
      for (const pd of periods) {
        lines.push(
          [p.name, pd.name, due.get(pd.name)?.get(p.id) ?? '0.00', carried.get(pd.name)?.get(p.id) ?? '0.00']
            .map(csvField)
            .join(','),
        );
      }
    }
    return lines.map((l) => l + '\n').join('');
  }

  /** Download the period figures as a CSV file, once the screen's reads (as of its date) are in. */
  protected async exportPeriodsCsv(): Promise<void> {
    await this.reads.idle();
    this.download(this.periodsCsv(), 'periods.csv');
  }

  private download(text: string, name: string): void {
    const blob = new Blob([text], { type: 'text/csv;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = name;
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }
  /**
   * Each person's due-total for each period, in whole cents, by period name then person id: the due
   * figures, as shown now, of their claims dated in it that count by the status they had at the end of
   * its last day (a claim without a figure adds nothing). A closed
   * (or soft-closed) period's figures are those fixed when it was closed (a person added since has none: 0).
   */
  private readonly personPeriodCents = computed(() => {
    const periods = this.periods.periods();
    const rates = this.rates.byGrade();
    const floor = this.settings.floorCentsOn();
    const late = this.late();
    const people = this.people();
    const personOf = new Map(people.map((p) => [p.id, p]));
    const out = new Map<string, Map<string, number>>();
    for (const period of periods) {
      const byPerson = new Map<string, number>(people.map((p) => [p.id, 0]));
      if (period.closed || period.soft) {
        for (const [id, total] of Object.entries(period.personTotals ?? {})) {
          if (byPerson.has(id)) byPerson.set(id, toCents(total));
        }
      }
      out.set(period.name, byPerson);
    }
    for (const c of this.claims()) {
      const period = periodOf(periods, c.dueBy || c.date);
      if (!period || period.closed || period.soft) continue;
      const person = personOf.get(c.personId);
      if (person === undefined) continue;
      // Open claims a hold covers, or of a person retired by today, leave the period's figures as they leave every live total.
      const today = this.sheets.current()?.today ?? '';
      if (!countsAsOf(c, period.to, (d) => this.leftOutLive(c.personId, d, today), today)) continue;
      const byPerson = out.get(period.name)!;
      const due = claimDueCents(c, rates.get(gradeOn(person, c.date)) ?? [], floor, late) ?? 0;
      byPerson.set(person.id, (byPerson.get(person.id) ?? 0) + due);
    }
    return out;
  });
  /**
   * Each person's carried figure for each period, with two decimals, by period name then person id: the
   * due figures, as shown now, of their claims that count and belong to a period ending before it starts,
   * still OPEN or PENDING by the status log at the end of its last day, plus any opening balance pasted for it
   * (0.00 when nothing is carried). A closed
   * (or soft-closed) period's figures are those fixed when it was closed (a person added since has none: 0.00).
   */
  protected readonly personPeriodCarried = computed(() => {
    const periods = this.periods.periods();
    const rates = this.rates.byGrade();
    const floor = this.settings.floorCentsOn();
    const late = this.late();
    const today = this.sheets.current()?.today ?? '';
    const personOf = this.personById();
    const claims = this.claims().map((c) => ({ c, period: periodOf(periods, c.dueBy || c.date) }));
    const out = new Map<string, Map<string, string>>();
    for (const period of periods) {
      if (period.closed || period.soft) {
        out.set(period.name, new Map(Object.entries(period.personCarried ?? {})));
        continue;
      }
      const byPerson = new Map<string, number>();
      for (const { c, period: own } of claims) {
        if (!own || own.to >= period.from) continue;
        const person = personOf.get(c.personId);
        if (person === undefined) continue;
        const status = statusAsOf(c, period.to);
        if (status !== 'OPEN' && status !== 'PENDING') continue;
        if (!countsAsOf(c, period.to, (d) => this.leftOutLive(c.personId, d, today), today)) continue;
        const due = claimDueCents(c, rates.get(gradeOn(person, c.date)) ?? [], floor, late) ?? 0;
        byPerson.set(person.id, (byPerson.get(person.id) ?? 0) + due);
      }
      for (const [id, amount] of Object.entries(period.personOpening ?? {})) {
        if (!personOf.has(id)) continue;
        byPerson.set(id, (byPerson.get(id) ?? 0) + toCents(amount));
      }
      out.set(period.name, new Map([...byPerson].map(([id, cents]) => [id, formatCents(cents)])));
    }
    return out;
  });
  /** Each person's due-total for each period, with two decimals, by period name then person id. */
  protected readonly personPeriodDue = computed(() => {
    const out = new Map<string, Map<string, string>>();
    for (const [name, byPerson] of this.personPeriodCents()) {
      out.set(name, new Map([...byPerson].map(([id, cents]) => [id, formatCents(cents)])));
    }
    return out;
  });
  /** Each period's claim count, by name: the claims whose due-by (else date) falls in it, VOID and DELETED left out. */
  protected readonly periodClaimCounts = computed(() => {
    const periods = this.periods.periods();
    const out = new Map<string, number>(periods.map((p) => [p.name, 0]));
    for (const c of this.claims()) {
      if (c.status === 'VOID' || c.status === 'DELETED') continue;
      const period = periodOf(periods, c.dueBy || c.date);
      if (period) out.set(period.name, (out.get(period.name) ?? 0) + 1);
    }
    return out;
  });
  /** Each period's due-total, with two decimals: the sum of the people's figures for it. */
  protected readonly periodDue = computed(() => {
    const out = new Map<string, string>();
    for (const [name, byPerson] of this.personPeriodCents()) {
      let total = 0;
      for (const cents of byPerson.values()) total += cents;
      out.set(name, formatCents(total));
    }
    return out;
  });
  /**
   * Per grade: how many people not retired are on it today, and their due-totals added up
   * (skipping n/a).
   */
  /**
   * The ids of the active people: those with an open (OPEN or PENDING) claim that counts, dated
   * within the 30 days up to and including the sheet's today.
   */
  protected readonly active = computed(() => {
    const today = this.sheets.current()?.today ?? '';
    const out = new Set<string>();
    if (!today) return out;
    const from = shiftDays(today, -29);
    for (const c of this.claims()) {
      if (!isOpen(c) || c.date < from || c.date > today) continue;
      if (countsLive(c, (d) => this.leftOutLive(c.personId, d, today), today)) out.add(c.personId);
    }
    return out;
  });
  protected readonly gradeSummary = computed(() => {
    const today = this.sheets.current()?.today ?? '';
    const due = this.dueCentsByPerson();
    const active = this.active();
    return this.grades().map((grade) => {
      let count = 0;
      let cents = 0;
      let activeCount = 0;
      for (const p of this.people()) {
        if (p.retired || gradeOn(p, today) !== grade) continue;
        count++;
        cents += due.get(p.id) ?? 0;
        if (active.has(p.id)) activeCount++;
      }
      return { grade, count, due: formatCents(cents), active: activeCount };
    });
  });
  /**
   * Per period: its due-total, as the periods list shows it (the sum of the people's figures for it),
   * and its change from the period before it by from-date (blank for the earliest).
   */
  protected readonly periodSummary = computed(() => {
    const due = this.periodDue();
    const periods = this.periods.periods();
    const byStart = [...periods].sort((a, b) => (a.from < b.from ? -1 : a.from > b.from ? 1 : 0));
    const change = new Map<string, string>();
    byStart.forEach((p, i) => {
      if (i === 0) return change.set(p.name, '');
      const prev = byStart[i - 1];
      return change.set(p.name, formatCents(toCents(due.get(p.name) ?? '0.00') - toCents(due.get(prev.name) ?? '0.00')));
    });
    return periods.map((p) => ({
      name: p.name,
      due: due.get(p.name) ?? '0.00',
      change: change.get(p.name) ?? '',
    }));
  });
  /**
   * The classic summary per period: its due-total counting each claim dated in it (by due-by, else date) by its
   * status now (OPEN, PENDING and SETTLED count, as in every live total); a closed (or soft-closed) period shows
   * the figure fixed when it was closed.
   */
  protected readonly classicPeriodSummary = computed(() => {
    const periods = this.periods.periods();
    const rates = this.rates.byGrade();
    const floor = this.settings.floorCentsOn();
    const late = this.late();
    const today = this.sheets.current()?.today ?? '';
    const personOf = this.personById();
    const live = new Map<string, number>(periods.map((p) => [p.name, 0]));
    for (const c of this.claims()) {
      const period = periodOf(periods, c.dueBy || c.date);
      if (!period || period.closed || period.soft) continue;
      const person = personOf.get(c.personId);
      if (person === undefined) continue;
      if (!countsLive(c, (d) => leftOutLive(person, d, today), today)) continue;
      const due = claimDueCents(c, rates.get(gradeOn(person, c.date)) ?? [], floor, late) ?? 0;
      live.set(period.name, (live.get(period.name) ?? 0) + due);
    }
    return periods.map((p) => {
      if (p.closed || p.soft) {
        const fixed = p.closedTotal != null
          ? toCents(p.closedTotal)
          : Object.values(p.personTotals ?? {}).reduce((a, t) => a + toCents(t), 0);
        return { name: p.name, due: formatCents(fixed) };
      }
      return { name: p.name, due: formatCents(live.get(p.name) ?? 0) };
    });
  });
  /** The classic sheet due-total: everyone's due-total added up, skipping n/a, with no trimming. */
  protected readonly classicDueTotal = computed(() =>
    formatCents([...this.dueCentsByPerson().values()].reduce((a, b) => a + b, 0)),
  );
  /** Per status: how many claims on the sheet have it. */
  protected readonly statusSummary = computed(() => {
    const by = new Map<string, number>(SUMMARY_STATUSES.map((s) => [s, 0]));
    // A DELETED claim counts nowhere, so it has no count of its own either.
    for (const c of this.claims()) if (c.status !== 'DELETED') by.set(c.status, (by.get(c.status) ?? 0) + 1);
    return [...by].map(([status, count]) => ({ status, count }));
  });
  /** How many REVIEW claims are review-late on the sheet's today. */
  protected readonly reviewLateCount = computed(() => {
    const today = this.sheets.current()?.today ?? '';
    const sla = this.settings.settings()?.reviewSla ?? '';
    return this.claims().filter((c) => isReviewLate(c, today, sla)).length;
  });
  /** How many PENDING claims are pending-late on the sheet's today. */
  protected readonly pendingLateCount = computed(() => {
    const today = this.sheets.current()?.today ?? '';
    const sla = this.settings.settings()?.pendingSla ?? '';
    return this.claims().filter((c) => isPendingLate(c, today, sla)).length;
  });
  /** Per reason on the sheet's void reasons: how many VOID claims were voided with it. */
  protected readonly voidReasonSummary = computed(() => {
    const by = new Map<string, number>(this.settings.voidReasons().map((r) => [r, 0]));
    for (const c of this.claims()) {
      const r = c.voidReason ?? '';
      if (c.status === 'VOID' && by.has(r)) by.set(r, (by.get(r) ?? 0) + 1);
    }
    return [...by].map(([reason, count]) => ({ reason, count }));
  });
  protected readonly name = signal('');
  protected readonly grade = signal<Grade>('A');
  /** The date the form's grade is in force from; blank: the sheet's today. */
  protected readonly gradeFrom = signal('');
  /** The form's own terms for the person in days; blank: none. */
  protected readonly terms = signal('');
  /** The date the form's terms are in force from; blank: from the beginning of time. */
  protected readonly termsFrom = signal('');
  /** The form's contact for the person; blank: none. */
  protected readonly contact = signal('');
  /** The form's tags for the person, comma separated; blank: none. */
  protected readonly personTags = signal('');
  protected readonly editingId = signal<string | null>(null);
  /** The version of the person the editor loaded. */
  private editingVersion = 0;
  /** A submit is waiting for the store: a second one is ignored, so one record is stored. */
  private submitting = false;
  protected readonly error = signal<string | null>(null);
  protected readonly listError = signal<string | null>(null);
  protected readonly quickName = signal('');
  protected readonly quickAmount = signal('');
  protected readonly quickError = signal<string | null>(null);
  /** A quick-add is waiting for the store: a second one is ignored. */
  private quickBusy = false;
  protected readonly pasteText = signal('');
  /** How many lines the last paste put through; null while a paste runs or before one. */
  protected readonly pasteAdded = signal<number | null>(null);
  protected readonly pasteError = signal<string | null>(null);
  protected readonly pasteBusy = signal(false);
  /** How many claims the last generate of the plans made; null while one runs or before one. */
  protected readonly planGenerated = signal<number | null>(null);
  protected readonly planGenerateError = signal<string | null>(null);
  protected readonly planGenerateBusy = signal(false);
  protected readonly importText = signal('');
  /** How many people the last import added; null while an import runs or before one. */
  protected readonly importAdded = signal<number | null>(null);
  protected readonly importUpdated = signal<number>(0);
  protected readonly importError = signal<string | null>(null);
  protected readonly importBusy = signal(false);
  /** The error of the last action taken on a person's row, shown on that row. */
  protected readonly rowError = signal<{ id: string; message: string } | null>(null);
  /** The person whose statement is being taken. */
  protected readonly statementBusy = signal<string | null>(null);

  /** The id of the sheet whose people are on screen. */
  private shownSheetId: string | null = null;

  constructor() {
    effect(() => {
      const sheet = this.sheets.current();
      // The same sheet re-read (its today changed): keep its lists on screen until the reload replaces them.
      const same = sheet !== null && sheet.id === this.shownSheetId;
      this.shownSheetId = sheet?.id ?? null;
      this.reset();
      if (!same) this.people.set([]);
      this.addedHere.set(new Set());
      this.watched.set(new Set());
      this.rowError.set(null);
      this.patronError.set(null);
      this.retireDates.set(new Map());
      this.inlineGrades.set(new Map());
      this.statementAsOfs.set(new Map());
      this.patronChoices.set(new Map());
      this.mergeChoices.set(new Map());
      this.transferInputs.set(new Map());
      this.aliasInputs.set(new Map());
      this.quickName.set('');
      this.quickAmount.set('');
      this.quickError.set(null);
      this.pasteText.set('');
      this.pasteAdded.set(null);
      this.pasteError.set(null);
      this.planGenerated.set(null);
      this.planGenerateError.set(null);
      if (!same) this.plans.clear();
      this.importText.set('');
      this.importAdded.set(null);
      this.importError.set(null);
      if (!same) this.claims.set([]);
      if (!same) this.tagsUsed.set([]);
      if (!same) this.descendantFigures.set(null);
      this.selectedClaims.set(new Set());
      this.bulkOpenResult.set(null);
      this.bulkOpenError.set(null);
      this.bulkSettleResult.set(null);
      this.bulkSettleError.set(null);
      this.bulkReassignTo.set('');
      this.bulkReassignResult.set(null);
      this.bulkReassignError.set(null);
      this.bulkRedateDate.set('');
      this.bulkRedateResult.set(null);
      this.bulkRedateError.set(null);
      this.bulkVoidReason.set('');
      this.bulkVoidResult.set(null);
      this.bulkVoidError.set(null);
      this.selectedPeople.set(new Set());
      this.bulkGradeValue.set('A');
      this.bulkGradeFrom.set('');
      this.bulkGraded.set(null);
      this.bulkGradeError.set(null);
      this.bulkRetireDate.set('');
      this.bulkRetired.set(null);
      this.bulkRetireError.set(null);
      this.bulkHoldFrom.set('');
      this.bulkHoldTo.set('');
      this.bulkHeld.set(null);
      this.bulkHoldError.set(null);
      if (sheet) void this.reload(sheet.id);
    });
    // a row's error replaces a bulk grade's: one person error shows at a time
    effect(() => {
      if (this.rowError() !== null) {
        this.bulkGradeError.set(null);
        this.bulkRetireError.set(null);
        this.bulkHoldError.set(null);
      }
    });
  }

  protected value(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected checked(event: Event): boolean {
    return (event.target as HTMLInputElement).checked;
  }

  protected setStatementAsOf(id: string, date: string): void {
    this.statementAsOfs.update((m) => new Map(m).set(id, date));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  protected setRetireDate(id: string, date: string): void {
    this.retireDates.update((m) => new Map(m).set(id, date));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** The grade chosen on each person's row, by id; a row without one shows the grade in force today. */
  protected readonly inlineGrades = signal<Map<string, Grade>>(new Map());
  /** The person whose row grade is being saved. */
  protected readonly inlineGradeBusy = signal<string | null>(null);

  protected setInlineGrade(id: string, grade: Grade): void {
    this.inlineGrades.update((m) => new Map(m).set(id, grade));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** Save the grade chosen on the row from the sheet's today, as the person form would. */
  protected async saveInlineGrade(p: Person): Promise<void> {
    if (this.inlineGradeBusy() !== null) return;
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    const grade = this.inlineGrades().get(p.id) ?? this.gradeToday(p);
    const fields = { name: p.name, grade, gradeFrom: '', terms: p.terms ?? '', contact: p.contact ?? '', tags: p.tags ?? '' };
    this.inlineGradeBusy.set(p.id);
    try {
      const saved = await this.service.update(sheet.id, p.id, user, fields, p.version);
      if (this.sheets.current()?.id !== sheet.id) return;
      this.people.update((list) => list.map((x) => (x.id === saved.id ? saved : x)));
      this.inlineGrades.update((m) => {
        const next = new Map(m);
        next.delete(p.id);
        return next;
      });
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: p.id, message: msg ?? 'The grade could not be saved.' });
    } finally {
      this.inlineGradeBusy.set(null);
    }
  }

  /** The person being moved up or down the list. */
  protected readonly moveBusy = signal<string | null>(null);

  /** Swap the person with the one above or below them; the list is re-read in its new order. */
  protected async move(p: Person, direction: 'up' | 'down'): Promise<void> {
    if (this.moveBusy() !== null) return;
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    this.moveBusy.set(p.id);
    try {
      await this.service.move(sheet.id, p.id, user, direction);
      if (this.sheets.current()?.id !== sheet.id) return;
      await this.reload(sheet.id);
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: p.id, message: msg ?? 'The person could not be moved.' });
    } finally {
      this.moveBusy.set(null);
    }
  }

  /** Retire the person from the date typed on their row (blank: the sheet's today). */
  protected async retire(p: Person): Promise<void> {
    if (this.retireBusy() !== null) return;
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    this.retireBusy.set(p.id);
    try {
      const saved = await this.service.retire(sheet.id, p.id, user, (this.retireDates().get(p.id) ?? '').trim());
      if (this.sheets.current()?.id !== sheet.id) return;
      this.people.update((list) => list.map((x) => (x.id === saved.id ? saved : x)));
      this.retireDates.update((m) => {
        const next = new Map(m);
        next.delete(p.id);
        return next;
      });
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: p.id, message: msg ?? 'The person could not be retired.' });
    } finally {
      this.retireBusy.set(null);
    }
  }

  /** Unretire the person on the sheet's today; anyone not retired is refused with an error on the row. */
  protected async unretire(p: Person): Promise<void> {
    if (this.retireBusy() !== null) return;
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    this.retireBusy.set(p.id);
    try {
      const saved = await this.service.unretire(sheet.id, p.id, user);
      if (this.sheets.current()?.id !== sheet.id) return;
      this.people.update((list) => list.map((x) => (x.id === saved.id ? saved : x)));
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: p.id, message: msg ?? 'The person could not be unretired.' });
    } finally {
      this.retireBusy.set(null);
    }
  }

  protected setPatronChoice(id: string, patronId: string): void {
    this.patronChoices.update((m) => new Map(m).set(id, patronId));
    if (this.patronError()?.id === id) this.patronError.set(null);
  }

  /** Name the person chosen on the row as this person's patron. */
  protected async addPatron(p: Person): Promise<void> {
    if (this.patronBusy() !== null) return;
    this.patronError.set(null);
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.patronError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    const patronId = (this.patronChoices().get(p.id) ?? '').trim();
    if (!patronId) {
      this.patronError.set({ id: p.id, message: 'Choose a patron.' });
      return;
    }
    this.patronBusy.set(p.id);
    try {
      const saved = await this.service.addPatron(sheet.id, p.id, user, patronId);
      if (this.sheets.current()?.id !== sheet.id) return;
      this.people.update((list) => list.map((x) => (x.id === saved.id ? saved : x)));
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.patronError.set({ id: p.id, message: msg ?? 'The patron could not be added.' });
    } finally {
      this.patronBusy.set(null);
    }
  }

  protected setMergeChoice(id: string, intoId: string): void {
    this.mergeChoices.update((m) => new Map(m).set(id, intoId));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** Merge the person into the person chosen on their row; the sheet is re-read, as every total moves. */
  protected async merge(p: Person): Promise<void> {
    if (this.mergeBusy() !== null) return;
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    const intoId = (this.mergeChoices().get(p.id) ?? '').trim();
    if (!intoId) {
      this.rowError.set({ id: p.id, message: 'Choose the person to merge into.' });
      return;
    }
    this.mergeBusy.set(p.id);
    try {
      await this.service.merge(sheet.id, p.id, user, intoId);
      if (this.sheets.current()?.id !== sheet.id) return;
      this.mergeChoices.update((m) => {
        const next = new Map(m);
        next.delete(p.id);
        return next;
      });
      this.selectedPeople.update((set) => {
        const next = new Set(set);
        next.delete(p.id);
        return next;
      });
      await Promise.all([this.reload(sheet.id), this.pools.reload(sheet.id).catch(() => undefined)]);
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: p.id, message: msg ?? 'The person could not be merged.' });
    } finally {
      this.mergeBusy.set(null);
    }
  }

  /** Undo the last merge into the person: the merged person comes back; the sheet is re-read, as every total moves. */
  protected async mergeUndo(p: Person): Promise<void> {
    if (this.mergeBusy() !== null) return;
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    this.mergeBusy.set(p.id);
    try {
      await this.service.mergeUndo(sheet.id, p.id, user);
      if (this.sheets.current()?.id !== sheet.id) return;
      await Promise.all([this.reload(sheet.id), this.pools.reload(sheet.id).catch(() => undefined)]);
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: p.id, message: msg ?? 'The merge could not be undone.' });
    } finally {
      this.mergeBusy.set(null);
    }
  }

  protected setTransferInput(id: string, toSheetId: string): void {
    this.transferInputs.update((m) => new Map(m).set(id, toSheetId));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** Transfer the person to the sheet entered on their row; this sheet is re-read, as they leave it entirely. */
  protected async transfer(p: Person): Promise<void> {
    if (this.transferBusy() !== null) return;
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    const toSheetId = (this.transferInputs().get(p.id) ?? '').trim();
    if (!toSheetId) {
      this.rowError.set({ id: p.id, message: 'Enter the id of the sheet to transfer to.' });
      return;
    }
    this.transferBusy.set(p.id);
    try {
      await this.service.transfer(sheet.id, p.id, user, toSheetId);
      if (this.sheets.current()?.id !== sheet.id) return;
      this.transferInputs.update((m) => {
        const next = new Map(m);
        next.delete(p.id);
        return next;
      });
      this.selectedPeople.update((set) => {
        const next = new Set(set);
        next.delete(p.id);
        return next;
      });
      await Promise.all([this.reload(sheet.id), this.pools.reload(sheet.id).catch(() => undefined)]);
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: p.id, message: msg ?? 'The person could not be transferred.' });
    } finally {
      this.transferBusy.set(null);
    }
  }

  /** Undo the transfer that brought the person here: they go back to the sheet they came from; this sheet is re-read. */
  protected async transferUndo(p: Person): Promise<void> {
    if (this.transferBusy() !== null) return;
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    this.transferBusy.set(p.id);
    try {
      await this.service.transferUndo(sheet.id, p.id, user);
      if (this.sheets.current()?.id !== sheet.id) return;
      this.transferInputs.update((m) => {
        const next = new Map(m);
        next.delete(p.id);
        return next;
      });
      this.selectedPeople.update((set) => {
        const next = new Set(set);
        next.delete(p.id);
        return next;
      });
      await Promise.all([this.reload(sheet.id), this.pools.reload(sheet.id).catch(() => undefined)]);
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: p.id, message: msg ?? 'The transfer could not be undone.' });
    } finally {
      this.transferBusy.set(null);
    }
  }

  protected setAliasInput(id: string, alias: string): void {
    this.aliasInputs.update((m) => new Map(m).set(id, alias));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** Give the person the alias typed on their row. */
  protected async addAlias(p: Person): Promise<void> {
    if (this.aliasBusy() !== null) return;
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    const alias = (this.aliasInputs().get(p.id) ?? '').trim();
    if (!alias) {
      this.rowError.set({ id: p.id, message: 'An alias is required.' });
      return;
    }
    this.aliasBusy.set(p.id);
    try {
      const saved = await this.service.addAlias(sheet.id, p.id, user, alias);
      if (this.sheets.current()?.id !== sheet.id) return;
      this.people.update((list) => list.map((x) => (x.id === saved.id ? saved : x)));
      this.aliasInputs.update((m) => {
        const next = new Map(m);
        next.delete(p.id);
        return next;
      });
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: p.id, message: msg ?? 'The alias could not be added.' });
    } finally {
      this.aliasBusy.set(null);
    }
  }

  protected setHoldDate(field: WritableSignal<ReadonlyMap<string, string>>, id: string, date: string): void {
    field.update((m) => new Map(m).set(id, date));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** Put the person on hold from the typed from-date (blank: the sheet's today) to the typed to-date (blank: no end). */
  protected async hold(p: Person): Promise<void> {
    if (this.holdBusy() !== null) return;
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    const from = (this.holdFroms().get(p.id) ?? '').trim();
    const to = (this.holdTos().get(p.id) ?? '').trim();
    this.holdBusy.set(p.id);
    try {
      const saved = await this.service.hold(sheet.id, p.id, user, from, to);
      if (this.sheets.current()?.id !== sheet.id) return;
      this.people.update((list) => list.map((x) => (x.id === saved.id ? saved : x)));
      for (const field of [this.holdFroms, this.holdTos]) {
        field.update((m) => {
          const next = new Map(m);
          next.delete(p.id);
          return next;
        });
      }
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: p.id, message: msg ?? 'The person could not be put on hold.' });
    } finally {
      this.holdBusy.set(null);
    }
  }

  /** Flag the person (a steward only) with the typed reason until the typed date. */
  protected async flag(p: Person): Promise<void> {
    if (this.flagBusy() !== null) return;
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    const reason = (this.flagReasons().get(p.id) ?? '').trim();
    const until = (this.flagUntils().get(p.id) ?? '').trim();
    this.flagBusy.set(p.id);
    try {
      const saved = await this.service.flag(sheet.id, p.id, user, reason, until);
      if (this.sheets.current()?.id !== sheet.id) return;
      this.people.update((list) => list.map((x) => (x.id === saved.id ? saved : x)));
      for (const field of [this.flagReasons, this.flagUntils]) {
        field.update((m) => {
          const next = new Map(m);
          next.delete(p.id);
          return next;
        });
      }
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: p.id, message: msg ?? 'The person could not be flagged.' });
    } finally {
      this.flagBusy.set(null);
    }
  }

  /** Name the typed user as the person's approver (blank: none). */
  protected async setApprover(p: Person): Promise<void> {
    if (this.approverBusy() !== null) return;
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    const approver = (this.approverInputs().get(p.id) ?? '').trim();
    this.approverBusy.set(p.id);
    try {
      const saved = await this.service.setApprover(sheet.id, p.id, user, approver);
      if (this.sheets.current()?.id !== sheet.id) return;
      this.people.update((list) => list.map((x) => (x.id === saved.id ? saved : x)));
      this.approverInputs.update((m) => {
        const next = new Map(m);
        next.delete(p.id);
        return next;
      });
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: p.id, message: msg ?? 'The approver could not be set.' });
    } finally {
      this.approverBusy.set(null);
    }
  }

  /** Start or stop watching the person as the signed-in user. */
  protected async toggleWatch(p: Person): Promise<void> {
    if (this.watchBusy() !== null) return;
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    this.watchBusy.set(p.id);
    try {
      const result = await this.service.watch(sheet.id, p.id, user, !this.watched().has(p.id));
      if (this.sheets.current()?.id !== sheet.id) return;
      this.watched.update((s) => {
        const next = new Set(s);
        if (result.watched) next.add(result.personId);
        else next.delete(result.personId);
        return next;
      });
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: p.id, message: msg ?? 'The watch could not be changed.' });
    } finally {
      this.watchBusy.set(null);
    }
  }

  protected asGrade(event: Event): Grade {
    const v = (event.target as HTMLSelectElement).value;
    return this.grades().includes(v) ? v : 'A';
  }

  private async reload(sheetId: string): Promise<void> {
    const seq = ++this.loadSeq;
    this.listError.set(null);
    void this.reloadDescendants(sheetId, seq);
    try {
      const user = this.session.user();
      const [list, claims, watched, tags] = await Promise.all([
        this.service.list(sheetId),
        this.claimsService.list(sheetId),
        user ? this.service.watched(sheetId, user) : Promise.resolve([]),
        this.claimsService.tagsUsed(sheetId),
        this.plans.reload(sheetId),
      ]);
      if (seq === this.loadSeq) {
        this.people.set(list);
        this.claims.set(claims);
        this.tagsUsed.set(tags);
        this.watched.set(new Set(watched));
      }
    } catch {
      if (seq === this.loadSeq) this.listError.set('The people could not be loaded.');
    }
  }

  /** Re-read the figures of the sheets below this one. */
  private async reloadDescendants(sheetId: string, seq: number): Promise<void> {
    try {
      const figures = await this.service.descendantFigures(sheetId);
      if (seq === this.loadSeq) this.descendantFigures.set(figures);
    } catch {
      if (seq === this.loadSeq) this.descendantFigures.set(null);
    }
  }

  /** The ids of the claims ticked for a bulk action. */
  protected readonly selectedClaims = signal<ReadonlySet<string>>(new Set());
  protected readonly bulkOpenBusy = signal(false);
  protected readonly bulkOpenResult = signal<{ opened: number; refused: number } | null>(null);
  protected readonly bulkOpenError = signal<string | null>(null);
  protected readonly bulkSettleBusy = signal(false);
  protected readonly bulkSettleResult = signal<{ settled: number; refused: number } | null>(null);
  protected readonly bulkSettleError = signal<string | null>(null);
  protected readonly bulkReassignTo = signal('');
  protected readonly bulkReassignBusy = signal(false);
  protected readonly bulkReassignResult = signal<{ reassigned: number; refused: number } | null>(null);
  protected readonly bulkReassignError = signal<string | null>(null);
  /** The date the selected claims are re-dated to; blank: the sheet's today. */
  protected readonly bulkRedateDate = signal('');
  protected readonly bulkRedateBusy = signal(false);
  protected readonly bulkRedateResult = signal<{ redated: number; refused: number } | null>(null);
  protected readonly bulkRedateError = signal<string | null>(null);

  protected toggleClaim(id: string, checked: boolean): void {
    this.selectedClaims.update((s) => {
      const next = new Set(s);
      if (checked) next.add(id);
      else next.delete(id);
      return next;
    });
  }

  /** Open every selected claim that can be opened (numbered in list order), then show the claims as stored. */
  protected async bulkOpen(): Promise<void> {
    if (this.bulkOpenBusy()) return;
    this.bulkOpenResult.set(null);
    this.bulkOpenError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.bulkOpenError.set('Load a sheet first.');
      return;
    }
    const ids = [...this.selectedClaims()];
    if (ids.length === 0) {
      this.bulkOpenError.set('Select the claims to open first.');
      return;
    }
    this.bulkOpenBusy.set(true);
    try {
      const result = await this.claimsService.bulkOpen(sheet.id, user, ids);
      if (this.sheets.current()?.id !== sheet.id) return;
      this.selectedClaims.set(new Set());
      await this.reload(sheet.id);
      this.bulkOpenResult.set(result);
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.bulkOpenError.set(msg ?? 'The claims could not be opened.');
    } finally {
      this.bulkOpenBusy.set(false);
    }
  }

  /** Settle every selected claim that can be settled (in list order), then show the claims as stored. */
  protected async bulkSettle(): Promise<void> {
    if (this.bulkSettleBusy()) return;
    this.bulkSettleResult.set(null);
    this.bulkSettleError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.bulkSettleError.set('Load a sheet first.');
      return;
    }
    const ids = [...this.selectedClaims()];
    if (ids.length === 0) {
      this.bulkSettleError.set('Select the claims to settle first.');
      return;
    }
    this.bulkSettleBusy.set(true);
    try {
      const result = await this.claimsService.bulkSettle(sheet.id, user, ids);
      if (this.sheets.current()?.id !== sheet.id) return;
      this.sheets.setLastBatch(sheet.id, result.lastBatch);
      this.selectedClaims.set(new Set());
      await this.reload(sheet.id);
      this.bulkSettleResult.set({ settled: result.settled, refused: result.refused });
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.bulkSettleError.set(msg ?? 'The claims could not be settled.');
    } finally {
      this.bulkSettleBusy.set(false);
    }
  }

  /** Move every selected claim that can be moved to the chosen person (in list order), then show the claims as stored. */
  protected async bulkReassign(): Promise<void> {
    if (this.bulkReassignBusy()) return;
    this.bulkReassignResult.set(null);
    this.bulkReassignError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.bulkReassignError.set('Load a sheet first.');
      return;
    }
    const personId = this.bulkReassignTo();
    if (!personId) {
      this.bulkReassignError.set('Choose the person to move the claims to.');
      return;
    }
    const ids = [...this.selectedClaims()];
    if (ids.length === 0) {
      this.bulkReassignError.set('Select the claims to move first.');
      return;
    }
    this.bulkReassignBusy.set(true);
    try {
      const result = await this.claimsService.bulkReassign(sheet.id, user, personId, ids);
      if (this.sheets.current()?.id !== sheet.id) return;
      this.selectedClaims.set(new Set());
      await this.reload(sheet.id);
      this.bulkReassignResult.set(result);
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.bulkReassignError.set(msg ?? 'The claims could not be moved.');
    } finally {
      this.bulkReassignBusy.set(false);
    }
  }

  /** Re-date every selected claim that can be re-dated (in list order), then show the claims as stored. */
  protected async bulkRedate(): Promise<void> {
    if (this.bulkRedateBusy()) return;
    this.bulkRedateResult.set(null);
    this.bulkRedateError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.bulkRedateError.set('Load a sheet first.');
      return;
    }
    const ids = [...this.selectedClaims()];
    if (ids.length === 0) {
      this.bulkRedateError.set('Select the claims to re-date first.');
      return;
    }
    this.bulkRedateBusy.set(true);
    try {
      const result = await this.claimsService.bulkRedate(sheet.id, user, this.bulkRedateDate(), ids);
      if (this.sheets.current()?.id !== sheet.id) return;
      this.selectedClaims.set(new Set());
      await this.reload(sheet.id);
      this.bulkRedateResult.set(result);
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.bulkRedateError.set(msg ?? 'The claims could not be re-dated.');
    } finally {
      this.bulkRedateBusy.set(false);
    }
  }

  /** The sheet's void reasons, offered for a bulk void. */
  protected readonly voidReasonChoices = computed(() => this.settings.voidReasons());
  /** The reason chosen for the next bulk void; blank: none. */
  protected readonly bulkVoidReason = signal('');
  protected readonly bulkVoidBusy = signal(false);
  protected readonly bulkVoidResult = signal<{ voided: number; refused: number } | null>(null);
  protected readonly bulkVoidError = signal<string | null>(null);

  /** Void every selected claim that can be voided (in list order, as the row's void does), then show the claims as stored. */
  protected async bulkVoid(): Promise<void> {
    if (this.bulkVoidBusy()) return;
    this.bulkVoidResult.set(null);
    this.bulkVoidError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.bulkVoidError.set('Load a sheet first.');
      return;
    }
    const ids = [...this.selectedClaims()];
    if (ids.length === 0) {
      this.bulkVoidError.set('Select the claims to void first.');
      return;
    }
    this.bulkVoidBusy.set(true);
    try {
      const result = await this.claimsService.bulkVoid(sheet.id, user, this.bulkVoidReason(), ids);
      if (this.sheets.current()?.id !== sheet.id) return;
      this.selectedClaims.set(new Set());
      this.bulkVoidReason.set('');
      await this.reload(sheet.id);
      this.bulkVoidResult.set(result);
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.bulkVoidError.set(msg ?? 'The claims could not be voided.');
    } finally {
      this.bulkVoidBusy.set(false);
    }
  }

  /** The ids of the people ticked for a bulk grade. */
  protected readonly selectedPeople = signal<ReadonlySet<string>>(new Set());
  protected readonly bulkGradeValue = signal<Grade>('A');
  /** The date the bulk grade is in force from; blank: the sheet's today. */
  protected readonly bulkGradeFrom = signal('');
  protected readonly bulkGradeBusy = signal(false);
  /** How many people the last bulk grade changed; null while one runs or before one. */
  protected readonly bulkGraded = signal<number | null>(null);
  protected readonly bulkGradeError = signal<string | null>(null);

  protected togglePerson(id: string, checked: boolean): void {
    this.selectedPeople.update((s) => {
      const next = new Set(s);
      if (checked) next.add(id);
      else next.delete(id);
      return next;
    });
    this.bulkGradeError.set(null);
    this.bulkRetireError.set(null);
    this.bulkHoldError.set(null);
  }

  /** Give every selected person the grade from the from-date (in list order), then show the people as stored. */
  protected async bulkGrade(event: Event): Promise<void> {
    event.preventDefault();
    if (this.bulkGradeBusy()) return;
    this.bulkGraded.set(null);
    this.bulkGradeError.set(null);
    this.bulkRetireError.set(null);
    this.bulkHoldError.set(null);
    this.rowError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.bulkGradeError.set('Load a sheet first.');
      return;
    }
    const ids = this.people().filter((p) => this.selectedPeople().has(p.id)).map((p) => p.id);
    if (ids.length === 0) {
      this.bulkGradeError.set('Select the people to grade first.');
      return;
    }
    this.bulkGradeBusy.set(true);
    try {
      const result = await this.service.bulkGrade(sheet.id, user, ids, this.bulkGradeValue(), this.bulkGradeFrom().trim());
      if (this.sheets.current()?.id !== sheet.id) return;
      this.selectedPeople.set(new Set());
      this.bulkGradeFrom.set('');
      await this.reload(sheet.id);
      this.bulkGraded.set(result.changed);
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.bulkGradeError.set(msg ?? 'The people could not be graded.');
    } finally {
      this.bulkGradeBusy.set(false);
    }
  }

  /** The date the bulk retire takes effect from; blank: the sheet's today. */
  protected readonly snapshotFrom = signal('');
  protected readonly snapshotTo = signal('');
  /** The last comparison of two snapshot dates: per person in list order, "<name> <then> <now>", trimmed. */
  protected readonly snapshotLines = signal<string[]>([]);

  /**
   * Compare two snapshot dates: `then` is the person's due-total in the snapshot written when today was changed
   * away from the from-date ('' when there is none), `now` likewise for the to-date, or their due-total now
   * when the to-date is blank. The latest snapshot for a day is the one used.
   */
  protected compareSnapshots(): void {
    const from = this.snapshotFrom().trim();
    const to = this.snapshotTo().trim();
    const due = this.due();
    const on = (p: Person, day: string): string => {
      if (day === '') return '';
      let found = '';
      for (const line of p.snapshots) {
        const i = line.indexOf(' ');
        if (i > 0 && line.slice(0, i) === day) found = line.slice(i + 1).trim();
      }
      return found;
    };
    this.snapshotLines.set(
      this.sortedVisiblePeople().map((p) => {
        const then = on(p, from);
        const now = to === '' ? (due.get(p.id) ?? 'n/a') : on(p, to);
        return `${p.name} ${then} ${now}`.trim();
      }),
    );
  }

  /** The id of the sheet to compare this one with. */
  protected readonly compareSheetId = signal('');
  /** The last comparison with another sheet: per grade, "<grade> <this sheet's due-total> <the other's>". */
  protected readonly compareLines = signal<string[]>([]);
  private compareSeq = 0;

  /**
   * Compare this sheet with another, grade by grade: this sheet's summary due-total for the grade and the other's
   * (0.00 for a grade it has no one on); a sheet that does not exist gives no lines.
   */
  protected async compareSheet(): Promise<void> {
    const seq = ++this.compareSeq;
    this.compareLines.set([]);
    const other = this.compareSheetId().trim();
    if (other === '') return;
    try {
      const figures = await this.service.gradeDueTotals(other);
      if (seq !== this.compareSeq) return;
      if (!figures.exists) return;
      this.compareLines.set(
        this.gradeSummary().map((g) => `${g.grade} ${g.due} ${figures.gradeDueTotals[g.grade] ?? '0.00'}`),
      );
    } catch {
      if (seq === this.compareSeq) this.compareLines.set([]);
    }
  }

  protected readonly bulkRetireDate = signal('');
  protected readonly bulkRetireBusy = signal(false);
  /** How many people the last bulk retire retired; null while one runs or before one. */
  protected readonly bulkRetired = signal<number | null>(null);
  protected readonly bulkRetireError = signal<string | null>(null);

  /** Retire every selected person from the date (in list order), then show the people as stored. */
  protected async bulkRetire(event: Event): Promise<void> {
    event.preventDefault();
    if (this.bulkRetireBusy()) return;
    this.bulkRetired.set(null);
    this.bulkRetireError.set(null);
    this.bulkGradeError.set(null);
    this.bulkHoldError.set(null);
    this.rowError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.bulkRetireError.set('Load a sheet first.');
      return;
    }
    const ids = this.people().filter((p) => this.selectedPeople().has(p.id)).map((p) => p.id);
    if (ids.length === 0) {
      this.bulkRetireError.set('Select the people to retire first.');
      return;
    }
    this.bulkRetireBusy.set(true);
    try {
      const result = await this.service.bulkRetire(sheet.id, user, ids, this.bulkRetireDate().trim());
      if (this.sheets.current()?.id !== sheet.id) return;
      this.selectedPeople.set(new Set());
      this.bulkRetireDate.set('');
      await this.reload(sheet.id);
      this.bulkRetired.set(result.retired);
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.bulkRetireError.set(msg ?? 'The people could not be retired.');
    } finally {
      this.bulkRetireBusy.set(false);
    }
  }

  protected readonly bulkHoldFrom = signal('');
  protected readonly bulkHoldTo = signal('');
  protected readonly bulkHoldBusy = signal(false);
  /** How many people the last bulk hold held; null while one runs or before one. */
  protected readonly bulkHeld = signal<number | null>(null);
  protected readonly bulkHoldError = signal<string | null>(null);

  /** Hold every selected person over the dates (in list order) as the row's hold does, then show the people as stored. */
  protected async bulkHold(event: Event): Promise<void> {
    event.preventDefault();
    if (this.bulkHoldBusy()) return;
    this.bulkHeld.set(null);
    this.bulkHoldError.set(null);
    this.bulkGradeError.set(null);
    this.bulkRetireError.set(null);
    this.rowError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.bulkHoldError.set('Load a sheet first.');
      return;
    }
    const ids = this.people().filter((p) => this.selectedPeople().has(p.id)).map((p) => p.id);
    if (ids.length === 0) {
      this.bulkHoldError.set('Select the people to hold first.');
      return;
    }
    this.bulkHoldBusy.set(true);
    try {
      const result = await this.service.bulkHold(sheet.id, user, ids, this.bulkHoldFrom().trim(), this.bulkHoldTo().trim());
      if (this.sheets.current()?.id !== sheet.id) return;
      this.selectedPeople.set(new Set());
      this.bulkHoldFrom.set('');
      this.bulkHoldTo.set('');
      await this.reload(sheet.id);
      this.bulkHeld.set(result.held);
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.bulkHoldError.set(msg ?? 'The people could not be held.');
    } finally {
      this.bulkHoldBusy.set(false);
    }
  }

  protected claimSaved(claim: Claim): void {
    this.claims.update((list) =>
      list.some((c) => c.id === claim.id)
        ? list.map((c) => (c.id === claim.id ? claim : c))
        : [claim, ...list],
    );
  }

  /** A plan's amount changed: re-read the claims, its drafts having taken the new amount. */
  protected async planAmountChanged(): Promise<void> {
    const sheet = this.sheets.current();
    if (!sheet) return;
    const seq = this.loadSeq;
    try {
      const claims = await this.claimsService.list(sheet.id);
      if (seq === this.loadSeq && this.sheets.current()?.id === sheet.id) this.claims.set(claims);
    } catch {
      // The claims show as they were until the sheet is next loaded.
    }
  }

  /** A claim moved to another person: listed first, as that person's newest claim. */
  protected claimMoved(claim: Claim): void {
    this.claims.update((list) => [claim, ...list.filter((c) => c.id !== claim.id)]);
  }

  /** Take the person's statement, then show the person and their claims as the store now has them. */
  protected async statement(p: Person): Promise<void> {
    const asOf = (this.statementAsOfs().get(p.id) ?? '').trim();
    await this.runStatement(p, (sheetId, user) => this.service.statement(sheetId, p.id, user, asOf),
      'The statement could not be taken.');
    // Taken or refused, the date typed for it does not carry into the next statement.
    this.statementAsOfs.update((m) => {
      if ((m.get(p.id) ?? '').trim() !== asOf) return m; // a new date was typed meanwhile
      const next = new Map(m);
      next.delete(p.id);
      return next;
    });
  }

  /** Cancel the person's last statement, then show the person and their claims as the store now has them. */
  protected async unstate(p: Person): Promise<void> {
    await this.runStatement(p, (sheetId, user) => this.service.unstate(sheetId, p.id, user),
      'The statement could not be cancelled.');
  }

  private async runStatement(
    p: Person,
    call: (sheetId: string, user: string) => Promise<StatementResult>,
    fallback: string,
  ): Promise<boolean> {
    if (this.statementBusy() !== null) return false;
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: p.id, message: 'Load a sheet first.' });
      return false;
    }
    this.statementBusy.set(p.id);
    try {
      const result = await call(sheet.id, user);
      if (this.sheets.current()?.id !== sheet.id) return false;
      const byId = new Map(result.claims.map((c) => [c.id, c]));
      this.claims.update((list) => list.map((c) => byId.get(c.id) ?? c));
      this.people.update((list) => list.map((x) => (x.id === result.person.id ? result.person : x)));
      return true;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: p.id, message: msg ?? fallback });
      return false;
    } finally {
      this.statementBusy.set(null);
    }
  }

  private reset(): void {
    this.editingId.set(null);
    this.name.set('');
    this.grade.set('A');
    this.gradeFrom.set('');
    this.terms.set('');
    this.termsFrom.set('');
    this.contact.set('');
    this.personTags.set('');
    this.error.set(null);
  }

  /** The person's grade in force on the sheet's today. */
  protected gradeToday(p: Person): Grade {
    return gradeOn(p, this.sheets.current()?.today ?? '');
  }

  /** Each person's rates for a date: those of the grade the person holds then. */
  protected readonly ratesOn = computed(() => {
    const byGrade = this.rates.byGrade();
    const out = new Map<string, (date: string) => readonly Rate[]>();
    for (const p of this.people()) out.set(p.id, (date) => byGrade.get(gradeOn(p, date)) ?? []);
    return out;
  });
  protected readonly noRates = (): readonly Rate[] => [];

  protected edit(p: Person): void {
    this.editingId.set(p.id);
    this.editingVersion = p.version;
    this.name.set(p.name);
    this.grade.set(this.gradeToday(p));
    this.gradeFrom.set('');
    this.terms.set(p.terms ?? '');
    this.termsFrom.set('');
    this.contact.set(p.contact ?? '');
    this.personTags.set(p.tags ?? '');
    this.error.set(null);
  }

  protected cancel(): void {
    this.reset();
  }

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    if (this.submitting) return;
    this.error.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    const name = this.name().trim();
    if (!sheet || !user) {
      this.error.set('Load a sheet first.');
      return;
    }
    if (!name) {
      this.error.set('Type a name.');
      return;
    }
    const fields = { name, grade: this.grade(), gradeFrom: this.gradeFrom().trim(), terms: this.terms().trim(), termsFrom: this.termsFrom().trim(), contact: this.contact().trim(), tags: this.personTags().trim() };
    const id = this.editingId();
    this.submitting = true;
    try {
      if (id) {
        const saved = await this.service.update(sheet.id, id, user, fields, this.editingVersion);
        this.people.update((list) => list.map((p) => (p.id === saved.id ? saved : p)));
      } else {
        const added = await this.service.add(sheet.id, user, fields);
        this.people.update((list) => [...list, added]);
        this.addedHere.update((ids) => new Set([...ids, added.id]));
      }
      this.reset();
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      if (id && e instanceof HttpErrorResponse && e.status === 409) await this.showCurrent(sheet.id, id);
      // a save the rules refuse changes nothing: the editor closes, the form back to adding
      else if (id) this.reset();
      this.error.set(msg ?? (id ? 'The person could not be saved.' : 'The person could not be added.'));
    } finally {
      this.submitting = false;
    }
  }

  /** Quick-add: a DRAFT claim dated the sheet's today for the named person, added (with the sheet's default grade) when new. */
  protected async quickAdd(event: Event): Promise<void> {
    event.preventDefault();
    if (this.quickBusy) return;
    this.quickError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    const name = this.quickName().trim();
    if (!sheet || !user) {
      this.quickError.set('Load a sheet first.');
      return;
    }
    if (!name) {
      this.quickError.set('Type a name.');
      return;
    }
    this.quickBusy = true;
    try {
      const result = await this.service.quickAdd(sheet.id, user, name, this.quickAmount().trim());
      if (this.sheets.current()?.id !== sheet.id) return;
      if (!this.people().some((p) => p.id === result.person.id)) {
        this.people.update((list) => [...list, result.person]);
        this.addedHere.update((ids) => new Set([...ids, result.person.id]));
      }
      this.claimSaved(result.claim);
      this.quickName.set('');
      this.quickAmount.set('');
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.quickError.set(msg ?? 'The claim could not be added.');
    } finally {
      this.quickBusy = false;
    }
  }

  /** Paste claims: per line, a claim added (or a matching DRAFT updated) and opened; one refused line changes nothing. */
  protected async pasteClaims(event: Event): Promise<void> {
    event.preventDefault();
    if (this.pasteBusy()) return;
    this.pasteAdded.set(null);
    this.pasteError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.pasteError.set('Load a sheet first.');
      return;
    }
    if (!this.pasteText().trim()) {
      this.pasteError.set('Paste at least one line of name,amount,date,note.');
      return;
    }
    this.pasteBusy.set(true);
    try {
      const result = await this.claimsService.paste(sheet.id, user, this.pasteText());
      if (this.sheets.current()?.id !== sheet.id) return;
      for (const c of result.claims) this.claimSaved(c);
      this.pasteText.set('');
      this.pasteAdded.set(result.added);
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.pasteError.set(msg ?? 'The claims could not be added.');
    } finally {
      this.pasteBusy.set(false);
    }
  }

  /** Generate the plans' claims: a DRAFT claim for every plan date due that has none yet. */
  protected async generatePlans(): Promise<void> {
    if (this.planGenerateBusy()) return;
    this.planGenerated.set(null);
    this.planGenerateError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.planGenerateError.set('Load a sheet first.');
      return;
    }
    this.planGenerateBusy.set(true);
    try {
      const result = await this.plans.generate(sheet.id, user);
      if (this.sheets.current()?.id !== sheet.id) return;
      for (const c of result.claims) this.claimSaved(c);
      this.planGenerated.set(result.made);
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.planGenerateError.set(msg ?? 'The plan claims could not be made.');
    } finally {
      this.planGenerateBusy.set(false);
    }
  }

  /** Import people: one per line of name,grade,terms,contact; a line naming a person on the sheet updates them; one refused line changes nobody. */
  protected async importPeople(event: Event): Promise<void> {
    event.preventDefault();
    if (this.importBusy()) return;
    this.importAdded.set(null);
    this.importError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.importError.set('Load a sheet first.');
      return;
    }
    if (!this.importText().trim()) {
      this.importError.set('Paste at least one line of name,grade,terms,contact.');
      return;
    }
    this.importBusy.set(true);
    try {
      const result = await this.service.importPeople(sheet.id, user, this.importText());
      if (this.sheets.current()?.id !== sheet.id) return;
      await this.reload(sheet.id);
      this.importText.set('');
      this.importUpdated.set(result.updated);
      this.importAdded.set(result.added);
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.importError.set(msg ?? 'The people could not be imported.');
    } finally {
      this.importBusy.set(false);
    }
  }

  /** After a refused stale save: re-read the people and show the person's current values in the editor. */
  private async showCurrent(sheetId: string, id: string): Promise<void> {
    try {
      const list = await this.service.list(sheetId);
      if (this.sheets.current()?.id !== sheetId) return;
      this.people.set(list);
      const current = list.find((p) => p.id === id);
      if (current && this.editingId() === id) {
        this.name.set(current.name);
        this.grade.set(this.gradeToday(current));
        this.terms.set(current.terms ?? '');
        this.contact.set(current.contact ?? '');
        this.personTags.set(current.tags ?? '');
        this.editingVersion = current.version;
      }
    } catch {
      // the error shown already says the save was refused
    }
  }
}

/**
 * A sheet total of per-person figures: their sum, leaving out the single highest and the single
 * lowest figure when there are three or more.
 */
/** n / d rounded half to even (d > 0). */
function roundHalfEven(n: bigint, d: bigint): bigint {
  const neg = n < 0n;
  const a = neg ? -n : n;
  let q = a / d;
  const r = a % d;
  if (r * 2n > d || (r * 2n === d && q % 2n === 1n)) q += 1n;
  return neg ? -q : q;
}

/** A person of the tree from the store's figures: their name and aliases, due (null: n/a) and overdue in cents. */
/** One person of the tree, as the consolidated figures use them: their names and figures in cents (due null: n/a). */
interface TreePerson {
  names: string[];
  due: number | null;
  overdue: number;
  settled: number;
  open: number;
  cut: number;
}

function toTreePerson(p: PersonFigures): TreePerson {
  return {
    names: [p.name, ...(p.aliases ?? [])],
    due: p.dueTotal === null || p.dueTotal === undefined ? null : toCents(p.dueTotal),
    overdue: toCents(p.overdueTotal ?? '0.00'),
    settled: toCents(p.settledTotal ?? '0.00'),
    open: toCents(p.openTotal ?? '0.00'),
    cut: toCents(p.cutTotal ?? '0.00'),
  };
}

/** How many people there are, each list of names being one entry and entries sharing a name (as names are compared) one person. */
function countDistinctPeople(entries: readonly string[][]): number {
  const parent = entries.map((_, i) => i);
  const find = (i: number): number => {
    while (parent[i] !== i) {
      parent[i] = parent[parent[i]];
      i = parent[i];
    }
    return i;
  };
  const owner = new Map<string, number>();
  entries.forEach((names, i) => {
    for (const n of names) {
      const key = n.trim().toLowerCase();
      const other = owner.get(key);
      if (other === undefined) owner.set(key, i);
      else parent[find(i)] = find(other);
    }
  });
  return entries.filter((_, i) => find(i) === i).length;
}

function trimmedSum(figures: readonly number[]): number {
  const total = figures.reduce((a, b) => a + b, 0);
  return figures.length >= 3 ? total - Math.max(...figures) - Math.min(...figures) : total;
}

/** The yyyy-mm-dd date `days` days from `date` (negative: before it). */
function shiftDays(date: string, days: number): string {
  const [y, m, d] = date.split('-').map(Number);
  return new Date(Date.UTC(y, m - 1, d + days)).toISOString().slice(0, 10);
}

/** A person's tags, as a list. */
function personTagsOf(p: Person): string[] {
  return (p.tags ?? '').split(',').map((t) => t.trim()).filter((t) => t);
}
