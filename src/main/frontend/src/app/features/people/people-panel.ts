import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal, WritableSignal } from '@angular/core';
import { Claims, cents, money } from '../../core/claims';
import { Grade, People, Person, gradeOn, nameWithGrade, personTagsOf } from '../../core/people';
import { Grades } from '../../core/grades';
import { Figures } from '../../core/figures';
import { Periods } from '../../core/periods';
import { Rates } from '../../core/rates';
import { Session } from '../../core/session';
import { TreeSearch } from '../../core/tree-search';
import { COLUMNS, Column, UserColumns } from '../../core/user-columns';
import { Settings } from '../../core/settings';
import { Crews } from '../../core/crews';
import { Pools } from '../../core/pools';
import { PoolCuts } from '../../core/pool-cuts';
import { VoidReasons } from '../../core/void-reasons';
import { PersonClaims } from '../claims/person-claims';
import { PersonPlans } from '../plans/person-plans';
import { GeneratePlansBox } from '../plans/generate-plans-box';
import { QuickAddBar } from '../quick-add/quick-add-bar';
import { PasteClaimsBox } from '../paste-claims/paste-claims-box';
import { ImportPeopleBox } from '../import-people/import-people-box';
import { SnapshotCompareBox } from '../snapshot-compare/snapshot-compare-box';

const SORT_KEYS = ['added', 'name', 'grade', 'due-total'] as const;
type SortKey = (typeof SORT_KEYS)[number];

/** Compares two sort keys ascending; null (n/a) sorts last. */
function compareKeys(a: string | number | null, b: string | number | null): number {
  if (a === null || b === null) return a === b ? 0 : a === null ? 1 : -1;
  return a < b ? -1 : a > b ? 1 : 0;
}

