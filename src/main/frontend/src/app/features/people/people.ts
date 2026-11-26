import { FigurePipe } from '../../shared/figure.pipe';
import { Component, computed, inject, linkedSignal, signal } from '@angular/core';
import { ClaimStatus, ConflictError, GRADES, Grade, PEOPLE_COLUMNS, Person, Session } from '../../core/session';
import { Claims } from './claims';
import { PlanGenerate, Plans } from './plans';

/** A CSV cell: quoted (inner quotes doubled) when it holds a quote, comma or line end. */
function csvCell(v: string): string {
  return /[",\r\n]/.test(v) ? '"' + v.replace(/"/g, '""') + '"' : v;
}

/** The cells of a person's row that its CSV export carries, in order. */
const PERSON_EXPORT_CELLS = [
  'person-name', 'person-grade', 'person-claimed', 'person-due-total', 'person-statement-count',
  'person-overdue-total', 'person-hold', 'person-retired', 'person-aliases', 'person-score',
];

// The people kept on the active sheet, in the order they were added, and the one form that adds a
// person or, once a person's editor is opened, edits them.
@Component({
  selector: 'app-people',
  imports: [FigurePipe, Claims, Plans, PlanGenerate],
  template: `
    <section aria-labelledby="people-heading">
      <h2 id="people-heading">People</h2>
      <app-plan-generate />
      <form (submit)="save($event)" [attr.aria-label]="editingId() === null ? 'Add person' : 'Edit person'">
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
        <label for="person-form-grade-from">Grade from (blank: today)</label>
        <input
          id="person-form-grade-from"
          type="date"
          data-testid="person-form-grade-from"
          [value]="gradeFrom()"
          (input)="gradeFrom.set($any($event.target).value); error.set(null)"
        />
        <label for="person-form-terms">Terms in days (blank: none)</label>
        <input
          id="person-form-terms"
          inputmode="numeric"
          data-testid="person-form-terms"
          [value]="terms()"
          (input)="terms.set($any($event.target).value); error.set(null)"
        />
        <label for="person-form-terms-from">Terms from (blank: from the beginning)</label>
        <input
          id="person-form-terms-from"
          type="date"
          data-testid="person-form-terms-from"
          [value]="termsFrom()"
          (input)="termsFrom.set($any($event.target).value); error.set(null)"
        />
        <label for="person-form-contact">Contact (blank: none)</label>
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
      <form (submit)="quickAdd($event)" aria-label="Quick-add a claim">
        <label for="quick-name">Name</label>
        <input
          id="quick-name"
          data-testid="quick-name"
          [value]="quickName()"
          (input)="quickName.set($any($event.target).value); quickError.set(null)"
        />
        <label for="quick-amount">Amount</label>
        <input
          id="quick-amount"
          data-testid="quick-amount"
          inputmode="decimal"
          [value]="quickAmount()"
          (input)="quickAmount.set($any($event.target).value); quickError.set(null)"
        />
        <button type="submit" data-testid="quick-submit">Quick-add claim</button>
        @if (quickError(); as err) {
          <p role="alert" data-testid="quick-error">{{ err }}</p>
        }
      </form>
      <form (submit)="importPeople($event)" aria-label="Import people">
        <label for="import-people">Import people (one per line: name,grade,terms,contact — terms and contact optional)</label>
        <textarea
          id="import-people"
          data-testid="import-people"
          rows="4"
          [value]="importText()"
          (input)="importText.set($any($event.target).value); importError.set(null)"
        ></textarea>
        <button type="submit" data-testid="import-submit">Import people</button>
        @if (importAdded() !== null) {
          <span role="status">Added <span data-testid="import-added">{{ importAdded() }}</span>,
            updated <span data-testid="import-updated">{{ importUpdated() }}</span></span>
        }
        @if (importError(); as err) {
          <p role="alert" data-testid="import-error">{{ err }}</p>
        }
      </form>
      <form (submit)="pasteClaims($event)" aria-label="Paste claims">
        <label for="paste-claims">Paste claims (one per line: name,amount,date,note — end the note with " #reference" to give one)</label>
        <textarea
          id="paste-claims"
          data-testid="paste-claims"
          rows="4"
          [value]="pasteText()"
          (input)="pasteText.set($any($event.target).value); pasteError.set(null)"
        ></textarea>
        <button type="submit" data-testid="paste-submit">Add and open pasted claims</button>
        @if (pasteAdded() !== null) {
          <span role="status">Lines through: <span data-testid="paste-added">{{ pasteAdded() }}</span></span>
        }
        @if (pasteError(); as err) {
          <p role="alert" data-testid="paste-error">{{ err }}</p>
        }
      </form>
      <p>
        <input
          id="show-retired"
          type="checkbox"
          data-testid="show-retired"
          [checked]="showRetired()"
          (change)="showRetired.set($any($event.target).checked)"
        />
        <label for="show-retired">Show retired</label>
      </p>
      <fieldset>
        <legend>Columns shown</legend>
        @for (c of columns; track c.key) {
          <input type="checkbox" [id]="'column-' + c.key" [attr.data-testid]="'column-' + c.key"
            [checked]="shows(c.key)"
            (change)="session.setColumnShown(c.key, $any($event.target).checked)" />
          <label [attr.for]="'column-' + c.key">{{ c.label }}</label>
        }
      </fieldset>
      <p>
        <label for="sort-by">Sort people by</label>
        <select id="sort-by" data-testid="sort-by" [value]="sortBy()"
          (change)="setSortBy($any($event.target).value)">
          <option value="added">Added</option>
          <option value="name">Name</option>
          <option value="grade">Grade</option>
          <option value="due-total">Due total</option>
        </select>
      </p>
      <p>
        <button type="button" data-testid="export-people" (click)="exportCsv()">Export people (CSV)</button>
        <button type="button" data-testid="export-claims" (click)="exportClaims()">Export claims (CSV)</button>
        <button type="button" data-testid="export-periods" (click)="exportPeriods()">Export period figures (CSV)</button>
      </p>
      <p>
        <button type="button" data-testid="bulk-open" (click)="bulkOpen()">Open selected claims</button>
        @if (bulkResult(); as r) {
          <span role="status">Opened <span data-testid="bulk-opened">{{ r.opened }}</span>,
            refused <span data-testid="bulk-refused">{{ r.refused }}</span></span>
        }
        @if (bulkError(); as err) {
          <span role="alert" data-testid="bulk-open-error">{{ err }}</span>
        }
      </p>
      <p>
        <button type="button" data-testid="bulk-settle" (click)="bulkSettle()">Settle selected claims</button>
        <span>Last batch <span data-testid="bulk-settle-batch">{{ session.sheet()?.lastBatch ?? '' }}</span></span>
        @if (bulkSettleResult(); as r) {
          <span role="status">Settled <span data-testid="bulk-settled">{{ r.settled }}</span>,
            refused <span data-testid="bulk-settle-refused">{{ r.refused }}</span></span>
        }
        @if (bulkSettleError(); as err) {
          <span role="alert" data-testid="bulk-settle-error">{{ err }}</span>
        }
      </p>
      <p>
        @if (voidReasons().length) {
          <label for="bulk-void-reason">Void reason</label>
          <select id="bulk-void-reason" data-testid="bulk-void-reason"
            (change)="bulkVoidReason.set($any($event.target).value); bulkVoidError.set(null)">
            <option value="" [selected]="!bulkVoidReason()">Void reason…</option>
            @for (r of voidReasons(); track r) {
              <option [value]="r" [selected]="bulkVoidReason() === r">{{ r }}</option>
            }
          </select>
        }
        <button type="button" data-testid="bulk-void" (click)="bulkVoid()">Void selected claims</button>
        @if (bulkVoidResult(); as r) {
          <span role="status">Voided <span data-testid="bulk-voided">{{ r.voided }}</span>,
            refused <span data-testid="bulk-void-refused">{{ r.refused }}</span></span>
        }
        @if (bulkVoidError(); as err) {
          <span role="alert" data-testid="bulk-void-error">{{ err }}</span>
        }
      </p>
      <p>
        <label for="bulk-reassign-to">Move selected claims to</label>
        <select id="bulk-reassign-to" data-testid="bulk-reassign-to"
          (change)="bulkReassignTo.set($any($event.target).value); bulkReassignError.set(null)">
          <option value="" [selected]="!bulkReassignTo()">Choose a person</option>
          @for (p of allPeople(); track p.id) {
            <option [value]="p.id" [selected]="bulkReassignTo() === '' + p.id">{{ p.name }}</option>
          }
        </select>
        <button type="button" data-testid="bulk-reassign" (click)="bulkReassign()">Move selected claims</button>
        @if (bulkReassignResult(); as r) {
          <span role="status">Moved <span data-testid="bulk-reassigned">{{ r.reassigned }}</span>,
            refused <span data-testid="bulk-reassign-refused">{{ r.refused }}</span></span>
        }
        @if (bulkReassignError(); as err) {
          <span role="alert" data-testid="bulk-reassign-error">{{ err }}</span>
        }
      </p>
      <p>
        <label for="bulk-redate-date">Re-date selected claims to</label>
        <input id="bulk-redate-date" type="date" data-testid="bulk-redate-date"
          [value]="bulkRedateDate()" (input)="bulkRedateDate.set($any($event.target).value); bulkRedateError.set(null)" />
        <button type="button" data-testid="bulk-redate" (click)="bulkRedate()">Re-date selected claims</button>
        @if (bulkRedateResult(); as r) {
          <span role="status">Re-dated <span data-testid="bulk-redated">{{ r.redated }}</span>,
            refused <span data-testid="bulk-redate-refused">{{ r.refused }}</span></span>
        }
        @if (bulkRedateError(); as err) {
          <span role="alert" data-testid="bulk-redate-error">{{ err }}</span>
        }
      </p>
      <form (submit)="bulkGrade($event)" aria-label="Grade selected people">
        <label for="bulk-grade">Grade for selected people</label>
        <select
          id="bulk-grade"
          data-testid="bulk-grade"
          [value]="bulkGradeValue()"
          (change)="bulkGradeValue.set($any($event.target).value); bulkGradeError.set(null)"
        >
          @for (g of grades(); track g) {
            <option [value]="g" [selected]="g === bulkGradeValue()">{{ g }}</option>
          }
        </select>
        <label for="bulk-grade-from">from (blank: today)</label>
        <input
          id="bulk-grade-from"
          type="date"
          data-testid="bulk-grade-from"
          [value]="bulkGradeFrom()"
          (input)="bulkGradeFrom.set($any($event.target).value); bulkGradeError.set(null)"
        />
        <button type="submit" data-testid="bulk-grade-apply">Grade selected people</button>
        @if (bulkGraded() !== null) {
          <span role="status">Changed <span data-testid="bulk-graded">{{ bulkGraded() }}</span></span>
        }
        @if (bulkGradeError(); as err) {
          <span role="alert" data-testid="person-error">{{ err }}</span>
        }
      </form>
      <form (submit)="bulkRetire($event)" aria-label="Retire selected people">
        <label for="bulk-retire-date">Retire selected people from (blank: today)</label>
        <input
          id="bulk-retire-date"
          type="date"
          data-testid="bulk-retire-date"
          [value]="bulkRetireFrom()"
          (input)="bulkRetireFrom.set($any($event.target).value); bulkRetireError.set(null)"
        />
        <button type="submit" data-testid="bulk-retire">Retire selected people</button>
        @if (bulkRetired() !== null) {
          <span role="status">Retired <span data-testid="bulk-retired">{{ bulkRetired() }}</span></span>
        }
        @if (bulkRetireError(); as err) {
          <span role="alert" data-testid="person-error">{{ err }}</span>
        }
      </form>
      <form (submit)="bulkHold($event)" aria-label="Hold selected people">
        <label for="bulk-hold-from">Hold selected people from (blank: today)</label>
        <input
          id="bulk-hold-from"
          type="date"
          data-testid="bulk-hold-from"
          [value]="bulkHoldFrom()"
          (input)="bulkHoldFrom.set($any($event.target).value); bulkHoldError.set(null)"
        />
        <label for="bulk-hold-to">to (blank: no end)</label>
        <input
          id="bulk-hold-to"
          type="date"
          data-testid="bulk-hold-to"
          [value]="bulkHoldTo()"
          (input)="bulkHoldTo.set($any($event.target).value); bulkHoldError.set(null)"
        />
        <button type="submit" data-testid="bulk-hold">Hold selected people</button>
        @if (bulkHeld() !== null) {
          <span role="status">Held <span data-testid="bulk-held">{{ bulkHeld() }}</span></span>
        }
        @if (bulkHoldError(); as err) {
          <span role="alert" data-testid="person-error">{{ err }}</span>
        }
      </form>
      @if (allPeople().length) {
        <table>
          <thead>
            <tr><th scope="col">Select</th><th scope="col">Name</th><th scope="col">Grade</th>@if (shows('terms')) {<th scope="col">Terms</th>}@if (shows('contact')) {<th scope="col">Contact</th>}<th scope="col">Tags</th><th scope="col">From sheet</th><th scope="col">Clashing</th>@if (shows('aliases')) {<th scope="col">Aliases</th>}<th scope="col">Add alias</th>@if (shows('claimed')) {<th scope="col">Claimed</th>}@if (shows('due-total')) {<th scope="col">Due</th>}@if (shows('excess')) {<th scope="col">Excess</th>}<th scope="col">Settled, open, cut</th><th scope="col">Score</th><th scope="col">Band</th><th scope="col">Due by period</th>@if (shows('overdue-count')) {<th scope="col">Overdue</th>}@if (shows('overdue-total')) {<th scope="col">Overdue total</th>}<th scope="col">Due by age</th>@if (shows('statement-count')) {<th scope="col">Statements</th>}@if (shows('stated-total')) {<th scope="col">Last stated</th>}@if (shows('statement-date')) {<th scope="col">Last statement on</th>}<th scope="col">Statement history</th>@if (shows('retired')) {<th scope="col">Retired</th>}<th scope="col">Retired from</th><th scope="col">Timeline</th><th scope="col">Active</th>@if (shows('hold')) {<th scope="col">On hold</th>}<th scope="col">Holds</th><th scope="col">Flag</th><th scope="col">Approver</th><th scope="col">Watched</th>@if (shows('patrons')) {<th scope="col">Patrons</th>}<th scope="col">Add patron</th>@if (shows('backing')) {<th scope="col">Backing</th>}<th scope="col"><span class="visually-hidden">Actions</span></th><th scope="col">Plans</th><th scope="col">Claims</th></tr>
          </thead>
          <tbody>
            @for (p of people(); track p.id) {
              <tr [attr.data-testid]="'person-row-' + p.id">
                <td>
                  <input type="checkbox" data-testid="person-select"
                    [checked]="session.selectedPeople().has(p.id)"
                    (change)="session.selectPerson(p.id, $any($event.target).checked)"
                    [attr.aria-label]="'Select ' + p.name" />
                </td>
                <td data-testid="person-name">{{ p.name }} ({{ p.grade }})</td>
                <td>
                  <span data-testid="person-grade">{{ p.grade }}</span>
                  <label [attr.for]="'person-inline-grade-' + p.id" class="visually-hidden">New grade for {{ p.name }}</label>
                  <select
                    [id]="'person-inline-grade-' + p.id"
                    data-testid="person-inline-grade"
                    [value]="inlineGrades()[p.id] ?? p.grade"
                    (change)="setInlineGrade(p.id, $any($event.target).value)"
                  >
                    @for (g of grades(); track g) {
                      <option [value]="g" [selected]="g === (inlineGrades()[p.id] ?? p.grade)">{{ g }}</option>
                    }
                  </select>
                  <button type="button" data-testid="person-inline-grade-save" (click)="saveInlineGrade(p)"
                    [attr.aria-label]="'Save grade of ' + p.name">Save grade</button>
                </td>
                @if (shows('terms')) {<td data-testid="person-terms">{{ p.terms ?? '' }}</td>}
                @if (shows('contact')) {<td data-testid="person-contact">{{ p.contact ?? '' }}</td>}
                <td data-testid="person-tags">{{ (p.tags ?? []).join(', ') }}</td>
                <td data-testid="person-origin">{{ p.origin ?? '' }}</td>
                <td data-testid="person-clashing">{{ p.clashing ? 'yes' : 'no' }}</td>
                @if (shows('aliases')) {<td><span data-testid="person-aliases">{{ (p.aliases ?? []).join(', ') }}</span></td>}
                <td>
                  <label [attr.for]="'person-alias-input-' + p.id" class="visually-hidden">Alias for {{ p.name }}</label>
                  <input
                    [id]="'person-alias-input-' + p.id"
                    data-testid="person-alias-input"
                    [value]="aliasInputs()[p.id] ?? ''"
                    (input)="setAliasInput(p.id, $any($event.target).value)"
                  />
                  <button type="button" data-testid="person-alias-add" (click)="addAlias(p)"
                    [attr.aria-label]="'Add alias for ' + p.name">Add alias</button>
                </td>
                @if (shows('claimed')) {<td data-testid="person-claimed">{{ p.claimed | figure }}</td>}
                @if (shows('due-total')) {<td><span data-testid="person-due-total">{{ p.dueTotal | figure }}</span></td>}
                @if (shows('excess')) {<td><span data-testid="person-excess">{{ p.excess }}</span></td>}
                <td>
                  <span> settled <span data-testid="person-settled-total">{{ p.settledTotal | figure }}</span></span>
                  <span> open <span data-testid="person-open-total">{{ p.openTotal | figure }}</span></span>
                  <span> open claims <span data-testid="person-claims-OPEN-count">{{ claimCount(p, 'OPEN') }}</span></span>
                  <span> settled claims <span data-testid="person-claims-SETTLED-count">{{ claimCount(p, 'SETTLED') }}</span></span>
                  <span> cut <span data-testid="person-cut-total">{{ cutTotal(p.id) | figure }}</span></span>
                  @if (p.snapshots.length) {
                    <ul aria-label="Snapshots">
                      @for (line of p.snapshots; track $index) {
                        <li data-testid="person-snapshot-line">{{ line }}</li>
                      }
                    </ul>
                  }
                </td>
                <td data-testid="person-score">{{ p.score }}</td>
                <td data-testid="person-band">{{ band(p.score) }}</td>
                <td>
                  @for (pd of p.periodDues; track pd.period) {
                    <span>{{ pd.period }}: <span [attr.data-testid]="'person-period-' + pd.period + '-due-total'">{{ pd.dueTotal | figure }}</span>
                      (carried <span [attr.data-testid]="'person-period-' + pd.period + '-carried'">{{ pd.carried | figure }}</span>)</span>
                    @if (!$last) { <span>, </span> }
                  }
                </td>
                @if (shows('overdue-count')) {<td><span data-testid="person-overdue-count">{{ p.overdueCount }}</span></td>}
                @if (shows('overdue-total')) {<td><span data-testid="person-overdue-total">{{ p.overdueTotal | figure }}</span></td>}
                <td>
                  <span>0–30 days: <span data-testid="person-aged-0-30">{{ p.aged0to30 }}</span></span>,
                  <span>31–60: <span data-testid="person-aged-31-60">{{ p.aged31to60 }}</span></span>,
                  <span>61+: <span data-testid="person-aged-61">{{ p.aged61 }}</span></span>
                </td>
                @if (shows('statement-count')) {<td><span data-testid="person-statement-count">{{ p.statementCount }}</span></td>}
                @if (shows('stated-total')) {<td><span data-testid="person-stated-total">{{ p.statedTotal ?? '' | figure }}</span></td>}
                @if (shows('statement-date')) {<td><span data-testid="person-statement-date">{{ p.statementDate ?? '' }}</span></td>}
                <td>
                  @if (p.statements.length) {
                    <ul [attr.aria-label]="'Statements of ' + p.name">
                      @for (line of p.statements; track $index) {
                        <li data-testid="person-statement-line-line">{{ line }}</li>
                      }
                    </ul>
                  }
                </td>
                @if (shows('retired')) {<td><span data-testid="person-retired">{{ p.retired ? 'yes' : 'no' }}</span></td>}
                <td>
                  <span> from <span data-testid="person-retired-from">{{ p.retiredFrom ?? '' }}</span></span>
                  @if (p.retirements.length) {
                    <ul>
                      @for (r of p.retirements; track $index) {
                        <li data-testid="person-retirement-line">{{ r }}</li>
                      }
                    </ul>
                  }
                </td>
                <td>
                  @if (p.timeline.length) {
                    <ul>
                      @for (line of p.timeline; track $index) {
                        <li data-testid="person-timeline-line">{{ line }}</li>
                      }
                    </ul>
                  }
                </td>
                <td>
                  <span data-testid="person-active">{{ p.active ? 'yes' : 'no' }}</span>
                </td>
                @if (shows('hold')) {<td><span data-testid="person-hold">{{ p.held ? 'yes' : 'no' }}</span></td>}
                <td>
                  @if (p.holds.length) {
                    <ul>
                      @for (h of p.holds; track $index) {
                        <li data-testid="person-hold-line">from {{ h.from }}{{ h.to ? ' to ' + h.to : '' }}</li>
                      }
                    </ul>
                  }
                </td>
                <td><span data-testid="person-flag-shown">{{ p.flag ?? '' }}</span></td>
                <td>
                  <span data-testid="person-approver">{{ p.approver ?? '' }}</span>
                  <label [attr.for]="'person-approver-input-' + p.id" class="visually-hidden">Approver of {{ p.name }}</label>
                  <input
                    [id]="'person-approver-input-' + p.id"
                    type="text"
                    data-testid="person-approver-input"
                    [value]="approvers()[p.id] ?? ''"
                    (input)="setApproverInput(p.id, $any($event.target).value)"
                  />
                  <button type="button" data-testid="person-approver-save" (click)="saveApprover(p)"
                    [attr.aria-label]="'Set approver of ' + p.name">Set approver</button>
                </td>
                <td>
                  <span data-testid="person-watched">{{ session.isWatching(p.id) ? 'yes' : 'no' }}</span>
                  <button type="button" data-testid="person-watch" (click)="watch(p)"
                    [attr.aria-pressed]="session.isWatching(p.id)"
                    [attr.aria-label]="(session.isWatching(p.id) ? 'Stop watching ' : 'Watch ') + p.name">
                    {{ session.isWatching(p.id) ? 'Unwatch' : 'Watch' }}
                  </button>
                </td>
                @if (shows('patrons')) {<td><span data-testid="person-patrons">{{ p.patrons.join(', ') }}</span></td>}
                <td>
                  <label [attr.for]="'person-patron-select-' + p.id" class="visually-hidden">Patron for {{ p.name }}</label>
                  <select
                    [id]="'person-patron-select-' + p.id"
                    data-testid="person-patron-select"
                    [value]="patronChoices()[p.id] ?? ''"
                    (change)="setPatronChoice(p.id, $any($event.target).value)"
                  >
                    <option value="">Choose a patron</option>
                    @for (o of allPeople(); track o.id) {
                      <option [value]="'' + o.id">{{ o.name }}</option>
                    }
                  </select>
                  <button type="button" data-testid="person-patron-add" (click)="addPatron(p)"
                    [attr.aria-label]="'Add patron for ' + p.name">Add patron</button>
                  @if (patronErrors()[p.id]; as err) {
                    <p role="alert" data-testid="person-patron-error">{{ err }}</p>
                  }
                </td>
                @if (shows('backing')) {<td><span data-testid="person-backing">{{ p.backing }}</span></td>}
                <td>
                  <button type="button" data-testid="person-move-up" (click)="move(p, 'up')"
                    [attr.aria-label]="'Move ' + p.name + ' up'">Up</button>
                  <button type="button" data-testid="person-move-down" (click)="move(p, 'down')"
                    [attr.aria-label]="'Move ' + p.name + ' down'">Down</button>
                  <button type="button" [attr.data-testid]="'person-edit-' + p.id" (click)="edit(p)"
                    [attr.aria-label]="'Edit ' + p.name">Edit</button>
                  <label [attr.for]="'person-statement-asof-' + p.id">Statement as of</label>
                  <input
                    [id]="'person-statement-asof-' + p.id"
                    type="date"
                    data-testid="person-statement-asof"
                    [value]="statementAsOfs()[p.id] ?? ''"
                    (input)="setStatementAsOf(p.id, $any($event.target).value)"
                  />
                  <button type="button" data-testid="person-statement" (click)="statement(p)"
                    [attr.aria-label]="'Take statement of ' + p.name">Statement</button>
                  <button type="button" data-testid="person-export-statement" (click)="exportStatement(p)"
                    [attr.aria-label]="'Download last statement of ' + p.name + ' (CSV)'">Statement CSV</button>
                  <button type="button" data-testid="person-export" (click)="exportPerson(p, $event)"
                    [attr.aria-label]="'Download row of ' + p.name + ' (CSV)'">Row CSV</button>
                  <button type="button" data-testid="person-unstate" (click)="unstate(p)"
                    [attr.aria-label]="'Cancel last statement of ' + p.name">Cancel statement</button>
                  <label [attr.for]="'person-retire-date-' + p.id">Retire from</label>
                  <input
                    [id]="'person-retire-date-' + p.id"
                    type="date"
                    data-testid="person-retire-date"
                    [value]="retireDates()[p.id] ?? ''"
                    (input)="setRetireDate(p.id, $any($event.target).value)"
                  />
                  <button type="button" data-testid="person-retire" (click)="retire(p)"
                    [attr.aria-label]="'Retire ' + p.name">Retire</button>
                  <button type="button" data-testid="person-unretire" (click)="unretire(p)"
                    [attr.aria-label]="'Unretire ' + p.name">Unretire</button>
                  <label [attr.for]="'person-merge-into-' + p.id">Merge into</label>
                  <select
                    [id]="'person-merge-into-' + p.id"
                    data-testid="person-merge-into"
                    [value]="mergeChoices()[p.id] ?? ''"
                    (change)="setMergeChoice(p.id, $any($event.target).value)"
                  >
                    <option value="">Choose a person</option>
                    @for (o of allPeople(); track o.id) {
                      <option [value]="'' + o.id">{{ o.name }}</option>
                    }
                  </select>
                  <button type="button" data-testid="person-merge" (click)="merge(p)"
                    [attr.aria-label]="'Merge ' + p.name + ' into the chosen person'">Merge</button>
                  <button type="button" data-testid="person-merge-undo" (click)="undoMerge(p)"
                    [attr.aria-label]="'Undo the last merge into ' + p.name">Undo merge</button>
                  <label [attr.for]="'person-transfer-to-' + p.id">Transfer to sheet</label>
                  <input
                    [id]="'person-transfer-to-' + p.id"
                    type="text"
                    data-testid="person-transfer-to"
                    [value]="transferTos()[p.id] ?? ''"
                    (input)="setTransferTo(p.id, $any($event.target).value)"
                  />
                  <button type="button" data-testid="person-transfer" (click)="transfer(p)"
                    [attr.aria-label]="'Transfer ' + p.name + ' to the sheet entered'">Transfer</button>
                  <button type="button" data-testid="person-transfer-undo" (click)="undoTransfer(p)"
                    [attr.aria-label]="'Undo the transfer that brought ' + p.name + ' here'">Undo transfer</button>
                  <label [attr.for]="'person-hold-from-' + p.id">Hold from</label>
                  <input
                    [id]="'person-hold-from-' + p.id"
                    type="date"
                    data-testid="person-hold-from"
                    [value]="holdFroms()[p.id] ?? ''"
                    (input)="setHoldFrom(p.id, $any($event.target).value)"
                  />
                  <label [attr.for]="'person-hold-to-' + p.id">to</label>
                  <input
                    [id]="'person-hold-to-' + p.id"
                    type="date"
                    data-testid="person-hold-to"
                    [value]="holdTos()[p.id] ?? ''"
                    (input)="setHoldTo(p.id, $any($event.target).value)"
                  />
                  <button type="button" data-testid="person-hold-toggle" (click)="hold(p)"
                    [attr.aria-label]="'Hold ' + p.name">Hold</button>
                  <label [attr.for]="'person-flag-reason-' + p.id">Flag reason</label>
                  <input
                    [id]="'person-flag-reason-' + p.id"
                    type="text"
                    data-testid="person-flag-reason"
                    [value]="flagReasons()[p.id] ?? ''"
                    (input)="setFlagReason(p.id, $any($event.target).value)"
                  />
                  <label [attr.for]="'person-flag-until-' + p.id">until</label>
                  <input
                    [id]="'person-flag-until-' + p.id"
                    type="date"
                    data-testid="person-flag-until"
                    [value]="flagUntils()[p.id] ?? ''"
                    (input)="setFlagUntil(p.id, $any($event.target).value)"
                  />
                  <button type="button" data-testid="person-flag" (click)="flag(p)"
                    [attr.aria-label]="'Flag ' + p.name">Flag</button>
                  @if (rowErrors()[p.id]; as err) {
                    <p role="alert" data-testid="person-error">{{ err }}</p>
                  }
                </td>
                <td><app-plans [person]="p" /></td>
                <td (click)="clearRowError(p.id)"><app-claims [person]="p" /></td>
              </tr>
            }
          </tbody>
        </table>
      } @else {
        <p data-testid="people-none">No people yet.</p>
      }
      <p>Claimed total: <strong data-testid="rollup-claimed-total">{{ claimedTotal() | figure }}</strong></p>
      <p>Due total: <strong data-testid="rollup-due-total">{{ dueTotal() | figure }}</strong></p>
      <p>Settled total: <strong data-testid="rollup-settled-total">{{ settledTotal() | figure }}</strong>,
        open total: <strong data-testid="rollup-open-total">{{ openTotal() | figure }}</strong></p>
      <p>Overdue: <strong data-testid="rollup-overdue-count">{{ overdueCount() }}</strong>
        totalling <strong data-testid="rollup-overdue-total">{{ overdueTotal() | figure }}</strong></p>
      <p>Due by age: 0–30 days: <strong data-testid="rollup-aged-0-30">{{ aged0to30() | figure }}</strong>,
        31–60: <strong data-testid="rollup-aged-31-60">{{ aged31to60() | figure }}</strong>,
        61+: <strong data-testid="rollup-aged-61">{{ aged61() | figure }}</strong></p>
      <p>Cut total: <strong data-testid="rollup-cut-total">{{ sheetCutTotal() | figure }}</strong></p>
      @if (tagTotals().length) {
        <h3>Due by tag</h3>
        <ul aria-label="Due total by tag">
          @for (t of tagTotals(); track t.tag) {
            <li>{{ t.tag }}: <strong [attr.data-testid]="'tag-' + t.tag + '-due-total'">{{ t.total | figure }}</strong></li>
          }
        </ul>
      }
      @if (monthTotals().length) {
        <h3>Due by month</h3>
        <ul aria-label="Due total by month">
          @for (m of monthTotals(); track m.month) {
            <li>{{ m.month }}: <strong [attr.data-testid]="'month-' + m.month + '-due-total'">{{ m.total | figure }}</strong></li>
          }
        </ul>
      }
    </section>
  `,
})
export class People {
  protected readonly session = inject(Session);

  /** The count of the person's claims with the status. */
  protected claimCount(p: Person, status: ClaimStatus): number {
    return p.claims.filter((c) => c.status === status).length;
  }
  protected readonly grades = this.session.grades;
  protected readonly columns = PEOPLE_COLUMNS;
  /** Whether the signed-in user's screen shows the given people-list column. */
  protected shows(key: string): boolean {
    return !this.session.hiddenColumns().has(key);
  }
  protected readonly allPeople = computed(() => this.session.sheet()?.people ?? []);
  protected readonly showRetired = this.session.showRetired;
  /** What the last bulk open reported; cleared while the next one runs. */
  protected readonly bulkResult = signal<{ opened: number; refused: number } | null>(null);
  protected readonly bulkError = signal<string | null>(null);
  private bulkBusy = false;

  protected async bulkOpen(): Promise<void> {
    if (this.bulkBusy) return;
    this.bulkBusy = true;
    this.bulkResult.set(null);
    this.bulkError.set(null);
    try {
      this.bulkResult.set(await this.session.bulkOpen());
    } catch (e) {
      this.bulkError.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.bulkBusy = false;
    }
  }
  /** What the last bulk settle reported; cleared while the next one runs. */
  protected readonly bulkSettleResult = signal<{ settled: number; refused: number } | null>(null);
  protected readonly bulkSettleError = signal<string | null>(null);
  private bulkSettleBusy = false;

  protected async bulkSettle(): Promise<void> {
    if (this.bulkSettleBusy) return;
    this.bulkSettleBusy = true;
    this.bulkSettleResult.set(null);
    this.bulkSettleError.set(null);
    try {
      this.bulkSettleResult.set(await this.session.bulkSettle());
    } catch (e) {
      this.bulkSettleError.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.bulkSettleBusy = false;
    }
  }
  /** The bulk void: the sheet's void reasons, the one chosen, what the last one reported (cleared while the next one
   *  runs) and why it failed. */
  protected readonly voidReasons = computed(() => this.session.sheet()?.voidReasons ?? []);
  protected readonly bulkVoidReason = signal('');
  protected readonly bulkVoidResult = signal<{ voided: number; refused: number } | null>(null);
  protected readonly bulkVoidError = signal<string | null>(null);
  private bulkVoidBusy = false;

  protected async bulkVoid(): Promise<void> {
    if (this.bulkVoidBusy) return;
    this.bulkVoidBusy = true;
    this.bulkVoidResult.set(null);
    this.bulkVoidError.set(null);
    const reason = this.voidReasons().includes(this.bulkVoidReason()) ? this.bulkVoidReason() : '';
    try {
      this.bulkVoidResult.set(await this.session.bulkVoid(reason));
    } catch (e) {
      this.bulkVoidError.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.bulkVoidBusy = false;
    }
  }
  /** The bulk move: the chosen person's id, what the last one reported (cleared while the next one runs) and why
   *  it failed. */
  protected readonly bulkReassignTo = signal('');
  protected readonly bulkReassignResult = signal<{ reassigned: number; refused: number } | null>(null);
  protected readonly bulkReassignError = signal<string | null>(null);
  private bulkReassignBusy = false;

  protected async bulkReassign(): Promise<void> {
    if (this.bulkReassignBusy) return;
    this.bulkReassignBusy = true;
    this.bulkReassignResult.set(null);
    this.bulkReassignError.set(null);
    try {
      const to = this.bulkReassignTo();
      this.bulkReassignResult.set(await this.session.bulkReassign(to ? Number(to) : null));
    } catch (e) {
      this.bulkReassignError.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.bulkReassignBusy = false;
    }
  }
  /** The bulk re-date: the new date, what the last one reported (cleared while the next one runs) and why it failed. */
  protected readonly bulkRedateDate = signal('');
  protected readonly bulkRedateResult = signal<{ redated: number; refused: number } | null>(null);
  protected readonly bulkRedateError = signal<string | null>(null);
  private bulkRedateBusy = false;

  protected async bulkRedate(): Promise<void> {
    if (this.bulkRedateBusy) return;
    this.bulkRedateBusy = true;
    this.bulkRedateResult.set(null);
    this.bulkRedateError.set(null);
    try {
      this.bulkRedateResult.set(await this.session.bulkRedate(this.bulkRedateDate()));
    } catch (e) {
      this.bulkRedateError.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.bulkRedateBusy = false;
    }
  }
  /** The bulk grade form: the grade, its from-date (blank: the sheet's today), what the last one changed (cleared
   *  while the next one runs) and why it was refused. */
  protected readonly bulkGradeValue = signal<string>(GRADES[0]);
  protected readonly bulkGradeFrom = signal('');
  protected readonly bulkGraded = signal<number | null>(null);
  protected readonly bulkGradeError = signal<string | null>(null);
  private bulkGradeBusy = false;

  protected async bulkGrade(event: Event): Promise<void> {
    event.preventDefault();
    if (this.bulkGradeBusy) return;
    this.bulkGradeBusy = true;
    this.bulkGraded.set(null);
    this.bulkGradeError.set(null);
    this.session.selectedPeople().forEach((id) => this.clearRowError(id));
    try {
      this.bulkGraded.set(await this.session.bulkGrade(this.bulkGradeValue(), this.bulkGradeFrom()));
    } catch (e) {
      this.bulkGradeError.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.bulkGradeBusy = false;
    }
  }
  /** The bulk retire form: its from-date (blank: the sheet's today), how many the last one retired (cleared while
   *  the next one runs) and why it was refused. */
  protected readonly bulkRetireFrom = signal('');
  protected readonly bulkRetired = signal<number | null>(null);
  protected readonly bulkRetireError = signal<string | null>(null);
  private bulkRetireBusy = false;

  protected async bulkRetire(event: Event): Promise<void> {
    event.preventDefault();
    if (this.bulkRetireBusy) return;
    this.bulkRetireBusy = true;
    this.bulkRetired.set(null);
    this.bulkRetireError.set(null);
    this.session.selectedPeople().forEach((id) => this.clearRowError(id));
    try {
      this.bulkRetired.set(await this.session.bulkRetire(this.bulkRetireFrom()));
    } catch (e) {
      this.bulkRetireError.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.bulkRetireBusy = false;
    }
  }
  /** The bulk hold form: its from-date (blank: the sheet's today), to-date (blank: no end), how many the last one
   *  held (cleared while the next one runs) and why it was refused. */
  protected readonly bulkHoldFrom = signal('');
  protected readonly bulkHoldTo = signal('');
  protected readonly bulkHeld = signal<number | null>(null);
  protected readonly bulkHoldError = signal<string | null>(null);
  private bulkHoldBusy = false;

  protected async bulkHold(event: Event): Promise<void> {
    event.preventDefault();
    if (this.bulkHoldBusy) return;
    this.bulkHoldBusy = true;
    this.bulkHeld.set(null);
    this.bulkHoldError.set(null);
    this.session.selectedPeople().forEach((id) => this.clearRowError(id));
    try {
      this.bulkHeld.set(await this.session.bulkHold(this.bulkHoldFrom(), this.bulkHoldTo()));
    } catch (e) {
      this.bulkHoldError.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.bulkHoldBusy = false;
    }
  }
  /** The sort chosen on each signed-in user's screen (by folded user name); "added" is list order. */
  private readonly sortByUser = signal<Record<string, SortKey>>({});
  protected readonly sortBy = computed<SortKey>(() =>
    this.sortByUser()[foldName(this.session.user() ?? '')] ?? 'added');
  protected setSortBy(value: string): void {
    const key: SortKey = (SORT_KEYS as readonly string[]).includes(value) ? (value as SortKey) : 'added';
    const user = foldName(this.session.user() ?? '');
    this.sortByUser.update((m) => ({ ...m, [user]: key }));
  }
  /** For a user whose role on the sheet is restricted, the ids of the people they may see listed: the person with
   *  their name (by name or alias, case and surrounding spaces ignored) and the leads and members of the crews that
   *  person leads or belongs to. Null for any other role: everyone is listed. Only the list is narrowed; every
   *  figure stays over the whole sheet. */
  private readonly visibleTo = computed<Set<number> | null>(() => {
    const sheet = this.session.sheet();
    const key = foldName(this.session.user() ?? '');
    if (!sheet) return null;
    const role = sheet.roles.find((r) => foldName(r.user) === key)?.role;
    if (role !== 'restricted') return null;
    const visible = new Set<number>();
    const me = sheet.people.find((p) => foldName(p.name) === key)
      ?? sheet.people.find((p) => (p.aliases ?? []).some((a) => foldName(a) === key));
    if (!key || !me) return visible;
    visible.add(me.id);
    for (const crew of sheet.crews ?? []) {
      const ids = crew.members.map((m) => m.personId);
      if (crew.leadId !== null) ids.push(crew.leadId);
      if (!ids.includes(me.id)) continue;
      for (const id of ids) visible.add(id);
    }
    return visible;
  });
  /** The people listed: retired people only while "show retired" is on, in the screen's sort. Sorting changes
   *  only what is shown: list order (positions, rollups, actions) stays the store's. */
  protected readonly people = computed(() => {
    const visible = this.visibleTo();
    const all = visible ? this.allPeople().filter((p) => visible.has(p.id)) : this.allPeople();
    const listed = this.showRetired() ? all : all.filter((p) => !p.retired);
    const key = this.sortBy();
    if (key === 'added') return listed;
    const compare = PERSON_COMPARE[key];
    // Array.prototype.sort is stable: equal keys keep list order.
    return [...listed].sort(compare);
  });
  protected readonly claimedTotal = computed(() => this.session.sheet()?.claimedTotal ?? '0.00');
  protected readonly dueTotal = computed(() => this.session.sheet()?.dueTotal ?? '0.00');
  protected readonly overdueCount = computed(() => this.session.sheet()?.overdueCount ?? 0);
  protected readonly aged0to30 = computed(() => this.session.sheet()?.aged0to30 ?? '0.00');
  protected readonly aged31to60 = computed(() => this.session.sheet()?.aged31to60 ?? '0.00');
  protected readonly aged61 = computed(() => this.session.sheet()?.aged61 ?? '0.00');
  protected readonly overdueTotal = computed(() => this.session.sheet()?.overdueTotal ?? '0.00');
  protected readonly settledTotal = computed(() => this.session.sheet()?.settledTotal ?? '0.00');
  protected readonly tagTotals = computed(() =>
    Object.entries(this.session.sheet()?.tagTotals ?? {})
      .map(([tag, total]) => ({ tag, total }))
      .sort((a, b) => (a.tag < b.tag ? -1 : a.tag > b.tag ? 1 : 0)));
  protected readonly monthTotals = computed(() =>
    Object.entries(this.session.sheet()?.monthTotals ?? {})
      .map(([month, total]) => ({ month, total }))
      .sort((a, b) => (a.month < b.month ? -1 : a.month > b.month ? 1 : 0)));
  protected readonly openTotal = computed(() => this.session.sheet()?.openTotal ?? '0.00');
  /** Each person's cuts (in cents) across every pool they are a member of; a pool showing no cuts adds nothing. */
  private readonly cutCents = computed(() => {
    const cents = new Map<number, number>();
    for (const pool of this.session.sheet()?.pools ?? []) {
      for (const m of pool.members) {
        if (m.personId == null || m.pool || m.cut == null || m.cut === '') continue;
        cents.set(m.personId, (cents.get(m.personId) ?? 0) + toCents(m.cut));
      }
    }
    return cents;
  });
  /** A person's cut total, two decimals. */
  protected cutTotal(personId: number): string {
    return fromCents(this.cutCents().get(personId) ?? 0);
  }
  /** The person's score band: HIGH at or above the high threshold, MID at or above the mid one, else LOW;
   *  blank while either threshold is blank. */
  protected band(score: number): string {
    const sheet = this.session.sheet();
    const mid = sheet?.scoreMid;
    const high = sheet?.scoreHigh;
    if (mid == null || high == null) return '';
    return score >= high ? 'HIGH' : score >= mid ? 'MID' : 'LOW';
  }

  /** The sheet's cut total: everyone's cut totals added up, the single highest and lowest left out when three or
   *  more people have one (as the store computes it), two decimals. */
  protected readonly sheetCutTotal = computed(() => this.session.sheet()?.cutTotal ?? '0.00');
  private readonly sheetId = computed(() => this.session.sheet()?.id ?? null);
  /** The person whose editor is open; closed whenever another sheet is loaded. */
  protected readonly editingId = linkedSignal<string | null, number | null>({
    source: this.sheetId,
    computation: () => null,
  });
  protected readonly name = signal('');
  protected readonly grade = signal<string>('A');
  /** The date the form's grade applies from; blank: the sheet's today. */
  protected readonly gradeFrom = signal('');
  /** The person's own terms in days; blank: none. */
  protected readonly terms = signal('');
  /** The date the person's terms apply from; blank: from the beginning of time. */
  protected readonly termsFrom = signal('');
  /** The person's contact; blank: none. */
  protected readonly contact = signal('');
  /** The person's tags, comma separated; blank: none. */
  protected readonly tags = signal('');
  protected readonly error = signal<string | null>(null);
  /** The version of the person the open editor loaded. */
  private version = 0;
  /** A submit is waiting for its answer; a second submit meanwhile is ignored. */
  private busy = false;

  protected readonly quickName = signal('');
  protected readonly quickAmount = signal('');
  protected readonly quickError = signal<string | null>(null);
  /** A quick-add is waiting for its answer; a second submit meanwhile is ignored. */
  private quickBusy = false;

  protected readonly pasteText = signal('');
  /** How many lines the last paste put through; cleared while the next one runs. */
  protected readonly pasteAdded = signal<number | null>(null);
  protected readonly pasteError = signal<string | null>(null);
  private pasteBusy = false;

  protected async pasteClaims(event: Event): Promise<void> {
    event.preventDefault();
    if (this.pasteBusy) return;
    this.pasteBusy = true;
    this.pasteAdded.set(null);
    this.pasteError.set(null);
    try {
      this.pasteAdded.set(await this.session.pasteClaims(this.pasteText()));
      this.pasteText.set('');
    } catch (e) {
      this.pasteError.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.pasteBusy = false;
    }
  }

  protected readonly importText = signal('');
  /** How many people the last import added and updated; cleared while the next one runs. */
  protected readonly importAdded = signal<number | null>(null);
  protected readonly importUpdated = signal<number | null>(null);
  protected readonly importError = signal<string | null>(null);
  private importBusy = false;

  protected async importPeople(event: Event): Promise<void> {
    event.preventDefault();
    if (this.importBusy) return;
    this.importBusy = true;
    this.importAdded.set(null);
    this.importUpdated.set(null);
    this.importError.set(null);
    try {
      const result = await this.session.importPeople(this.importText());
      this.importUpdated.set(result.updated);
      this.importAdded.set(result.added);
      this.importText.set('');
    } catch (e) {
      this.importError.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.importBusy = false;
    }
  }

  /** Downloads every person (retired included), in list order, as a CSV file. */
  protected exportCsv(): void {
    const lines = ['name,grade,retired-from,due-total'];
    for (const p of this.allPeople()) {
      lines.push([p.name, p.grade, p.retiredFrom ?? '', p.dueTotal].map(csvCell).join(','));
    }
    this.downloadCsv('people', lines);
  }

  /** Downloads every claim as a CSV file: people in list order (retired included), each person's claims oldest
   *  first, with the figures as the claim rows show them. */
  protected exportClaims(): void {
    const lines = ['person,number,date,amount,due,status,period'];
    for (const p of this.allPeople()) {
      for (const c of [...p.claims].reverse()) {
        lines.push([p.name, c.number ?? '', c.date, c.amount, c.due, c.status, c.period ?? ''].map(csvCell).join(','));
      }
    }
    this.downloadCsv('claims', lines);
  }

  /** Downloads the period figures as a CSV file: people in list order (retired included), each person's periods
   *  in the order added, with the due-total and carried figures as the rows show them. */
  protected exportPeriods(): void {
    const lines = ['person,period,figure,carried'];
    for (const p of this.allPeople()) {
      for (const pd of p.periodDues) {
        lines.push([p.name, pd.period, pd.dueTotal, pd.carried].map(csvCell).join(','));
      }
    }
    this.downloadCsv('periods', lines);
  }

  /** Downloads the person's statement as a CSV file: their claims bound by their last statement, oldest first,
   *  with the bound figure as the claim shows it. */
  protected exportStatement(p: Person): void {
    const lines = ['number,date,amount,figure,status'];
    for (const c of [...p.claims].reverse()) {
      if (!c.stated) continue;
      lines.push([c.number ?? '', c.date, c.amount, c.figure, c.status].map(csvCell).join(','));
    }
    this.downloadCsv('statement-' + p.id, lines);
  }

  /** Downloads the person's row as a CSV file: one line per cell, with the value as the row shows it. */
  protected exportPerson(p: Person, event: Event): void {
    const row = (event.target as HTMLElement).closest('tr');
    const lines = ['cell,value'];
    for (const cell of PERSON_EXPORT_CELLS) {
      const text = row?.querySelector('[data-testid="' + cell + '"]')?.textContent?.trim() ?? '';
      lines.push([cell, text].map(csvCell).join(','));
    }
    this.downloadCsv('person-' + p.id, lines);
  }

  private downloadCsv(kind: string, lines: string[]): void {
    const blob = new Blob([lines.join('\n') + '\n'], { type: 'text/csv;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = kind + '-' + (this.sheetId() ?? 'sheet') + '.csv';
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }

  protected async quickAdd(event: Event): Promise<void> {
    event.preventDefault();
    if (this.quickBusy) return;
    this.quickBusy = true;
    this.quickError.set(null);
    try {
      await this.session.quickAdd(this.quickName(), this.quickAmount());
      this.quickName.set('');
      this.quickAmount.set('');
    } catch (e) {
      this.quickError.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.quickBusy = false;
    }
  }

  /** The error of the last refused action on each person's row, by person id. */
  protected readonly rowErrors = signal<Record<number, string>>({});

  /** The retirement date typed on each person's row, by person id. */
  protected readonly retireDates = signal<Record<number, string>>({});

  protected setRetireDate(id: number, value: string): void {
    this.retireDates.update((d) => ({ ...d, [id]: value }));
    this.clearRowError(id);
  }

  /** The hold from- and to-dates typed on each person's row, by person id. */
  protected readonly holdFroms = signal<Record<number, string>>({});
  protected readonly holdTos = signal<Record<number, string>>({});

  protected setHoldFrom(id: number, value: string): void {
    this.holdFroms.update((d) => ({ ...d, [id]: value }));
    this.clearRowError(id);
  }

  protected setHoldTo(id: number, value: string): void {
    this.holdTos.update((d) => ({ ...d, [id]: value }));
    this.clearRowError(id);
  }

  /** The patron chosen on each person's row (a person id as text), by person id. */
  protected readonly patronChoices = signal<Record<number, string>>({});
  /** The error of the last refused patron on each person's row, by person id. */
  protected readonly patronErrors = signal<Record<number, string>>({});

  protected setPatronChoice(id: number, value: string): void {
    this.patronChoices.update((c) => ({ ...c, [id]: value }));
    this.clearRowError(id);
  }

  protected async addPatron(p: Person): Promise<void> {
    this.clearRowError(p.id);
    const choice = this.patronChoices()[p.id] ?? '';
    try {
      if (!choice) throw new Error('Choose a person to name as patron.');
      await this.session.addPatron(p.id, Number(choice));
      this.patronChoices.update((c) => {
        const { [p.id]: _, ...rest } = c;
        return rest;
      });
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.patronErrors.update((errs) => ({ ...errs, [p.id]: message }));
    }
  }

  /** Removes the row's errors: the next action on the row (its claims included) clears them. */
  protected clearRowError(id: number): void {
    this.patronErrors.update((errs) => {
      const { [id]: _, ...rest } = errs;
      return rest;
    });
    this.rowErrors.update((errs) => {
      const { [id]: _, ...rest } = errs;
      return rest;
    });
  }

  /** The alias typed on each person's row, by person id. */
  protected readonly aliasInputs = signal<Record<number, string>>({});

  protected setAliasInput(id: number, value: string): void {
    this.aliasInputs.update((a) => ({ ...a, [id]: value }));
    this.clearRowError(id);
  }

  protected async addAlias(p: Person): Promise<void> {
    this.clearRowError(p.id);
    try {
      const alias = (this.aliasInputs()[p.id] ?? '').trim();
      if (!alias) throw new Error('Enter an alias.');
      await this.session.addAlias(p.id, alias);
      this.aliasInputs.update((a) => {
        const { [p.id]: _, ...rest } = a;
        return rest;
      });
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [p.id]: message }));
    }
  }

  /** The person chosen to merge each person's row into (a person id as text), by person id. */
  protected readonly mergeChoices = signal<Record<number, string>>({});

  protected setMergeChoice(id: number, value: string): void {
    this.mergeChoices.update((c) => ({ ...c, [id]: value }));
    this.clearRowError(id);
  }

  protected async merge(p: Person): Promise<void> {
    this.clearRowError(p.id);
    const choice = this.mergeChoices()[p.id] ?? '';
    try {
      if (!choice) throw new Error('Choose a person to merge into.');
      await this.session.mergePerson(p.id, Number(choice));
      this.mergeChoices.update((c) => {
        const { [p.id]: _, ...rest } = c;
        return rest;
      });
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [p.id]: message }));
    }
  }

  /** The id of the sheet each person's row is to be transferred to, by person id. */
  protected readonly transferTos = signal<Record<number, string>>({});

  protected setTransferTo(id: number, value: string): void {
    this.transferTos.update((t) => ({ ...t, [id]: value }));
    this.clearRowError(id);
  }

  protected async transfer(p: Person): Promise<void> {
    this.clearRowError(p.id);
    try {
      await this.session.transferPerson(p.id, this.transferTos()[p.id] ?? '');
      this.transferTos.update((t) => {
        const { [p.id]: _, ...rest } = t;
        return rest;
      });
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [p.id]: message }));
    }
  }

  protected async undoMerge(p: Person): Promise<void> {
    this.clearRowError(p.id);
    try {
      await this.session.undoMerge(p.id);
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [p.id]: message }));
    }
  }

  protected async undoTransfer(p: Person): Promise<void> {
    this.clearRowError(p.id);
    try {
      await this.session.undoTransfer(p.id);
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [p.id]: message }));
    }
  }

  protected async retire(p: Person): Promise<void> {
    this.clearRowError(p.id);
    try {
      await this.session.retirePerson(p.id, this.retireDates()[p.id] ?? '');
      this.retireDates.update((d) => {
        const { [p.id]: _, ...rest } = d;
        return rest;
      });
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [p.id]: message }));
    }
  }

  protected async unretire(p: Person): Promise<void> {
    this.clearRowError(p.id);
    try {
      await this.session.unretirePerson(p.id);
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [p.id]: message }));
    }
  }

  /** The grade chosen in each person's row select, by person id (absent: the person's grade). */
  protected readonly inlineGrades = signal<Record<number, string>>({});

  protected setInlineGrade(id: number, value: string): void {
    this.inlineGrades.update((g) => ({ ...g, [id]: value }));
    this.clearRowError(id);
  }

  /** Records the grade chosen on the row from the sheet's today, exactly as the person form would. */
  protected async saveInlineGrade(p: Person): Promise<void> {
    this.clearRowError(p.id);
    const grade = this.inlineGrades()[p.id] ?? p.grade;
    const terms = p.terms === null || p.terms === undefined ? '' : String(p.terms);
    try {
      await this.session.updatePerson(p.id, p.name, grade, '', p.version, terms, p.contact ?? '', (p.tags ?? []).join(', '));
      this.inlineGrades.update((g) => {
        const { [p.id]: _, ...rest } = g;
        return rest;
      });
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [p.id]: message }));
    }
  }

  /** The approver typed on each person's row, by person id. */
  protected readonly approvers = signal<Record<number, string>>({});

  protected setApproverInput(id: number, value: string): void {
    this.approvers.update((d) => ({ ...d, [id]: value }));
    this.clearRowError(id);
  }

  protected async saveApprover(p: Person): Promise<void> {
    this.clearRowError(p.id);
    try {
      await this.session.setApprover(p.id, this.approvers()[p.id] ?? '');
      this.approvers.update((d) => {
        const { [p.id]: _, ...rest } = d;
        return rest;
      });
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [p.id]: message }));
    }
  }

  /** The flag reason and until-date typed on each person's row, by person id. */
  protected readonly flagReasons = signal<Record<number, string>>({});
  protected readonly flagUntils = signal<Record<number, string>>({});

  protected setFlagReason(id: number, value: string): void {
    this.flagReasons.update((d) => ({ ...d, [id]: value }));
    this.clearRowError(id);
  }

  protected setFlagUntil(id: number, value: string): void {
    this.flagUntils.update((d) => ({ ...d, [id]: value }));
    this.clearRowError(id);
  }

  protected async flag(p: Person): Promise<void> {
    this.clearRowError(p.id);
    try {
      await this.session.flagPerson(p.id, this.flagReasons()[p.id] ?? '', this.flagUntils()[p.id] ?? '');
      const drop = (d: Record<number, string>) => {
        const { [p.id]: _, ...rest } = d;
        return rest;
      };
      this.flagReasons.update(drop);
      this.flagUntils.update(drop);
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [p.id]: message }));
    }
  }

  protected async hold(p: Person): Promise<void> {
    this.clearRowError(p.id);
    try {
      await this.session.holdPerson(p.id, this.holdFroms()[p.id] ?? '', this.holdTos()[p.id] ?? '');
      const drop = (d: Record<number, string>) => {
        const { [p.id]: _, ...rest } = d;
        return rest;
      };
      this.holdFroms.update(drop);
      this.holdTos.update(drop);
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [p.id]: message }));
    }
  }

  protected async move(p: Person, direction: 'up' | 'down'): Promise<void> {
    this.clearRowError(p.id);
    try {
      await this.session.movePerson(p.id, direction);
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [p.id]: message }));
    }
  }

  protected async watch(p: Person): Promise<void> {
    this.clearRowError(p.id);
    try {
      await this.session.toggleWatch(p.id);
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [p.id]: message }));
    }
  }

  /** The statement as-of date typed on each person's row, by person id; blank takes the statement now. */
  protected readonly statementAsOfs = signal<Record<number, string>>({});

  protected setStatementAsOf(id: number, value: string): void {
    this.statementAsOfs.update((d) => ({ ...d, [id]: value }));
    this.clearRowError(id);
  }

  protected async statement(p: Person): Promise<void> {
    this.clearRowError(p.id);
    try {
      await this.session.takeStatement(p.id, this.statementAsOfs()[p.id] ?? '');
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [p.id]: message }));
    } finally {
      // the as-of date typed is for this statement only, taken or refused: the next one starts blank
      this.statementAsOfs.update((d) => {
        const { [p.id]: _, ...rest } = d;
        return rest;
      });
    }
  }

  protected async unstate(p: Person): Promise<void> {
    this.clearRowError(p.id);
    try {
      await this.session.cancelStatement(p.id);
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [p.id]: message }));
    }
  }

  protected edit(p: Person): void {
    this.editingId.set(p.id);
    this.version = p.version;
    this.name.set(p.name);
    this.grade.set(p.grade);
    this.gradeFrom.set('');
    this.termsFrom.set('');
    this.terms.set(p.terms === null || p.terms === undefined ? '' : String(p.terms));
    this.contact.set(p.contact ?? '');
    this.tags.set((p.tags ?? []).join(', '));
    this.error.set(null);
  }

  protected reset(): void {
    this.editingId.set(null);
    this.name.set('');
    this.grade.set('A');
    this.gradeFrom.set('');
    this.termsFrom.set('');
    this.terms.set('');
    this.contact.set('');
    this.tags.set('');
    this.error.set(null);
  }

  protected async save(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.busy = true;
    this.error.set(null);
    const id = this.editingId();
    try {
      if (id === null) await this.session.addPerson(this.name(), this.grade(), this.terms(), this.contact(), this.tags());
      else await this.session.updatePerson(id, this.name(), this.grade(), this.gradeFrom(), this.version, this.terms(), this.contact(), this.tags(), this.termsFrom());
      this.reset();
    } catch (e) {
      if (e instanceof ConflictError && id !== null) {
        const current = this.allPeople().find((p) => p.id === id);
        if (current) this.edit(current);
        else this.reset();
      } else if (id !== null) {
        // a refused edit closes the editor (the person is unchanged), so the form is ready to add again
        this.reset();
      }
      this.error.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.busy = false;
    }
  }
}

