import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { FigurePipe, formatFigure } from '../../core/figure.pipe';
import { MonthDue, PERSON_COLUMNS, Person, PersonColumn, PersonSort, Session, TagDue } from '../../core/session';
import { Claims } from './claims';
import { QuickAdd } from './quick-add';
import { PasteClaims } from './paste-claims';
import { ImportPeople } from './import-people';
import { PersonPlans } from '../plans/person-plans';
import { roleOn } from '../dashboard/dashboard';

/** A CSV field, quoted (inner quotes doubled) when it holds a comma, quote or line end. */
const csvField = (v: string): string => (/[",\r\n]/.test(v) ? '"' + v.replace(/"/g, '""') + '"' : v);

// The sheet's people: one form adds a person, or saves the person whose editor is open.
@Component({
  selector: 'app-people',
  imports: [FigurePipe, Claims, QuickAdd, PasteClaims, ImportPeople, PersonPlans],
  template: `
    <section aria-labelledby="people-heading">
      <h2 id="people-heading">People</h2>

      <app-quick-add [sheetId]="sheetId()" />
      <app-paste-claims [sheetId]="sheetId()" />
      <app-import-people [sheetId]="sheetId()" />

      <form [attr.aria-label]="editingId() === null ? 'Add person' : 'Edit person'" (submit)="submit($event)">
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
          (change)="grade.set(value($event)); error.set(null)"
        >
          @for (g of grades(); track g) {
            <option [value]="g" [selected]="g === grade()">{{ g | figure }}</option>
          }
        </select>
        <label for="person-form-grade-from">Grade from (yyyy-mm-dd, blank = today)</label>
        <input
          id="person-form-grade-from"
          data-testid="person-form-grade-from"
          [value]="gradeFrom()"
          (input)="gradeFrom.set(value($event)); error.set(null)"
        />
        <label for="person-form-terms">Terms (days, blank = none)</label>
        <input
          id="person-form-terms"
          data-testid="person-form-terms"
          inputmode="numeric"
          [value]="terms()"
          (input)="terms.set(value($event)); error.set(null)"
        />
        <label for="person-form-terms-from">Terms from (yyyy-mm-dd, blank = from the beginning)</label>
        <input
          id="person-form-terms-from"
          data-testid="person-form-terms-from"
          [value]="termsFrom()"
          (input)="termsFrom.set(value($event)); error.set(null)"
        />
        <label for="person-form-contact">Contact (blank = none)</label>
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
          [value]="tags()"
          (input)="tags.set(value($event)); error.set(null)"
        />
        <button type="submit" data-testid="person-form-submit" [disabled]="saving()">
          {{ (editingId() === null ? 'Add person' : 'Save person') | figure }}
        </button>
        @if (editingId() !== null) {
          <button type="button" data-testid="person-form-cancel" (click)="reset()">Cancel</button>
        }
        @if (error(); as err) {
          <p role="alert" data-testid="person-form-error">{{ err | figure }}</p>
        }
      </form>

      <label>
        <input
          type="checkbox"
          data-testid="show-retired"
          [checked]="session.showRetired()"
          (change)="session.showRetired.set(checked($event))"
        />
        Show retired
      </label>

      <label>
        Sort by
        <select
          data-testid="sort-by"
          [value]="session.sortBy()"
          (change)="session.sortBy.set(sortKey($event))"
        >
          <option value="added">Added</option>
          <option value="name">Name</option>
          <option value="grade">Grade</option>
          <option value="due-total">Due total</option>
        </select>
      </label>

      <button type="button" data-testid="export-people" (click)="exportCsv()">Export CSV</button>
      <button type="button" data-testid="export-claims" (click)="exportClaims()">Export claims CSV</button>
      <button type="button" data-testid="export-periods" (click)="exportPeriods()">Export period figures CSV</button>

      <div role="group" aria-label="Selected claims">
        <button type="button" data-testid="bulk-open" [disabled]="bulkOpening()" (click)="bulkOpen()">
          Open selected claims
        </button>
        @if (bulkResult(); as r) {
          <span aria-live="polite">
            Opened <span data-testid="bulk-opened">{{ r.opened | figure }}</span>, refused
            <span data-testid="bulk-refused">{{ r.refused | figure }}</span>
          </span>
        }
        @if (bulkError(); as be) {
          <p role="alert" data-testid="bulk-open-error">{{ be | figure }}</p>
        }
        <button type="button" data-testid="bulk-settle" [disabled]="bulkSettling()" (click)="bulkSettle()">
          Settle selected claims
        </button>
        <span>Last batch <span data-testid="bulk-settle-batch">{{ (session.sheet()?.settleBatch ?? '') | figure }}</span></span>
        @if (settleResult(); as r) {
          <span aria-live="polite">
            Settled <span data-testid="bulk-settled">{{ r.settled | figure }}</span>, refused
            <span data-testid="bulk-settle-refused">{{ r.refused | figure }}</span>
          </span>
        }
        @if (settleError(); as se) {
          <p role="alert" data-testid="bulk-settle-error">{{ se | figure }}</p>
        }
        @if (bulkVoidReasons().length > 0) {
          <label for="bulk-void-reason">Void reason</label>
          <select id="bulk-void-reason" data-testid="bulk-void-reason"
            (change)="bulkVoidReason.set(value($event)); voidError.set(null)">
            <option value="" [selected]="bulkVoidReasonShown() === ''">— choose —</option>
            @for (r of bulkVoidReasons(); track r) {
              <option [value]="r" [selected]="bulkVoidReasonShown() === r">{{ r | figure }}</option>
            }
          </select>
        }
        <button type="button" data-testid="bulk-void" [disabled]="bulkVoiding()" (click)="bulkVoid()">
          Void selected claims
        </button>
        @if (voidResult(); as r) {
          <span aria-live="polite">
            Voided <span data-testid="bulk-voided">{{ r.voided | figure }}</span>, refused
            <span data-testid="bulk-void-refused">{{ r.refused | figure }}</span>
          </span>
        }
        @if (voidError(); as ve) {
          <p role="alert" data-testid="bulk-void-error">{{ ve | figure }}</p>
        }
        <label for="bulk-reassign-to">Move selected claims to</label>
        <select id="bulk-reassign-to" data-testid="bulk-reassign-to"
          (change)="bulkReassignTo.set(personIdOf(value($event))); reassignError.set(null)">
          <option value="" [selected]="bulkReassignTo() === null">Choose a person</option>
          @for (p of people(); track p.id) {
            <option [value]="p.id" [selected]="bulkReassignTo() === p.id">{{ p.name | figure }}</option>
          }
        </select>
        <button type="button" data-testid="bulk-reassign" [disabled]="bulkReassigning()" (click)="bulkReassign()">
          Move selected claims
        </button>
        @if (reassignResult(); as r) {
          <span aria-live="polite">
            Moved <span data-testid="bulk-reassigned">{{ r.reassigned | figure }}</span>, refused
            <span data-testid="bulk-reassign-refused">{{ r.refused | figure }}</span>
          </span>
        }
        @if (reassignError(); as re) {
          <p role="alert" data-testid="bulk-reassign-error">{{ re | figure }}</p>
        }
        <label for="bulk-redate-date">Re-date selected claims to</label>
        <input id="bulk-redate-date" type="text" placeholder="yyyy-mm-dd" data-testid="bulk-redate-date"
          [value]="bulkRedateDate()" (input)="bulkRedateDate.set(value($event)); redateError.set(null)" />
        <button type="button" data-testid="bulk-redate" [disabled]="bulkRedating()" (click)="bulkRedate()">
          Re-date selected claims
        </button>
        @if (redateResult(); as r) {
          <span aria-live="polite">
            Re-dated <span data-testid="bulk-redated">{{ r.redated | figure }}</span>, refused
            <span data-testid="bulk-redate-refused">{{ r.refused | figure }}</span>
          </span>
        }
        @if (redateError(); as rde) {
          <p role="alert" data-testid="bulk-redate-error">{{ rde | figure }}</p>
        }
      </div>

      <div role="group" aria-label="Grade selected people">
        <label for="bulk-grade">Grade for selected people</label>
        <select id="bulk-grade" data-testid="bulk-grade" [value]="bulkGradeValue()"
          (change)="bulkGradeValue.set(value($event)); bulkGradeError.set(null); bulkRetireError.set(null)">
          @for (g of grades(); track g) {
            <option [value]="g" [selected]="g === bulkGradeValue()">{{ g | figure }}</option>
          }
        </select>
        <label for="bulk-grade-from">From (yyyy-mm-dd, blank = today)</label>
        <input id="bulk-grade-from" data-testid="bulk-grade-from" [value]="bulkGradeFrom()"
          (input)="bulkGradeFrom.set(value($event)); bulkGradeError.set(null)" />
        <button type="button" data-testid="bulk-grade-apply" [disabled]="bulkGrading()" (click)="bulkGrade()">
          Grade selected people
        </button>
        @if (bulkGraded() !== null) {
          <span aria-live="polite">Changed <span data-testid="bulk-graded">{{ bulkGraded() | figure }}</span></span>
        }
        @if (bulkGradeError(); as ge) {
          <p role="alert" data-testid="person-error">{{ ge | figure }}</p>
        }
      </div>

      <div role="group" aria-label="Retire selected people">
        <label for="bulk-retire-date">Retire selected from (yyyy-mm-dd, blank = today)</label>
        <input id="bulk-retire-date" data-testid="bulk-retire-date" [value]="bulkRetireDate()"
          (input)="bulkRetireDate.set(value($event)); bulkRetireError.set(null)" />
        <button type="button" data-testid="bulk-retire" [disabled]="bulkRetiring()" (click)="bulkRetire()">
          Retire selected people
        </button>
        @if (bulkRetired() !== null) {
          <span aria-live="polite">Retired <span data-testid="bulk-retired">{{ bulkRetired() | figure }}</span></span>
        }
        @if (bulkRetireError(); as rte) {
          <p role="alert" data-testid="person-error">{{ rte | figure }}</p>
        }
      </div>

      <div role="group" aria-label="Hold selected people">
        <label for="bulk-hold-from">Hold selected from (yyyy-mm-dd, blank = today)</label>
        <input id="bulk-hold-from" data-testid="bulk-hold-from" [value]="bulkHoldFrom()"
          (input)="bulkHoldFrom.set(value($event)); bulkHoldError.set(null)" />
        <label for="bulk-hold-to">Hold selected to (yyyy-mm-dd, optional)</label>
        <input id="bulk-hold-to" data-testid="bulk-hold-to" [value]="bulkHoldTo()"
          (input)="bulkHoldTo.set(value($event)); bulkHoldError.set(null)" />
        <button type="button" data-testid="bulk-hold" [disabled]="bulkHolding()" (click)="bulkHold()">
          Hold selected people
        </button>
        @if (bulkHeld() !== null) {
          <span aria-live="polite">Held <span data-testid="bulk-held">{{ bulkHeld() | figure }}</span></span>
        }
        @if (bulkHoldError(); as hle) {
          <p role="alert" data-testid="person-error">{{ hle | figure }}</p>
        }
      </div>

      <fieldset>
        <legend>Columns shown</legend>
        @for (c of columns; track c) {
          <label>
            <input
              type="checkbox"
              [attr.data-testid]="'column-' + c"
              [checked]="shown(c)"
              (change)="session.showColumn(c, checked($event))"
            />
            {{ c }}
          </label>
        }
      </fieldset>

      <table>
        <thead>
          <tr>
            <th scope="col"><span class="visually-hidden">Select</span></th>
            <th scope="col">Move</th>
            <th scope="col">Name</th>
            <th scope="col">Grade</th>
            @if (shown('terms')) { <th scope="col">Terms</th> }
            @if (shown('contact')) { <th scope="col">Contact</th> }
            <th scope="col">Tags</th>
            <th scope="col">From sheet</th>
            <th scope="col">Clashing</th>
            <th scope="col">Aliases</th>
            @if (shown('claimed')) { <th scope="col">Claimed</th> }
            @if (shown('due-total')) { <th scope="col">Due total</th> }
            <th scope="col">Settled / open</th>
            <th scope="col">Claims (open / settled)</th>
            <th scope="col">Score</th>
            <th scope="col">Band</th>
            @if (shown('excess')) { <th scope="col">Excess</th> }
            <th scope="col">Cut total</th>
            <th scope="col">Aged due (0–30 / 31–60 / 61+ days)</th>
            <th scope="col">Periods</th>
            @if (shown('statement-count') || shown('stated-total') || shown('statement-date')) { <th scope="col">Statements</th> }
            <th scope="col">Snapshots</th>
            <th scope="col">Retired</th>
            <th scope="col">Active</th>
            <th scope="col">Watched</th>
            @if (shown('hold')) { <th scope="col">On hold</th> }
            @if (shown('overdue-count') || shown('overdue-total')) { <th scope="col">Overdue</th> }
            <th scope="col">Patrons</th>
            @if (shown('backing')) { <th scope="col">Backing</th> }
            <th scope="col">Plans</th>
            <th scope="col">Claims</th>
            <th scope="col"><span class="visually-hidden">Actions</span></th>
          </tr>
        </thead>
        <tbody>
          @for (p of listed(); track p.id) {
            <tr [attr.data-testid]="'person-row-' + p.id">
              <td>
                <input
                  type="checkbox"
                  data-testid="person-select"
                  [attr.aria-label]="'Select ' + p.name"
                  [checked]="session.selectedPeople().has(p.id)"
                  (change)="session.selectPerson(p.id, checked($event))"
                />
              </td>
              <td>
                <button
                  type="button"
                  data-testid="person-move-up"
                  [attr.aria-label]="'Move ' + p.name + ' up'"
                  [disabled]="movingId() === p.id"
                  (click)="move(p, 'up')"
                >
                  ↑
                </button>
                <button
                  type="button"
                  data-testid="person-move-down"
                  [attr.aria-label]="'Move ' + p.name + ' down'"
                  [disabled]="movingId() === p.id"
                  (click)="move(p, 'down')"
                >
                  ↓
                </button>
              </td>
              <td data-testid="person-name">{{ p.name | figure }} ({{ p.grade }})</td>
              <td data-testid="person-grade">{{ p.grade | figure }}</td>
              @if (shown('terms')) {
                <td data-testid="person-terms">{{ (p.terms ?? '') | figure }}</td>
              }
              @if (shown('contact')) {
                <td data-testid="person-contact">{{ (p.contact ?? '') | figure }}</td>
              }
              <td data-testid="person-tags">{{ ((p.tags ?? []).join(', ')) | figure }}</td>
              <td data-testid="person-origin">{{ (p.origin ?? '') | figure }}</td>
              <td data-testid="person-clashing">{{ (p.clashing ? 'yes' : 'no') | figure }}</td>
              <td>
                @if (shown('aliases')) {
                  <span data-testid="person-aliases">{{ (p.aliases.join(', ')) | figure }}</span>
                }
                <label class="visually-hidden" [for]="'person-alias-input-' + p.id">Alias for {{ p.name }}</label>
                <input
                  [id]="'person-alias-input-' + p.id"
                  type="text"
                  data-testid="person-alias-input"
                  [value]="aliasInputs()[p.id] ?? ''"
                  (input)="setAliasInput(p.id, value($event))"
                />
                <button
                  type="button"
                  data-testid="person-alias-add"
                  [attr.aria-label]="'Add alias for ' + p.name"
                  [disabled]="aliasAddingId() === p.id"
                  (click)="addAlias(p)"
                >
                  Add alias
                </button>
              </td>
              @if (shown('claimed')) {
                <td data-testid="person-claimed">{{ p.claimed | figure }}</td>
              }
              @if (shown('due-total')) {
                <td data-testid="person-due-total">{{ (p.dueTotal ?? 'n/a') | figure }}</td>
              }
              <td>
                <span data-testid="person-settled-total">{{ p.settledTotal | figure }}</span>
                /
                <span data-testid="person-open-total">{{ p.openTotal | figure }}</span>
              </td>
              <td>
                Open <span data-testid="person-claims-OPEN-count">{{ p.openCount }}</span>,
                settled <span data-testid="person-claims-SETTLED-count">{{ p.settledCount }}</span>
              </td>
              <td data-testid="person-score">{{ p.score }}</td>
              <td data-testid="person-band">{{ band(p.score) }}</td>
              @if (shown('excess')) {
                <td data-testid="person-excess">{{ p.excess | figure }}</td>
              }
              <td data-testid="person-cut-total">{{ p.cutTotal | figure }}</td>
              <td>
                <span data-testid="person-aged-0-30">{{ p.aged0to30 | figure }}</span>
                /
                <span data-testid="person-aged-31-60">{{ p.aged31to60 | figure }}</span>
                /
                <span data-testid="person-aged-61">{{ p.aged61 | figure }}</span>
              </td>
              <td>
                @for (f of p.periods; track f.name) {
                  <span>
                    {{ f.name }}:
                    <span [attr.data-testid]="'person-period-' + f.name + '-due-total'">{{ f.dueTotal | figure }}</span>
                    (carried <span [attr.data-testid]="'person-period-' + f.name + '-carried'">{{ f.carried | figure }}</span>)
                  </span>
                }
              </td>
              @if (shown('statement-count') || shown('stated-total') || shown('statement-date')) {
                <td>
                  @if (shown('statement-count')) {
                    <span data-testid="person-statement-count">{{ p.statementCount | figure }}</span>
                  }
                  @if (shown('stated-total')) {
                    — last
                    <span data-testid="person-stated-total">{{ (p.statementCount > 0 ? (p.statedTotal ?? 'n/a') : '') | figure }}</span>
                  }
                  @if (shown('statement-date')) {
                    on
                    <span data-testid="person-statement-date">{{ (p.statementDate ?? '') | figure }}</span>
                  }
                </td>
              }
              <td>
                @if (p.snapshots.length > 0) {
                  <ul aria-label="Snapshot lines">
                    @for (line of p.snapshots; track $index) {
                      <li data-testid="person-snapshot-line">{{ line | figure }}</li>
                    }
                  </ul>
                }
                @if (p.statementLines.length > 0) {
                  <ul aria-label="Statement lines">
                    @for (line of p.statementLines; track $index) {
                      <li data-testid="person-statement-line-line">{{ line | figure }}</li>
                    }
                  </ul>
                }
              </td>
              <td>
                @if (shown('retired')) {
                  <span data-testid="person-retired">{{ (p.retired ? 'yes' : 'no') | figure }}</span>
                }
                from
                <span data-testid="person-retired-from">{{ (p.retiredFrom ?? '') | figure }}</span>
                @if (p.retirements.length > 0) {
                  <ul aria-label="Past retirements">
                    @for (r of p.retirements; track $index) {
                      <li data-testid="person-retirement-line">{{ r | figure }}</li>
                    }
                  </ul>
                }
                @if (p.timeline.length > 0) {
                  <ul aria-label="Timeline">
                    @for (line of p.timeline; track $index) {
                      <li data-testid="person-timeline-line">{{ line }}</li>
                    }
                  </ul>
                }
              </td>
              <td data-testid="person-active">{{ (p.active ? 'yes' : 'no') | figure }}</td>
              <td>
                <span data-testid="person-watched">{{ (watched(p) ? 'yes' : 'no') | figure }}</span>
                <button
                  type="button"
                  data-testid="person-watch"
                  [attr.aria-pressed]="watched(p)"
                  [attr.aria-label]="(watched(p) ? 'Stop watching ' : 'Watch ') + p.name"
                  [disabled]="watchingId() === p.id"
                  (click)="toggleWatch(p)"
                >
                  {{ (watched(p) ? 'Unwatch' : 'Watch') | figure }}
                </button>
              </td>
              @if (shown('hold')) {
                <td>
                  <span data-testid="person-hold">{{ (p.held ? 'yes' : 'no') | figure }}</span>
                  @if (p.holds.length > 0) {
                    <ul>
                      @for (h of p.holds; track $index) {
                        <li data-testid="person-hold-line">from {{ h.from }}{{ h.to ? ' to ' + h.to : '' }}</li>
                      }
                    </ul>
                  }
                </td>
              }
              @if (shown('overdue-count') || shown('overdue-total')) {
                <td>
                  @if (shown('overdue-count')) {
                    <span data-testid="person-overdue-count">{{ p.overdueCount | figure }}</span>
                  }
                  @if (shown('overdue-total')) {
                    totalling
                    <span data-testid="person-overdue-total">{{ p.overdueTotal | figure }}</span>
                  }
                </td>
              }
              <td>
                @if (shown('patrons')) {
                  <span data-testid="person-patrons">{{ (p.patrons.join(', ')) | figure }}</span>
                }
                <label class="visually-hidden" [for]="'person-patron-select-' + p.id">Patron for {{ p.name }}</label>
                <select
                  [id]="'person-patron-select-' + p.id"
                  data-testid="person-patron-select"
                  (change)="setPatronChoice(p.id, value($event))"
                >
                  <option value="" [selected]="!patronChoices()[p.id]">Choose patron</option>
                  @for (o of people(); track o.id) {
                    <option [value]="o.id" [selected]="patronChoices()[p.id] === '' + o.id">{{ o.name | figure }}</option>
                  }
                </select>
                <button
                  type="button"
                  data-testid="person-patron-add"
                  [attr.aria-label]="'Add patron for ' + p.name"
                  [disabled]="patronAddingId() === p.id"
                  (click)="addPatron(p)"
                >
                  Add patron
                </button>
                @if (patronError(); as pe) {
                  @if (pe.id === p.id) {
                    <p role="alert" data-testid="person-patron-error">{{ pe.message | figure }}</p>
                  }
                }
              </td>
              @if (shown('backing')) {
                <td data-testid="person-backing">{{ p.backing | figure }}</td>
              }
              <td><app-person-plans [person]="p" /></td>
              <td><app-claims [person]="p" /></td>
              <td>
                <button
                  type="button"
                  [attr.data-testid]="'person-edit-' + p.id"
                  [attr.aria-label]="'Edit ' + p.name"
                  (click)="personError.set(null); patronError.set(null); edit(p)"
                >
                  Edit
                </button>
                <label [for]="'person-inline-grade-' + p.id">Grade</label>
                <select
                  [id]="'person-inline-grade-' + p.id"
                  data-testid="person-inline-grade"
                  (change)="setInlineGrade(p.id, value($event))"
                >
                  @for (g of grades(); track g) {
                    <option [value]="g" [selected]="(inlineGrades()[p.id] ?? p.grade) === g">{{ g | figure }}</option>
                  }
                </select>
                <button
                  type="button"
                  data-testid="person-inline-grade-save"
                  [attr.aria-label]="'Save grade of ' + p.name"
                  [disabled]="inlineGradingId() === p.id"
                  (click)="saveInlineGrade(p)"
                >
                  Save grade
                </button>
                <label [for]="'person-statement-asof-' + p.id">Statement as of</label>
                <input
                  [id]="'person-statement-asof-' + p.id"
                  type="date"
                  data-testid="person-statement-asof"
                  [value]="statementAsOfs()[p.id] ?? ''"
                  (input)="setStatementAsOf(p.id, value($event))"
                />
                <button
                  type="button"
                  data-testid="person-statement"
                  [attr.aria-label]="'Take statement of ' + p.name"
                  [disabled]="statingId() === p.id"
                  (click)="takeStatement(p)"
                >
                  Statement
                </button>
                <button
                  type="button"
                  data-testid="person-export"
                  [attr.aria-label]="'Download row of ' + p.name + ' as CSV'"
                  (click)="exportPerson(p)"
                >
                  Row CSV
                </button>
                <button
                  type="button"
                  data-testid="person-export-statement"
                  [attr.aria-label]="'Download statement of ' + p.name + ' as CSV'"
                  (click)="exportStatement(p)"
                >
                  Statement CSV
                </button>
                <button
                  type="button"
                  data-testid="person-unstate"
                  [attr.aria-label]="'Cancel last statement of ' + p.name"
                  [disabled]="statingId() === p.id"
                  (click)="cancelStatement(p)"
                >
                  Cancel statement
                </button>
                <label [for]="'person-retire-date-' + p.id">Retire from</label>
                <input
                  [id]="'person-retire-date-' + p.id"
                  type="date"
                  data-testid="person-retire-date"
                  [value]="retireDates()[p.id] ?? ''"
                  (input)="setRetireDate(p.id, value($event))"
                />
                <button
                  type="button"
                  data-testid="person-retire"
                  [attr.aria-label]="'Retire ' + p.name"
                  [disabled]="retiringId() === p.id"
                  (click)="retire(p)"
                >
                  Retire
                </button>
                <button
                  type="button"
                  data-testid="person-unretire"
                  [attr.aria-label]="'Unretire ' + p.name"
                  [disabled]="retiringId() === p.id"
                  (click)="unretire(p)"
                >
                  Unretire
                </button>
                <label [for]="'person-merge-into-' + p.id">Merge into</label>
                <select
                  [id]="'person-merge-into-' + p.id"
                  data-testid="person-merge-into"
                  (change)="setMergeChoice(p.id, value($event))"
                >
                  <option value="" [selected]="!mergeChoices()[p.id]">Choose person</option>
                  @for (o of people(); track o.id) {
                    <option [value]="o.id" [selected]="mergeChoices()[p.id] === '' + o.id">{{ o.name | figure }}</option>
                  }
                </select>
                <button
                  type="button"
                  data-testid="person-merge"
                  [attr.aria-label]="'Merge ' + p.name"
                  [disabled]="mergingId() === p.id"
                  (click)="merge(p)"
                >
                  Merge
                </button>
                <button
                  type="button"
                  data-testid="person-merge-undo"
                  [attr.aria-label]="'Undo the last merge into ' + p.name"
                  [disabled]="mergingId() === p.id"
                  (click)="undoMerge(p)"
                >
                  Undo merge
                </button>
                <label [for]="'person-transfer-to-' + p.id">Transfer to sheet</label>
                <input
                  [id]="'person-transfer-to-' + p.id"
                  type="text"
                  data-testid="person-transfer-to"
                  [value]="transferTos()[p.id] ?? ''"
                  (input)="setTransferTo(p.id, value($event))"
                />
                <button
                  type="button"
                  data-testid="person-transfer"
                  [attr.aria-label]="'Transfer ' + p.name"
                  [disabled]="transferringId() === p.id"
                  (click)="transfer(p)"
                >
                  Transfer
                </button>
                <button
                  type="button"
                  data-testid="person-transfer-undo"
                  [attr.aria-label]="'Undo transfer of ' + p.name"
                  [disabled]="transferringId() === p.id"
                  (click)="undoTransfer(p)"
                >
                  Undo transfer
                </button>
                <label [for]="'person-hold-from-' + p.id">Hold from</label>
                <input
                  [id]="'person-hold-from-' + p.id"
                  type="date"
                  data-testid="person-hold-from"
                  [value]="holdFroms()[p.id] ?? ''"
                  (input)="setHoldFrom(p.id, value($event))"
                />
                <label [for]="'person-hold-to-' + p.id">to</label>
                <input
                  [id]="'person-hold-to-' + p.id"
                  type="date"
                  data-testid="person-hold-to"
                  [value]="holdTos()[p.id] ?? ''"
                  (input)="setHoldTo(p.id, value($event))"
                />
                <button
                  type="button"
                  data-testid="person-hold-toggle"
                  [attr.aria-label]="'Hold ' + p.name"
                  [disabled]="holdingId() === p.id"
                  (click)="hold(p)"
                >
                  Hold
                </button>
                <span data-testid="person-flag-shown">{{ p.flag ?? '' }}</span>
                <label [for]="'person-flag-reason-' + p.id">Flag reason</label>
                <input
                  [id]="'person-flag-reason-' + p.id"
                  type="text"
                  data-testid="person-flag-reason"
                  [value]="flagReasons()[p.id] ?? ''"
                  (input)="setFlagReason(p.id, value($event))"
                />
                <label [for]="'person-flag-until-' + p.id">until</label>
                <input
                  [id]="'person-flag-until-' + p.id"
                  type="date"
                  data-testid="person-flag-until"
                  [value]="flagUntils()[p.id] ?? ''"
                  (input)="setFlagUntil(p.id, value($event))"
                />
                <button
                  type="button"
                  data-testid="person-flag"
                  [attr.aria-label]="'Flag ' + p.name"
                  [disabled]="flaggingId() === p.id"
                  (click)="flag(p)"
                >
                  Flag
                </button>
                <span data-testid="person-approver">{{ p.approver ?? '' }}</span>
                <label [for]="'person-approver-input-' + p.id">Approver</label>
                <input
                  [id]="'person-approver-input-' + p.id"
                  type="text"
                  data-testid="person-approver-input"
                  [value]="approverInputs()[p.id] ?? ''"
                  (input)="setApproverInput(p.id, value($event))"
                />
                <button
                  type="button"
                  data-testid="person-approver-save"
                  [attr.aria-label]="'Set approver of ' + p.name"
                  [disabled]="approverSavingId() === p.id"
                  (click)="saveApprover(p)"
                >
                  Set approver
                </button>
                @if (personError(); as pe) {
                  @if (pe.id === p.id) {
                    <p role="alert" data-testid="person-error">{{ pe.message | figure }}</p>
                  }
                }
              </td>
            </tr>
          }
        </tbody>
        <tfoot>
          <tr>
            <th scope="row" colspan="3">Claimed total</th>
            <td data-testid="rollup-claimed-total">{{ claimedTotal() | figure }}</td>
            <td data-testid="rollup-due-total">{{ dueTotal() | figure }}</td>
            <td>
              <span data-testid="rollup-settled-total">{{ settledTotal() | figure }}</span>
              /
              <span data-testid="rollup-open-total">{{ openTotal() | figure }}</span>
            </td>
            <td colspan="4"></td>
            <td>
              <span data-testid="rollup-overdue-count">{{ overdueCount() | figure }}</span>
              totalling
              <span data-testid="rollup-overdue-total">{{ overdueTotal() | figure }}</span>
            </td>
            <td>
              Cut total
              <span data-testid="rollup-cut-total">{{ cutTotal() | figure }}</span>
            </td>
            <td>
              Aged
              <span data-testid="rollup-aged-0-30">{{ aged0to30() | figure }}</span>
              /
              <span data-testid="rollup-aged-31-60">{{ aged31to60() | figure }}</span>
              /
              <span data-testid="rollup-aged-61">{{ aged61() | figure }}</span>
            </td>
            <td colspan="2"></td>
          </tr>
        </tfoot>
      </table>
      @if (tagDues().length > 0) {
        <table aria-label="Due-total per tag">
          <thead>
            <tr><th scope="col">Tag</th><th scope="col">Due-total</th></tr>
          </thead>
          <tbody>
            @for (t of tagDues(); track t.tag) {
              <tr>
                <th scope="row">{{ t.tag | figure }}</th>
                <td [attr.data-testid]="'tag-' + t.tag + '-due-total'">{{ t.dueTotal | figure }}</td>
              </tr>
            }
          </tbody>
        </table>
      }
      @if (monthDues().length > 0) {
        <table aria-label="Due-total per month">
          <thead>
            <tr><th scope="col">Month</th><th scope="col">Due-total</th></tr>
          </thead>
          <tbody>
            @for (m of monthDues(); track m.month) {
              <tr>
                <th scope="row">{{ m.month | figure }}</th>
                <td [attr.data-testid]="'month-' + m.month + '-due-total'">{{ m.dueTotal | figure }}</td>
              </tr>
            }
          </tbody>
        </table>
      }
    </section>
  `,
})
export class People {
  protected readonly session = inject(Session);

  /** A score's band: HIGH at or above the high threshold, MID at or above the mid one, else LOW; '' while either is blank. */
  protected band(score: number): string {
    const sheet = this.session.sheet();
    const mid = sheet?.scoreMid ?? null;
    const high = sheet?.scoreHigh ?? null;
    if (mid === null || high === null) return '';
    return score >= high ? 'HIGH' : score >= mid ? 'MID' : 'LOW';
  }
  readonly sheetId = input.required<string>();
  readonly people = input.required<Person[]>();
  readonly claimedTotal = input.required<string>();
  readonly dueTotal = input.required<string>();
  readonly overdueCount = input.required<number>();
  readonly overdueTotal = input.required<string>();
  readonly settledTotal = input.required<string>();
  readonly openTotal = input.required<string>();
  readonly cutTotal = input.required<string>();
  readonly aged0to30 = input.required<string>();
  readonly aged31to60 = input.required<string>();
  readonly aged61 = input.required<string>();
  readonly tagDues = input<TagDue[]>([]);
  readonly monthDues = input<MonthDue[]>([]);

  protected readonly grades = this.session.grades;
  protected readonly columns = PERSON_COLUMNS;
  /** Whether a column is shown on this user's screen. */
  protected shown(column: PersonColumn): boolean {
    return !this.session.hiddenColumns().has(column);
  }
  protected readonly name = signal('');
  protected readonly grade = signal<string>('A');
  /** The date the form's grade applies from (blank = the sheet's today). */
  protected readonly gradeFrom = signal('');
  protected readonly terms = signal('');
  /** The date the form's terms apply from (blank = from the beginning of time). */
  protected readonly termsFrom = signal('');
  protected readonly contact = signal('');
  protected readonly tags = signal('');
  protected readonly editingId = signal<number | null>(null);
  /** The version of the person the open editor loaded. */
  private readonly editingVersion = signal(0);
  protected readonly error = signal<string | null>(null);
  protected readonly saving = signal(false);
  /** The refusal of the last action taken on a person's row; cleared by the next action on a row. */
  protected readonly personError = signal<{ id: number; message: string } | null>(null);
  protected readonly statingId = signal<number | null>(null);
  protected readonly watchingId = signal<number | null>(null);
  protected readonly movingId = signal<number | null>(null);
  protected readonly retiringId = signal<number | null>(null);
  /** The row whose merge is being sent; null when none. */
  protected readonly mergingId = signal<number | null>(null);
  /** The person chosen to merge each row into (a person id; blank = none). */
  protected readonly mergeChoices = signal<Record<number, string>>({});
  /** The row whose transfer is being sent; null when none. */
  protected readonly transferringId = signal<number | null>(null);
  /** The sheet id typed on each row to transfer the person to. */
  protected readonly transferTos = signal<Record<number, string>>({});
  protected readonly holdingId = signal<number | null>(null);
  protected readonly patronAddingId = signal<number | null>(null);
  /** The refusal of the last patron added on a row; cleared by the next action on a row. */
  protected readonly patronError = signal<{ id: number; message: string } | null>(null);
  protected readonly aliasAddingId = signal<number | null>(null);
  /** The alias typed on each row. */
  protected readonly aliasInputs = signal<Record<number, string>>({});
  /** The patron chosen on each row (a person id; blank = none). */
  protected readonly patronChoices = signal<Record<number, string>>({});
  /** The row whose approver is being sent; null when none. */
  protected readonly approverSavingId = signal<number | null>(null);
  /** The approver typed on each row. */
  protected readonly approverInputs = signal<Record<number, string>>({});
  /** The row whose flag is being sent; null when none. */
  protected readonly flaggingId = signal<number | null>(null);
  /** The flag reason typed on each row. */
  protected readonly flagReasons = signal<Record<number, string>>({});
  /** The flag until-date typed on each row. */
  protected readonly flagUntils = signal<Record<number, string>>({});
  /** The hold from-date typed on each row (blank = the sheet's today). */
  protected readonly holdFroms = signal<Record<number, string>>({});
  /** The hold to-date typed on each row (blank = none). */
  protected readonly holdTos = signal<Record<number, string>>({});
  /** The statement as-of date typed on each row (blank = the statement is taken now). */
  protected readonly statementAsOfs = signal<Record<number, string>>({});
  /** The grade chosen on each row's grade select (not given = the grade the row shows). */
  protected readonly inlineGrades = signal<Record<number, string>>({});
  /** The row whose grade save is being sent; null when none. */
  protected readonly inlineGradingId = signal<number | null>(null);

  protected setInlineGrade(id: number, grade: string): void {
    this.inlineGrades.update((d) => ({ ...d, [id]: grade }));
    if (this.personError()?.id === id) this.personError.set(null);
  }

  /** Save the row's chosen grade from the sheet's today, exactly as the person form would. */
  protected async saveInlineGrade(p: Person): Promise<void> {
    if (this.inlineGradingId() !== null) return;
    this.personError.set(null);
    this.patronError.set(null);
    this.inlineGradingId.set(p.id);
    try {
      const grade = this.inlineGrades()[p.id] ?? p.grade;
      const err = await this.session.updatePerson(
        p.id,
        {
          name: p.name,
          grade,
          gradeFrom: '',
          terms: p.terms === null || p.terms === undefined ? '' : String(p.terms),
          contact: p.contact ?? '',
        },
        p.version,
      );
      if (err) this.personError.set({ id: p.id, message: err });
      // the choice is for this one save: the select shows the person's grade again
      this.inlineGrades.update((d) => {
        const { [p.id]: _, ...rest } = d;
        return rest;
      });
    } finally {
      this.inlineGradingId.set(null);
    }
  }

  /** The retirement date typed on each row (blank = the sheet's today). */
  protected readonly retireDates = signal<Record<number, string>>({});
  /** The people listed: retired people only when show-retired is on; for a restricted user only those visible to them. */
  protected readonly listed = computed(() => {
    const visible = this.visibleIds();
    const people = visible === null ? this.people() : this.people().filter((p) => visible.has(p.id));
    return sortPeople(this.session.showRetired() ? people : people.filter((p) => !p.retired), this.session.sortBy());
  });

  /**
   * For a restricted user, the ids of the people they may see on the list: the person with the user's name (or
   * alias; trimmed, ignoring case) and the leads and members of every crew that person leads or belongs to. None
   * when no person has the user's name. The people the user quick-added since the sheet was loaded are listed too,
   * until it is loaded again. Null for any other role: everyone is listed.
   */
  private readonly visibleIds = computed<Set<number> | null>(() => {
    const sheet = this.session.sheet();
    const user = this.session.user();
    if (!sheet || roleOn(sheet, user) !== 'restricted') return null;
    const key = (user ?? '').trim().toLowerCase();
    const same = (n: string) => n.trim().toLowerCase() === key;
    const me = this.people().find((p) => same(p.name) || (p.aliases ?? []).some(same));
    const ids = new Set<number>(this.session.addedHere());
    if (!me) return ids;
    ids.add(me.id);
    for (const c of sheet.crews ?? []) {
      if (c.leadId !== me.id && !c.members.some((m) => m.personId === me.id)) continue;
      if (c.leadId !== null) ids.add(c.leadId);
      for (const m of c.members) ids.add(m.personId);
    }
    return ids;
  });

  /** Download every person (retired included, list order) as CSV. */
  protected exportCsv(): void {
    const lines = ['name,grade,retired-from,due-total'];
    for (const p of this.people()) {
      lines.push([p.name, p.grade, p.retiredFrom ?? '', p.dueTotal ?? 'n/a'].map(csvField).join(','));
    }
    this.downloadCsv(lines, `people-${this.sheetId()}.csv`);
  }

  /** Download every claim as CSV: people in list order (retired included), each person's claims
   *  oldest first, the figures as the screen shows them. */
  protected exportClaims(): void {
    const lines = ['person,number,date,amount,due,status,period'];
    for (const p of this.people()) {
      for (const c of [...p.claims].reverse()) {
        lines.push(
          [p.name, c.number ?? '', c.date, c.amount, c.due ?? 'n/a', c.status, c.period ?? '']
            .map(csvField)
            .join(','),
        );
      }
    }
    this.downloadCsv(lines, `claims-${this.sheetId()}.csv`);
  }

  /** Download the period figures as CSV: one line per listed person (list order) and period (the order the
   *  periods were added), with the due-total and carried figures each row shows. */
  protected exportPeriods(): void {
    const order = new Map((this.session.sheet()?.periods ?? []).map((p) => [p.name, p.added]));
    const rank = (name: string) => order.get(name) ?? Number.MAX_SAFE_INTEGER;
    const lines = ['person,period,figure,carried'];
    for (const p of this.listed()) {
      for (const f of [...p.periods].sort((a, b) => rank(a.name) - rank(b.name))) {
        lines.push([p.name, f.name, f.dueTotal, f.carried].map(csvField).join(','));
      }
    }
    this.downloadCsv(lines, `periods-${this.sheetId()}.csv`);
  }

  /** Download a person's row as CSV: one line per cell, each with the value as the row shows it. */
  protected exportPerson(p: Person): void {
    this.personError.set(null);
    const fig = (v: unknown): string => String(formatFigure(v, this.session.locale()) ?? '');
    const cells: [string, string][] = [
      ['person-name', `${fig(p.name)} (${p.grade})`],
      ['person-grade', fig(p.grade)],
      ['person-claimed', fig(p.claimed)],
      ['person-due-total', fig(p.dueTotal ?? 'n/a')],
      ['person-statement-count', fig(p.statementCount)],
      ['person-overdue-total', fig(p.overdueTotal)],
      ['person-hold', fig(p.held ? 'yes' : 'no')],
      ['person-retired', fig(p.retired ? 'yes' : 'no')],
      ['person-aliases', fig(p.aliases.join(', '))],
      ['person-score', String(p.score ?? '')],
    ];
    const lines = ['cell,value', ...cells.map(([k, v]) => `${k},${csvField(v)}`)];
    this.downloadCsv(lines, `person-${this.sheetId()}-${p.id}.csv`);
  }

  /** Download a person's statement as CSV: the claims bound by their last statement, oldest
   *  first, each with its bound figure as the claim shows it. */
  protected exportStatement(p: Person): void {
    this.personError.set(null);
    const lines = ['number,date,amount,figure,status'];
    for (const c of [...p.claims].reverse()) {
      if (!c.stated) continue;
      lines.push([c.number ?? '', c.date, c.amount, c.due ?? 'n/a', c.status].map(csvField).join(','));
    }
    this.downloadCsv(lines, `statement-${this.sheetId()}-${p.id}.csv`);
  }

  private downloadCsv(lines: string[], fileName: string): void {
    const blob = new Blob([lines.join('\n') + '\n'], { type: 'text/csv;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = fileName;
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }

  /** How many the last bulk open opened and refused; cleared while the next one runs. */
  protected readonly bulkResult = signal<{ opened: number; refused: number } | null>(null);
  protected readonly bulkError = signal<string | null>(null);
  protected readonly bulkOpening = signal(false);

  protected async bulkOpen(): Promise<void> {
    if (this.bulkOpening()) return;
    this.bulkResult.set(null);
    this.bulkError.set(null);
    this.bulkOpening.set(true);
    try {
      const result = await this.session.bulkOpen();
      if (typeof result === 'string') this.bulkError.set(result);
      else this.bulkResult.set(result);
    } finally {
      this.bulkOpening.set(false);
    }
  }

  /** How many people the last bulk grade changed; cleared while the next one runs. */
  protected readonly bulkGraded = signal<number | null>(null);
  protected readonly bulkGradeError = signal<string | null>(null);
  protected readonly bulkGrading = signal(false);
  protected readonly bulkGradeValue = signal<string>('A');
  /** The bulk grade's from-date (blank = the sheet's today). */
  protected readonly bulkGradeFrom = signal('');

  protected async bulkGrade(): Promise<void> {
    if (this.bulkGrading()) return;
    this.bulkGraded.set(null);
    this.bulkGradeError.set(null);
    this.bulkRetireError.set(null);
    this.bulkHoldError.set(null);
    this.personError.set(null); // the bulk error shares the person-error anchor: one shows at a time
    this.bulkGrading.set(true);
    try {
      const result = await this.session.bulkGrade(this.bulkGradeValue(), this.bulkGradeFrom().trim());
      if (typeof result === 'string') this.bulkGradeError.set(result);
      else this.bulkGraded.set(result);
    } finally {
      this.bulkGrading.set(false);
    }
  }

  /** How many people the last bulk retire retired; cleared while the next one runs. */
  protected readonly bulkRetired = signal<number | null>(null);
  protected readonly bulkRetireError = signal<string | null>(null);
  protected readonly bulkRetiring = signal(false);
  /** The bulk retire's date (blank = the sheet's today). */
  protected readonly bulkRetireDate = signal('');

  protected async bulkRetire(): Promise<void> {
    if (this.bulkRetiring()) return;
    this.bulkRetired.set(null);
    this.bulkRetireError.set(null);
    this.bulkHoldError.set(null);
    this.bulkGradeError.set(null);
    this.personError.set(null); // the bulk error shares the person-error anchor: one shows at a time
    this.bulkRetiring.set(true);
    try {
      const result = await this.session.bulkRetire(this.bulkRetireDate().trim());
      if (typeof result === 'string') this.bulkRetireError.set(result);
      else this.bulkRetired.set(result);
    } finally {
      this.bulkRetiring.set(false);
    }
  }

  /** How many people the last bulk hold held; cleared while the next one runs. */
  protected readonly bulkHeld = signal<number | null>(null);
  protected readonly bulkHoldError = signal<string | null>(null);
  protected readonly bulkHolding = signal(false);
  /** The bulk hold's from-date (blank = the sheet's today) and optional to-date. */
  protected readonly bulkHoldFrom = signal('');
  protected readonly bulkHoldTo = signal('');

  protected async bulkHold(): Promise<void> {
    if (this.bulkHolding()) return;
    this.bulkHeld.set(null);
    this.bulkHoldError.set(null);
    this.bulkGradeError.set(null);
    this.bulkRetireError.set(null);
    this.personError.set(null); // the bulk error shares the person-error anchor: one shows at a time
    this.bulkHolding.set(true);
    try {
      const result = await this.session.bulkHold(this.bulkHoldFrom().trim(), this.bulkHoldTo().trim());
      if (typeof result === 'string') this.bulkHoldError.set(result);
      else this.bulkHeld.set(result);
    } finally {
      this.bulkHolding.set(false);
    }
  }

  /** How many the last bulk void voided and refused; cleared while the next one runs. */
  protected readonly voidResult = signal<{ voided: number; refused: number } | null>(null);
  protected readonly voidError = signal<string | null>(null);
  protected readonly bulkVoiding = signal(false);
  /** The reason chosen for a bulk void (blank = none). */
  protected readonly bulkVoidReason = signal('');
  protected readonly bulkVoidReasons = computed(() =>
    (this.session.sheet()?.voidReasons ?? []).map((v) => v.reason),
  );
  /** The chosen reason while it is still one of the sheet's void reasons, else blank. */
  protected readonly bulkVoidReasonShown = computed(() =>
    this.bulkVoidReasons().includes(this.bulkVoidReason()) ? this.bulkVoidReason() : '',
  );

  protected async bulkVoid(): Promise<void> {
    if (this.bulkVoiding()) return;
    this.voidResult.set(null);
    this.voidError.set(null);
    this.bulkVoiding.set(true);
    try {
      const result = await this.session.bulkVoid(this.bulkVoidReasonShown());
      if (typeof result === 'string') this.voidError.set(result);
      else this.voidResult.set(result);
    } finally {
      this.bulkVoiding.set(false);
    }
  }

  /** How many the last bulk settle settled and refused; cleared while the next one runs. */
  protected readonly settleResult = signal<{ settled: number; refused: number } | null>(null);
  protected readonly settleError = signal<string | null>(null);
  protected readonly bulkSettling = signal(false);

  protected async bulkSettle(): Promise<void> {
    if (this.bulkSettling()) return;
    this.settleResult.set(null);
    this.settleError.set(null);
    this.bulkSettling.set(true);
    try {
      const result = await this.session.bulkSettle();
      if (typeof result === 'string') this.settleError.set(result);
      else this.settleResult.set(result);
    } finally {
      this.bulkSettling.set(false);
    }
  }

  /** How many the last bulk move moved and refused; cleared while the next one runs. */
  protected readonly reassignResult = signal<{ reassigned: number; refused: number } | null>(null);
  protected readonly reassignError = signal<string | null>(null);
  protected readonly bulkReassigning = signal(false);
  /** The person the selected claims move to. */
  protected readonly bulkReassignTo = signal<number | null>(null);

  protected personIdOf(v: string): number | null {
    return v === '' ? null : Number(v);
  }

  protected async bulkReassign(): Promise<void> {
    if (this.bulkReassigning()) return;
    this.reassignResult.set(null);
    this.reassignError.set(null);
    this.bulkReassigning.set(true);
    try {
      const result = await this.session.bulkReassign(this.bulkReassignTo());
      if (typeof result === 'string') this.reassignError.set(result);
      else this.reassignResult.set(result);
    } finally {
      this.bulkReassigning.set(false);
    }
  }

  /** How many the last bulk re-date re-dated and refused; cleared while the next one runs. */
  protected readonly redateResult = signal<{ redated: number; refused: number } | null>(null);
  protected readonly redateError = signal<string | null>(null);
  protected readonly bulkRedating = signal(false);
  /** The date the selected claims are re-dated to. */
  protected readonly bulkRedateDate = signal('');

  protected async bulkRedate(): Promise<void> {
    if (this.bulkRedating()) return;
    this.redateResult.set(null);
    this.redateError.set(null);
    this.bulkRedating.set(true);
    try {
      const result = await this.session.bulkRedate(this.bulkRedateDate());
      if (typeof result === 'string') this.redateError.set(result);
      else this.redateResult.set(result);
    } finally {
      this.bulkRedating.set(false);
    }
  }

  protected sortKey(e: Event): PersonSort {
    return (e.target as HTMLSelectElement).value as PersonSort;
  }

  protected checked(e: Event): boolean {
    return (e.target as HTMLInputElement).checked;
  }

  protected setStatementAsOf(id: number, date: string): void {
    this.statementAsOfs.update((d) => ({ ...d, [id]: date }));
    if (this.personError()?.id === id) this.personError.set(null);
  }

  protected setRetireDate(id: number, date: string): void {
    this.retireDates.update((d) => ({ ...d, [id]: date }));
    if (this.personError()?.id === id) this.personError.set(null);
  }

  protected async retire(p: Person): Promise<void> {
    if (this.retiringId() !== null) return;
    this.personError.set(null);
    this.bulkGradeError.set(null);
    this.bulkRetireError.set(null);
    this.bulkHoldError.set(null);
    this.patronError.set(null);
    this.retiringId.set(p.id);
    try {
      const err = await this.session.retirePerson(p.id, this.retireDates()[p.id] ?? '');
      if (err) this.personError.set({ id: p.id, message: err });
      else this.retireDates.update((d) => ({ ...d, [p.id]: '' }));
    } finally {
      this.retiringId.set(null);
    }
  }

  protected async unretire(p: Person): Promise<void> {
    if (this.retiringId() !== null) return;
    this.personError.set(null);
    this.bulkGradeError.set(null);
    this.bulkRetireError.set(null);
    this.bulkHoldError.set(null);
    this.patronError.set(null);
    this.retiringId.set(p.id);
    try {
      const err = await this.session.unretirePerson(p.id);
      if (err) this.personError.set({ id: p.id, message: err });
    } finally {
      this.retiringId.set(null);
    }
  }

  protected setApproverInput(id: number, user: string): void {
    this.approverInputs.update((a) => ({ ...a, [id]: user }));
    if (this.personError()?.id === id) this.personError.set(null);
  }

  protected async saveApprover(p: Person): Promise<void> {
    if (this.approverSavingId() !== null) return;
    this.personError.set(null);
    this.bulkGradeError.set(null);
    this.bulkRetireError.set(null);
    this.bulkHoldError.set(null);
    this.patronError.set(null);
    this.approverSavingId.set(p.id);
    try {
      const err = await this.session.setApprover(p.id, this.approverInputs()[p.id] ?? '');
      if (err) this.personError.set({ id: p.id, message: err });
      else this.approverInputs.update((a) => ({ ...a, [p.id]: '' }));
    } finally {
      this.approverSavingId.set(null);
    }
  }

  protected setMergeChoice(id: number, choice: string): void {
    this.mergeChoices.update((c) => ({ ...c, [id]: choice }));
    if (this.personError()?.id === id) this.personError.set(null);
  }

  protected async merge(p: Person): Promise<void> {
    if (this.mergingId() !== null) return;
    this.personError.set(null);
    this.bulkGradeError.set(null);
    this.bulkRetireError.set(null);
    this.bulkHoldError.set(null);
    this.patronError.set(null);
    this.mergingId.set(p.id);
    try {
      const choice = this.mergeChoices()[p.id] ?? '';
      const err = await this.session.mergePerson(p.id, choice === '' ? null : Number(choice));
      if (err) this.personError.set({ id: p.id, message: err });
      else this.mergeChoices.update((c) => ({ ...c, [p.id]: '' }));
    } finally {
      this.mergingId.set(null);
    }
  }

  protected async undoMerge(p: Person): Promise<void> {
    if (this.mergingId() !== null) return;
    this.personError.set(null);
    this.bulkGradeError.set(null);
    this.bulkRetireError.set(null);
    this.bulkHoldError.set(null);
    this.patronError.set(null);
    this.mergingId.set(p.id);
    try {
      const err = await this.session.undoMerge(p.id);
      if (err) this.personError.set({ id: p.id, message: err });
    } finally {
      this.mergingId.set(null);
    }
  }

  protected setTransferTo(id: number, to: string): void {
    this.transferTos.update((t) => ({ ...t, [id]: to }));
    if (this.personError()?.id === id) this.personError.set(null);
  }

  protected async transfer(p: Person): Promise<void> {
    if (this.transferringId() !== null) return;
    this.personError.set(null);
    this.bulkGradeError.set(null);
    this.bulkRetireError.set(null);
    this.bulkHoldError.set(null);
    this.patronError.set(null);
    this.transferringId.set(p.id);
    try {
      const err = await this.session.transferPerson(p.id, this.transferTos()[p.id] ?? '');
      if (err) this.personError.set({ id: p.id, message: err });
      else this.transferTos.update((t) => ({ ...t, [p.id]: '' }));
    } finally {
      this.transferringId.set(null);
    }
  }

  protected async undoTransfer(p: Person): Promise<void> {
    if (this.transferringId() !== null) return;
    this.personError.set(null);
    this.bulkGradeError.set(null);
    this.bulkRetireError.set(null);
    this.bulkHoldError.set(null);
    this.patronError.set(null);
    this.transferringId.set(p.id);
    try {
      const err = await this.session.undoTransfer(p.id);
      if (err) this.personError.set({ id: p.id, message: err });
    } finally {
      this.transferringId.set(null);
    }
  }

  protected setAliasInput(id: number, alias: string): void {
    this.aliasInputs.update((a) => ({ ...a, [id]: alias }));
    if (this.personError()?.id === id) this.personError.set(null);
  }

  protected async addAlias(p: Person): Promise<void> {
    if (this.aliasAddingId() !== null) return;
    this.personError.set(null);
    this.bulkGradeError.set(null);
    this.bulkRetireError.set(null);
    this.bulkHoldError.set(null);
    this.patronError.set(null);
    this.aliasAddingId.set(p.id);
    try {
      const err = await this.session.addAlias(p.id, this.aliasInputs()[p.id] ?? '');
      if (err) this.personError.set({ id: p.id, message: err });
      else this.aliasInputs.update((a) => ({ ...a, [p.id]: '' }));
    } finally {
      this.aliasAddingId.set(null);
    }
  }

  protected setPatronChoice(id: number, choice: string): void {
    this.patronChoices.update((c) => ({ ...c, [id]: choice }));
    if (this.patronError()?.id === id) this.patronError.set(null);
  }

  protected async addPatron(p: Person): Promise<void> {
    if (this.patronAddingId() !== null) return;
    this.personError.set(null);
    this.bulkGradeError.set(null);
    this.bulkRetireError.set(null);
    this.bulkHoldError.set(null);
    this.patronError.set(null);
    this.patronAddingId.set(p.id);
    try {
      const choice = this.patronChoices()[p.id] ?? '';
      const err = await this.session.addPatron(p.id, choice === '' ? null : Number(choice));
      if (err) this.patronError.set({ id: p.id, message: err });
      else this.patronChoices.update((c) => ({ ...c, [p.id]: '' }));
    } finally {
      this.patronAddingId.set(null);
    }
  }

  protected setHoldFrom(id: number, from: string): void {
    this.holdFroms.update((d) => ({ ...d, [id]: from }));
    if (this.personError()?.id === id) this.personError.set(null);
  }

  protected setHoldTo(id: number, to: string): void {
    this.holdTos.update((d) => ({ ...d, [id]: to }));
    if (this.personError()?.id === id) this.personError.set(null);
  }

  protected async hold(p: Person): Promise<void> {
    if (this.holdingId() !== null) return;
    this.personError.set(null);
    this.bulkGradeError.set(null);
    this.bulkRetireError.set(null);
    this.bulkHoldError.set(null);
    this.patronError.set(null);
    this.holdingId.set(p.id);
    try {
      const err = await this.session.addHold(p.id, this.holdFroms()[p.id] ?? '', this.holdTos()[p.id] ?? '');
      if (err) {
        this.personError.set({ id: p.id, message: err });
      } else {
        this.holdFroms.update((d) => ({ ...d, [p.id]: '' }));
        this.holdTos.update((d) => ({ ...d, [p.id]: '' }));
      }
    } finally {
      this.holdingId.set(null);
    }
  }

  protected setFlagReason(id: number, reason: string): void {
    this.flagReasons.update((d) => ({ ...d, [id]: reason }));
    if (this.personError()?.id === id) this.personError.set(null);
  }

  protected setFlagUntil(id: number, date: string): void {
    this.flagUntils.update((d) => ({ ...d, [id]: date }));
    if (this.personError()?.id === id) this.personError.set(null);
  }

  /** Flag the person with the row's reason until the row's date (a steward's action). */
  protected async flag(p: Person): Promise<void> {
    if (this.flaggingId() !== null) return;
    this.personError.set(null);
    this.bulkGradeError.set(null);
    this.bulkRetireError.set(null);
    this.bulkHoldError.set(null);
    this.patronError.set(null);
    this.flaggingId.set(p.id);
    try {
      const err = await this.session.flagPerson(p.id, this.flagReasons()[p.id] ?? '', this.flagUntils()[p.id] ?? '');
      if (err) {
        this.personError.set({ id: p.id, message: err });
      } else {
        this.flagReasons.update((d) => ({ ...d, [p.id]: '' }));
        this.flagUntils.update((d) => ({ ...d, [p.id]: '' }));
      }
    } finally {
      this.flaggingId.set(null);
    }
  }

  /** Whether the signed-in user watches the person. */
  protected watched(p: Person): boolean {
    const user = this.session.user()?.trim();
    return !!user && p.watchers.includes(user);
  }

  protected async move(p: Person, direction: 'up' | 'down'): Promise<void> {
    if (this.movingId() !== null) return;
    this.personError.set(null);
    this.bulkGradeError.set(null);
    this.bulkRetireError.set(null);
    this.bulkHoldError.set(null);
    this.patronError.set(null);
    this.movingId.set(p.id);
    try {
      const err = await this.session.movePerson(p.id, direction);
      if (err) this.personError.set({ id: p.id, message: err });
    } finally {
      this.movingId.set(null);
    }
  }

  protected async toggleWatch(p: Person): Promise<void> {
    if (this.watchingId() !== null) return;
    this.personError.set(null);
    this.bulkGradeError.set(null);
    this.bulkRetireError.set(null);
    this.bulkHoldError.set(null);
    this.patronError.set(null);
    this.watchingId.set(p.id);
    try {
      const err = await this.session.watchPerson(p.id, !this.watched(p));
      if (err) this.personError.set({ id: p.id, message: err });
    } finally {
      this.watchingId.set(null);
    }
  }

  protected async cancelStatement(p: Person): Promise<void> {
    if (this.statingId() !== null) return;
    this.personError.set(null);
    this.bulkGradeError.set(null);
    this.bulkRetireError.set(null);
    this.bulkHoldError.set(null);
    this.patronError.set(null);
    this.statingId.set(p.id);
    try {
      const err = await this.session.cancelStatement(p.id);
      if (err) this.personError.set({ id: p.id, message: err });
    } finally {
      this.statingId.set(null);
    }
  }

  protected async takeStatement(p: Person): Promise<void> {
    if (this.statingId() !== null) return;
    this.personError.set(null);
    this.bulkGradeError.set(null);
    this.bulkRetireError.set(null);
    this.bulkHoldError.set(null);
    this.patronError.set(null);
    this.statingId.set(p.id);
    try {
      const asOf = (this.statementAsOfs()[p.id] ?? '').trim();
      const err = await this.session.takeStatement(p.id, asOf);
      if (err) this.personError.set({ id: p.id, message: err });
      // the as-of date is for this one statement: it never carries into the next
      this.statementAsOfs.update((d) => ({ ...d, [p.id]: '' }));
    } finally {
      this.statingId.set(null);
    }
  }

  constructor() {
    // a different sheet closes any open editor and clears the form
    effect(() => {
      this.sheetId();
      untracked(() => this.reset());
    });
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement | HTMLSelectElement).value;
  }

  protected edit(p: Person): void {
    this.editingId.set(p.id);
    this.editingVersion.set(p.version);
    this.name.set(p.name);
    this.grade.set(p.grade);
    this.gradeFrom.set('');
    this.terms.set(p.terms === null || p.terms === undefined ? '' : String(p.terms));
    this.termsFrom.set('');
    this.contact.set(p.contact ?? '');
    this.tags.set((p.tags ?? []).join(', '));
    this.error.set(null);
  }

  protected reset(): void {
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

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.saving()) return;
    this.error.set(null);
    this.saving.set(true);
    try {
      const id = this.editingId();
      const input = { name: this.name(), grade: this.grade(), gradeFrom: this.gradeFrom(), terms: this.terms(),
        termsFrom: this.termsFrom(), contact: this.contact(), tags: this.tags() };
      const err =
        id === null
          ? await this.session.addPerson(input)
          : await this.session.updatePerson(id, input, this.editingVersion());
      if (err) {
        // a stale editor shows the person as they are now (the sheet was re-loaded), keeping the error
        const current = id === null ? undefined : this.session.sheet()?.people.find((x) => x.id === id);
        if (current && current.version !== this.editingVersion()) {
          this.edit(current);
        } else if (id !== null) {
          // a refused edit changes nothing: the form returns to adding, showing why it was refused
          this.reset();
        }
        this.error.set(err);
      } else this.reset();
    } finally {
      this.saving.set(false);
    }
  }
}

/** A name as names are compared: trimmed, ignoring case. */
function nameKey(name: string): string {
  return name.trim().toLowerCase();
}

/** The people in the order the screen shows them; equal keys keep list order (the sort is stable). */
function sortPeople<T extends { name: string; grade: string; dueTotal: string | null }>(
  people: T[],
  by: PersonSort,
): T[] {
  if (by === 'added') return people;
  const cmp = (a: string, b: string) => (a < b ? -1 : a > b ? 1 : 0);
  const sorted = [...people];
  if (by === 'name') sorted.sort((a, b) => cmp(nameKey(a.name), nameKey(b.name)));
  else if (by === 'grade') sorted.sort((a, b) => cmp(a.grade, b.grade));
  else
    sorted.sort((a, b) => {
      if (a.dueTotal === null || b.dueTotal === null) return (a.dueTotal === null ? 1 : 0) - (b.dueTotal === null ? 1 : 0);
      return Number(a.dueTotal) - Number(b.dueTotal);
    });
  return sorted;
}