// The people on the sheet: a form that adds a person or edits the one opened, and the list.
@Component({
  selector: 'app-people-panel',
  imports: [PersonClaims, PersonPlans, GeneratePlansBox, QuickAddBar, PasteClaimsBox, ImportPeopleBox, SnapshotCompareBox],
  template: `
    <section aria-labelledby="people-heading">
      <h2 id="people-heading">People</h2>
      <p>Claimed total <strong data-testid="rollup-claimed-total">{{ money(claims.total()) }}</strong></p>
      <p>Due total <strong data-testid="rollup-due-total">{{ money(dueTotal()) }}</strong></p>
      <p>
        Overdue <strong data-testid="rollup-overdue-count">{{ sheetOverdue().count }}</strong>
        totalling <strong data-testid="rollup-overdue-total">{{ money(sheetOverdue().total) }}</strong>
      </p>
      <p>
        Settled total <strong data-testid="rollup-settled-total">{{ money(figures.sheetSplit().settled) }}</strong>
        — open total <strong data-testid="rollup-open-total">{{ money(figures.sheetSplit().open) }}</strong>
      </p>
      <p>Cut total <strong data-testid="rollup-cut-total">{{ poolCuts.sheetTotalMoney() }}</strong></p>
      <p>
        Aged 0–30 <strong data-testid="rollup-aged-0-30">{{ money(figures.sheetAged().upTo30) }}</strong>
        — 31–60 <strong data-testid="rollup-aged-31-60">{{ money(figures.sheetAged().upTo60) }}</strong>
        — 61+ <strong data-testid="rollup-aged-61">{{ money(figures.sheetAged().over60) }}</strong>
      </p>
      @if (figures.tagDues().length) {
        <ul aria-label="Due total by tag" data-testid="tag-due-totals">
          @for (t of figures.tagDues(); track t.tag) {
            <li>Tag {{ t.tag }}: due total <strong [attr.data-testid]="'tag-' + t.tag + '-due-total'">{{ money(t.due) }}</strong></li>
          }
        </ul>
      }
      @if (figures.monthDues().length) {
        <ul aria-label="Due total by month" data-testid="month-due-totals">
          @for (m of figures.monthDues(); track m.month) {
            <li>Month {{ m.month }}: due total <strong [attr.data-testid]="'month-' + m.month + '-due-total'">{{ money(m.due) }}</strong></li>
          }
        </ul>
      }
      <form (submit)="submit($event)">
        <label for="person-name">Name</label>
        <input
          id="person-name"
          data-testid="person-form-name"
          [value]="name()"
          (input)="name.set(value($event)); error.set('')"
        />
        <label for="person-grade">Grade</label>
        <select
          id="person-grade"
          data-testid="person-form-grade"
          [value]="grade()"
          (change)="grade.set(gradeOf($event)); error.set('')"
        >
          @for (g of grades(); track g) {
            <option [value]="g" [selected]="g === grade()">{{ g }}</option>
          }
        </select>
        @if (editing()) {
          <label for="person-grade-from">Grade from</label>
          <input
            id="person-grade-from"
            type="date"
            data-testid="person-form-grade-from"
            aria-describedby="person-grade-from-hint"
            [value]="gradeFrom()"
            (input)="gradeFrom.set(value($event)); error.set('')"
          />
          <span id="person-grade-from-hint">Blank: the sheet's today ({{ realToday() }})</span>
        }
        <label for="person-terms">Terms (days)</label>
        <input
          id="person-terms"
          inputmode="numeric"
          data-testid="person-form-terms"
          aria-describedby="person-terms-hint"
          [value]="terms()"
          (input)="terms.set(value($event)); error.set('')"
        />
        <span id="person-terms-hint">Blank: none of their own</span>
        <label for="person-terms-from">Terms from</label>
        <input
          id="person-terms-from"
          type="date"
          data-testid="person-form-terms-from"
          aria-describedby="person-terms-from-hint"
          [value]="termsFrom()"
          (input)="termsFrom.set(value($event)); error.set('')"
        />
        <span id="person-terms-from-hint">Blank: from the beginning of time</span>
        <label for="person-contact">Contact</label>
        <input
          id="person-contact"
          data-testid="person-form-contact"
          aria-describedby="person-contact-hint"
          [value]="contact()"
          (input)="contact.set(value($event)); error.set('')"
        />
        <span id="person-contact-hint">Blank: none; must not be another person's on this sheet</span>
        <label for="person-tags">Tags (comma separated)</label>
        <input
          id="person-tags"
          data-testid="person-form-tags"
          aria-describedby="person-tags-hint"
          [value]="tags()"
          (input)="tags.set(value($event)); error.set('')"
        />
        <span id="person-tags-hint">Blank: none</span>
        <button type="submit" data-testid="person-form-submit" [attr.aria-busy]="busy()">
          {{ editing() ? 'Save person' : 'Add person' }}
        </button>
        @if (editing()) {
          <button type="button" data-testid="person-form-cancel" (click)="reset()">Cancel</button>
        }
      </form>
      @if (error()) {
        <p role="alert" data-testid="person-form-error">{{ error() }}</p>
      }
      <app-quick-add-bar />
      <app-paste-claims-box />
      <app-generate-plans-box />
      <app-import-people-box />
      <app-snapshot-compare-box />
      <p>
        <button type="button" data-testid="export-people" (click)="exportCsv()">Export people (CSV)</button>
        <button type="button" data-testid="export-claims" (click)="exportClaimsCsv()">Export claims (CSV)</button>
        <button type="button" data-testid="export-periods" (click)="exportPeriodsCsv()">Export periods (CSV)</button>
        <button type="button" data-testid="export-tree" (click)="exportTreeCsv()">Export tree people (CSV)</button>
        @if (treeError()) {
          <span role="alert" data-testid="export-tree-error">{{ treeError() }}</span>
        }
      </p>
      <p>
        <input
          id="show-retired"
          type="checkbox"
          data-testid="show-retired"
          [checked]="people.showRetired()"
          (change)="people.showRetired.set(checked($event))"
        />
        <label for="show-retired">Show retired</label>
      </p>
      <p>
        <label for="sort-by">Sort people by</label>
        <select
          id="sort-by"
          data-testid="sort-by"
          [value]="sortKey()"
          (change)="sortKey.set(sortKeyOf($event))"
        >
          <option value="added">added</option>
          <option value="name">name</option>
          <option value="grade">grade</option>
          <option value="due-total">due-total</option>
        </select>
      </p>
      <p>
        <button
          type="button"
          data-testid="bulk-open"
          [attr.aria-busy]="bulkOpening()"
          (click)="bulkOpen()"
        >
          Open selected claims
        </button>
        @if (bulkOpenResult(); as r) {
          <span role="status">
            opened <strong data-testid="bulk-opened">{{ r.opened }}</strong>,
            refused <strong data-testid="bulk-refused">{{ r.refused }}</strong>
          </span>
        }
      </p>
      @if (bulkOpenError()) {
        <p role="alert" data-testid="bulk-open-error">{{ bulkOpenError() }}</p>
      }
      <p>
        <button
          type="button"
          data-testid="bulk-settle"
          [attr.aria-busy]="bulkSettling()"
          (click)="bulkSettle()"
        >
          Settle selected claims
        </button>
        <span>Last batch <strong data-testid="bulk-settle-batch">{{ claims.lastBatch() }}</strong></span>
        @if (bulkSettleResult(); as r) {
          <span role="status">
            settled <strong data-testid="bulk-settled">{{ r.settled }}</strong>,
            refused <strong data-testid="bulk-settle-refused">{{ r.refused }}</strong>
          </span>
        }
      </p>
      @if (bulkSettleError()) {
        <p role="alert" data-testid="bulk-settle-error">{{ bulkSettleError() }}</p>
      }
      <p>
        <label for="bulk-reassign-to">Move selected claims to</label>
        <select
          id="bulk-reassign-to"
          data-testid="bulk-reassign-to"
          (change)="bulkReassignTo.set(choice($event)); bulkReassignError.set('')"
        >
          <option value="" [selected]="!bulkReassignTo()">Choose a person</option>
          @for (o of people.list(); track o.id) {
            <option [value]="o.id" [selected]="bulkReassignTo() === o.id">{{ o.name }}</option>
          }
        </select>
        <button
          type="button"
          data-testid="bulk-reassign"
          [attr.aria-busy]="bulkReassigning()"
          (click)="bulkReassign()"
        >
          Move selected claims
        </button>
        @if (bulkReassignResult(); as r) {
          <span role="status">
            moved <strong data-testid="bulk-reassigned">{{ r.reassigned }}</strong>,
            refused <strong data-testid="bulk-reassign-refused">{{ r.refused }}</strong>
          </span>
        }
      </p>
      @if (bulkReassignError()) {
        <p role="alert" data-testid="bulk-reassign-error">{{ bulkReassignError() }}</p>
      }
      <p>
        <label for="bulk-redate-date">Re-date selected claims to</label>
        <input
          id="bulk-redate-date"
          type="date"
          data-testid="bulk-redate-date"
          [value]="bulkRedateDate()"
          (input)="bulkRedateDate.set(inputValue($event)); bulkRedateError.set('')"
        />
        <button
          type="button"
          data-testid="bulk-redate"
          [attr.aria-busy]="bulkRedating()"
          (click)="bulkRedate()"
        >
          Re-date selected claims
        </button>
        @if (bulkRedateResult(); as r) {
          <span role="status">
            re-dated <strong data-testid="bulk-redated">{{ r.redated }}</strong>,
            refused <strong data-testid="bulk-redate-refused">{{ r.refused }}</strong>
          </span>
        }
      </p>
      @if (bulkRedateError()) {
        <p role="alert" data-testid="bulk-redate-error">{{ bulkRedateError() }}</p>
      }
      <p>
        @if (voidReasons.list().length) {
          <label for="bulk-void-reason">Void reason</label>
          <select
            id="bulk-void-reason"
            data-testid="bulk-void-reason"
            (change)="bulkVoidReason.set(choice($event)); bulkVoidError.set('')"
          >
            <option value="" [selected]="!bulkVoidReason()">Choose a reason</option>
            @for (r of voidReasons.list(); track r) {
              <option [value]="r" [selected]="bulkVoidReason() === r">{{ r }}</option>
            }
          </select>
        }
        <button
          type="button"
          data-testid="bulk-void"
          [attr.aria-busy]="bulkVoiding()"
          (click)="bulkVoid()"
        >
          Void selected claims
        </button>
        @if (bulkVoidResult(); as r) {
          <span role="status">
            voided <strong data-testid="bulk-voided">{{ r.voided }}</strong>,
            refused <strong data-testid="bulk-void-refused">{{ r.refused }}</strong>
          </span>
        }
      </p>
      @if (bulkVoidError()) {
        <p role="alert" data-testid="bulk-void-error">{{ bulkVoidError() }}</p>
      }
      <p>
        <label for="bulk-grade">Grade selected people</label>
        <select id="bulk-grade" data-testid="bulk-grade" (change)="bulkGradeChoice.set(gradeOf($event)); clearBulkGradeError()">
          @for (g of grades(); track g) {
            <option [value]="g" [selected]="g === bulkGradeChoice()">{{ g }}</option>
          }
        </select>
        <label for="bulk-grade-from">from</label>
        <input
          id="bulk-grade-from"
          type="date"
          data-testid="bulk-grade-from"
          aria-describedby="bulk-grade-from-hint"
          [value]="bulkGradeFrom()"
          (input)="bulkGradeFrom.set(value($event)); clearBulkGradeError()"
        />
        <span id="bulk-grade-from-hint">Blank: the sheet's today ({{ realToday() }})</span>
        <button type="button" data-testid="bulk-grade-apply" [attr.aria-busy]="bulkGrading()" (click)="bulkGrade()">
          Grade selected
        </button>
        @if (bulkGraded() !== null) {
          <span role="status">changed <strong data-testid="bulk-graded">{{ bulkGraded() }}</strong></span>
        }
      </p>
      @if (bulkGradeError() && !bulkGradeErrorRow()) {
        <p role="alert" data-testid="person-error">{{ bulkGradeError() }}</p>
      }
      <p>
        <label for="bulk-retire-date">Retire selected people from</label>
        <input
          id="bulk-retire-date"
          type="date"
          data-testid="bulk-retire-date"
          aria-describedby="bulk-retire-date-hint"
          [value]="bulkRetireFrom()"
          (input)="bulkRetireFrom.set(value($event)); clearBulkRetireError()"
        />
        <span id="bulk-retire-date-hint">Blank: the sheet's today ({{ realToday() }})</span>
        <button type="button" data-testid="bulk-retire" [attr.aria-busy]="bulkRetiring()" (click)="bulkRetire()">
          Retire selected
        </button>
        @if (bulkRetired() !== null) {
          <span role="status">retired <strong data-testid="bulk-retired">{{ bulkRetired() }}</strong></span>
        }
      </p>
      @if (bulkRetireError() && !bulkRetireErrorRow()) {
        <p role="alert" data-testid="person-error">{{ bulkRetireError() }}</p>
      }
      <p>
        <label for="bulk-hold-from">Hold selected people from</label>
        <input
          id="bulk-hold-from"
          type="date"
          data-testid="bulk-hold-from"
          aria-describedby="bulk-hold-hint"
          [value]="bulkHoldFrom()"
          (input)="bulkHoldFrom.set(value($event)); clearBulkHoldError()"
        />
        <label for="bulk-hold-to">to</label>
        <input
          id="bulk-hold-to"
          type="date"
          data-testid="bulk-hold-to"
          aria-describedby="bulk-hold-hint"
          [value]="bulkHoldTo()"
          (input)="bulkHoldTo.set(value($event)); clearBulkHoldError()"
        />
        <span id="bulk-hold-hint">Blank from: the sheet's today ({{ realToday() }}); blank to: open-ended</span>
        <button type="button" data-testid="bulk-hold" [attr.aria-busy]="bulkHolding()" (click)="bulkHold()">
          Hold selected
        </button>
        @if (bulkHeld() !== null) {
          <span role="status">held <strong data-testid="bulk-held">{{ bulkHeld() }}</strong></span>
        }
      </p>
      @if (bulkHoldError() && !bulkHoldErrorRow()) {
        <p role="alert" data-testid="person-error">{{ bulkHoldError() }}</p>
      }
      <fieldset>
        <legend>Columns shown</legend>
        @for (c of columnChoices; track c) {
          <label>
            <input
              type="checkbox"
              [attr.data-testid]="'column-' + c"
              [checked]="columns.shows(c)"
              (change)="setColumn(c, checked($event))"
            />
            {{ c }}
          </label>
        }
      </fieldset>
      <ul data-testid="person-list">
        @for (p of sortedListed(); track p.id) {
          <li [attr.data-testid]="'person-row-' + p.id">
            <input
              type="checkbox"
              data-testid="person-select"
              [attr.aria-label]="'Select ' + p.name"
              [checked]="people.selected().has(p.id)"
              (change)="selectPerson(p.id, checked($event))"
            />
            <span data-testid="person-name">{{ shownName(p) }}</span>
            <button
              type="button"
              data-testid="person-move-up"
              [attr.aria-label]="'Move ' + p.name + ' up'"
              [attr.aria-busy]="moving()[p.id] ?? false"
              (click)="move(p, 'up')"
            >
              Up
            </button>
            <button
              type="button"
              data-testid="person-move-down"
              [attr.aria-label]="'Move ' + p.name + ' down'"
              [attr.aria-busy]="moving()[p.id] ?? false"
              (click)="move(p, 'down')"
            >
              Down
            </button>
            — grade <span data-testid="person-grade">{{ gradeToday(p) }}</span>
            @if (columns.shows('terms')) {— terms <span data-testid="person-terms">{{ p.terms }}</span>}
            @if (columns.shows('contact')) {— contact <span data-testid="person-contact">{{ p.contact }}</span>}
            @if (p.tags) {<span> — tags </span>}<span data-testid="person-tags">{{ shownPersonTags(p) }}</span>
            @if (p.origin) { — from sheet }<span data-testid="person-origin">{{ p.origin }}</span>
            <button
              type="button"
              [attr.data-testid]="'person-edit-' + p.id"
              [attr.aria-label]="'Edit ' + p.name"
              (click)="open(p)"
            >
              Edit
            </button>
            <label [for]="'inline-grade-' + p.id">Grade from today</label>
            <select
              [id]="'inline-grade-' + p.id"
              data-testid="person-inline-grade"
              (change)="setInlineGrade(p.id, gradeOf($event))"
            >
              @for (g of grades(); track g) {
                <option [value]="g" [selected]="g === (inlineGrade()[p.id] ?? gradeToday(p))">{{ g }}</option>
              }
            </select>
            <button
              type="button"
              data-testid="person-inline-grade-save"
              [attr.aria-label]="'Save the grade of ' + p.name"
              [attr.aria-busy]="inlineGrading()[p.id] ?? false"
              (click)="saveInlineGrade(p)"
            >
              Save grade
            </button>
            @if (columns.shows('claimed')) {
              — claimed
              <span data-testid="person-claimed">{{ money(claims.claimedByPerson().get(p.id) ?? 0) }}</span>
            }
            @if (columns.shows('due-total')) {
              — due
              <span data-testid="person-due-total">{{ shown(personDue(p)) }}</span>
            }
            @let statusCounts = claims.statusCountsByPerson().get(p.id);
            — open claims <span data-testid="person-claims-OPEN-count">{{ statusCounts?.get('OPEN') ?? 0 }}</span>
            — settled claims <span data-testid="person-claims-SETTLED-count">{{ statusCounts?.get('SETTLED') ?? 0 }}</span>
            — score <span data-testid="person-score">{{ score(p) }}</span>
            — band <span data-testid="person-band">{{ band(p) }}</span>
            — cut total <span data-testid="person-cut-total">{{ poolCuts.personTotal(p.id) }}</span>
            @let split = figures.splitByPerson().get(p.id);
            — settled <span data-testid="person-settled-total">{{ money(split?.settled ?? 0) }}</span>
            — open <span data-testid="person-open-total">{{ money(split?.open ?? 0) }}</span>
            @let aged = figures.agedByPerson().get(p.id);
            — aged 0–30 <span data-testid="person-aged-0-30">{{ money(aged?.upTo30 ?? 0) }}</span>
            — 31–60 <span data-testid="person-aged-31-60">{{ money(aged?.upTo60 ?? 0) }}</span>
            — 61+ <span data-testid="person-aged-61">{{ money(aged?.over60 ?? 0) }}</span>
            @for (period of periods.sorted(); track period.id) {
              — {{ period.name }}
              <span [attr.data-testid]="'person-period-' + period.name + '-due-total'">{{
                figures.personPeriodDue(p, period)
              }}</span>
              carried
              <span [attr.data-testid]="'person-period-' + period.name + '-carried'">{{
                figures.personPeriodCarry(p, period)
              }}</span>
            }
            @if (overdueByPerson().get(p.id); as o) {
              @if (columns.shows('overdue-count')) {— overdue <span data-testid="person-overdue-count">{{ o.count }}</span>}
              @if (columns.shows('overdue-total')) {— overdue total <span data-testid="person-overdue-total">{{ money(o.total) }}</span>}
            }
            @if (columns.shows('statement-count')) {— statements <span data-testid="person-statement-count">{{ p.statementCount }}</span>}
            @if (columns.shows('stated-total')) {@if (p.statementCount) {<span> last </span>}<span data-testid="person-stated-total">{{ p.statedTotal }}</span>}
            @if (columns.shows('statement-date')) {@if (p.statementCount) {<span> on </span>}<span data-testid="person-statement-date">{{ p.statementDate }}</span>}
            <label [for]="'statement-asof-' + p.id">as of</label>
            <input
              type="date"
              [id]="'statement-asof-' + p.id"
              data-testid="person-statement-asof"
              [value]="statementAsOf()[p.id] ?? ''"
              (input)="setStatementAsOf(p.id, value($event))"
            />
            <button
              type="button"
              data-testid="person-statement"
              [attr.aria-label]="'Take statement for ' + p.name"
              [attr.aria-busy]="stating()[p.id] ?? false"
              (click)="statement(p)"
            >
              Statement
            </button>
            <button
              type="button"
              data-testid="person-unstate"
              [attr.aria-label]="'Cancel last statement for ' + p.name"
              [attr.aria-busy]="stating()[p.id] ?? false"
              (click)="unstate(p)"
            >
              Cancel statement
            </button>
            <button
              type="button"
              data-testid="person-export-statement"
              [attr.aria-label]="'Download statement for ' + p.name + ' as CSV'"
              (click)="exportStatement(p)"
            >
              Export statement
            </button>
            <button
              type="button"
              data-testid="person-export"
              [attr.aria-label]="'Download the row of ' + p.name + ' as CSV'"
              (click)="exportPerson(p)"
            >
              Export row
            </button>
            @if (columns.shows('retired')) {— retired <span data-testid="person-retired">{{ p.retired ? 'yes' : 'no' }}</span>}
            @if (p.retired) {<span> from </span>}<span data-testid="person-retired-from">{{ p.retiredFrom }}</span>
            <label [for]="'retire-date-' + p.id">Retire from</label>
            <input
              type="date"
              [id]="'retire-date-' + p.id"
              data-testid="person-retire-date"
              [value]="retireDate()[p.id] ?? ''"
              (input)="setRetireDate(p.id, value($event))"
            />
            <button
              type="button"
              data-testid="person-retire"
              [attr.aria-label]="'Retire ' + p.name"
              [attr.aria-busy]="retiring()[p.id] ?? false"
              (click)="retire(p)"
            >
              Retire
            </button>
            <button
              type="button"
              data-testid="person-unretire"
              [attr.aria-label]="'Unretire ' + p.name"
              [attr.aria-busy]="retiring()[p.id] ?? false"
              (click)="unretire(p)"
            >
              Unretire
            </button>
            @for (r of p.pastRetirements ?? []; track $index) {
              <span data-testid="person-retirement-line">{{ r.from }} to {{ r.to }}</span>
            }
            <span data-testid="person-timeline">
              @for (t of timelines().get(p.id) ?? []; track $index) {
                <span data-testid="person-timeline-line">{{ t }}</span>
              }
            </span>
            @for (s of p.snapshots ?? []; track $index) {
              <span data-testid="person-snapshot-line">{{ s }}</span>
            }
            @for (l of p.statementLines ?? []; track $index) {
              <span data-testid="person-statement-line-line">{{ l }}</span>
            }
            — active <span data-testid="person-active">{{ figures.activePeople().has(p.id) ? 'yes' : 'no' }}</span>
            @if (columns.shows('hold')) {— on hold <span data-testid="person-hold">{{ p.held ? 'yes' : 'no' }}</span>}
            @for (h of p.holds; track $index) {
              <span data-testid="person-hold-line">{{ h.from }} to {{ h.to || 'open' }}</span>
            }
            <label [for]="'hold-from-' + p.id">Hold from</label>
            <input
              type="date"
              [id]="'hold-from-' + p.id"
              data-testid="person-hold-from"
              [value]="holdFrom()[p.id] ?? ''"
              (input)="setHoldDate(holdFrom, p.id, value($event))"
            />
            <label [for]="'hold-to-' + p.id">to</label>
            <input
              type="date"
              [id]="'hold-to-' + p.id"
              data-testid="person-hold-to"
              [value]="holdTo()[p.id] ?? ''"
              (input)="setHoldDate(holdTo, p.id, value($event))"
            />
            <button
              type="button"
              data-testid="person-hold-toggle"
              [attr.aria-label]="'Hold ' + p.name"
              [attr.aria-busy]="holding()[p.id] ?? false"
              (click)="hold(p)"
            >
              Hold
            </button>
            — flag <span data-testid="person-flag-shown">{{ p.flag ?? '' }}</span>
            <label [for]="'flag-reason-' + p.id">Flag reason</label>
            <input
              type="text"
              [id]="'flag-reason-' + p.id"
              data-testid="person-flag-reason"
              [value]="flagReason()[p.id] ?? ''"
              (input)="setHoldDate(flagReason, p.id, value($event))"
            />
            <label [for]="'flag-until-' + p.id">until</label>
            <input
              type="date"
              [id]="'flag-until-' + p.id"
              data-testid="person-flag-until"
              [value]="flagUntil()[p.id] ?? ''"
              (input)="setHoldDate(flagUntil, p.id, value($event))"
            />
            <button
              type="button"
              data-testid="person-flag"
              [attr.aria-label]="'Flag ' + p.name"
              [attr.aria-busy]="flagging()[p.id] ?? false"
              (click)="flag(p)"
            >
              Flag
            </button>
            — approver <span data-testid="person-approver">{{ p.approver ?? '' }}</span>
            <label [for]="'approver-' + p.id">Approver</label>
            <input
              type="text"
              [id]="'approver-' + p.id"
              data-testid="person-approver-input"
              [value]="approverInput()[p.id] ?? ''"
              (input)="setHoldDate(approverInput, p.id, value($event))"
            />
            <button
              type="button"
              data-testid="person-approver-save"
              [attr.aria-label]="'Set approver of ' + p.name"
              [attr.aria-busy]="settingApprover()[p.id] ?? false"
              (click)="saveApprover(p)"
            >
              Set approver
            </button>
            — watched <span data-testid="person-watched">{{ p.watched ? 'yes' : 'no' }}</span>
            <button
              type="button"
              data-testid="person-watch"
              [attr.aria-label]="(p.watched ? 'Stop watching ' : 'Watch ') + p.name"
              [attr.aria-pressed]="p.watched"
              [attr.aria-busy]="watching()[p.id] ?? false"
              (click)="watch(p)"
            >
              {{ p.watched ? 'Unwatch' : 'Watch' }}
            </button>
            — clashing <span data-testid="person-clashing">{{ p.clashing ? 'yes' : 'no' }}</span>
            @if (columns.shows('aliases')) {— aliases <span data-testid="person-aliases">{{ (p.aliases ?? []).join(', ') }}</span>}
            <label [for]="'alias-input-' + p.id">Add alias</label>
            <input
              [id]="'alias-input-' + p.id"
              data-testid="person-alias-input"
              [value]="aliasInput()[p.id] ?? ''"
              (input)="setAliasInput(p.id, value($event))"
            />
            <button
              type="button"
              data-testid="person-alias-add"
              [attr.aria-label]="'Add alias for ' + p.name"
              [attr.aria-busy]="aliasing()[p.id] ?? false"
              (click)="addAlias(p)"
            >
              Add alias
            </button>
            @if (columns.shows('patrons')) {— patrons <span data-testid="person-patrons">{{ patronNames(p) }}</span>}
            @if (columns.shows('backing')) {— backing <span data-testid="person-backing">{{ money(backing(p)) }}</span>}
            @if (columns.shows('excess')) {— excess <span data-testid="person-excess">{{ money(figures.personExcess(p)) }}</span>}
            <label [for]="'patron-select-' + p.id">Add patron</label>
            <select
              [id]="'patron-select-' + p.id"
              data-testid="person-patron-select"
              (change)="setPatronChoice(p.id, value($event))"
            >
              <option value="" [selected]="!patronChoice()[p.id]">Choose a person</option>
              @for (o of people.list(); track o.id) {
                @if (o.id !== p.id) {
                  <option [value]="o.id" [selected]="patronChoice()[p.id] === o.id">{{ o.name }}</option>
                }
              }
            </select>
            <button
              type="button"
              data-testid="person-patron-add"
              [attr.aria-label]="'Add patron for ' + p.name"
              [attr.aria-busy]="patroning()[p.id] ?? false"
              (click)="addPatron(p)"
            >
              Add patron
            </button>
            <label [for]="'merge-select-' + p.id">Merge into</label>
            <select
              [id]="'merge-select-' + p.id"
              data-testid="person-merge-into"
              (change)="setMergeChoice(p.id, value($event))"
            >
              <option value="" [selected]="!mergeChoice()[p.id]">Choose a person</option>
              @for (o of people.list(); track o.id) {
                <option [value]="o.id" [selected]="mergeChoice()[p.id] === o.id">{{ o.name }}</option>
              }
            </select>
            <button
              type="button"
              data-testid="person-merge"
              [attr.aria-label]="'Merge ' + p.name + ' into the chosen person'"
              [attr.aria-busy]="merging()[p.id] ?? false"
              (click)="merge(p)"
            >
              Merge
            </button>
            <button
              type="button"
              data-testid="person-merge-undo"
              [attr.aria-label]="'Undo the last merge into ' + p.name"
              [attr.aria-busy]="merging()[p.id] ?? false"
              (click)="undoMerge(p)"
            >
              Undo merge
            </button>
            <label [for]="'transfer-to-' + p.id">Transfer to sheet</label>
            <input
              [id]="'transfer-to-' + p.id"
              type="text"
              data-testid="person-transfer-to"
              [value]="transferTo()[p.id] ?? ''"
              (input)="setTransferTo(p.id, value($event))"
            />
            <button
              type="button"
              data-testid="person-transfer"
              [attr.aria-label]="'Transfer ' + p.name + ' to the sheet entered'"
              [attr.aria-busy]="transferring()[p.id] ?? false"
              (click)="transfer(p)"
            >
              Transfer
            </button>
            <button
              type="button"
              data-testid="person-transfer-undo"
              [attr.aria-label]="'Undo the transfer that brought ' + p.name + ' to this sheet'"
              [attr.aria-busy]="transferring()[p.id] ?? false"
              (click)="undoTransfer(p)"
            >
              Undo transfer
            </button>
            @if (patronError()[p.id]; as message) {
              <p role="alert" data-testid="person-patron-error">{{ message }}</p>
            }
            @if (rowError()[p.id]; as message) {
              <p role="alert" data-testid="person-error">{{ message }}</p>
            }
            <app-person-plans [personId]="p.id" [personName]="p.name" />
            <app-person-claims [personId]="p.id" [personName]="p.name" [grades]="p.grades" />
          </li>
        }
      </ul>
    </section>
  `,
})
export class PeoplePanel {
  protected readonly people = inject(People);
  protected readonly claims = inject(Claims);
  private readonly pools = inject(Pools);
  protected readonly poolCuts = inject(PoolCuts);
  protected readonly voidReasons = inject(VoidReasons);
  protected readonly money = money;
  private readonly rates = inject(Rates);
  protected readonly figures = inject(Figures);
  protected readonly periods = inject(Periods);
  private readonly settings = inject(Settings);
  private readonly crews = inject(Crews);
  private readonly session = inject(Session);
  private readonly treeSearch = inject(TreeSearch);
  protected readonly grades = inject(Grades).codes;
  protected readonly columns = inject(UserColumns);