/** A two-decimal amount as whole cents. */
function toCents(amount: string): number {
  return Math.round(Number(amount) * 100);
}

/** Whole cents as a two-decimal amount. */
function fromCents(cents: number): string {
  const sign = cents < 0 ? '-' : '';
  const abs = Math.abs(cents);
  return sign + Math.floor(abs / 100) + '.' + String(abs % 100).padStart(2, '0');
}

type SortKey = 'added' | 'name' | 'grade' | 'due-total';
const SORT_KEYS: readonly SortKey[] = ['added', 'name', 'grade', 'due-total'];

/** A name as names are compared: case and surrounding spaces ignored. */
function foldName(name: string): string {
  return name.trim().toLowerCase();
}

/** A due total in cents, null for n/a. */
function dueCents(due: string): number | null {
  if (!/^-?\d+(\.\d+)?$/.test(due.trim())) return null;
  return Math.round(Number(due) * 100);
}

/** A grade's place when sorting: A, B and C first, then added grades by code. */
function gradeRank(grade: Grade): number {
  const base = GRADES.indexOf(grade);
  return base >= 0 ? base : GRADES.length;
}

type Listed = { name: string; grade: Grade; dueTotal: string };
const PERSON_COMPARE: Record<Exclude<SortKey, 'added'>, (a: Listed, b: Listed) => number> = {
  name: (a, b) => {
    const x = foldName(a.name), y = foldName(b.name);
    return x < y ? -1 : x > y ? 1 : 0;
  },
  grade: (a, b) => gradeRank(a.grade) - gradeRank(b.grade) || (a.grade < b.grade ? -1 : a.grade > b.grade ? 1 : 0),
  'due-total': (a, b) => {
    const x = dueCents(a.dueTotal), y = dueCents(b.dueTotal);
    if (x === null || y === null) return x === y ? 0 : x === null ? 1 : -1;
    return x - y;
  },
};
