import { Component, computed, inject, signal } from '@angular/core';
import { CrewsStore } from '../crews/crews-store';
import { ClaimsStore, claimDueCents } from '../claims/claims-store';
import { Session } from '../../core/session';
import { PersonClaims } from '../claims/person-claims';
import { VoidReasonsStore } from '../void-reasons/void-reasons-store';
import { QuickAdd } from './quick-add';
import { PasteClaims } from '../claims/paste-claims';
import { ImportPeople } from './import-people';
import { GradesStore } from '../grades/grades-store';
import { PeopleStore, Person, PersonConflict, gradeOn, nameWithGrade, personTagsOf } from './people-store';
import { NA, RatesStore, fixed2, hundredths } from '../rates/rates-store';
import { SettingsStore } from '../settings/settings-store';
import { DueTotals, addDays } from '../summary/due-totals';
import { PeriodsStore } from '../periods/periods-store';
import { PoolsStore } from '../pools/pools-store';
import { PersonPlans } from '../plans/person-plans';
import { FigurePipe, formatFigure } from '../../core/figure';
import { TreeExport } from '../tree/tree-export';

const SORT_KEYS = ['added', 'name', 'grade', 'due-total'] as const;
type SortKey = (typeof SORT_KEYS)[number];

/** A CSV field: quoted, with its quotes doubled, when it holds a comma, quote or line break. */
function csvField(v: string): string {
  return /[",\r\n]/.test(v) ? '"' + v.replace(/"/g, '""') + '"' : v;
}

// The people on the sheet: one form that adds a person, or edits one when its editor is open,
// and the list of everyone in the order they were added.
@Component({
  selector: 'app-people',
  imports: [FigurePipe, PersonClaims, QuickAdd, PasteClaims, ImportPeople, PersonPlans],
  template: `
    <section aria-labelledby="people-heading">
      <h2 id="people-heading">People</h2>
      <form (submit)="submit($event)" class="inline" [attr.aria-label]="editing() ? 'Edit person' : 'Add person'">
        <label for="person-form-name">Name</label>
        <input
          id="person-form-name"
          data-testid="person-form-name"
          [value]="name()"
          (input)="name.set($any($event.target).value); error.set(null)"
        />
        <label for="person-form-grade">Grade</label>
        <select
          id="person-form-grade"
          data-testid="person-form-grade"
          [value]="grade()"
          (change)="grade.set($any($event.target).value); error.set(null)"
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
          (input)="gradeFrom.set($any($event.target).value); error.set(null)"
        />
        <label for="person-form-terms">Terms (business days)</label>
        <input
          id="person-form-terms"
          inputmode="numeric"
          data-testid="person-form-terms"
          [value]="terms()"
          (input)="terms.set($any($event.target).value); error.set(null)"
        />
        <label for="person-form-terms-from">Terms from</label>
        <input
          id="person-form-terms-from"
          type="date"
          data-testid="person-form-terms-from"
          [value]="termsFrom()"
          (input)="termsFrom.set($any($event.target).value); error.set(null)"
        />
        <label for="person-form-contact">Contact</label>
        <input
          id="person-form-contact"
          data-testid="person-form-contact"
          [value]="contact()"
          (input)="contact.set($any($event.target).value); error.set(null)"
        />
        <label for="person-form-tags">Tags (comma separated)</label>
        <input
          id="person-form-tags"
          data-testid="person-form-tags"
          [value]="tags()"
          (input)="tags.set($any($event.target).value); error.set(null)"
        />
        <button type="submit" data-testid="person-form-submit" [disabled]="busy()">
          {{ editing() ? 'Save person' : 'Add person' }}
        </button>
        @if (editing()) {
          <button type="button" data-testid="person-form-cancel" (click)="cancel()">Cancel</button>
        }
      </form>
      @if (error(); as err) {
        <p role="alert" class="error" data-testid="person-form-error">{{ err }}</p>
      }
      <app-quick-add />
      <app-import-people />
      <app-paste-claims />
      <p>Claimed total <strong data-testid="rollup-claimed-total">{{ (claims.total()) | figure: figLocale() }}</strong></p>
      <p>Due total <strong data-testid="rollup-due-total">{{ (dueTotal()) | figure: figLocale() }}</strong></p>
      <p>Settled total <strong data-testid="rollup-settled-total">{{ (totals.settledTotal()) | figure: figLocale() }}</strong></p>
      <p>Open total <strong data-testid="rollup-open-total">{{ (totals.openTotal()) | figure: figLocale() }}</strong></p>
      <p>Overdue <strong data-testid="rollup-overdue-count">{{ overdueTotals().count }}</strong>
        totalling <strong data-testid="rollup-overdue-total">{{ (overdueTotals().total) | figure: figLocale() }}</strong></p>
      <p>Due by age: 0–30 days <strong data-testid="rollup-aged-0-30">{{ (totals.agedTotals().d30) | figure: figLocale() }}</strong>,
        31–60 days <strong data-testid="rollup-aged-31-60">{{ (totals.agedTotals().d60) | figure: figLocale() }}</strong>,
        61+ days <strong data-testid="rollup-aged-61">{{ (totals.agedTotals().d61) | figure: figLocale() }}</strong></p>
      <p>Cut total <strong data-testid="rollup-cut-total">{{ (totals.cutTotal()) | figure: figLocale() }}</strong></p>
      <label class="toggle">
        <input
          type="checkbox"
          data-testid="show-retired"
          [checked]="store.showRetired()"
          (change)="store.showRetired.set($any($event.target).checked)"
        />
        Show retired
      </label>
      <label class="toggle">
        Sort by
        <select data-testid="sort-by" [value]="sortKey()" (change)="setSort($any($event.target).value)">
          <option value="added">Added</option>
          <option value="name">Name</option>
          <option value="grade">Grade</option>
          <option value="due-total">Due total</option>
        </select>
      </label>
      <button type="button" data-testid="export-people" (click)="exportCsv()">Export people (CSV)</button>
      <button type="button" data-testid="export-claims" (click)="exportClaimsCsv()">Export claims (CSV)</button>
      <button type="button" data-testid="export-periods" (click)="exportPeriodsCsv()">Export period figures (CSV)</button>
      <button type="button" data-testid="export-tree" (click)="exportTreeCsv()" [disabled]="exportingTree()">Export tree people (CSV)</button>
      <div class="inline bulk">
        <button type="button" data-testid="bulk-open" (click)="bulkOpen()" [disabled]="bulkOpening()">
          Open selected claims ({{ claims.selected().size }})
        </button>
        @if (bulkOpenResult(); as r) {
          <span role="status">Opened <strong data-testid="bulk-opened">{{ r.opened }}</strong>,
            refused <strong data-testid="bulk-refused">{{ r.refused }}</strong></span>
        }
      </div>
      @if (bulkOpenError(); as err) {
        <p role="alert" class="error" data-testid="bulk-open-error">{{ err }}</p>
      }
      <div class="inline bulk">
        <button type="button" data-testid="bulk-settle" (click)="bulkSettle()" [disabled]="bulkSettling()">
          Settle selected claims ({{ claims.selected().size }})
        </button>
        <span>Last batch <strong data-testid="bulk-settle-batch">{{ lastBatch() ?? '' }}</strong></span>
        @if (bulkSettleResult(); as r) {
          <span role="status">Settled <strong data-testid="bulk-settled">{{ r.settled }}</strong>,
            refused <strong data-testid="bulk-settle-refused">{{ r.refused }}</strong></span>
        }
      </div>
      @if (bulkSettleError(); as err) {
        <p role="alert" class="error" data-testid="bulk-settle-error">{{ err }}</p>
      }
      <div class="inline bulk" role="group" aria-label="Void selected claims">
        @if (voidReasons.required()) {
          <label for="bulk-void-reason">Void reason</label>
          <select id="bulk-void-reason" data-testid="bulk-void-reason" [value]="bulkVoidReason()"
            (change)="bulkVoidReason.set($any($event.target).value); bulkVoidError.set(null)">
            <option value="" [selected]="!bulkVoidReason()">Void reason…</option>
            @for (r of voidReasons.reasons(); track r.reason) {
              <option [value]="r.reason" [selected]="bulkVoidReason() === r.reason">{{ r.reason }}</option>
            }
          </select>
        }
        <button type="button" data-testid="bulk-void" (click)="bulkVoid()" [disabled]="bulkVoiding()">
          Void selected claims ({{ claims.selected().size }})
        </button>
        @if (bulkVoidResult(); as r) {
          <span role="status">Voided <strong data-testid="bulk-voided">{{ r.voided }}</strong>,
            refused <strong data-testid="bulk-void-refused">{{ r.refused }}</strong></span>
        }
      </div>
      @if (bulkVoidError(); as err) {
        <p role="alert" class="error" data-testid="bulk-void-error">{{ err }}</p>
      }
      <div class="inline bulk" role="group" aria-label="Move selected claims to another person">
        <label for="bulk-reassign-to">Move selected claims to</label>
        <select id="bulk-reassign-to" data-testid="bulk-reassign-to" [value]="bulkReassignTo()"
          (change)="bulkReassignTo.set($any($event.target).value); bulkReassignError.set(null)">
          <option value="">Choose a person…</option>
          @for (p of store.people(); track p.id) {
            <option [value]="'' + p.id" [selected]="bulkReassignTo() === '' + p.id">{{ p.name }}</option>
          }
        </select>
        <button type="button" data-testid="bulk-reassign" (click)="bulkReassign()" [disabled]="bulkReassigning()">
          Move selected claims
        </button>
        @if (bulkReassignResult(); as r) {
          <span role="status">Moved <strong data-testid="bulk-reassigned">{{ r.reassigned }}</strong>,
            refused <strong data-testid="bulk-reassign-refused">{{ r.refused }}</strong></span>
        }
      </div>
      @if (bulkReassignError(); as err) {
        <p role="alert" class="error" data-testid="bulk-reassign-error">{{ err }}</p>
      }
      <div class="inline bulk" role="group" aria-label="Re-date selected claims">
        <label for="bulk-redate-date">Re-date selected claims to</label>
        <input id="bulk-redate-date" type="date" data-testid="bulk-redate-date" [value]="bulkRedateDate()"
          (input)="bulkRedateDate.set($any($event.target).value); bulkRedateError.set(null)" />
        <button type="button" data-testid="bulk-redate" (click)="bulkRedate()" [disabled]="bulkRedating()">
          Re-date selected claims
        </button>
        @if (bulkRedateResult(); as r) {
          <span role="status">Re-dated <strong data-testid="bulk-redated">{{ r.redated }}</strong>,
            refused <strong data-testid="bulk-redate-refused">{{ r.refused }}</strong></span>
        }
      </div>
      @if (bulkRedateError(); as err) {
        <p role="alert" class="error" data-testid="bulk-redate-error">{{ err }}</p>
      }
      <div class="inline bulk" role="group" aria-label="Grade selected people">
        <label for="bulk-grade">Grade selected ({{ store.selected().size }})</label>
        <select id="bulk-grade" data-testid="bulk-grade" [value]="bulkGradeValue()"
          (change)="bulkGradeValue.set($any($event.target).value); bulkGradeError.set(null)">
          @for (g of grades(); track g) {
            <option [value]="g" [selected]="g === bulkGradeValue()">{{ g }}</option>
          }
        </select>
        <label for="bulk-grade-from">from</label>
        <input id="bulk-grade-from" type="date" data-testid="bulk-grade-from" [value]="bulkGradeFrom()"
          (input)="bulkGradeFrom.set($any($event.target).value); bulkGradeError.set(null)" />
        <button type="button" data-testid="bulk-grade-apply" (click)="bulkGrade()" [disabled]="bulkGrading()">
          Set grade
        </button>
        <span role="status">@if (bulkGraded() !== null) {Changed }<strong data-testid="bulk-graded">{{ bulkGraded() ?? '' }}</strong></span>
      </div>
      <div class="inline bulk" role="group" aria-label="Retire selected people">
        <label for="bulk-retire-date">Retire selected ({{ store.selected().size }}) from</label>
        <input id="bulk-retire-date" type="date" data-testid="bulk-retire-date" [value]="bulkRetireFrom()"
          (input)="bulkRetireFrom.set($any($event.target).value); bulkGradeError.set(null)" />
        <button type="button" data-testid="bulk-retire" (click)="bulkRetire()" [disabled]="bulkRetiring()">
          Retire
        </button>
        <span role="status">@if (bulkRetired() !== null) {Retired }<strong data-testid="bulk-retired">{{ bulkRetired() ?? '' }}</strong></span>
      </div>
      <div class="inline bulk" role="group" aria-label="Hold selected people">
        <label for="bulk-hold-from">Hold selected ({{ store.selected().size }}) from</label>
        <input id="bulk-hold-from" type="date" data-testid="bulk-hold-from" [value]="bulkHoldFrom()"
          (input)="bulkHoldFrom.set($any($event.target).value); bulkGradeError.set(null)" />
        <label for="bulk-hold-to">to</label>
        <input id="bulk-hold-to" type="date" data-testid="bulk-hold-to" [value]="bulkHoldTo()"
          (input)="bulkHoldTo.set($any($event.target).value); bulkGradeError.set(null)" />
        <button type="button" data-testid="bulk-hold" (click)="bulkHold()" [disabled]="bulkHolding()">
          Hold
        </button>
        <span role="status">@if (bulkHeld() !== null) {Held }<strong data-testid="bulk-held">{{ bulkHeld() ?? '' }}</strong></span>
      </div>
      @if (bulkGradeError(); as err) {
        <p role="alert" class="error" data-testid="person-error">{{ err }}</p>
      }
      <fieldset class="inline columns">
        <legend>Columns on your screen</legend>
        @for (c of columnChoices; track c.id) {
          <label>
            <input type="checkbox" [attr.data-testid]="'column-' + c.id" [checked]="shows(c.id)"
              (change)="setColumn(c.id, $any($event.target).checked)" />
            {{ c.label }}
          </label>
        }
      </fieldset>
      @if (columnsError(); as err) {
        <p role="alert" class="error" data-testid="columns-error">{{ err }}</p>
      }
      @if (shown().length) {
        <table data-testid="people-list">
          <thead>
            <tr><th scope="col"><span class="sr-only">Select</span></th><th scope="col">Name</th>@if (shows('aliases')) {<th scope="col">Aliases</th>}<th scope="col">Grade</th>@if (shows('terms')) {<th scope="col">Terms</th>}@if (shows('contact')) {<th scope="col">Contact</th>}<th scope="col">Tags</th><th scope="col">Clashing</th><th scope="col">Came from</th>@if (shows('claimed')) {<th scope="col">Claimed</th>}@if (shows('due-total')) {<th scope="col">Due</th>}<th scope="col">Settled total</th><th scope="col">Score</th><th scope="col">Band</th><th scope="col">Open total</th><th scope="col">Open claims</th><th scope="col">Settled claims</th><th scope="col">Cut total</th>@if (shows('statement-count')) {<th scope="col">Statements</th>}@if (shows('stated-total')) {<th scope="col">Last stated</th>}@if (shows('statement-date')) {<th scope="col">Stated on</th>}@if (shows('retired')) {<th scope="col">Retired</th>}<th scope="col">Retired from</th><th scope="col">Past retirements</th><th scope="col">Timeline</th><th scope="col">Snapshots</th><th scope="col">Statement lines</th>@if (shows('hold')) {<th scope="col">On hold</th>}<th scope="col">Active</th>@if (shows('overdue-count')) {<th scope="col">Overdue</th>}@if (shows('overdue-total')) {<th scope="col">Overdue total</th>}<th scope="col">Flagged</th><th scope="col">Approver</th><th scope="col">Watched</th>@if (shows('patrons')) {<th scope="col">Patrons</th>}@if (shows('backing')) {<th scope="col">Backing</th>}@if (shows('excess')) {<th scope="col">Excess</th>}<th scope="col">Due 0–30 days</th><th scope="col">Due 31–60 days</th><th scope="col">Due 61+ days</th>@for (per of periods.periods(); track per.id) {<th scope="col">{{ per.name }} due</th><th scope="col">{{ per.name }} carried</th>}<th scope="col"><span class="sr-only">Actions</span></th><th scope="col">Plans</th><th scope="col">Claims</th></tr>
          </thead>
          <tbody>
            @for (p of sorted(); track p.id) {
              <tr [attr.data-testid]="'person-row-' + p.id" [class.editing]="p.id === editing()?.id">
                <td><input type="checkbox" data-testid="person-select" [checked]="store.selected().has(p.id)"
                  (change)="store.select(p.id, $any($event.target).checked); bulkGradeError.set(null)"
                  [attr.aria-label]="'Select ' + p.name" /></td>
                <td data-testid="person-name">{{ shownName(p) }}</td>
                @if (shows('aliases')) { <td data-testid="person-aliases">{{ aliasesOf(p) }}</td> }
                <td data-testid="person-grade">{{ gradeToday(p) }}</td>
                @if (shows('terms')) { <td data-testid="person-terms" class="num">{{ p.terms ?? '' }}</td> }
                @if (shows('contact')) { <td data-testid="person-contact">{{ p.contact ?? '' }}</td> }
                <td data-testid="person-tags">{{ shownTags(p) }}</td>
                <td data-testid="person-clashing">{{ p.clashing ? 'yes' : 'no' }}</td>
                <td data-testid="person-origin">{{ p.origin ?? '' }}</td>
                @if (shows('claimed')) { <td data-testid="person-claimed" class="num">{{ (claims.claimed(p.id)) | figure: figLocale() }}</td> }
                @if (shows('due-total')) { <td data-testid="person-due-total" class="num">{{ (dueOf(p)) | figure: figLocale() }}</td> }
                <td data-testid="person-settled-total" class="num">{{ (settledOf(p)) | figure: figLocale() }}</td>
                <td data-testid="person-score" class="num">{{ scoreOf(p) }}</td>
                <td data-testid="person-band">{{ bandOf(p) }}</td>
                <td data-testid="person-open-total" class="num">{{ (openOf(p)) | figure: figLocale() }}</td>
                <td data-testid="person-claims-OPEN-count" class="num">{{ claims.statusCount(p.id, 'OPEN') }}</td>
                <td data-testid="person-claims-SETTLED-count" class="num">{{ claims.statusCount(p.id, 'SETTLED') }}</td>
                <td data-testid="person-cut-total" class="num">{{ (pools.cutTotalOf(p.id)) | figure: figLocale() }}</td>
                @if (shows('statement-count')) { <td data-testid="person-statement-count" class="num">{{ p.statementCount }}</td> }
                @if (shows('stated-total')) { <td data-testid="person-stated-total" class="num">{{ (p.statedTotal ?? '') | figure: figLocale() }}</td> }
                @if (shows('statement-date')) { <td data-testid="person-statement-date">{{ p.statementDate ?? '' }}</td> }
                @if (shows('retired')) { <td data-testid="person-retired">{{ p.retired ? 'yes' : 'no' }}</td> }
                <td data-testid="person-retired-from">{{ p.retiredFrom ?? '' }}</td>
                <td data-testid="person-retirements">
                  @for (r of p.retirements ?? []; track $index) {
                    <div data-testid="person-retirement-line">{{ r.from }} to {{ r.to }}</div>
                  }
                </td>
                <td data-testid="person-timeline">
                  @for (line of timelineOf(p); track $index) {
                    <div data-testid="person-timeline-line">{{ line }}</div>
                  }
                </td>
                <td data-testid="person-snapshots">
                  @for (line of p.snapshots ?? []; track $index) {
                    <div data-testid="person-snapshot-line">{{ line }}</div>
                  }
                </td>
                <td data-testid="person-statement-lines">
                  @for (line of p.statementLines ?? []; track $index) {
                    <div data-testid="person-statement-line-line">{{ line }}</div>
                  }
                </td>
                @if (shows('hold')) { <td data-testid="person-hold">{{ p.held ? 'yes' : 'no' }}</td> }
                <td data-testid="person-active">{{ totals.active().has(p.id) ? 'yes' : 'no' }}</td>
                @if (shows('overdue-count')) { <td data-testid="person-overdue-count" class="num">{{ overdue().get(p.id)?.count ?? 0 }}</td> }
                @if (shows('overdue-total')) { <td data-testid="person-overdue-total" class="num">{{ (overdueTotalOf(p)) | figure: figLocale() }}</td> }
                <td data-testid="person-flag-shown">{{ flagShown(p) }}</td>
                <td data-testid="person-approver">{{ p.approver ?? '' }}</td>
                <td data-testid="person-watched">{{ store.watched().has(p.id) ? 'yes' : 'no' }}</td>
                @if (shows('patrons')) { <td data-testid="person-patrons">{{ patronNamesOf(p) }}</td> }
                @if (shows('backing')) { <td data-testid="person-backing" class="num">{{ (backingOf(p)) | figure: figLocale() }}</td> }
                @if (shows('excess')) { <td data-testid="person-excess" class="num">{{ (excessOf(p)) | figure: figLocale() }}</td> }
                <td data-testid="person-aged-0-30" class="num">{{ (agedOf(p).d30) | figure: figLocale() }}</td>
                <td data-testid="person-aged-31-60" class="num">{{ (agedOf(p).d60) | figure: figLocale() }}</td>
                <td data-testid="person-aged-61" class="num">{{ (agedOf(p).d61) | figure: figLocale() }}</td>
                @for (per of periods.periods(); track per.id) {
                  <td class="num" [attr.data-testid]="'person-period-' + per.name + '-due-total'">{{ (totals.personPeriodTotal(per, p.id)) | figure: figLocale() }}</td>
                  <td class="num" [attr.data-testid]="'person-period-' + per.name + '-carried'">{{ (totals.personPeriodCarried(per, p.id)) | figure: figLocale() }}</td>
                }
                <td>
                  <button type="button" data-testid="person-move-up" (click)="move(p, 'up')"
                    [disabled]="moving() === p.id" [attr.aria-label]="'Move ' + p.name + ' up'">Up</button>
                  <button type="button" data-testid="person-move-down" (click)="move(p, 'down')"
                    [disabled]="moving() === p.id" [attr.aria-label]="'Move ' + p.name + ' down'">Down</button>
                  <button type="button" [attr.data-testid]="'person-edit-' + p.id" (click)="open(p)"
                    [attr.aria-label]="'Edit ' + p.name">Edit</button>
                  <label class="sr-only" [attr.for]="'person-statement-asof-' + p.id">Statement of {{ p.name }} as of</label>
                  <input [id]="'person-statement-asof-' + p.id" data-testid="person-statement-asof" placeholder="yyyy-mm-dd"
                    [value]="statementDates().get(p.id) ?? ''"
                    (input)="setStatementDate(p.id, $any($event.target).value)" />
                  <button type="button" data-testid="person-statement" (click)="statement(p)"
                    [disabled]="stating() === p.id" [attr.aria-label]="'Take statement of ' + p.name">Statement</button>
                  <button type="button" data-testid="person-unstate" (click)="cancelStatement(p)"
                    [disabled]="stating() === p.id" [attr.aria-label]="'Cancel last statement of ' + p.name">Cancel statement</button>
                  <button type="button" data-testid="person-export-statement" (click)="exportStatement(p)"
                    [attr.aria-label]="'Download statement of ' + p.name + ' as CSV'">Statement CSV</button>
                  <button type="button" data-testid="person-export" (click)="exportPerson(p)"
                    [attr.aria-label]="'Download row of ' + p.name + ' as CSV'">Row CSV</button>
                  <button type="button" data-testid="person-watch" (click)="watch(p)"
                    [disabled]="watching() === p.id" [attr.aria-pressed]="store.watched().has(p.id)"
                    [attr.aria-label]="(store.watched().has(p.id) ? 'Stop watching ' : 'Watch ') + p.name">
                    {{ store.watched().has(p.id) ? 'Unwatch' : 'Watch' }}</button>
                  <span class="inline-grade">
                    <label class="sr-only" [attr.for]="'person-inline-grade-' + p.id">Grade of {{ p.name }}</label>
                    <select [id]="'person-inline-grade-' + p.id" data-testid="person-inline-grade"
                      (change)="setInlineGrade(p.id, $any($event.target).value)">
                      @for (g of grades(); track g) {
                        <option [value]="g" [selected]="g === (inlineGrades().get(p.id) ?? gradeToday(p))">{{ g }}</option>
                      }
                    </select>
                    <button type="button" data-testid="person-inline-grade-save" (click)="saveInlineGrade(p)"
                      [disabled]="inlineGrading() === p.id" [attr.aria-label]="'Save grade of ' + p.name">Save grade</button>
                  </span>
                  <span class="retire">
                    <label class="sr-only" [attr.for]="'person-retire-date-' + p.id">Retire {{ p.name }} from</label>
                    <input [id]="'person-retire-date-' + p.id" data-testid="person-retire-date" placeholder="yyyy-mm-dd"
                      [value]="retireDates().get(p.id) ?? ''"
                      (input)="setRetireDate(p.id, $any($event.target).value)" />
                    <button type="button" data-testid="person-retire" (click)="retire(p)"
                      [disabled]="retiring() === p.id" [attr.aria-label]="'Retire ' + p.name">Retire</button>
                    <button type="button" data-testid="person-unretire" (click)="unretire(p)"
                      [disabled]="retiring() === p.id" [attr.aria-label]="'Unretire ' + p.name">Unretire</button>
                  </span>
                  <span class="hold">
                    <label class="sr-only" [attr.for]="'person-hold-from-' + p.id">Hold {{ p.name }} from</label>
                    <input [id]="'person-hold-from-' + p.id" data-testid="person-hold-from" placeholder="yyyy-mm-dd"
                      [value]="holdDates().get(p.id)?.from ?? ''"
                      (input)="setHoldDate(p.id, 'from', $any($event.target).value)" />
                    <label class="sr-only" [attr.for]="'person-hold-to-' + p.id">Hold {{ p.name }} to</label>
                    <input [id]="'person-hold-to-' + p.id" data-testid="person-hold-to" placeholder="yyyy-mm-dd"
                      [value]="holdDates().get(p.id)?.to ?? ''"
                      (input)="setHoldDate(p.id, 'to', $any($event.target).value)" />
                    <button type="button" data-testid="person-hold-toggle" (click)="hold(p)"
                      [disabled]="holding() === p.id" [attr.aria-label]="'Hold ' + p.name">Hold</button>
                    @if (p.holds?.length) {
                      <ul class="holds" [attr.aria-label]="'Holds of ' + p.name">
                        @for (h of p.holds; track $index) {
                          <li data-testid="person-hold-line">{{ h.from }} to {{ h.to ?? 'no end' }}</li>
                        }
                      </ul>
                    }
                  </span>
                  <span class="flag">
                    <label class="sr-only" [attr.for]="'person-flag-reason-' + p.id">Flag reason for {{ p.name }}</label>
                    <input [id]="'person-flag-reason-' + p.id" data-testid="person-flag-reason" placeholder="flag reason"
                      [value]="flagInputs().get(p.id)?.reason ?? ''"
                      (input)="setFlagInput(p.id, 'reason', $any($event.target).value)" />
                    <label class="sr-only" [attr.for]="'person-flag-until-' + p.id">Flag {{ p.name }} until</label>
                    <input [id]="'person-flag-until-' + p.id" data-testid="person-flag-until" placeholder="yyyy-mm-dd"
                      [value]="flagInputs().get(p.id)?.until ?? ''"
                      (input)="setFlagInput(p.id, 'until', $any($event.target).value)" />
                    <button type="button" data-testid="person-flag" (click)="flag(p)"
                      [disabled]="flagging() === p.id" [attr.aria-label]="'Flag ' + p.name">Flag</button>
                  </span>
                  <span class="approver">
                    <label class="sr-only" [attr.for]="'person-approver-input-' + p.id">Approver for {{ p.name }}</label>
                    <input [id]="'person-approver-input-' + p.id" data-testid="person-approver-input" placeholder="approver"
                      [value]="approverInputs().get(p.id) ?? ''"
                      (input)="setApproverInput(p.id, $any($event.target).value)" />
                    <button type="button" data-testid="person-approver-save" (click)="saveApprover(p)"
                      [disabled]="settingApprover() === p.id" [attr.aria-label]="'Set approver of ' + p.name">Set approver</button>
                  </span>
                  <span class="alias">
                    <label class="sr-only" [attr.for]="'person-alias-input-' + p.id">Alias for {{ p.name }}</label>
                    <input [id]="'person-alias-input-' + p.id" data-testid="person-alias-input" placeholder="alias"
                      [value]="aliasInputs().get(p.id) ?? ''"
                      (input)="setAliasInput(p.id, $any($event.target).value)" />
                    <button type="button" data-testid="person-alias-add" (click)="addAlias(p)"
                      [disabled]="aliasing() === p.id" [attr.aria-label]="'Add alias for ' + p.name">Add alias</button>
                  </span>
                  <span class="patron">
                    <label class="sr-only" [attr.for]="'person-patron-select-' + p.id">Patron for {{ p.name }}</label>
                    <select [id]="'person-patron-select-' + p.id" data-testid="person-patron-select"
                      [value]="patronChoices().get(p.id) ?? ''"
                      (change)="setPatronChoice(p.id, $any($event.target).value)">
                      <option value="">Choose a patron</option>
                      @for (c of patronOptionsOf(p); track c.id) {
                        <option [value]="c.id">{{ c.name }}</option>
                      }
                    </select>
                    <button type="button" data-testid="person-patron-add" (click)="addPatron(p)"
                      [disabled]="patroning() === p.id" [attr.aria-label]="'Add patron for ' + p.name">Add patron</button>
                  </span>
                  <span class="merge">
                    <label class="sr-only" [attr.for]="'person-merge-into-' + p.id">Merge {{ p.name }} into</label>
                    <select [id]="'person-merge-into-' + p.id" data-testid="person-merge-into"
                      [value]="mergeChoices().get(p.id) ?? ''"
                      (change)="setMergeChoice(p.id, $any($event.target).value)">
                      <option value="">Merge into…</option>
                      @for (c of store.people(); track c.id) {
                        <option [value]="c.id">{{ c.name }}</option>
                      }
                    </select>
                    <button type="button" data-testid="person-merge" (click)="merge(p)"
                      [disabled]="merging() === p.id" [attr.aria-label]="'Merge ' + p.name">Merge</button>
                    <button type="button" data-testid="person-merge-undo" (click)="mergeUndo(p)"
                      [disabled]="merging() === p.id" [attr.aria-label]="'Undo the last merge into ' + p.name">Undo merge</button>
                  </span>
                  <span class="transfer">
                    <label class="sr-only" [attr.for]="'person-transfer-to-' + p.id">Transfer {{ p.name }} to sheet</label>
                    <input [id]="'person-transfer-to-' + p.id" data-testid="person-transfer-to" placeholder="sheet id"
                      [value]="transferTargets().get(p.id) ?? ''"
                      (input)="setTransferTarget(p.id, $any($event.target).value)" />
                    <button type="button" data-testid="person-transfer" (click)="transfer(p)"
                      [disabled]="transferring() === p.id" [attr.aria-label]="'Transfer ' + p.name">Transfer</button>
                    <button type="button" data-testid="person-transfer-undo" (click)="transferUndo(p)"
                      [disabled]="transferring() === p.id" [attr.aria-label]="'Undo the transfer of ' + p.name">Undo transfer</button>
                  </span>
                  @if (patronErrors().get(p.id); as err) {
                    <p role="alert" class="error" data-testid="person-patron-error">{{ err }}</p>
                  }
                  @if (rowErrors().get(p.id); as err) {
                    <p role="alert" class="error" data-testid="person-error">{{ err }}</p>
                  }
                </td>
                <td><app-person-plans [personId]="p.id" [personName]="p.name" /></td>
                <td><app-person-claims [personId]="p.id" [personName]="p.name" [person]="p" /></td>
              </tr>
            }
          </tbody>
        </table>
      } @else {
        <p data-testid="people-none">No one on this sheet yet.</p>
      }
    </section>
  `,
  styles: `
    .inline { display: flex; gap: 0.5rem; align-items: center; flex-wrap: wrap; }
    .error { color: #b00020; }
    table { border-collapse: collapse; margin-top: 1rem; }
    th, td { text-align: left; vertical-align: top; padding: 0.25rem 0.75rem; border-bottom: 1px solid #ccc; }
    td.num { text-align: right; }
    td[data-testid='person-name'] { white-space: pre; }
    tr.editing { background: #fff8d6; }
    .bulk { margin-top: 0.5rem; }
    .toggle { display: inline-flex; gap: 0.25rem; align-items: center; margin-top: 0.5rem; }
    .retire, .patron, .alias, .merge, .transfer { display: inline-flex; gap: 0.25rem; }
    .transfer input { width: 8rem; }
    .retire input { width: 7rem; }
    .sr-only { position: absolute; width: 1px; height: 1px; overflow: hidden; clip: rect(0 0 0 0); white-space: nowrap; }
  `,
})
export class People {
  /** The signed-in user\'s locale: how figures are shown. */
  protected readonly figLocale = inject(Session).locale;
  protected readonly store = inject(PeopleStore);
  protected readonly claims = inject(ClaimsStore);
  protected readonly voidReasons = inject(VoidReasonsStore);
  protected readonly pools = inject(PoolsStore);
  protected readonly rates = inject(RatesStore);
  protected readonly periods = inject(PeriodsStore);
  private readonly settings = inject(SettingsStore);
  private readonly crews = inject(CrewsStore);
  protected readonly session = inject(Session);
  /** The sheet's grades, for every grade select. */
  protected readonly grades = inject(GradesStore).codes;
  /** The people-list columns each user may switch off on their own screen. */
  protected readonly columnChoices: readonly { id: string; label: string }[] = [
    { id: 'aliases', label: 'Aliases' },
    { id: 'terms', label: 'Terms' },
    { id: 'contact', label: 'Contact' },
    { id: 'claimed', label: 'Claimed' },
    { id: 'due-total', label: 'Due' },
    { id: 'statement-count', label: 'Statements' },
    { id: 'stated-total', label: 'Last stated' },
    { id: 'statement-date', label: 'Stated on' },
    { id: 'retired', label: 'Retired' },
    { id: 'hold', label: 'On hold' },
    { id: 'overdue-count', label: 'Overdue' },
    { id: 'overdue-total', label: 'Overdue total' },
    { id: 'patrons', label: 'Patrons' },
    { id: 'backing', label: 'Backing' },
    { id: 'excess', label: 'Excess' },
  ];
  protected readonly columnsError = signal<string | null>(null);

  /** Whether the signed-in user's screen shows the people-list column. */
  protected shows(column: string): boolean {
    return !this.session.hiddenColumns().has(column);
  }

  /** Switches a people-list column on or off on the signed-in user's screen. */
  protected async setColumn(column: string, shown: boolean): Promise<void> {
    this.columnsError.set(null);
    try {
      await this.session.setColumnShown(column, shown);
    } catch (e) {
      this.columnsError.set(e instanceof Error ? e.message : 'The columns could not be saved.');
    }
  }
  protected readonly name = signal('');
  protected readonly grade = signal<string>('A');
  /** The date the form's grade is recorded from; blank for the sheet's today. */
  protected readonly gradeFrom = signal('');
  /** The person's own terms in days on the form; blank for none. */
  protected readonly terms = signal('');
  /** The date the terms on the form are recorded from; blank for the beginning of time. */
  protected readonly termsFrom = signal('');
  /** The person's contact on the form; blank for none. */
  protected readonly contact = signal('');
  /** The person's tags on the form, comma separated; blank for none. */
  protected readonly tags = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  private readonly editingId = signal<number | null>(null);
  /** The version of the person the open editor loaded; a save is made from it. */
  private readonly editingVersion = signal(0);
  /** The refusal of the last action on each person's row, until the next action on that row. */
  protected readonly rowErrors = signal<ReadonlyMap<number, string>>(new Map());
  /** Whether a bulk open is in flight. */
  protected readonly bulkOpening = signal(false);
  /** How many the last bulk open opened and refused; cleared while the next one runs. */
  protected readonly bulkOpenResult = signal<{ opened: number; refused: number } | null>(null);
  /** The refusal of the last bulk open, until the next one. */
  protected readonly bulkOpenError = signal<string | null>(null);
  /** Whether a bulk settle is in flight. */
  protected readonly bulkSettling = signal(false);
  /** How many the last bulk settle settled and refused; cleared while the next one runs. */
  protected readonly bulkSettleResult = signal<{ settled: number; refused: number } | null>(null);
  /** The refusal of the last bulk settle, until the next one. */
  protected readonly bulkSettleError = signal<string | null>(null);
  /**
   * The number of the sheet's last bulk-settle batch, null for none: while an as-of date is set, the
   * last of the batches made by then (the claims read as of that date carry only those).
   */
  protected readonly lastBatch = computed(() => {
    if (this.session.asOf() === null) return this.session.lastBatch();
    let last = 0;
    for (const c of this.claims.claims()) if (c.batch != null && c.batch > last) last = c.batch;
    return last || null;
  });
  /** The void reason (blank for none) the selected claims are voided with. */
  protected readonly bulkVoidReason = signal('');
  /** Whether a bulk void is in flight. */
  protected readonly bulkVoiding = signal(false);
  /** How many the last bulk void voided and refused; cleared while the next one runs. */
  protected readonly bulkVoidResult = signal<{ voided: number; refused: number } | null>(null);
  /** The refusal of the last bulk void, until the form changes or it is pressed again. */
  protected readonly bulkVoidError = signal<string | null>(null);
  /** The person (by id, blank for none chosen) the selected claims move to. */
  protected readonly bulkReassignTo = signal('');
  /** Whether a bulk move is in flight. */
  protected readonly bulkReassigning = signal(false);
  /** How many the last bulk move moved and refused; cleared while the next one runs. */
  protected readonly bulkReassignResult = signal<{ reassigned: number; refused: number } | null>(null);
  /** The refusal of the last bulk move, until the form changes or it is pressed again. */
  protected readonly bulkReassignError = signal<string | null>(null);
  /** The new date the selected claims are re-dated to. */
  protected readonly bulkRedateDate = signal('');
  /** Whether a bulk re-date is in flight. */
  protected readonly bulkRedating = signal(false);
  /** How many the last bulk re-date re-dated and refused; cleared while the next one runs. */
  protected readonly bulkRedateResult = signal<{ redated: number; refused: number } | null>(null);
  /** The refusal of the last bulk re-date, until the form changes or it is pressed again. */
  protected readonly bulkRedateError = signal<string | null>(null);
  /** The grade and from-date (blank for the sheet's today) of the bulk grade. */
  protected readonly bulkGradeValue = signal<string>('A');
  protected readonly bulkGradeFrom = signal('');
  /** Whether a bulk grade is in flight. */
  protected readonly bulkGrading = signal(false);
  /** How many the last bulk grade changed; cleared while the next one runs. */
  protected readonly bulkGraded = signal<number | null>(null);
  /** The refusal of the last bulk grade, until the form changes or it is pressed again. */
  protected readonly bulkGradeError = signal<string | null>(null);
  /** The date (blank for the sheet's today) of the bulk retire. */
  protected readonly bulkRetireFrom = signal('');
  /** Whether a bulk retire is in flight. */
  protected readonly bulkRetiring = signal(false);
  /** How many the last bulk retire retired; cleared while the next one runs. */
  protected readonly bulkRetired = signal<number | null>(null);
  /** The from-date (blank for the sheet's today) and to-date (blank for none) of the bulk hold. */
  protected readonly bulkHoldFrom = signal('');
  protected readonly bulkHoldTo = signal('');
  /** Whether a bulk hold is in flight. */
  protected readonly bulkHolding = signal(false);
  /** How many the last bulk hold held; cleared while the next one runs. */
  protected readonly bulkHeld = signal<number | null>(null);
  /** Unretires the person on the sheet's today; a refusal (anyone not retired) shows on their row. */
  protected async unretire(person: Person): Promise<void> {
    if (this.retiring() === person.id) return;
    this.setRowError(person.id, null);
    this.retiring.set(person.id);
    try {
      await this.store.unretire(person.id);
    } catch (e) {
      this.setRowError(person.id, e instanceof Error ? e.message : 'The person could not be unretired.');
    } finally {
      this.retiring.set(null);
    }
  }

  /** The person whose statement is being taken. */
  protected readonly stating = signal<number | null>(null);
  /** The flag reason and until-date typed on each person's row (blank until: the sheet's today). */
  protected readonly flagInputs = signal<ReadonlyMap<number, { reason: string; until: string }>>(new Map());
  /** The approver typed on each person's row. */
  protected readonly approverInputs = signal<ReadonlyMap<number, string>>(new Map());
  /** The person whose approver is being set. */
  protected readonly settingApprover = signal<number | null>(null);
  /** The person being flagged. */
  protected readonly flagging = signal<number | null>(null);
  /** The person whose watch is being toggled. */
  protected readonly watching = signal<number | null>(null);
  /** The person being retired. */
  protected readonly retiring = signal<number | null>(null);
  /** The person whose row grade is being saved. */
  protected readonly inlineGrading = signal<number | null>(null);
  /** The grade chosen on each row, until saved; a row without one shows the grade in force. */
  protected readonly inlineGrades = signal<ReadonlyMap<number, string>>(new Map());
  /** The person being held. */
  protected readonly holding = signal<number | null>(null);
  /** The hold dates typed on each person's row (blank from: the sheet's today; blank to: no end). */
  protected readonly holdDates = signal<ReadonlyMap<number, { from: string; to: string }>>(new Map());
  /** The person being given an alias. */
  protected readonly aliasing = signal<number | null>(null);
  /** The alias typed on each person's row. */
  protected readonly aliasInputs = signal<ReadonlyMap<number, string>>(new Map());
  /** The person naming a patron. */
  protected readonly patroning = signal<number | null>(null);
  /** The patron chosen on each person's row (a person's id, or blank). */
  protected readonly patronChoices = signal<ReadonlyMap<number, string>>(new Map());
  /** The refusal of the last patron named on each person's row, until the next action on that row. */
  protected readonly patronErrors = signal<ReadonlyMap<number, string>>(new Map());
  /** The person being merged into another. */
  protected readonly merging = signal<number | null>(null);
  /** The person chosen on each person's row to merge them into (a person's id, or blank). */
  protected readonly mergeChoices = signal<ReadonlyMap<number, string>>(new Map());
  /** The person being transferred to another sheet. */
  protected readonly transferring = signal<number | null>(null);
  /** The sheet id typed on each person's row to transfer them to. */
  protected readonly transferTargets = signal<ReadonlyMap<number, string>>(new Map());
  /** The person being moved in the list. */
  protected readonly moving = signal<number | null>(null);
  /** The retirement date typed on each person's row (blank for the sheet's today). */
  protected readonly retireDates = signal<ReadonlyMap<number, string>>(new Map());
  /** The as-of date typed beside each person's statement button (blank: the statement is taken now). */
  protected readonly statementDates = signal<ReadonlyMap<number, string>>(new Map());
  /**
   * The people listed: retired people only when "show retired" is on. A restricted user lists only
   * the person with their name and the people of the crews that person leads or belongs to (nobody
   * until the sheet's roles are read).
   */
  protected readonly shown = computed(() => {
    const visible = this.visibleIds();
    const people = this.store.people().filter((p) => visible === null || visible.has(p.id));
    return this.store.showRetired() ? people : people.filter((p) => !p.retired);
  });
  /** The ids a restricted user may see on the list; null when the user sees everyone. */
  private readonly visibleIds = computed<ReadonlySet<number> | null>(() => {
    const me = this.session.user();
    if (!this.settings.rolesLoaded()) return new Set();
    if (!this.settings.roles().some((r) => r.user === me && r.role === 'restricted')) return null;
    const mine = new Set(this.store.people().filter((p) => p.name === me).map((p) => p.id));
    const ids = new Set([...mine, ...this.store.addedHere()]);
    for (const c of this.crews.crews()) {
      const crewIds = [...(c.leadId === null ? [] : [c.leadId]), ...c.members.map((m) => m.personId)];
      if (crewIds.some((id) => mine.has(id))) for (const id of crewIds) ids.add(id);
    }
    return ids;
  });
  /** The sort each user chose for this screen (added, name, grade or due-total); added by default. */
  private readonly sortKeys = signal<ReadonlyMap<string, SortKey>>(new Map());
  /** The sort of the signed-in user on this screen. */
  protected readonly sortKey = computed<SortKey>(() => this.sortKeys().get(this.session.user() ?? '') ?? 'added');
  protected setSort(key: string): void {
    if (!SORT_KEYS.includes(key as SortKey)) return;
    const user = this.session.user() ?? '';
    this.sortKeys.update((m) => new Map(m).set(user, key as SortKey));
  }
  /**
   * The people listed, in the screen's sort. Only the screen's order: positions, rollups and every
   * action keep list order. The sort is stable, so equal keys keep list order.
   */
  protected readonly sorted = computed(() => {
    const list = this.shown();
    const key = this.sortKey();
    if (key === 'added') return list;
    const cmp = (a: string, b: string) => (a < b ? -1 : a > b ? 1 : 0);
    if (key === 'name') {
      const k = (p: Person) => p.name.trim().toLowerCase();
      return [...list].sort((a, b) => cmp(k(a), k(b)));
    }
    if (key === 'grade') {
      const order = this.grades();
      const k = (p: Person) => order.indexOf(this.gradeToday(p));
      return [...list].sort((a, b) => k(a) - k(b));
    }
    const due = this.dueCents();
    return [...list].sort((a, b) => {
      const x = due.get(a.id);
      const y = due.get(b.id);
      if (x === undefined || y === undefined) return x === undefined ? (y === undefined ? 0 : 1) : -1;
      return x < y ? -1 : x > y ? 1 : 0;
    });
  });
  /** The person whose editor is open, while they are still on the sheet. */
  protected readonly editing = computed(() => {
    const id = this.editingId();
    return id === null ? null : (this.store.people().find((p) => p.id === id) ?? null);
  });

  protected readonly totals = inject(DueTotals);
  private readonly dueCents = this.totals.dueCents;
  private readonly treeExport = inject(TreeExport);
  /** Whether the tree export is being read. */
  protected readonly exportingTree = signal(false);

  /** Each person's overdue claims that count: how many, and the sum in cents of their figures. */
  protected readonly overdue = this.totals.overdue;

  /** The sheet's overdue count and overdue-total, over everyone on it. */
  protected readonly overdueTotals = this.totals.overdueTotals;

  protected overdueTotalOf(person: Person): string {
    return fixed2(this.overdue().get(person.id)?.cents ?? 0n);
  }

  /** Everyone's due-total added up, skipping those that are n/a. */
  protected readonly dueTotal = this.totals.dueTotal;

  /** How far the sum of the person's figures is above the cap; 0.00 when not (or n/a). */
  protected excessOf(person: Person): string {
    return fixed2(this.totals.excessCents().get(person.id) ?? 0n);
  }

  /** The due of the person's open and pending claims that count, by age: 0–30, 31–60 and 61+ days. */
  protected agedOf(person: Person): { d30: string; d60: string; d61: string } {
    const b = this.totals.aged().get(person.id);
    return { d30: fixed2(b?.d30 ?? 0n), d60: fixed2(b?.d60 ?? 0n), d61: fixed2(b?.d61 ?? 0n) };
  }

  /** The due of the person's settled claims that count, at their frozen figures. */
  protected settledOf(person: Person): string {
    return fixed2(this.totals.splitCents().get(person.id)?.settled ?? 0n);
  }

  /**
   * The person's score: the settled figures of their claims that correct nothing divided by 100, minus 5 for every overdue claim of theirs
   * that counts, rounded half to even to a whole number.
   */
  protected scoreOf(person: Person): string {
    const settled = this.totals.splitCents().get(person.id)?.scored ?? 0n;
    const count = BigInt(this.overdue().get(person.id)?.count ?? 0);
    // settled is in cents, so the score is (settled - 5 * 100 * 100 per overdue claim) / 10000
    const num = settled - 50000n * count;
    const den = 10000n;
    let q = num / den;
    let r = num % den;
    if (r < 0n) {
      q -= 1n;
      r += den;
    }
    if (r * 2n > den || (r * 2n === den && q % 2n !== 0n)) q += 1n;
    return q.toString();
  }

  /**
   * The person's score band while both score thresholds are set: HIGH at or above the high one,
   * MID at or above the mid one, else LOW; blank while either is blank.
   */
  protected bandOf(person: Person): string {
    const mid = this.settings.scoreMid().trim();
    const high = this.settings.scoreHigh().trim();
    if (!mid || !high) return '';
    const score = BigInt(this.scoreOf(person));
    if (score >= BigInt(high)) return 'HIGH';
    if (score >= BigInt(mid)) return 'MID';
    return 'LOW';
  }

  /** The due of the person's open and pending claims that count. */
  protected openOf(person: Person): string {
    return fixed2(this.totals.splitCents().get(person.id)?.open ?? 0n);
  }

  protected dueOf(person: Person): string {
    const due = this.dueCents().get(person.id);
    return due === undefined ? NA : fixed2(due);
  }

  /**
   * Downloads everyone on the sheet, retired people included, in list order as CSV: name, the grade
   * in force today, the retired-from date or nothing, and the due-total as shown.
   */
  protected exportCsv(): void {
    const lines = ['name,grade,retired-from,due-total'];
    for (const p of this.store.people()) {
      lines.push([p.name, this.gradeToday(p), p.retiredFrom ?? '', this.dueOf(p)].map(csvField).join(','));
    }
    this.download(lines, `people-${this.session.sheetId() ?? 'sheet'}.csv`);
  }

  /**
   * Downloads the people of the whole tree as CSV: sheet, name, the grade in force on that sheet's today
   * and the due-total as that sheet shows it; this sheet's people first in list order, then the other
   * sheets of the tree (its ancestors and descendants) by sheet id, each in its own list order.
   */
  protected async exportTreeCsv(): Promise<void> {
    const sheetId = this.session.sheetId();
    if (!sheetId || this.exportingTree()) return;
    this.exportingTree.set(true);
    try {
      const lines = ['sheet,name,grade,due-total'];
      for (const p of this.store.people()) {
        lines.push([sheetId, p.name, this.gradeToday(p), this.dueOf(p)].map(csvField).join(','));
      }
      for (const l of await this.treeExport.otherSheets(sheetId)) {
        lines.push([l.sheet, l.name, l.grade, l.due].map(csvField).join(','));
      }
      this.download(lines, `tree-${sheetId}.csv`);
    } finally {
      this.exportingTree.set(false);
    }
  }

  /**
   * Downloads every claim on the sheet as CSV: people in list order, retired people included, each
   * person's claims oldest first, with the number, date, amount, due, status and period as shown.
   */
  protected exportClaimsCsv(): void {
    const lines = ['person,number,date,amount,due,status,period'];
    const byPerson = this.claims.byPerson();
    const late = this.totals.late();
    for (const p of this.store.people()) {
      for (const c of [...(byPerson.get(p.id) ?? [])].reverse()) {
        const cents = claimDueCents(c, this.rates.rateOn(gradeOn(p, c.date), c.date, c), this.settings.floorCentsOn(c.date), late);
        lines.push(
          [
            p.name,
            c.number == null ? '' : String(c.number),
            c.date,
            c.amount,
            cents === null ? NA : fixed2(cents),
            c.status,
            this.periods.periodOf(c.dueBy)?.name ?? '',
          ].map(csvField).join(','),
        );
      }
    }
    this.download(lines, `claims-${this.session.sheetId() ?? 'sheet'}.csv`);
  }

  /**
   * Downloads the period figures as CSV: one line per person and period, people in list order and
   * periods in the order added, with the figure (due-total) and carried as the person's row shows them.
   */
  protected exportPeriodsCsv(): void {
    const lines = ['person,period,figure,carried'];
    const periods = [...this.periods.periods()].sort((a, b) => a.id - b.id);
    for (const p of this.store.people()) {
      for (const per of periods) {
        lines.push(
          [p.name, per.name, this.totals.personPeriodTotal(per, p.id), this.totals.personPeriodCarried(per, p.id)]
            .map(csvField)
            .join(','),
        );
      }
    }
    this.download(lines, `periods-${this.session.sheetId() ?? 'sheet'}.csv`);
  }

  /**
   * Downloads the person's statement as CSV: a header line, then one line per claim of theirs bound by
   * their last statement, oldest first (by date, then as added), with the bound figure as the claim shows it.
   */
  protected exportStatement(person: Person): void {
    const bound = (this.claims.byPerson().get(person.id) ?? [])
      .filter((c) => c.stated)
      .sort((a, b) => (a.date < b.date ? -1 : a.date > b.date ? 1 : a.id - b.id));
    const lines = ['number,date,amount,figure,status'];
    for (const c of bound) {
      lines.push(
        [c.number ?? '', c.date, c.amount, c.settledDue ?? c.statedDue ?? NA, c.status].map(csvField).join(','),
      );
    }
    this.download(lines, `statement-${this.session.sheetId() ?? 'sheet'}-${person.id}.csv`);
  }

  /**
   * Downloads the person's row as CSV: a header line cell,value, then one line per cell with the
   * value as the row shows it.
   */
  protected exportPerson(person: Person): void {
    const loc = this.figLocale();
    const cells: [string, string][] = [
      ['person-name', this.shownName(person)],
      ['person-grade', this.gradeToday(person)],
      ['person-claimed', formatFigure(this.claims.claimed(person.id), loc)],
      ['person-due-total', formatFigure(this.dueOf(person), loc)],
      ['person-statement-count', String(person.statementCount)],
      ['person-overdue-total', formatFigure(this.overdueTotalOf(person), loc)],
      ['person-hold', person.held ? 'yes' : 'no'],
      ['person-retired', person.retired ? 'yes' : 'no'],
      ['person-aliases', this.aliasesOf(person)],
      ['person-score', this.scoreOf(person)],
    ];
    const lines = ['cell,value', ...cells.map(([c, v]) => [c, v].map(csvField).join(','))];
    this.download(lines, `person-${this.session.sheetId() ?? 'sheet'}-${person.id}.csv`);
  }

  /** Saves the lines, each ended by a line feed, as a CSV file of the given name. */
  private download(lines: readonly string[], fileName: string): void {
    const blob = new Blob([lines.join('\n') + '\n'], { type: 'text/csv;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = fileName;
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 0);
  }

  /** The person's aliases, sorted as names are compared, comma and space separated. */
  protected aliasesOf(person: Person): string {
    return (this.store.aliases().get(person.id) ?? []).join(', ');
  }

  protected setAliasInput(id: number, value: string): void {
    this.setRowError(id, null);
    this.aliasInputs.update((inputs) => new Map(inputs).set(id, value));
  }

  /** Gives the person the typed alias; a refusal shows on their row. */
  protected async addAlias(person: Person): Promise<void> {
    if (this.aliasing() === person.id) return;
    this.setRowError(person.id, null);
    const alias = (this.aliasInputs().get(person.id) ?? '').trim();
    if (!alias) {
      this.setRowError(person.id, 'Enter an alias.');
      return;
    }
    this.aliasing.set(person.id);
    try {
      await this.store.addAlias(person.id, alias);
      this.aliasInputs.update((inputs) => {
        const next = new Map(inputs);
        next.delete(person.id);
        return next;
      });
    } catch (e) {
      this.setRowError(person.id, e instanceof Error ? e.message : 'The alias could not be added.');
    } finally {
      this.aliasing.set(null);
    }
  }

  /**
   * The person's patrons with their shares, in the order named: 100.00 split equally, each share
   * rounded half to even to hundredths, the remainder going to the first named.
   */
  private sharesOf(person: Person): { id: number; share: bigint }[] {
    const ids = this.store.patrons().get(person.id) ?? [];
    if (ids.length === 0) return [];
    const n = BigInt(ids.length);
    let each = 10000n / n;
    const r = 10000n % n;
    if (r * 2n > n || (r * 2n === n && each % 2n === 1n)) each += 1n;
    return ids.map((id, i) => ({ id, share: i === 0 ? 10000n - each * (n - 1n) : each }));
  }

  /** The person's patrons as "<name> <share>", sorted by name, comma and space separated. */
  protected patronNamesOf(person: Person): string {
    const byId = new Map(this.store.people().map((p) => [p.id, p]));
    return this.sharesOf(person)
      .map((s) => ({ patron: byId.get(s.id), share: s.share }))
      .filter((s): s is { patron: Person; share: bigint } => s.patron !== undefined)
      .sort((a, b) => (a.patron.name < b.patron.name ? -1 : a.patron.name > b.patron.name ? 1 : 0))
      .map((s) => `${this.shownName(s.patron)} ${fixed2(s.share)}`)
      .join(', ');
  }

  /**
   * The person's backing: the sum over their patrons of the patron's settled figure (over their
   * SETTLED claims dated within the 90 days up to and including the sheet's today, each at its frozen
   * figure) times their share divided by 100, rounded half to even; 0.00 with none.
   */
  protected backingOf(person: Person): string {
    const today = this.session.today();
    if (!today) return fixed2(0n);
    const from = addDays(today, -89);
    const byPerson = this.claims.byPerson();
    let product = 0n;
    for (const { id, share } of this.sharesOf(person)) {
      let cents = 0n;
      for (const c of byPerson.get(id) ?? []) {
        if (c.status !== 'SETTLED' || c.settledDue === null) continue;
        if (c.date < from || c.date > today) continue;
        cents += hundredths(c.settledDue);
      }
      product += cents * share;
    }
    return fixed2(halfEven(product, 10000n));
  }

  /** Who the person may still name as a patron: anyone else on the sheet not already named. */
  protected patronOptionsOf(person: Person): Person[] {
    const named = new Set(this.store.patrons().get(person.id) ?? []);
    return this.store.people().filter((p) => p.id !== person.id && !named.has(p.id));
  }

  protected setPatronChoice(id: number, value: string): void {
    this.setPatronError(id, null);
    this.setRowError(id, null);
    this.patronChoices.update((choices) => new Map(choices).set(id, value));
  }

  /** Names the chosen person as the person's patron; a refusal shows on their row. */
  protected async addPatron(person: Person): Promise<void> {
    if (this.patroning() === person.id) return;
    this.setPatronError(person.id, null);
    this.setRowError(person.id, null);
    const choice = this.patronChoices().get(person.id) ?? '';
    if (!choice) {
      this.setPatronError(person.id, 'Choose a patron.');
      return;
    }
    this.patroning.set(person.id);
    try {
      await this.store.addPatron(person.id, Number(choice));
      this.patronChoices.update((choices) => {
        const next = new Map(choices);
        next.delete(person.id);
        return next;
      });
    } catch (e) {
      this.setPatronError(person.id, e instanceof Error ? e.message : 'The patron could not be added.');
    } finally {
      this.patroning.set(null);
    }
  }

  private setPatronError(id: number, error: string | null): void {
    this.patronErrors.update((errors) => {
      const next = new Map(errors);
      if (error === null) next.delete(id);
      else next.set(id, error);
      return next;
    });
  }

  /** Takes a statement of the person; a refusal shows on their row. */
  /** Opens the selected claims together and shows how many were opened and refused. */
  protected async bulkOpen(): Promise<void> {
    if (this.bulkOpening()) return;
    this.bulkOpenResult.set(null);
    this.bulkOpenError.set(null);
    this.bulkOpening.set(true);
    try {
      this.bulkOpenResult.set(await this.claims.bulkOpen());
    } catch (e) {
      this.bulkOpenError.set(e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.bulkOpening.set(false);
    }
  }

  /** Gives the selected people the grade from the from-date and shows how many were changed. */
  protected async bulkGrade(): Promise<void> {
    if (this.bulkGrading()) return;
    this.bulkGraded.set(null);
    this.bulkGradeError.set(null);
    for (const id of this.store.selected()) this.setRowError(id, null);
    this.bulkGrading.set(true);
    try {
      this.bulkGraded.set(await this.store.bulkGrade(this.bulkGradeValue(), this.bulkGradeFrom().trim()));
    } catch (e) {
      this.bulkGradeError.set(e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.bulkGrading.set(false);
    }
  }

  /** Holds the selected people from the from-date to the to-date and shows how many were held. */
  protected async bulkHold(): Promise<void> {
    if (this.bulkHolding()) return;
    this.bulkHeld.set(null);
    this.bulkGradeError.set(null);
    for (const id of this.store.selected()) this.setRowError(id, null);
    this.bulkHolding.set(true);
    try {
      this.bulkHeld.set(await this.store.bulkHold(this.bulkHoldFrom().trim(), this.bulkHoldTo().trim()));
    } catch (e) {
      this.bulkGradeError.set(e instanceof Error ? e.message : 'The people could not be held.');
    } finally {
      this.bulkHolding.set(false);
    }
  }

  /** Retires the selected people from the date and shows how many were retired. */
  protected async bulkRetire(): Promise<void> {
    if (this.bulkRetiring()) return;
    this.bulkRetired.set(null);
    this.bulkGradeError.set(null);
    for (const id of this.store.selected()) this.setRowError(id, null);
    this.bulkRetiring.set(true);
    try {
      this.bulkRetired.set(await this.store.bulkRetire(this.bulkRetireFrom().trim()));
    } catch (e) {
      this.bulkGradeError.set(e instanceof Error ? e.message : 'The people could not be retired.');
    } finally {
      this.bulkRetiring.set(false);
    }
  }

  /** Moves the selected claims to the chosen person and shows how many were moved and refused. */
  protected async bulkRedate(): Promise<void> {
    if (this.bulkRedating()) return;
    this.bulkRedateResult.set(null);
    this.bulkRedateError.set(null);
    this.bulkRedating.set(true);
    try {
      const date = this.bulkRedateDate();
      if (!date) throw new Error('Enter the new date for the selected claims.');
      this.bulkRedateResult.set(await this.claims.bulkRedate(date));
    } catch (e) {
      this.bulkRedateError.set(e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.bulkRedating.set(false);
    }
  }

  protected async bulkReassign(): Promise<void> {
    if (this.bulkReassigning()) return;
    this.bulkReassignResult.set(null);
    this.bulkReassignError.set(null);
    this.bulkReassigning.set(true);
    try {
      const to = this.bulkReassignTo();
      if (!to) throw new Error('Choose a person to move the claims to.');
      this.bulkReassignResult.set(await this.claims.bulkReassign(Number(to)));
    } catch (e) {
      this.bulkReassignError.set(e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.bulkReassigning.set(false);
    }
  }

  /** Voids the selected claims together and shows how many were voided and refused. */
  protected async bulkVoid(): Promise<void> {
    if (this.bulkVoiding()) return;
    this.bulkVoidResult.set(null);
    this.bulkVoidError.set(null);
    this.bulkVoiding.set(true);
    try {
      const reason = this.voidReasons.required() ? this.bulkVoidReason() : '';
      this.bulkVoidResult.set(await this.claims.bulkVoid(reason));
      this.bulkVoidReason.set('');
      void this.voidReasons.refresh();
    } catch (e) {
      this.bulkVoidError.set(e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.bulkVoiding.set(false);
    }
  }

  /** Settles the selected claims together and shows how many were settled and refused. */
  protected async bulkSettle(): Promise<void> {
    if (this.bulkSettling()) return;
    this.bulkSettleResult.set(null);
    this.bulkSettleError.set(null);
    this.bulkSettling.set(true);
    try {
      this.bulkSettleResult.set(await this.claims.bulkSettle());
    } catch (e) {
      this.bulkSettleError.set(e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.bulkSettling.set(false);
    }
  }

  protected async statement(person: Person): Promise<void> {
    if (this.stating() === person.id) return;
    this.setRowError(person.id, null);
    this.stating.set(person.id);
    try {
      await this.store.statement(person.id, (this.statementDates().get(person.id) ?? '').trim());
    } catch (e) {
      this.setRowError(person.id, e instanceof Error ? e.message : 'The statement could not be taken.');
    } finally {
      this.statementDates.update((dates) => {
        const next = new Map(dates);
        next.delete(person.id);
        return next;
      });
      this.stating.set(null);
    }
  }

  /** Cancels the person's last statement; a refusal shows on their row. */
  protected async cancelStatement(person: Person): Promise<void> {
    if (this.stating() === person.id) return;
    this.setRowError(person.id, null);
    this.stating.set(person.id);
    try {
      await this.store.cancelStatement(person.id);
    } catch (e) {
      this.setRowError(person.id, e instanceof Error ? e.message : 'The statement could not be cancelled.');
    } finally {
      this.stating.set(null);
    }
  }

  /** The person's flag reason while it is in force on the sheet's today (on or before its until-date); blank otherwise. */
  protected flagShown(person: Person): string {
    const today = this.session.today();
    if (!person.flagReason || !person.flagUntil || !today) return '';
    return today <= person.flagUntil ? person.flagReason : '';
  }

  protected setFlagInput(id: number, field: 'reason' | 'until', value: string): void {
    this.setRowError(id, null);
    this.flagInputs.update((inputs) => {
      const was = inputs.get(id) ?? { reason: '', until: '' };
      return new Map(inputs).set(id, { ...was, [field]: value });
    });
  }

  /** Flags the person with the reason and until-date typed on their row; a refusal shows on their row. */
  protected async flag(person: Person): Promise<void> {
    if (this.flagging() === person.id) return;
    this.setRowError(person.id, null);
    this.flagging.set(person.id);
    try {
      const input = this.flagInputs().get(person.id) ?? { reason: '', until: '' };
      await this.store.flag(person.id, input.reason.trim(), input.until.trim());
      this.flagInputs.update((all) => {
        const next = new Map(all);
        next.delete(person.id);
        return next;
      });
    } catch (e) {
      this.setRowError(person.id, e instanceof Error ? e.message : 'The person could not be flagged.');
    } finally {
      this.flagging.set(null);
    }
  }

  protected setApproverInput(id: number, value: string): void {
    this.setRowError(id, null);
    this.approverInputs.update((inputs) => new Map(inputs).set(id, value));
  }

  /** Sets the person's approver to the user typed on their row; a refusal shows on their row. */
  protected async saveApprover(person: Person): Promise<void> {
    if (this.settingApprover() === person.id) return;
    this.setRowError(person.id, null);
    this.settingApprover.set(person.id);
    try {
      await this.store.setApprover(person.id, (this.approverInputs().get(person.id) ?? '').trim());
      this.approverInputs.update((all) => {
        const next = new Map(all);
        next.delete(person.id);
        return next;
      });
    } catch (e) {
      this.setRowError(person.id, e instanceof Error ? e.message : 'The approver could not be set.');
    } finally {
      this.settingApprover.set(null);
    }
  }

  protected setHoldDate(id: number, field: 'from' | 'to', value: string): void {
    this.setRowError(id, null);
    this.holdDates.update((dates) => {
      const was = dates.get(id) ?? { from: '', to: '' };
      return new Map(dates).set(id, { ...was, [field]: value });
    });
  }

  /** Adds a hold to the person from the dates typed on their row; a refusal shows on their row. */
  protected async hold(person: Person): Promise<void> {
    if (this.holding() === person.id) return;
    this.setRowError(person.id, null);
    this.holding.set(person.id);
    try {
      const dates = this.holdDates().get(person.id) ?? { from: '', to: '' };
      await this.store.hold(person.id, dates.from.trim(), dates.to.trim());
      this.holdDates.update((all) => {
        const next = new Map(all);
        next.delete(person.id);
        return next;
      });
    } catch (e) {
      this.setRowError(person.id, e instanceof Error ? e.message : 'The hold could not be changed.');
    } finally {
      this.holding.set(null);
    }
  }

  protected setStatementDate(id: number, value: string): void {
    this.setRowError(id, null);
    this.statementDates.update((dates) => new Map(dates).set(id, value));
  }

  protected setInlineGrade(id: number, value: string): void {
    this.setRowError(id, null);
    this.inlineGrades.update((grades) => new Map(grades).set(id, value));
  }

  /**
   * Saves the grade chosen on the person's row from the sheet's today, exactly as the person form
   * would save it with the person's other values unchanged; a refusal shows on their row.
   */
  protected async saveInlineGrade(person: Person): Promise<void> {
    if (this.inlineGrading() === person.id) return;
    this.setRowError(person.id, null);
    this.inlineGrading.set(person.id);
    try {
      await this.store.edit(person.id, person.version, {
        name: person.name,
        grade: this.inlineGrades().get(person.id) ?? this.gradeToday(person),
        gradeFrom: '',
        terms: person.terms ?? '',
        contact: person.contact ?? '',
        tags: person.tags ?? '',
      });
      this.inlineGrades.update((grades) => {
        const next = new Map(grades);
        next.delete(person.id);
        return next;
      });
    } catch (e) {
      this.setRowError(person.id, e instanceof Error ? e.message : 'The grade could not be saved.');
    } finally {
      this.inlineGrading.set(null);
    }
  }

  protected setRetireDate(id: number, value: string): void {
    this.setRowError(id, null);
    this.retireDates.update((dates) => new Map(dates).set(id, value));
  }

  /** Toggles whether the signed-in user watches the person; a refusal shows on their row. */
  protected async watch(person: Person): Promise<void> {
    if (this.watching() === person.id) return;
    this.setRowError(person.id, null);
    this.watching.set(person.id);
    try {
      await this.store.watch(person.id, !this.store.watched().has(person.id));
    } catch (e) {
      this.setRowError(person.id, e instanceof Error ? e.message : 'The watch could not be changed.');
    } finally {
      this.watching.set(null);
    }
  }

  /** Swaps the person with the one above or below them in the list; a refusal shows on their row. */
  protected async move(person: Person, direction: 'up' | 'down'): Promise<void> {
    if (this.moving() === person.id) return;
    this.setRowError(person.id, null);
    this.moving.set(person.id);
    try {
      await this.store.move(person.id, direction);
    } catch (e) {
      this.setRowError(person.id, e instanceof Error ? e.message : 'The person could not be moved.');
    } finally {
      this.moving.set(null);
    }
  }

  /** Retires the person from the typed date (blank for the sheet's today); a refusal shows on their row. */
  protected async retire(person: Person): Promise<void> {
    if (this.retiring() === person.id) return;
    this.setRowError(person.id, null);
    this.retiring.set(person.id);
    try {
      await this.store.retire(person.id, (this.retireDates().get(person.id) ?? '').trim());
      this.retireDates.update((dates) => {
        const next = new Map(dates);
        next.delete(person.id);
        return next;
      });
    } catch (e) {
      this.setRowError(person.id, e instanceof Error ? e.message : 'The person could not be retired.');
    } finally {
      this.retiring.set(null);
    }
  }

  protected setMergeChoice(id: number, value: string): void {
    this.setRowError(id, null);
    this.mergeChoices.update((choices) => new Map(choices).set(id, value));
  }

  /** Merges the person into the one chosen on their row; a refusal shows on their row. */
  protected async merge(person: Person): Promise<void> {
    if (this.merging() === person.id) return;
    this.setRowError(person.id, null);
    const choice = this.mergeChoices().get(person.id) ?? '';
    if (!choice) {
      this.setRowError(person.id, 'Choose the person to merge into.');
      return;
    }
    this.merging.set(person.id);
    try {
      await this.store.merge(person.id, Number(choice));
      this.mergeChoices.update((choices) => {
        const next = new Map(choices);
        next.delete(person.id);
        return next;
      });
    } catch (e) {
      this.setRowError(person.id, e instanceof Error ? e.message : 'The person could not be merged.');
    } finally {
      this.merging.set(null);
    }
  }

  /** Undoes the last merge into the person; a refusal shows on their row. */
  protected async mergeUndo(person: Person): Promise<void> {
    if (this.merging() === person.id) return;
    this.setRowError(person.id, null);
    this.merging.set(person.id);
    try {
      await this.store.mergeUndo(person.id);
    } catch (e) {
      this.setRowError(person.id, e instanceof Error ? e.message : 'The merge could not be undone.');
    } finally {
      this.merging.set(null);
    }
  }

  protected setTransferTarget(id: number, value: string): void {
    this.setRowError(id, null);
    this.transferTargets.update((targets) => new Map(targets).set(id, value));
  }

  /** Transfers the person to the sheet typed on their row; a refusal shows on their row. */
  protected async transfer(person: Person): Promise<void> {
    if (this.transferring() === person.id) return;
    this.setRowError(person.id, null);
    const target = (this.transferTargets().get(person.id) ?? '').trim();
    if (!target) {
      this.setRowError(person.id, 'Enter the id of the sheet to transfer to.');
      return;
    }
    this.transferring.set(person.id);
    try {
      await this.store.transfer(person.id, target);
      this.transferTargets.update((targets) => {
        const next = new Map(targets);
        next.delete(person.id);
        return next;
      });
    } catch (e) {
      this.setRowError(person.id, e instanceof Error ? e.message : 'The person could not be transferred.');
    } finally {
      this.transferring.set(null);
    }
  }

  /** Undoes the transfer that brought the person here; a refusal shows on their row. */
  protected async transferUndo(person: Person): Promise<void> {
    if (this.transferring() === person.id) return;
    this.setRowError(person.id, null);
    this.transferring.set(person.id);
    try {
      await this.store.transferUndo(person.id);
    } catch (e) {
      this.setRowError(person.id, e instanceof Error ? e.message : 'The transfer could not be undone.');
    } finally {
      this.transferring.set(null);
    }
  }

  private setRowError(id: number, error: string | null): void {
    if (error === null && this.patronErrors().has(id)) this.setPatronError(id, null);
    this.rowErrors.update((errors) => {
      const next = new Map(errors);
      if (error === null) next.delete(id);
      else next.set(id, error);
      return next;
    });
  }

  protected open(person: Person): void {
    this.setRowError(person.id, null);
    this.editingId.set(person.id);
    this.editingVersion.set(person.version);
    this.name.set(person.name);
    this.grade.set(this.gradeToday(person));
    this.gradeFrom.set('');
    this.terms.set(person.terms ?? '');
    this.termsFrom.set('');
    this.contact.set(person.contact ?? '');
    this.tags.set(personTagsOf(person).join(', '));
    this.error.set(null);
  }

  protected cancel(): void {
    this.reset();
  }

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const values = { name: this.name().trim(), grade: this.grade(), gradeFrom: this.gradeFrom().trim(), terms: this.terms().trim(), termsFrom: this.termsFrom().trim(), contact: this.contact().trim(), tags: this.tags().trim() };
    if (!values.name.trim()) {
      this.error.set('Enter a name.');
      return;
    }
    this.busy.set(true);
    try {
      const editing = this.editing();
      if (editing) await this.store.edit(editing.id, this.editingVersion(), values);
      else await this.store.add(values);
      this.reset();
    } catch (e) {
      const message = e instanceof Error ? e.message : 'The change could not be saved.';
      if (this.editing()) {
        // a refused save closes the editor (the person is left as stored); opening it again edits
        // from the stored values
        this.reset();
      } else if (e instanceof PersonConflict) {
        this.name.set(e.current.name);
        this.grade.set(this.gradeToday(e.current));
        this.terms.set(e.current.terms ?? '');
        this.contact.set(e.current.contact ?? '');
        this.tags.set(personTagsOf(e.current).join(', '));
      }
      this.error.set(message);
    } finally {
      this.busy.set(false);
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
    this.tags.set('');
    this.error.set(null);
  }

  /**
   * The person's timeline: one line per dated thing about them, in date order; on one date their grade
   * changes, then claims (by their line), then holds, then retirements, then unretirements.
   */
  protected timelineOf(person: Person): string[] {
    const items: { date: string; kind: number; seq: number; text: string }[] = [];
    let seq = 0;
    for (const g of person.grades ?? []) {
      if (g.from) items.push({ date: g.from, kind: 0, seq: seq++, text: `grade ${g.grade}` });
    }
    for (const c of this.claims.byPerson().get(person.id) ?? []) {
      items.push({ date: c.date, kind: 1, seq: 0, text: `claim ${c.amount} ${c.status}` });
    }
    for (const h of person.holds ?? []) {
      items.push({ date: h.from, kind: 2, seq: seq++, text: h.to ? `hold to ${h.to}` : 'hold' });
    }
    for (const r of person.retirements ?? []) items.push({ date: r.from, kind: 3, seq: seq++, text: 'retired' });
    if (person.retiredFrom) items.push({ date: person.retiredFrom, kind: 3, seq: seq++, text: 'retired' });
    for (const r of person.retirements ?? []) items.push({ date: r.to, kind: 4, seq: seq++, text: 'unretired' });
    items.sort((a, b) => (a.date < b.date ? -1 : a.date > b.date ? 1 : a.kind - b.kind || a.seq - b.seq || (a.text < b.text ? -1 : a.text > b.text ? 1 : 0)));
    return items.map((i) => `${i.date} ${i.text}`);
  }

  /** The person's tags as shown: sorted, comma and space separated. */
  protected shownTags(person: Person): string {
    return personTagsOf(person).join(', ');
  }

  /** The person's name with their grade in force on the sheet's today. */
  protected shownName(person: Person): string {
    return nameWithGrade(person, this.session.today() ?? '');
  }

  /** The person's grade in force on the sheet's today. */
  protected gradeToday(person: Person): string {
    return gradeOn(person, this.session.today() ?? '');
  }
}

/** The numerator divided by the (positive) denominator, rounded half to even. */
function halfEven(num: bigint, den: bigint): bigint {
  if (num < 0n) return -halfEven(-num, den);
  const q = num / den;
  const r = num % den;
  return r * 2n > den || (r * 2n === den && q % 2n === 1n) ? q + 1n : q;
}