  /**
   * Each person's timeline: one line per dated thing about them, by date; on one date their grade changes, then
   * claims, then holds, then retirements, then unretirements; within those, by the line's text.
   */
  protected readonly timelines = computed(() => {
    const byPerson = new Map<string, { date: string; rank: number; seq: number; text: string }[]>();
    const entries = (id: string) => {
      let list = byPerson.get(id);
      if (!list) byPerson.set(id, (list = []));
      return list;
    };
    for (const p of this.people.list()) {
      const list = entries(p.id);
      (p.grades ?? []).forEach((g, i) => {
        if (g.from) list.push({ date: g.from, rank: 0, seq: i, text: `${g.from} grade ${g.grade}` });
      });
      (p.holds ?? []).forEach((h, i) =>
        list.push({ date: h.from, rank: 2, seq: i, text: h.to ? `${h.from} hold to ${h.to}` : `${h.from} hold` }),
      );
      (p.pastRetirements ?? []).forEach((r, i) => {
        list.push({ date: r.from, rank: 3, seq: i, text: `${r.from} retired` });
        list.push({ date: r.to, rank: 4, seq: i, text: `${r.to} unretired` });
      });
      if (p.retired && p.retiredFrom) {
        list.push({ date: p.retiredFrom, rank: 3, seq: Number.MAX_SAFE_INTEGER, text: `${p.retiredFrom} retired` });
      }
    }
    for (const c of this.claims.list()) {
      if (!byPerson.has(c.personId)) continue;
      entries(c.personId).push({ date: c.date, rank: 1, seq: Number(c.id), text: `${c.date} claim ${c.amount} ${c.status}` });
    }
    const timelines = new Map<string, string[]>();
    for (const [id, list] of byPerson) {
      list.sort((a, b) => (a.date < b.date ? -1 : a.date > b.date ? 1 : a.rank - b.rank || (a.text < b.text ? -1 : a.text > b.text ? 1 : a.seq - b.seq)));
      timelines.set(id, list.map((e) => e.text));
    }
    return timelines;
  });
  protected readonly columnChoices = COLUMNS;
  protected readonly name = signal('');
  protected readonly grade = signal<Grade>('A');
  /** The date an edited grade is in force from; blank means the sheet's today. */
  protected readonly gradeFrom = signal('');
  /** The person's own terms in days; blank means none of their own. */
  protected readonly terms = signal('');
  /** The date the terms are in force from; blank means from the beginning of time. */
  protected readonly termsFrom = signal('');
  /** The person's contact; blank means none. */
  protected readonly contact = signal('');
  /** The person's tags, comma separated; blank means none. */
  protected readonly tags = signal('');

  /** A person's tags as shown: sorted, comma and space separated. */
  protected shownPersonTags(p: Person): string {
    return personTagsOf(p).join(', ');
  }
  protected readonly today = computed(() => this.session.sheet()?.today ?? '');
  /** The sheet's real today, which a change uses even while the screen shows a preview date. */
  protected readonly realToday = computed(() => this.session.storedToday());
  protected readonly editing = signal<string | null>(null);
  /** The version of the person the editor loaded; a save over a newer one is refused. */
  private readonly version = signal(0);
  /** A submit is waiting for its answer; another submit meanwhile is ignored. */
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  /** The refusal shown on a person's row, by person id. */
  protected readonly rowError = signal<Record<string, string>>({});
  /** A statement is waiting for its answer, by person id; another press meanwhile is ignored. */
  protected readonly stating = signal<Record<string, boolean>>({});

  /** The date typed for a statement to be taken as of, by person id ("" = now). */
  protected readonly statementAsOf = signal<Record<string, string>>({});

  /** A move up or down is waiting for its answer, by person id; another press meanwhile is ignored. */
  protected readonly moving = signal<Record<string, boolean>>({});

  /** The from-date typed for retiring a person, by person id. */
  protected readonly retireDate = signal<Record<string, string>>({});
  /** The grade chosen on each row's grade select, until it is saved. */
  protected readonly inlineGrade = signal<Record<string, Grade>>({});
  protected readonly inlineGrading = signal<Record<string, boolean>>({});
  /** A retirement is waiting for its answer, by person id; another press meanwhile is ignored. */
  protected readonly retiring = signal<Record<string, boolean>>({});

  /** The from-date typed for a hold, by person id ("" = the sheet's today). */
  protected readonly holdFrom = signal<Record<string, string>>({});
  /** The to-date typed for a hold, by person id ("" = open-ended). */
  protected readonly holdTo = signal<Record<string, string>>({});
  /** The reason typed for a flag, by person id. */
  protected readonly flagReason = signal<Record<string, string>>({});
  /** The until-date typed for a flag, by person id ("" = the sheet's today). */
  protected readonly flagUntil = signal<Record<string, string>>({});
  /** The approver typed, by person id. */
  protected readonly approverInput = signal<Record<string, string>>({});
  /** An approver is waiting for its answer, by person id; another press meanwhile is ignored. */
  protected readonly settingApprover = signal<Record<string, boolean>>({});
  /** A flag is waiting for its answer, by person id; another press meanwhile is ignored. */
  protected readonly flagging = signal<Record<string, boolean>>({});
  /** A hold is waiting for its answer, by person id; another press meanwhile is ignored. */
  protected readonly holding = signal<Record<string, boolean>>({});

  /** A watch toggle is waiting for its answer, by person id; another press meanwhile is ignored. */
  protected readonly watching = signal<Record<string, boolean>>({});

  /** The person chosen to merge a person's row into, by person id. */
  protected readonly mergeChoice = signal<Record<string, string>>({});
  /** A merge is waiting for its answer, by person id; another press meanwhile is ignored. */
  protected readonly merging = signal<Record<string, boolean>>({});
  /** The sheet id typed to transfer a person's row to, by person id. */
  protected readonly transferTo = signal<Record<string, string>>({});
  /** A transfer is waiting for its answer, by person id; another press meanwhile is ignored. */
  protected readonly transferring = signal<Record<string, boolean>>({});
  /** The patron chosen in a person's row, by person id. */
  protected readonly patronChoice = signal<Record<string, string>>({});
  /** A patron is waiting to be added, by person id; another press meanwhile is ignored. */
  protected readonly patroning = signal<Record<string, boolean>>({});
  /** The refusal of a patron shown on a person's row, by person id. */
  protected readonly patronError = signal<Record<string, string>>({});

  /** The alias typed in a person's row, by person id. */
  protected readonly aliasInput = signal<Record<string, string>>({});
  /** An alias is waiting to be added, by person id; another press meanwhile is ignored. */
  protected readonly aliasing = signal<Record<string, boolean>>({});

  /** How many the last bulk open opened and refused; null while one runs or before the first. */
  protected readonly bulkOpenResult = signal<{ opened: number; refused: number } | null>(null);
  /** A bulk open is waiting for its answer; another press meanwhile is ignored. */
  protected readonly bulkOpening = signal(false);
  protected readonly bulkOpenError = signal('');

  /** How many the last bulk settle settled and refused; null while one runs or before the first. */
  protected readonly bulkSettleResult = signal<{ settled: number; refused: number } | null>(null);
  /** A bulk settle is waiting for its answer; another press meanwhile is ignored. */
  protected readonly bulkSettling = signal(false);
  protected readonly bulkSettleError = signal('');

  /** The date a bulk re-date moves the ticked claims to; "" for the sheet's today. */
  protected readonly bulkRedateDate = signal('');
  /** How many the last bulk re-date re-dated and refused; null while one runs or before the first. */
  protected readonly bulkRedateResult = signal<{ redated: number; refused: number } | null>(null);
  /** A bulk re-date is waiting for its answer; another press meanwhile is ignored. */
  protected readonly bulkRedating = signal(false);
  protected readonly bulkRedateError = signal('');
  /** The void reason a bulk void uses; "" before one is chosen. */
  protected readonly bulkVoidReason = signal('');
  /** How many the last bulk void voided and refused; null while one runs or before the first. */
  protected readonly bulkVoidResult = signal<{ voided: number; refused: number } | null>(null);
  /** A bulk void is waiting for its answer; another press meanwhile is ignored. */
  protected readonly bulkVoiding = signal(false);
  protected readonly bulkVoidError = signal('');
  /** The person (by id) a bulk reassign moves the ticked claims to; "" before one is chosen. */
  protected readonly bulkReassignTo = signal('');
  /** How many the last bulk reassign moved and refused; null while one runs or before the first. */
  protected readonly bulkReassignResult = signal<{ reassigned: number; refused: number } | null>(null);
  /** A bulk reassign is waiting for its answer; another press meanwhile is ignored. */
  protected readonly bulkReassigning = signal(false);
  protected readonly bulkReassignError = signal('');

  /** The grade a bulk grade gives the ticked people. */
  protected readonly bulkGradeChoice = signal<Grade>('A');
  /** The date a bulk grade is in force from; blank means the sheet's today. */
  protected readonly bulkGradeFrom = signal('');
  /** How many people the last bulk grade changed; null while one runs or before the first. */
  protected readonly bulkGraded = signal<number | null>(null);
  /** A bulk grade is waiting for its answer; another press meanwhile is ignored. */
  protected readonly bulkGrading = signal(false);
  protected readonly bulkGradeError = signal('');
  /** The row a bulk grade's refusal is shown on (the first ticked person listed); "" when none is listed. */
  protected readonly bulkGradeErrorRow = signal('');

  /** The date a bulk retire retires the ticked people from; blank means the sheet's today. */
  protected readonly bulkRetireFrom = signal('');
  /** How many people the last bulk retire retired; null while one runs or before the first. */
  protected readonly bulkRetired = signal<number | null>(null);
  /** A bulk retire is waiting for its answer; another press meanwhile is ignored. */
  protected readonly bulkRetiring = signal(false);
  protected readonly bulkRetireError = signal('');
  /** The row a bulk retire's refusal is shown on (the first ticked person listed); "" when none is listed. */
  protected readonly bulkRetireErrorRow = signal('');

  /** The dates a bulk hold holds the ticked people from (blank: the sheet's today) and to (blank: open-ended). */
  protected readonly bulkHoldFrom = signal('');
  protected readonly bulkHoldTo = signal('');
  /** How many people the last bulk hold held; null while one runs or before the first. */
  protected readonly bulkHeld = signal<number | null>(null);
  /** A bulk hold is waiting for its answer; another press meanwhile is ignored. */
  protected readonly bulkHolding = signal(false);
  protected readonly bulkHoldError = signal('');
  /** The row a bulk hold's refusal is shown on (the first ticked person listed); "" when none is listed. */
  protected readonly bulkHoldErrorRow = signal('');

  /** The people listed: retired people only while "show retired" is on (they still count in every total). */
  protected readonly listed = computed(() => {
    const all = this.people.showRetired() ? this.people.list() : this.people.list().filter((p) => !p.retired);
    const visible = this.restrictedTo();
    return visible ? all.filter((p) => visible.has(String(p.id))) : all;
  });

  /**
   * For a restricted user, the ids of the people they may see listed: each person with the user's name, and the
   * leads and members of every crew such a person leads or belongs to. Null for any other role (everyone listed).
   * A steward delegation in force on the sheet's today makes the user a steward, not restricted. A person this screen
   * has just added (see People.addedHere) stays listed until the sheet is next loaded.
   */
  private readonly restrictedTo = computed<Set<string> | null>(() => {
    const user = (this.session.user() ?? '').trim();
    const current = this.settings.current();
    if (!current.roles.some((r) => r.user === user && r.role === 'restricted')) return null;
    const today = this.today();
    if ((current.delegations ?? []).some((d) => d.user === user && d.from <= today && today <= d.to)) return null;
    const key = user.toLowerCase();
    const selves = new Set(this.people.list().filter((p) => p.name.trim().toLowerCase() === key).map((p) => String(p.id)));
    const out = new Set([...selves, ...this.people.addedHere()]);
    for (const crew of this.crews.list()) {
      const ids = [...(crew.lead ? [crew.lead.personId] : []), ...crew.members.map((m) => m.personId)].map(String);
      if (ids.some((id) => selves.has(id))) ids.forEach((id) => out.add(id));
    }
    return out;
  });

  /** How this user's screen orders the people list; display only — list order is unchanged. */
  protected readonly sortKey = signal<SortKey>('added');

  protected sortKeyOf(e: Event): SortKey {
    const v = (e.target as HTMLSelectElement).value;
    return (SORT_KEYS as readonly string[]).includes(v) ? (v as SortKey) : 'added';
  }

  /**
   * The people listed, in the order the screen shows them: list order for "added"; otherwise by name (ignoring
   * case, as names are compared), by grade in force today, or by due-total (n/a last). Equal keys keep list order.
   */
  protected readonly sortedListed = computed(() => {
    const list = this.listed();
    const key = this.sortKey();
    if (key === 'added') return list;
    const keyed = list.map((p, i) => ({ p, i, k: this.sortValue(p, key) }));
    keyed.sort((a, b) => compareKeys(a.k, b.k) || a.i - b.i);
    return keyed.map((x) => x.p);
  });

  private sortValue(p: Person, key: SortKey): string | number | null {
    switch (key) {
      case 'name':
        return p.name.toLowerCase();
      case 'grade':
        return this.gradeToday(p);
      case 'due-total':
        return this.personDue(p);
      default:
        return null;
    }
  }

  /** The sheet's due-total (see Figures.dueTotal). */
  protected readonly dueTotal = this.figures.dueTotal;
  /** Each person's overdue count and overdue-total (see Figures.overdueByPerson). */
  protected readonly overdueByPerson = this.figures.overdueByPerson;
  /** The sheet's overdue count and overdue-total (see Figures.sheetOverdue). */
  protected readonly sheetOverdue = this.figures.sheetOverdue;

  /** A person's score as shown: a whole number, a minus sign when negative (see Figures.scoreByPerson). */
  protected score(p: Person): string {
    const s = this.figures.scoreByPerson().get(p.id) ?? 0;
    return s === 0 ? '0' : String(s);
  }

  /** A person's score band while both score thresholds are set: HIGH at or above the high one, MID at or above
   *  the mid one, else LOW; "" while either is blank. */
  protected band(p: Person): string {
    const s = this.settings.current();
    const mid = (s.scoreMid ?? '').trim();
    const high = (s.scoreHigh ?? '').trim();
    if (mid === '' || high === '') return '';
    const score = this.figures.scoreByPerson().get(p.id) ?? 0;
    if (score >= Number(high)) return 'HIGH';
    return score >= Number(mid) ? 'MID' : 'LOW';
  }

  /** A person's due-total in cents; null when n/a (see Figures.personDue). */
  protected personDue(p: Person): number | null {
    return this.figures.personDue(p);
  }

  /** The name the screen shows: "<name> (<grade in force on the sheet's today>)". */
  protected shownName(p: Person): string {
    return nameWithGrade(p, this.today());
  }

  /** The grade the row shows: the one in force on the sheet's today. */
  protected gradeToday(p: Person): Grade {
    return gradeOn(p, this.today());
  }

  /**
   * Each patron's share in hundredths of a percent, in the order they were named: 100.00 split equally, each
   * rounded half to even to two decimals, the remainder (100.00 less the shares added up) to the first named.
   */
  private patronShares(p: Person): { id: string; share: number }[] {
    const ids = p.patrons ?? [];
    const n = ids.length;
    if (n === 0) return [];
    const q = Math.floor(10_000 / n);
    const r = 10_000 - q * n;
    const each = 2 * r > n || (2 * r === n && q % 2 === 1) ? q + 1 : q;
    return ids.map((id, i) => ({ id, share: i === 0 ? 10_000 - each * (n - 1) : each }));
  }

  /** The person's patrons as "<name> <share>", sorted by name, comma and space separated. */
  protected patronNames(p: Person): string {
    const byId = new Map(this.people.list().map((o) => [o.id, o]));
    return this.patronShares(p)
      .map(({ id, share }) => ({ person: byId.get(id), share }))
      .filter((s): s is { person: Person; share: number } => s.person !== undefined)
      .sort((a, b) => a.person.name.localeCompare(b.person.name))
      .map((s) => `${this.shownName(s.person)} ${money(s.share)}`)
      .join(', ');
  }

  /**
   * The person's backing in cents: over their patrons, the patron's figure (their SETTLED claims dated within the
   * 90 days up to and including the sheet's today, each at its frozen figure, added up) times their share divided
   * by 100, added up and rounded half to even; 0 with none.
   */
  protected backing(p: Person): number {
    const shares = this.patronShares(p);
    if (shares.length === 0) return 0;
    const today = this.today();
    if (!today) return 0;
    const from = addDays(today, -89);
    const figure = new Map<string, number>();
    for (const c of this.claims.list()) {
      if (c.status === 'SETTLED' && c.date >= from && c.date <= today) {
        figure.set(c.personId, (figure.get(c.personId) ?? 0) + (c.settledDue ? cents(c.settledDue) : 0));
      }
    }
    // Cents times hundredths of a percent: 10 000 of these make one cent.
    const total = shares.reduce((s, { id, share }) => s + (figure.get(id) ?? 0) * share, 0);
    return roundHalfEven(total, 10_000);
  }

  /** Opens the ticked claims together and shows how many were opened and refused. */
  protected async bulkOpen(): Promise<void> {
    if (this.bulkOpening()) return;
    this.bulkOpenResult.set(null);
    this.bulkOpenError.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    this.bulkOpening.set(true);
    try {
      this.bulkOpenResult.set(await this.claims.bulkOpen(sheet.id, this.session.user() ?? ''));
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.bulkOpenError.set(reason || 'The selected claims could not be opened.');
    } finally {
      this.bulkOpening.set(false);
    }
  }

  /** Settles the ticked claims together and shows how many were settled and refused. */
  protected async bulkSettle(): Promise<void> {
    if (this.bulkSettling()) return;
    this.bulkSettleResult.set(null);
    this.bulkSettleError.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    this.bulkSettling.set(true);
    try {
      this.bulkSettleResult.set(await this.claims.bulkSettle(sheet.id, this.session.user() ?? ''));
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.bulkSettleError.set(reason || 'The selected claims could not be settled.');
    } finally {
      this.bulkSettling.set(false);
    }
  }

  /** The value chosen in a select. */
  protected choice(e: Event): string {
    return (e.target as HTMLSelectElement).value;
  }

  /** The value typed in an input. */
  protected inputValue(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  /** Re-dates the ticked claims together and shows how many were re-dated and refused. */
  protected async bulkRedate(): Promise<void> {
    if (this.bulkRedating()) return;
    this.bulkRedateResult.set(null);
    this.bulkRedateError.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    this.bulkRedating.set(true);
    try {
      this.bulkRedateResult.set(
        await this.claims.bulkRedate(sheet.id, this.session.user() ?? '', this.bulkRedateDate().trim()),
      );
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.bulkRedateError.set(reason || 'The selected claims could not be re-dated.');
    } finally {
      this.bulkRedating.set(false);
    }
  }

  /** Voids the ticked claims together and shows how many were voided and refused. */
  protected async bulkVoid(): Promise<void> {
    if (this.bulkVoiding()) return;
    this.bulkVoidResult.set(null);
    this.bulkVoidError.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    this.bulkVoiding.set(true);
    try {
      const reason = this.voidReasons.list().includes(this.bulkVoidReason()) ? this.bulkVoidReason() : '';
      this.bulkVoidResult.set(await this.claims.bulkVoid(sheet.id, this.session.user() ?? '', reason));
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.bulkVoidError.set(reason || 'The selected claims could not be voided.');
    } finally {
      this.bulkVoiding.set(false);
    }
  }

  /** Moves the ticked claims to the chosen person together and shows how many were moved and refused. */
  protected async bulkReassign(): Promise<void> {
    if (this.bulkReassigning()) return;
    this.bulkReassignResult.set(null);
    this.bulkReassignError.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const to = this.bulkReassignTo();
    if (!to) {
      this.bulkReassignError.set('Choose the person to move the claims to.');
      return;
    }
    this.bulkReassigning.set(true);
    try {
      this.bulkReassignResult.set(await this.claims.bulkReassign(sheet.id, this.session.user() ?? '', to));
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.bulkReassignError.set(reason || 'The selected claims could not be moved.');
    } finally {
      this.bulkReassigning.set(false);
    }
  }

  /** Ticks or unticks a person for a bulk action; a change clears a bulk grade's refusal. */
  protected selectPerson(id: string, on: boolean): void {
    this.people.select(id, on);
    this.clearBulkGradeError();
    this.clearBulkRetireError();
    this.clearBulkHoldError();
  }

  protected clearBulkHoldError(): void {
    const row = this.bulkHoldErrorRow();
    if (row) this.setRowError(row, '');
    this.bulkHoldError.set('');
    this.bulkHoldErrorRow.set('');
  }

  /**
   * Holds the ticked people from the dates typed (blank from = the sheet's today, blank to = open-ended) and shows
   * how many were held. A refusal shows the error on the first ticked row listed (else above the list).
   */
  protected async bulkHold(): Promise<void> {
    if (this.bulkHolding()) return;
    this.bulkHeld.set(null);
    this.clearBulkHoldError();
    const sheet = this.session.sheet();
    if (!sheet) return;
    const user = this.session.user() ?? '';
    const ticked = this.people.selected();
    const first = this.listed().find((p) => ticked.has(p.id));
    // A bulk hold is the next action on every ticked row: any refusal left on them goes.
    for (const id of ticked) this.setRowError(id, '');
    this.bulkHolding.set(true);
    try {
      const held = await this.people.bulkHold(sheet.id, user, this.bulkHoldFrom().trim(), this.bulkHoldTo().trim());
      try {
        await this.claims.reload(sheet.id, user);
      } catch {
        // the people were held; the claims show their new figures on the next load
      }
      this.bulkHeld.set(held);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      const message = reason || 'The selected people could not be put on hold: the dates must be yyyy-mm-dd, to not before from.';
      this.bulkHoldError.set(message);
      if (first) {
        this.bulkHoldErrorRow.set(first.id);
        this.setRowError(first.id, message);
      }
    } finally {
      this.bulkHolding.set(false);
    }
  }

  protected clearBulkRetireError(): void {
    const row = this.bulkRetireErrorRow();
    if (row) this.setRowError(row, '');
    this.bulkRetireError.set('');
    this.bulkRetireErrorRow.set('');
  }

  /**
   * Retires the ticked people from the date typed (blank = the sheet's today) and shows how many were retired.
   * A refusal shows the error on the first ticked row listed (else above the list).
   */
  protected async bulkRetire(): Promise<void> {
    if (this.bulkRetiring()) return;
    this.bulkRetired.set(null);
    this.clearBulkRetireError();
    const sheet = this.session.sheet();
    if (!sheet) return;
    const user = this.session.user() ?? '';
    const ticked = this.people.selected();
    const first = this.listed().find((p) => ticked.has(p.id));
    // A bulk retire is the next action on every ticked row: any refusal left on them goes.
    for (const id of ticked) this.setRowError(id, '');
    this.bulkRetiring.set(true);
    try {
      const retired = await this.people.bulkRetire(sheet.id, user, this.bulkRetireFrom().trim());
      try {
        await this.claims.reload(sheet.id, user);
      } catch {
        // the people were retired; the claims show their new figures on the next load
      }
      this.bulkRetired.set(retired);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      const message = reason || 'The selected people could not be retired: the date must be yyyy-mm-dd.';
      this.bulkRetireError.set(message);
      if (first) {
        this.bulkRetireErrorRow.set(first.id);
        this.setRowError(first.id, message);
      }
    } finally {
      this.bulkRetiring.set(false);
    }
  }

  protected clearBulkGradeError(): void {
    const row = this.bulkGradeErrorRow();
    if (row) this.setRowError(row, '');
    this.bulkGradeError.set('');
    this.bulkGradeErrorRow.set('');
  }

  /**
   * Gives the ticked people the chosen grade from the from-date typed (blank = the sheet's today) and shows how
   * many were changed. A refusal shows the error on the first ticked row listed (else above the list).
   */
  protected async bulkGrade(): Promise<void> {
    if (this.bulkGrading()) return;
    this.bulkGraded.set(null);
    this.clearBulkGradeError();
    const sheet = this.session.sheet();
    if (!sheet) return;
    const user = this.session.user() ?? '';
    const ticked = this.people.selected();
    const first = this.listed().find((p) => ticked.has(p.id));
    // A bulk grade is the next action on every ticked row: any refusal left on them goes.
    for (const id of ticked) this.setRowError(id, '');
    this.bulkGrading.set(true);
    try {
      const graded = await this.people.bulkGrade(sheet.id, user, this.bulkGradeChoice(), this.bulkGradeFrom().trim());
      try {
        await this.claims.reload(sheet.id, user);
      } catch {
        // the grades were given; the claims show their new figures on the next load
      }
      this.bulkGraded.set(graded);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      const message = reason || 'The selected people could not be given the grade.';
      this.bulkGradeError.set(message);
      if (first) {
        this.bulkGradeErrorRow.set(first.id);
        this.setRowError(first.id, message);
      }
    } finally {
      this.bulkGrading.set(false);
    }
  }

  protected setAliasInput(id: string, alias: string): void {
    this.aliasInput.update((m) => ({ ...m, [id]: alias }));
    this.setRowError(id, '');
  }

  /** Gives the person the alias typed. A refusal (blank, or a name or alias in use) shows the error on the row. */
  protected async addAlias(p: Person): Promise<void> {
    if (this.aliasing()[p.id]) return;
    this.setRowError(p.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const alias = (this.aliasInput()[p.id] ?? '').trim();
    if (!alias) {
      this.setRowError(p.id, 'Enter an alias.');
      return;
    }
    const user = this.session.user() ?? '';
    this.aliasing.update((m) => ({ ...m, [p.id]: true }));
    try {
      await this.people.addAlias(sheet.id, user, p.id, alias);
      this.aliasInput.update((m) => {
        const next = { ...m };
        delete next[p.id];
        return next;
      });
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(p.id, reason || 'The alias could not be added.');
    } finally {
      this.aliasing.update((m) => ({ ...m, [p.id]: false }));
    }
  }

  protected setPatronChoice(id: string, patronId: string): void {
    this.patronChoice.update((m) => ({ ...m, [id]: patronId }));
    this.setPatronError(id, '');
  }

  /** Names the chosen person as the person's patron. A refusal shows the error on the row. */
  protected async addPatron(p: Person): Promise<void> {
    if (this.patroning()[p.id]) return;
    this.setPatronError(p.id, '');
    this.setRowError(p.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const patronId = this.patronChoice()[p.id] ?? '';
    if (!patronId) {
      this.setPatronError(p.id, 'Choose a person to add as a patron.');
      return;
    }
    const user = this.session.user() ?? '';
    this.patroning.update((m) => ({ ...m, [p.id]: true }));
    try {
      await this.people.addPatron(sheet.id, user, p.id, patronId);
      this.patronChoice.update((m) => {
        const next = { ...m };
        delete next[p.id];
        return next;
      });
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setPatronError(p.id, reason || 'The patron could not be added.');
    } finally {
      this.patroning.update((m) => ({ ...m, [p.id]: false }));
    }
  }

  protected setMergeChoice(id: string, intoId: string): void {
    this.mergeChoice.update((m) => ({ ...m, [id]: intoId }));
    this.setRowError(id, '');
  }

  /**
   * Merges the person into the chosen one; the person's row then goes, and the people, claims and pools show
   * as the store now has them. A refusal shows the error on the row.
   */
  protected async merge(p: Person): Promise<void> {
    if (this.merging()[p.id]) return;
    this.setRowError(p.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const intoId = this.mergeChoice()[p.id] ?? '';
    if (!intoId) {
      this.setRowError(p.id, 'Choose a person to merge into.');
      return;
    }
    const user = this.session.user() ?? '';
    this.merging.update((m) => ({ ...m, [p.id]: true }));
    try {
      await this.people.merge(sheet.id, user, p.id, intoId);
      this.mergeChoice.update((m) => {
        const next = { ...m };
        delete next[p.id];
        return next;
      });
      try {
        await this.claims.reload(sheet.id, user);
        this.pools.list.set(await this.pools.fetch(sheet.id, user));
      } catch {
        // the merge was made; the claims and pools show it on the next load
      }
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(p.id, reason || 'The person could not be merged.');
    } finally {
      this.merging.update((m) => ({ ...m, [p.id]: false }));
    }
  }

  /**
   * Undoes the last merge into the person; the merged person's row comes back, and the people, claims and pools
   * show as the store now has them. A refusal shows the error on the row.
   */
  protected async undoMerge(p: Person): Promise<void> {
    if (this.merging()[p.id]) return;
    this.setRowError(p.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const user = this.session.user() ?? '';
    this.merging.update((m) => ({ ...m, [p.id]: true }));
    try {
      await this.people.undoMerge(sheet.id, user, p.id);
      try {
        await this.claims.reload(sheet.id, user);
        this.pools.list.set(await this.pools.fetch(sheet.id, user));
      } catch {
        // the undo was made; the claims and pools show it on the next load
      }
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(p.id, reason || 'The merge could not be undone.');
    } finally {
      this.merging.update((m) => ({ ...m, [p.id]: false }));
    }
  }

  protected setTransferTo(id: string, toSheetId: string): void {
    this.transferTo.update((m) => ({ ...m, [id]: toSheetId }));
    this.setRowError(id, '');
  }

  /**
   * Transfers the person to the sheet entered; the person's row then goes, and the people, claims and pools
   * show as the store now has them. A refusal shows the error on the row.
   */
  protected async transfer(p: Person): Promise<void> {
    if (this.transferring()[p.id]) return;
    this.setRowError(p.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const toSheetId = (this.transferTo()[p.id] ?? '').trim();
    if (!toSheetId) {
      this.setRowError(p.id, 'Enter the id of the sheet to transfer to.');
      return;
    }
    const user = this.session.user() ?? '';
    this.transferring.update((m) => ({ ...m, [p.id]: true }));
    try {
      await this.people.transfer(sheet.id, user, p.id, toSheetId);
      this.transferTo.update((m) => {
        const next = { ...m };
        delete next[p.id];
        return next;
      });
      try {
        await this.claims.reload(sheet.id, user);
        this.pools.list.set(await this.pools.fetch(sheet.id, user));
      } catch {
        // the transfer was made; the claims and pools show it on the next load
      }
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(p.id, reason || 'The person could not be transferred.');
    } finally {
      this.transferring.update((m) => ({ ...m, [p.id]: false }));
    }
  }

  /**
   * Undoes the transfer that brought the person to this sheet today, sending them back to the sheet they came
   * from; the person's row then goes. A refusal shows the error on the row.
   */
  protected async undoTransfer(p: Person): Promise<void> {
    if (this.transferring()[p.id]) return;
    this.setRowError(p.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const user = this.session.user() ?? '';
    this.transferring.update((m) => ({ ...m, [p.id]: true }));
    try {
      await this.people.undoTransfer(sheet.id, user, p.id);
      try {
        await this.claims.reload(sheet.id, user);
        this.pools.list.set(await this.pools.fetch(sheet.id, user));
      } catch {
        // the undo was made; the claims and pools show it on the next load
      }
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(p.id, reason || 'The transfer could not be undone.');
    } finally {
      this.transferring.update((m) => ({ ...m, [p.id]: false }));
    }
  }

  private setPatronError(id: string, message: string): void {
    this.patronError.update((m) => {
      const next = { ...m };
      if (message) next[id] = message;
      else delete next[id];
      return next;
    });
  }

  /**
   * Takes the person's statement; the row then shows the person and their claims as the store now
   * has them. A refusal shows the error on the row. Either way the as-of date typed is used up, so the
   * next statement is taken now unless a date is typed again.
   */
  /**
   * Downloads the person's statement as a CSV file: a header line, then one line per claim of theirs bound by their
   * last statement, oldest first, with the bound figure as the claim shows it.
   */
  protected exportStatement(p: Person): void {
    this.setRowError(p.id, '');
    const lines = this.claims
      .list()
      .filter((c) => c.personId === p.id && c.stated)
      .reverse()
      .map((c) => [c.number, c.date, c.amount, this.figures.claimDue(p.grades, c), c.status].join(','));
    const csv = ['number,date,amount,figure,status', ...lines].map((l) => l + '\n').join('');
    const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv' }));
    const a = document.createElement('a');
    a.href = url;
    a.download = `statement-${p.name || p.id}.csv`;
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }

  /**
   * Downloads the person's row as a CSV file: a header line, then one line per cell with its value as the
   * row shows it.
   */
  protected exportPerson(p: Person): void {
    this.setRowError(p.id, '');
    const cells: [string, string | number][] = [
      ['person-name', this.shownName(p)],
      ['person-grade', this.gradeToday(p)],
      ['person-claimed', this.money(this.claims.claimedByPerson().get(p.id) ?? 0)],
      ['person-due-total', this.shown(this.personDue(p))],
      ['person-statement-count', p.statementCount],
      ['person-overdue-total', this.money(this.overdueByPerson().get(p.id)?.total ?? 0)],
      ['person-hold', p.held ? 'yes' : 'no'],
      ['person-retired', p.retired ? 'yes' : 'no'],
      ['person-aliases', (p.aliases ?? []).join(', ')],
      ['person-score', this.score(p)],
    ];
    const field = (v: string | number | null | undefined): string => {
      const t = String(v ?? '');
      return /[",\r\n]/.test(t) ? '"' + t.replace(/"/g, '""') + '"' : t;
    };
    const csv = ['cell,value', ...cells.map(([k, v]) => k + ',' + field(v))].map((l) => l + '\n').join('');
    const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv' }));
    const a = document.createElement('a');
    a.href = url;
    a.download = `person-${p.name || p.id}.csv`;
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }

  protected async statement(p: Person): Promise<void> {
    if (this.stating()[p.id]) return;
    this.setRowError(p.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const user = this.session.user() ?? '';
    this.stating.update((m) => ({ ...m, [p.id]: true }));
    try {
      const asOf = this.statementAsOf()[p.id] ?? '';
      this.setStatementAsOf(p.id, '', false);
      const person = await this.people.statement(sheet.id, user, p.id, asOf);
      try {
        await this.claims.reload(sheet.id, user);
      } catch {
        // the statement was taken; the claims show their new binding on the next load
      }
      this.people.replace(person);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(p.id, reason || 'The statement could not be taken.');
    } finally {
      this.stating.update((m) => ({ ...m, [p.id]: false }));
    }
  }

  /** Sets the date a person's statement is to be taken as of; changing it clears the row's error. */
  protected setStatementAsOf(id: string, date: string, clearError = true): void {
    this.statementAsOf.update((m) => {
      const next = { ...m };
      if (date) next[id] = date;
      else delete next[id];
      return next;
    });
    if (clearError) this.setRowError(id, '');
  }

  /**
   * Cancels the person's last statement; the row then shows the statement before it (or none) and the
   * claims it bound as live again. A refusal shows the error on the row.
   */
  protected async unstate(p: Person): Promise<void> {
    if (this.stating()[p.id]) return;
    this.setRowError(p.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const user = this.session.user() ?? '';
    this.stating.update((m) => ({ ...m, [p.id]: true }));
    try {
      const person = await this.people.cancelStatement(sheet.id, user, p.id);
      try {
        await this.claims.reload(sheet.id, user);
      } catch {
        // the statement was cancelled; the claims show as live on the next load
      }
      this.people.replace(person);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(p.id, reason || 'The statement could not be cancelled.');
    } finally {
      this.stating.update((m) => ({ ...m, [p.id]: false }));
    }
  }

  /** Moves the person one place up or down the list. A refusal shows the error on the row. */
  protected async move(p: Person, direction: 'up' | 'down'): Promise<void> {
    if (this.moving()[p.id]) return;
    this.setRowError(p.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const user = this.session.user() ?? '';
    this.moving.update((m) => ({ ...m, [p.id]: true }));
    try {
      await this.people.move(sheet.id, user, p.id, direction);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(p.id, reason || `The person could not be moved ${direction}.`);
    } finally {
      this.moving.update((m) => ({ ...m, [p.id]: false }));
    }
  }

  protected setInlineGrade(id: string, grade: Grade): void {
    this.inlineGrade.update((m) => ({ ...m, [id]: grade }));
    this.setRowError(id, '');
  }

  /** Records the grade chosen on the row from the sheet's today, as the person form would. A refusal shows the error on the row. */
  protected async saveInlineGrade(p: Person): Promise<void> {
    if (this.inlineGrading()[p.id]) return;
    this.setRowError(p.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const user = this.session.user() ?? '';
    const grade = this.inlineGrade()[p.id] ?? this.gradeToday(p);
    this.inlineGrading.update((m) => ({ ...m, [p.id]: true }));
    try {
      await this.people.inlineGrade(sheet.id, user, p.id, grade);
      this.inlineGrade.update((m) => {
        const next = { ...m };
        delete next[p.id];
        return next;
      });
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(p.id, reason || 'The grade could not be saved.');
    } finally {
      this.inlineGrading.update((m) => ({ ...m, [p.id]: false }));
    }
  }

  protected setRetireDate(id: string, date: string): void {
    this.retireDate.update((m) => ({ ...m, [id]: date }));
    this.setRowError(id, '');
  }

  /** Retires the person from the date typed (blank = the sheet's today). A refusal shows the error on the row. */
  protected async retire(p: Person): Promise<void> {
    if (this.retiring()[p.id]) return;
    this.setRowError(p.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const user = this.session.user() ?? '';
    this.retiring.update((m) => ({ ...m, [p.id]: true }));
    try {
      await this.people.retire(sheet.id, user, p.id, (this.retireDate()[p.id] ?? '').trim());
      this.retireDate.update((m) => {
        const next = { ...m };
        delete next[p.id];
        return next;
      });
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(p.id, reason || 'The person could not be retired: the date must be yyyy-mm-dd.');
    } finally {
      this.retiring.update((m) => ({ ...m, [p.id]: false }));
    }
  }

  /** Unretires the person on the sheet's today. A refusal (not retired) shows the error on the row. */
  protected async unretire(p: Person): Promise<void> {
    if (this.retiring()[p.id]) return;
    this.setRowError(p.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const user = this.session.user() ?? '';
    this.retiring.update((m) => ({ ...m, [p.id]: true }));
    try {
      await this.people.unretire(sheet.id, user, p.id);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(p.id, reason || p.name + ' could not be unretired: they are not retired.');
    } finally {
      this.retiring.update((m) => ({ ...m, [p.id]: false }));
    }
  }

  protected setHoldDate(dates: WritableSignal<Record<string, string>>, id: string, date: string): void {
    dates.update((m) => ({ ...m, [id]: date }));
    this.setRowError(id, '');
  }

  /** Adds a hold from the dates typed (blank from = the sheet's today, blank to = open-ended). A refusal shows the error on the row. */
  protected async hold(p: Person): Promise<void> {
    if (this.holding()[p.id]) return;
    this.setRowError(p.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const user = this.session.user() ?? '';
    this.holding.update((m) => ({ ...m, [p.id]: true }));
    try {
      await this.people.hold(sheet.id, user, p.id, (this.holdFrom()[p.id] ?? '').trim(), (this.holdTo()[p.id] ?? '').trim());
      const clear = (m: Record<string, string>) => {
        const next = { ...m };
        delete next[p.id];
        return next;
      };
      this.holdFrom.update(clear);
      this.holdTo.update(clear);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(p.id, reason || 'The person could not be put on hold: the dates must be yyyy-mm-dd, to not before from.');
    } finally {
      this.holding.update((m) => ({ ...m, [p.id]: false }));
    }
  }

  /** Flags the person with the reason and until-date typed (a steward only). A refusal shows the error on the row. */
  protected async flag(p: Person): Promise<void> {
    if (this.flagging()[p.id]) return;
    this.setRowError(p.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const user = this.session.user() ?? '';
    this.flagging.update((m) => ({ ...m, [p.id]: true }));
    try {
      await this.people.flag(sheet.id, user, p.id, (this.flagReason()[p.id] ?? '').trim(), (this.flagUntil()[p.id] ?? '').trim());
      const clear = (m: Record<string, string>) => {
        const next = { ...m };
        delete next[p.id];
        return next;
      };
      this.flagReason.update(clear);
      this.flagUntil.update(clear);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(p.id, reason || p.name + ' could not be flagged: only a steward can, with a reason.');
    } finally {
      this.flagging.update((m) => ({ ...m, [p.id]: false }));
    }
  }

  /** Sets the person's approver to the user typed ("" = none). A refusal shows the error on the row. */
  protected async saveApprover(p: Person): Promise<void> {
    if (this.settingApprover()[p.id]) return;
    this.setRowError(p.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const user = this.session.user() ?? '';
    this.settingApprover.update((m) => ({ ...m, [p.id]: true }));
    try {
      await this.people.setApprover(sheet.id, user, p.id, (this.approverInput()[p.id] ?? '').trim());
      this.approverInput.update((m) => {
        const next = { ...m };
        delete next[p.id];
        return next;
      });
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(p.id, reason || 'The approver of ' + p.name + ' could not be set: it must be a single user name.');
    } finally {
      this.settingApprover.update((m) => ({ ...m, [p.id]: false }));
    }
  }

  /** Starts or stops the signed-in user watching the person. A refusal shows the error on the row. */
  protected async watch(p: Person): Promise<void> {
    if (this.watching()[p.id]) return;
    this.setRowError(p.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const user = this.session.user() ?? '';
    this.watching.update((m) => ({ ...m, [p.id]: true }));
    try {
      await this.people.watch(sheet.id, user, p.id, !p.watched);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(p.id, reason || 'The watch could not be changed.');
    } finally {
      this.watching.update((m) => ({ ...m, [p.id]: false }));
    }
  }

  private setRowError(id: string, message: string): void {
    if (!message) this.setPatronError(id, '');
    this.rowError.update((m) => {
      const next = { ...m };
      if (message) next[id] = message;
      else delete next[id];
      return next;
    });
  }

  /**
   * Downloads the people as CSV: a header line, then one line per person in list order (retired people
   * included) with the grade in force today, the retired-from date or nothing, and the due-total as shown.
   */
  protected exportCsv(): void {
    const lines = [['name', 'grade', 'retired-from', 'due-total']];
    for (const p of this.people.list()) {
      lines.push([p.name, this.gradeToday(p), p.retired ? p.retiredFrom : '', this.shown(this.personDue(p))]);
    }
    this.download(lines, `people-${this.session.sheet()?.id ?? 'sheet'}.csv`);
  }

  /**
   * Downloads the claims as CSV: a header line, then one line per claim — people in list order (retired people
   * included), each person's claims oldest first — with the figures as their rows show them.
   */
  protected exportClaimsCsv(): void {
    const lines = [['person', 'number', 'date', 'amount', 'due', 'status', 'period']];
    const all = this.claims.list();
    for (const p of this.people.list()) {
      const mine = all.filter((c) => c.personId === p.id).reverse();
      for (const c of mine) {
        lines.push([
          p.name,
          c.number ?? '',
          c.date,
          c.amount,
          this.figures.claimDue(p.grades ?? [], c),
          c.status,
          this.periods.containing(c.dueBy)?.name ?? '',
        ]);
      }
    }
    this.download(lines, `claims-${this.session.sheet()?.id ?? 'sheet'}.csv`);
  }

  /**
   * Downloads the period figures as CSV: a header line, then one line per person and period — people in list order
   * (retired people included), periods in the order added — with the figure and carried figure as the rows show them.
   */
  protected exportPeriodsCsv(): void {
    const lines = [['person', 'period', 'figure', 'carried']];
    const added = [...this.periods.list()].sort((a, b) => Number(a.id) - Number(b.id) || a.id.localeCompare(b.id));
    for (const p of this.people.list()) {
      for (const period of added) {
        lines.push([p.name, period.name, this.figures.personPeriodDue(p, period), this.figures.personPeriodCarry(p, period)]);
      }
    }
    this.download(lines, `periods-${this.session.sheet()?.id ?? 'sheet'}.csv`);
  }

  protected readonly treeError = signal('');

  /** Downloads the people of the whole tree as CSV: this sheet first in list order, then the other sheets by id. */
  protected async exportTreeCsv(): Promise<void> {
    this.treeError.set('');
    try {
      const rows = await this.treeSearch.exportRows();
      this.download([['sheet', 'name', 'grade', 'due-total'], ...rows], `tree-${this.session.sheet()?.id ?? 'sheet'}.csv`);
    } catch {
      this.treeError.set('The tree could not be exported.');
    }
  }

  /** Saves the lines as a CSV file (values quoted as csvValue, each line ended by a line feed). */
  private download(lines: string[][], name: string): void {
    const text = lines.map((l) => l.map(csvValue).join(',') + '\n').join('');
    const url = URL.createObjectURL(new Blob([text], { type: 'text/csv;charset=utf-8' }));
    const a = document.createElement('a');
    a.href = url;
    a.download = name;
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }

  protected shown(c: number | null): string {
    return c === null ? 'n/a' : money(c);
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  /** Switches a people-list column on or off for the signed-in user. */
  protected setColumn(column: Column, shown: boolean): void {
    void this.columns.set(this.session.user() ?? '', column, shown).catch(() => undefined);
  }

  protected checked(e: Event): boolean {
    return (e.target as HTMLInputElement).checked;
  }

  protected gradeOf(e: Event): Grade {
    return (e.target as HTMLSelectElement).value as Grade;
  }

  protected open(p: Person): void {
    this.editing.set(p.id);
    this.version.set(p.version);
    this.name.set(p.name);
    this.grade.set(this.gradeToday(p));
    this.gradeFrom.set('');
    this.terms.set(p.terms ?? '');
    this.termsFrom.set('');
    this.contact.set(p.contact ?? '');
    this.tags.set(this.shownPersonTags(p));
    this.error.set('');
  }

  protected reset(): void {
    this.editing.set(null);
    this.name.set('');
    this.grade.set('A');
    this.gradeFrom.set('');
    this.terms.set('');
    this.termsFrom.set('');
    this.contact.set('');
    this.tags.set('');
    this.error.set('');
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    if (!this.name().trim()) {
      this.error.set('A name is required.');
      return;
    }
    const fields = this.editing()
      ? { name: this.name(), grade: this.grade(), gradeFrom: this.gradeFrom().trim(), terms: this.terms().trim(), termsFrom: this.termsFrom().trim(), contact: this.contact().trim(), tags: this.tags() }
      : { name: this.name(), grade: this.grade(), terms: this.terms().trim(), termsFrom: this.termsFrom().trim(), contact: this.contact().trim(), tags: this.tags() };
    const user = this.session.user() ?? '';
    const id = this.editing();
    this.busy.set(true);
    try {
      if (id) await this.people.edit(sheet.id, user, id, fields, this.version());
      else await this.people.add(sheet.id, user, fields);
      this.reset();
    } catch (err) {
      if (id && err instanceof HttpErrorResponse && err.status === 409) await this.showCurrent(sheet.id, user, id);
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      // a refused edit (other than a conflict) closes the editor; the form is ready to add again
      if (id && !(err instanceof HttpErrorResponse && err.status === 409)) this.reset();
      this.error.set(
        reason ||
          (id ? 'The person could not be saved.' : 'The person could not be added: a name and a grade A, B or C are required.'),
      );
    } finally {
      this.busy.set(false);
    }
  }

  /** After a conflicting save: the editor (still open) and the row show the person as stored now. */
  private async showCurrent(sheetId: string, user: string, id: string): Promise<void> {
    try {
      const current = await this.people.reload(sheetId, user, id);
      if (current && this.editing() === id) {
        this.version.set(current.version);
        this.name.set(current.name);
        this.grade.set(this.gradeToday(current));
        this.terms.set(current.terms ?? '');
        this.contact.set(current.contact ?? '');
        this.tags.set(this.shownPersonTags(current));
      }
    } catch {
      // the error below still tells the user the save was refused
    }
  }
}

/** A CSV value: wrapped in double quotes (any quote inside doubled) when it holds a comma, a quote or a line break. */
function csvValue(v: string): string {
  return /[",\r\n]/.test(v) ? `"${v.replace(/"/g, '""')}"` : v;
}

/** The yyyy-mm-dd date the given number of days after (or, negative, before) a yyyy-mm-dd date. */
function addDays(date: string, days: number): string {
  const [y, m, d] = date.split('-').map(Number);
  return new Date(Date.UTC(y, m - 1, d + days)).toISOString().slice(0, 10);
}

/** The whole number nearest num / den (den > 0), a half going to the even one. */
function roundHalfEven(num: number, den: number): number {
  const q = Math.floor(num / den);
  const r = num - q * den;
  if (2 * r > den) return q + 1;
  if (2 * r < den) return q;
  return q % 2 === 0 ? q : q + 1;
}
