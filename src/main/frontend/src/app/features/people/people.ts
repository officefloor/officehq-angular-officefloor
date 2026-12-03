import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { Session } from '../../core/session';
import { UserColumns } from '../../core/columns';
import { FigurePipe } from '../../core/locale';
import { Claims } from '../claims/claims.service';
import { Crews } from '../crews/crews.service';
import { PersonClaims } from '../claims/person-claims';
import { formatCents } from '../claims/money';
import { Periods } from '../periods/periods.service';
import { PoolCuts } from '../pools/pool-cuts';
import { PersonPlans } from '../plans/person-plans';
import { Plans } from '../plans/plans.service';
import { Settings } from '../settings/settings.service';
import { gradeOn } from './grades';
import { Grade, People, Person, PersonConflict } from './people.service';
import { Grades } from '../grades/grades.service';

// The people on the sheet: a form that adds a person or edits the one opened, and the list.
@Component({
  selector: 'app-people',
  imports: [PersonClaims, PersonPlans, FigurePipe],
  template: `
    <section aria-labelledby="people-heading">
      <h2 id="people-heading">People</h2>
      <p>Claimed total <strong data-testid="rollup-claimed-total">{{ claims.total() | fig }}</strong></p>
      <p>Due total <strong data-testid="rollup-due-total">{{ claims.sheetTrimmedDueTotal(people.list()) | fig }}</strong></p>
      <p>
        Settled total <strong data-testid="rollup-settled-total">{{ claims.sheetSettledTotal(people.list()) | fig }}</strong>,
        open total <strong data-testid="rollup-open-total">{{ claims.sheetOpenTotal(people.list()) | fig }}</strong>
      </p>
      @let sheetAges = claims.sheetAged(people.list());
      <p>
        Open due by age: 0–30 days <strong data-testid="rollup-aged-0-30">{{ sheetAges.d0to30 | fig }}</strong>,
        31–60 days <strong data-testid="rollup-aged-31-60">{{ sheetAges.d31to60 | fig }}</strong>,
        61+ days <strong data-testid="rollup-aged-61">{{ sheetAges.d61 | fig }}</strong>
      </p>
      <p>Cut total <strong data-testid="rollup-cut-total">{{ poolCuts.sheetTotal() | fig }}</strong></p>
      <p>
        Overdue <strong data-testid="rollup-overdue-count">{{ claims.sheetOverdueCount(people.list()) }}</strong>
        totalling <strong data-testid="rollup-overdue-total">{{ claims.sheetOverdueTotal(people.list()) | fig }}</strong>
      </p>
      <form (submit)="quickAdd($event)" aria-label="Quick-add a claim">
        <label for="quick-name">Name</label>
        <input id="quick-name" data-testid="quick-name" [value]="quickName()" (input)="onQuickName($event)" />
        <label for="quick-amount">Amount</label>
        <input
          id="quick-amount"
          data-testid="quick-amount"
          inputmode="decimal"
          [value]="quickAmount()"
          (input)="onQuickAmount($event)"
        />
        <button type="submit" data-testid="quick-submit" [disabled]="quickBusy()">Quick-add claim</button>
        @if (quickError(); as err) {
          <p role="alert" data-testid="quick-error">{{ err }}</p>
        }
      </form>
      <form (submit)="paste($event)" aria-label="Paste claims">
        <label for="paste-claims">Claims to paste (name,amount,date,note per line)</label>
        <textarea id="paste-claims" data-testid="paste-claims" rows="3" [value]="pasteText()" (input)="onPasteText($event)"></textarea>
        <button type="submit" data-testid="paste-submit" [disabled]="pasteBusy()">Paste claims</button>
        @if (pasteAdded() !== null) {
          <p>Went through <strong data-testid="paste-added">{{ pasteAdded() }}</strong></p>
        }
        @if (pasteError(); as err) {
          <p role="alert" data-testid="paste-error">{{ err }}</p>
        }
      </form>
      <section aria-label="Plans">
        <button type="button" data-testid="plan-generate" [disabled]="generateBusy()" (click)="generatePlans()">
          Generate plan claims
        </button>
        @if (generated() !== null) {
          <p>Made <strong data-testid="plan-generated-count">{{ generated() }}</strong></p>
        }
        @if (generateError(); as err) {
          <p role="alert" data-testid="plan-generate-error">{{ err }}</p>
        }
      </section>
      <form (submit)="importPeople($event)" aria-label="Import people">
        <label for="import-people">People to import (name,grade,terms,contact per line)</label>
        <textarea id="import-people" data-testid="import-people" rows="3" [value]="importText()" (input)="onImportText($event)"></textarea>
        <button type="submit" data-testid="import-submit" [disabled]="importBusy()">Import people</button>
        @if (importAdded(); as result) {
          <p>
            Added <strong data-testid="import-added">{{ result.added }}</strong>,
            updated <strong data-testid="import-updated">{{ result.updated }}</strong>
          </p>
        }
        @if (importError(); as err) {
          <p role="alert" data-testid="import-error">{{ err }}</p>
        }
      </form>
      <form (submit)="submit($event)" [attr.aria-label]="editingId() === null ? 'Add a person' : 'Edit a person'">
        <label for="person-form-name">Name</label>
        <input
          id="person-form-name"
          data-testid="person-form-name"
          [value]="name()"
          (input)="onName($event)"
        />
        <label for="person-form-grade">Grade</label>
        <select
          id="person-form-grade"
          data-testid="person-form-grade"
          [value]="grade()"
          (change)="onGrade($event)"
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
          (input)="onGradeFrom($event)"
        />
        <label for="person-form-terms">Terms (business days; blank: none)</label>
        <input
          id="person-form-terms"
          data-testid="person-form-terms"
          inputmode="numeric"
          [value]="terms()"
          (input)="onTerms($event)"
        />
        <label for="person-form-terms-from">Terms from (blank: from the beginning)</label>
        <input
          id="person-form-terms-from"
          type="date"
          data-testid="person-form-terms-from"
          [value]="termsFrom()"
          (input)="onTermsFrom($event)"
        />
        <label for="person-form-contact">Contact (blank: none)</label>
        <input
          id="person-form-contact"
          data-testid="person-form-contact"
          [value]="contact()"
          (input)="onContact($event)"
        />
        <label for="person-form-tags">Tags (comma separated; blank: none)</label>
        <input
          id="person-form-tags"
          data-testid="person-form-tags"
          [value]="tags()"
          (input)="onTags($event)"
        />
        <button type="submit" data-testid="person-form-submit" [disabled]="busy()">
          {{ editingId() === null ? 'Add person' : 'Save person' }}
        </button>
        @if (editingId() !== null) {
          <button type="button" data-testid="person-form-cancel" (click)="cancel()">Cancel</button>
        }
        @if (error(); as err) {
          <p role="alert" data-testid="person-form-error">{{ err }}</p>
        }
      </form>
      <p>
        <input
          id="show-retired"
          type="checkbox"
          data-testid="show-retired"
          [checked]="people.showRetired()"
          (change)="onShowRetired($event)"
        />
        <label for="show-retired">Show retired</label>
      </p>
      <p>
        <label for="sort-by">Sort by</label>
        <select id="sort-by" data-testid="sort-by" [value]="sortKey()" (change)="onSortBy($event)">
          <option value="added">added</option>
          <option value="name">name</option>
          <option value="grade">grade</option>
          <option value="due-total">due-total</option>
        </select>
      </p>
      <p>
        <button type="button" data-testid="export-people" (click)="exportCsv()">Export people as CSV</button>
        <button type="button" data-testid="export-claims" (click)="exportClaimsCsv()">Export claims as CSV</button>
      </p>
      <p>
        <button type="button" data-testid="bulk-open" [disabled]="bulkBusy()" (click)="bulkOpen()">
          Open selected claims
        </button>
        @if (bulkResult(); as r) {
          <span role="status">
            Opened <strong data-testid="bulk-opened">{{ r.opened }}</strong>,
            refused <strong data-testid="bulk-refused">{{ r.refused }}</strong>
          </span>
        }
      </p>
      <p>
        <button type="button" data-testid="bulk-settle" [disabled]="bulkBusy()" (click)="bulkSettle()">
          Settle selected claims
        </button>
        Last batch <strong data-testid="bulk-settle-batch">{{ claims.lastBatch() ?? '' }}</strong>
        @if (bulkSettleResult(); as r) {
          <span role="status">
            Settled <strong data-testid="bulk-settled">{{ r.settled }}</strong>,
            refused <strong data-testid="bulk-settle-refused">{{ r.refused }}</strong>
          </span>
        }
      </p>
      <p>
        <label for="bulk-reassign-to">Move selected claims to</label>
        <select id="bulk-reassign-to" data-testid="bulk-reassign-to" (change)="onBulkReassignTo($event)">
          <option value="" [selected]="bulkReassignTo() === null">Pick a person</option>
          @for (o of people.list(); track o.id) {
            <option [value]="o.id" [selected]="bulkReassignTo() === o.id">{{ o.name }}</option>
          }
        </select>
        <button type="button" data-testid="bulk-reassign" [disabled]="bulkBusy()" (click)="bulkReassign()">
          Move selected claims
        </button>
        @if (bulkReassignResult(); as r) {
          <span role="status">
            Moved <strong data-testid="bulk-reassigned">{{ r.reassigned }}</strong>,
            refused <strong data-testid="bulk-reassign-refused">{{ r.refused }}</strong>
          </span>
        }
      </p>
      <p>
        @if (settings.voidReasons().length > 0) {
          <label for="bulk-void-reason">Void reason for selected claims</label>
          <select id="bulk-void-reason" data-testid="bulk-void-reason" (change)="onBulkVoidReason($event)">
            <option value="" [selected]="bulkVoidReason() === ''">(choose a reason)</option>
            @for (r of settings.voidReasons(); track r) {
              <option [value]="r" [selected]="bulkVoidReason() === r">{{ r }}</option>
            }
          </select>
        }
        <button type="button" data-testid="bulk-void" [disabled]="bulkBusy()" (click)="bulkVoid()">
          Void selected claims
        </button>
        @if (bulkVoidResult(); as r) {
          <span role="status">
            Voided <strong data-testid="bulk-voided">{{ r.voided }}</strong>,
            refused <strong data-testid="bulk-void-refused">{{ r.refused }}</strong>
          </span>
        }
      </p>
      <p>
        <label for="bulk-redate-date">Re-date selected claims to</label>
        <input
          id="bulk-redate-date"
          type="date"
          data-testid="bulk-redate-date"
          [value]="bulkRedateDate()"
          (input)="onBulkRedateDate($event)"
        />
        <button type="button" data-testid="bulk-redate" [disabled]="bulkBusy()" (click)="bulkRedate()">
          Re-date selected claims
        </button>
        @if (bulkRedateResult(); as r) {
          <span role="status">
            Re-dated <strong data-testid="bulk-redated">{{ r.redated }}</strong>,
            refused <strong data-testid="bulk-redate-refused">{{ r.refused }}</strong>
          </span>
        }
      </p>
      <form (submit)="bulkGrade($event)" aria-label="Grade the selected people">
        <label for="bulk-grade">Grade for selected people</label>
        <select id="bulk-grade" data-testid="bulk-grade" [value]="bulkGradeValue()" (change)="onBulkGrade($event)">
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
          (input)="onBulkGradeFrom($event)"
        />
        <button type="submit" data-testid="bulk-grade-apply" [disabled]="bulkGradeBusy()">Grade selected people</button>
        @if (bulkGraded() !== null) {
          <span role="status">Changed <strong data-testid="bulk-graded">{{ bulkGraded() }}</strong></span>
        }
        @if (bulkGradeError(); as err) {
          <span role="alert" data-testid="person-error">{{ err }}</span>
        }
      </form>
      <form (submit)="bulkRetire($event)" aria-label="Retire the selected people">
        <label for="bulk-retire-date">Retire selected people from</label>
        <input
          id="bulk-retire-date"
          type="date"
          data-testid="bulk-retire-date"
          [value]="bulkRetireFrom()"
          (input)="onBulkRetireFrom($event)"
        />
        <button type="submit" data-testid="bulk-retire" [disabled]="bulkRetireBusy()">Retire selected people</button>
        @if (bulkRetired() !== null) {
          <span role="status">Retired <strong data-testid="bulk-retired">{{ bulkRetired() }}</strong></span>
        }
        @if (bulkRetireError(); as err) {
          <span role="alert" data-testid="person-error">{{ err }}</span>
        }
      </form>
      <form (submit)="bulkHold($event)" aria-label="Hold the selected people">
        <label for="bulk-hold-from">Hold selected people from</label>
        <input
          id="bulk-hold-from"
          type="date"
          data-testid="bulk-hold-from"
          [value]="bulkHoldFrom()"
          (input)="onBulkHoldDate('from', $event)"
        />
        <label for="bulk-hold-to">To</label>
        <input
          id="bulk-hold-to"
          type="date"
          data-testid="bulk-hold-to"
          [value]="bulkHoldTo()"
          (input)="onBulkHoldDate('to', $event)"
        />
        <button type="submit" data-testid="bulk-hold" [disabled]="bulkHoldBusy()">Hold selected people</button>
        @if (bulkHeld() !== null) {
          <span role="status">Held <strong data-testid="bulk-held">{{ bulkHeld() }}</strong></span>
        }
        @if (bulkHoldError(); as err) {
          <span role="alert" data-testid="person-error">{{ err }}</span>
        }
      </form>
      <ul aria-label="People on the sheet">
        @for (p of sorted(); track p.id) {
          <li [attr.data-testid]="'person-row-' + p.id">
            <input
              type="checkbox"
              [id]="'person-select-' + p.id"
              data-testid="person-select"
              [checked]="selected().has(p.id)"
              (change)="onSelect(p, $event)"
            />
            <label class="visually-hidden" [for]="'person-select-' + p.id">Select {{ p.name }}</label>
            <span data-testid="person-name">{{ nameWithGrade(p) }}</span>
            — grade <span data-testid="person-grade">{{ gradeNow(p) }}</span>
            <label [attr.for]="'person-inline-grade-' + p.id">Grade for {{ p.name }}</label>
            <select
              [id]="'person-inline-grade-' + p.id"
              data-testid="person-inline-grade"
              [value]="inlineGrades()[p.id] ?? gradeNow(p)"
              (change)="onInlineGrade(p, $event)"
            >
              @for (g of grades(); track g) {
                <option [value]="g" [selected]="(inlineGrades()[p.id] ?? gradeNow(p)) === g">{{ g }}</option>
              }
            </select>
            <button type="button" data-testid="person-inline-grade-save" (click)="saveInlineGrade(p)">
              Save grade<span class="visually-hidden"> of {{ p.name }}</span>
            </button>
            @if (show()('terms')) {— terms <span data-testid="person-terms">{{ p.terms ?? '' }}</span>}
            @if (show()('contact')) {— contact <span data-testid="person-contact">{{ p.contact ?? '' }}</span>}
            — tags <span data-testid="person-tags">{{ personTags(p) }}</span>
            @if (show()('aliases')) {— aliases <span data-testid="person-aliases">{{ (p.aliases ?? []).join(', ') }}</span>}
            — from sheet <span data-testid="person-origin">{{ p.originSheet ?? '' }}</span>
            — clashing <span data-testid="person-clashing">{{ p.clashing ? 'yes' : 'no' }}</span>
            — cut total <span data-testid="person-cut-total">{{ poolCuts.personTotal(p.id) | fig }}</span>
            <label [attr.for]="'person-alias-input-' + p.id">Add alias</label>
            <input
              [id]="'person-alias-input-' + p.id"
              type="text"
              data-testid="person-alias-input"
              [value]="aliasInputs()[p.id] ?? ''"
              (input)="onAliasInput(p, $event)"
            />
            <button type="button" data-testid="person-alias-add" (click)="addAlias(p)">
              Add alias<span class="visually-hidden"> to {{ p.name }}</span>
            </button>
            <button type="button" data-testid="person-move-up" (click)="move(p, 'up')">
              Up<span class="visually-hidden"> move {{ p.name }} up the list</span>
            </button>
            <button type="button" data-testid="person-move-down" (click)="move(p, 'down')">
              Down<span class="visually-hidden"> move {{ p.name }} down the list</span>
            </button>
            <button type="button" [attr.data-testid]="'person-edit-' + p.id" (click)="open(p)">
              Edit<span class="visually-hidden"> {{ p.name }}</span>
            </button>
            <span>
              @if (show()('statement-count')) {Statements <span data-testid="person-statement-count">{{ p.statementCount }}</span>}
              @if (show()('stated-total')) {— last due-total <span data-testid="person-stated-total">{{ p.statedTotal ?? '' | fig }}</span>}
              @if (show()('statement-date')) {on <span data-testid="person-statement-date">{{ p.statementDate ?? '' }}</span>}
            </span>
            <label [attr.for]="'person-statement-asof-' + p.id">Statement as of</label>
            <input
              [id]="'person-statement-asof-' + p.id"
              type="date"
              data-testid="person-statement-asof"
              [value]="statementDates()[p.id] ?? ''"
              (input)="onStatementDate(p, $event)"
            />
            <button type="button" data-testid="person-statement" (click)="statement(p)">
              Take statement<span class="visually-hidden"> of {{ p.name }}</span>
            </button>
            <button type="button" data-testid="person-unstate" (click)="unstate(p)">
              Cancel last statement<span class="visually-hidden"> of {{ p.name }}</span>
            </button>
            <button type="button" data-testid="person-export-statement" (click)="exportStatementCsv(p)">
              Download statement<span class="visually-hidden"> of {{ p.name }}</span> as CSV
            </button>
            <span>
              @if (show()('retired')) {Retired <span data-testid="person-retired">{{ p.retiredFrom === null ? 'no' : 'yes' }}</span>}
              from <span data-testid="person-retired-from">{{ p.retiredFrom ?? '' }}</span>
            </span>
            <label [attr.for]="'person-retire-date-' + p.id">Retire from</label>
            <input
              [id]="'person-retire-date-' + p.id"
              type="date"
              data-testid="person-retire-date"
              [value]="retireDates()[p.id] ?? ''"
              (input)="onRetireDate(p, $event)"
            />
            <button type="button" data-testid="person-retire" (click)="retire(p)">
              Retire<span class="visually-hidden"> {{ p.name }}</span>
            </button>
            <button type="button" data-testid="person-unretire" (click)="unretire(p)">
              Unretire<span class="visually-hidden"> {{ p.name }}</span>
            </button>
            @if ((p.retirements ?? []).length > 0) {
              <ul aria-label="Past retirements">
                @for (r of p.retirements; track $index) {
                  <li data-testid="person-retirement-line">{{ r.from }} to {{ r.to }}</li>
                }
              </ul>
            }
            @if (timeline(p); as lines) {
              @if (lines.length > 0) {
                <ul aria-label="Timeline">
                  @for (l of lines; track $index) {
                    <li data-testid="person-timeline-line">{{ l }}</li>
                  }
                </ul>
              }
            }
            @if ((p.snapshots ?? []).length > 0) {
              <ul aria-label="Snapshots">
                @for (s of p.snapshots; track $index) {
                  <li data-testid="person-snapshot-line">{{ s }}</li>
                }
              </ul>
            }
            @if ((p.statements ?? []).length > 0) {
              <ul aria-label="Statements">
                @for (s of p.statements; track $index) {
                  <li data-testid="person-statement-line-line">{{ s }}</li>
                }
              </ul>
            }
            <span>
              @if (show()('hold')) {On hold <span data-testid="person-hold">{{ p.held ? 'yes' : 'no' }}</span>}
            </span>
            <span>
              Active <span data-testid="person-active">{{ claims.isActive(p.id) ? 'yes' : 'no' }}</span>
            </span>
            <span>
              Watched <span data-testid="person-watched">{{ people.watched().has(p.id) ? 'yes' : 'no' }}</span>
            </span>
            <button
              type="button"
              data-testid="person-watch"
              [attr.aria-pressed]="people.watched().has(p.id)"
              (click)="watch(p)"
            >
              {{ people.watched().has(p.id) ? 'Unwatch' : 'Watch' }}<span class="visually-hidden"> {{ p.name }}</span>
            </button>
            <ul aria-label="Holds">
              @for (h of p.holds; track $index) {
                <li data-testid="person-hold-line">Held from {{ h.from ?? 'the start' }} to {{ h.to ?? 'no end' }}</li>
              }
            </ul>
            <label [attr.for]="'person-hold-from-' + p.id">Hold from</label>
            <input
              [id]="'person-hold-from-' + p.id"
              type="date"
              data-testid="person-hold-from"
              [value]="holdDates()[p.id]?.from ?? ''"
              (input)="onHoldDate(p, 'from', $event)"
            />
            <label [attr.for]="'person-hold-to-' + p.id">to</label>
            <input
              [id]="'person-hold-to-' + p.id"
              type="date"
              data-testid="person-hold-to"
              [value]="holdDates()[p.id]?.to ?? ''"
              (input)="onHoldDate(p, 'to', $event)"
            />
            <button type="button" data-testid="person-hold-toggle" (click)="hold(p)">
              Hold<span class="visually-hidden"> {{ p.name }}</span>
            </button>
            <span>Flag <span data-testid="person-flag-shown">{{ p.flag ?? '' }}</span></span>
            <label [attr.for]="'person-flag-reason-' + p.id">Flag reason</label>
            <input
              [id]="'person-flag-reason-' + p.id"
              type="text"
              data-testid="person-flag-reason"
              [value]="flagEntries()[p.id]?.reason ?? ''"
              (input)="onFlagEntry(p, 'reason', $event)"
            />
            <label [attr.for]="'person-flag-until-' + p.id">until</label>
            <input
              [id]="'person-flag-until-' + p.id"
              type="date"
              data-testid="person-flag-until"
              [value]="flagEntries()[p.id]?.until ?? ''"
              (input)="onFlagEntry(p, 'until', $event)"
            />
            <button type="button" data-testid="person-flag" (click)="flag(p)">
              Flag<span class="visually-hidden"> {{ p.name }}</span>
            </button>
            <span>Approver <span data-testid="person-approver">{{ p.approver ?? '' }}</span></span>
            <label [attr.for]="'person-approver-input-' + p.id">Approver user</label>
            <input
              [id]="'person-approver-input-' + p.id"
              type="text"
              data-testid="person-approver-input"
              [value]="approverEntries()[p.id] ?? ''"
              (input)="onApproverEntry(p, $event)"
            />
            <button type="button" data-testid="person-approver-save" (click)="saveApprover(p)">
              Set approver<span class="visually-hidden"> of {{ p.name }}</span>
            </button>
            <span>
              @if (show()('patrons')) {Patrons <span data-testid="person-patrons">{{ patronNames(p.id) }}</span>}
              @if (show()('backing')) {— backing <span data-testid="person-backing">{{ claims.backing(people.patrons().get(p.id) ?? []) | fig }}</span>}
            </span>
            <label [attr.for]="'person-patron-select-' + p.id">Add patron</label>
            <select
              [id]="'person-patron-select-' + p.id"
              data-testid="person-patron-select"
              (change)="onPatronPick(p, $event)"
            >
              <option value="" [selected]="!patronPicks()[p.id]">Pick a person</option>
              @for (o of people.list(); track o.id) {
                @if (o.id !== p.id) {
                  <option [value]="o.id" [selected]="patronPicks()[p.id] === '' + o.id">{{ o.name }}</option>
                }
              }
            </select>
            <button type="button" data-testid="person-patron-add" (click)="addPatron(p)">
              Add patron<span class="visually-hidden"> to {{ p.name }}</span>
            </button>
            <label [attr.for]="'person-merge-into-' + p.id">Merge into</label>
            <select
              [id]="'person-merge-into-' + p.id"
              data-testid="person-merge-into"
              (change)="onMergePick(p, $event)"
            >
              <option value="" [selected]="!mergePicks()[p.id]">Pick a person</option>
              @for (o of people.list(); track o.id) {
                <option [value]="o.id" [selected]="mergePicks()[p.id] === '' + o.id">{{ o.name }}</option>
              }
            </select>
            <button type="button" data-testid="person-merge" (click)="merge(p)">
              Merge<span class="visually-hidden"> {{ p.name }} into the person picked</span>
            </button>
            <button type="button" data-testid="person-merge-undo" (click)="mergeUndo(p)">
              Undo merge<span class="visually-hidden"> into {{ p.name }}</span>
            </button>
            <label [attr.for]="'person-transfer-to-' + p.id">Transfer to sheet</label>
            <input
              [id]="'person-transfer-to-' + p.id"
              type="text"
              data-testid="person-transfer-to"
              [value]="transferTargets()[p.id] ?? ''"
              (input)="onTransferInput(p, $event)"
            />
            <button type="button" data-testid="person-transfer" (click)="transfer(p)">
              Transfer<span class="visually-hidden"> {{ p.name }} to the sheet entered</span>
            </button>
            @if (p.originSheet) {
              <button type="button" data-testid="person-transfer-undo" (click)="transferUndo(p)">
                Undo transfer<span class="visually-hidden"> of {{ p.name }} back to {{ p.originSheet }}</span>
              </button>
            }
            @if (patronError()?.id === p.id) {
              <span role="alert" data-testid="person-patron-error">{{ patronError()?.message }}</span>
            }
            @if (rowError()?.id === p.id) {
              <span role="alert" data-testid="person-error">{{ rowError()?.message }}</span>
            }
            <button type="button" data-testid="person-export" (click)="exportPerson(p, $event)">
              Export<span class="visually-hidden"> {{ p.name }} as CSV</span>
            </button>
            <app-person-plans [personId]="p.id" [personName]="p.name" />
            <app-person-claims [personId]="p.id" [personName]="p.name" [personGrades]="p.grades" />
          </li>
        }
      </ul>
    </section>
  `,
  styles: `
    .visually-hidden {
      position: absolute;
      width: 1px;
      height: 1px;
      overflow: hidden;
      clip: rect(0 0 0 0);
      white-space: nowrap;
    }
  `,
})
export class PeopleSection {
  protected readonly people = inject(People);
  protected readonly claims = inject(Claims);
  protected readonly settings = inject(Settings);
  /** Whether the signed-in user's screen shows a people-list column. */
  protected readonly show = inject(UserColumns).shown;
  protected readonly poolCuts = inject(PoolCuts);
  private readonly periods = inject(Periods);
  private readonly session = inject(Session);
  protected readonly grades = inject(Grades).codes;
  /** How this user's screen orders the list; the list order itself is untouched. */
  protected readonly sortKey = signal<SortKey>('added');
  private readonly crews = inject(Crews);
  /**
   * The ids a restricted user may see on the list: the people named as the user and everyone in a crew one of
   * them leads or belongs to; null when the user is not restricted (every row is shown). Only the rows are
   * narrowed: every total stays over everyone on the sheet.
   */
  private readonly allowedIds = computed<ReadonlySet<number> | null>(() => {
    const user = this.session.user();
    const role = this.settings.roles().find((r) => r.user === user)?.role;
    if (role !== 'restricted') return null;
    const own = new Set(this.people.list().filter((p) => p.name === user).map((p) => p.id));
    const ids = new Set(own);
    for (const c of this.crews.list()) {
      const inCrew = (c.leadId !== null && own.has(c.leadId)) || c.members.some((m) => own.has(m.personId));
      if (!inCrew) continue;
      if (c.leadId !== null) ids.add(c.leadId);
      for (const m of c.members) ids.add(m.personId);
    }
    for (const id of this.quickAddedIds()) ids.add(id);
    return ids;
  });
  /**
   * The people this screen quick-added a claim to since the sheet was last loaded: a restricted user still sees
   * the row their own quick-add landed on (so the add shows), until the sheet is loaded again.
   */
  private readonly quickAddedIds = signal<ReadonlySet<number>>(new Set());
  /** The visible people in the chosen order; equal keys keep list order. */
  protected readonly sorted = computed(() => {
    const allowed = this.allowedIds();
    const all = this.people.visible();
    const list = allowed ? all.filter((p) => allowed.has(p.id)) : all;
    const key = this.sortKey();
    if (key === 'added') return list;
    const keyed = list.map((p, i) => ({ p, i, k: this.sortValue(p, key) }));
    keyed.sort((a, b) => compareKeys(a.k, b.k) || a.i - b.i);
    return keyed.map((x) => x.p);
  });
  protected readonly name = signal('');
  protected readonly grade = signal<Grade>('A');
  /** The date the form's grade applies from; blank takes the sheet's today. */
  protected readonly gradeFrom = signal('');
  /** The person's own terms typed in (days); blank for none. */
  protected readonly terms = signal('');
  /** The date the typed terms apply from (yyyy-mm-dd); blank for from the beginning of time. */
  protected readonly termsFrom = signal('');
  /** The person's contact typed in; blank for none. */
  protected readonly contact = signal('');
  /** The person's tags typed in, comma separated; blank for none. */
  protected readonly tags = signal('');
  protected readonly editingId = signal<number | null>(null);
  /** The version of the person the editor loaded. */
  private readonly editingVersion = signal(0);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly quickName = signal('');
  protected readonly quickAmount = signal('');
  protected readonly quickError = signal<string | null>(null);
  protected readonly quickBusy = signal(false);
  protected readonly importText = signal('');
  protected readonly importError = signal<string | null>(null);
  protected readonly importBusy = signal(false);
  /** How many people the last import added; null while an import runs or before any. */
  protected readonly importAdded = signal<{ added: number; updated: number } | null>(null);
  protected readonly pasteText = signal('');
  protected readonly pasteError = signal<string | null>(null);
  protected readonly pasteBusy = signal(false);
  /** How many lines the last paste put through; null while a paste runs or before any. */
  protected readonly pasteAdded = signal<number | null>(null);
  private readonly plans = inject(Plans);
  /** How many claims the last generate made; null while one runs or before any. */
  protected readonly generated = signal<number | null>(null);
  protected readonly generateError = signal<string | null>(null);
  protected readonly generateBusy = signal(false);
  /** The refusal of the last action taken on a person's row. */
  protected readonly rowError = signal<{ id: number; message: string } | null>(null);
  /** The refusal of the last patron added on a person's row. */
  protected readonly patronError = signal<{ id: number; message: string } | null>(null);
  /** The patron picked on each person's row (the patron's id), by person id. */
  protected readonly patronPicks = signal<Record<number, string>>({});
  /** The people whose patron has been sent and not yet answered. */
  private readonly patroning = new Set<number>();
  /** The person picked on each person's row to merge them into (that person's id), by person id. */
  protected readonly mergePicks = signal<Record<number, string>>({});
  /** The people whose merge has been sent and not yet answered. */
  private readonly merging = new Set<number>();
  /** The sheet id typed on each person's row to transfer them to, by person id. */
  protected readonly transferTargets = signal<Record<number, string>>({});
  /** The people whose transfer has been sent and not yet answered. */
  private readonly transferring = new Set<number>();
  /** The alias typed on each person's row, by id. */
  protected readonly aliasInputs = signal<Record<number, string>>({});
  /** The people whose alias has been sent and not yet answered. */
  private readonly aliasing = new Set<number>();
  /** The retirement date typed on each person's row, by id. */
  protected readonly retireDates = signal<Record<number, string>>({});
  /** The grade chosen in each person's row select, by id; unset shows the grade in force. */
  protected readonly inlineGrades = signal<Record<number, Grade>>({});
  /** The people whose row grade save has been sent and not yet answered. */
  private readonly inlineGrading = new Set<number>();
  /** The people whose retirement has been sent and not yet answered. */
  private readonly retiring = new Set<number>();
  /** The hold dates typed on each person's row, by id. */
  protected readonly holdDates = signal<Record<number, { from: string; to: string }>>({});
  /** The flag reason and until-date typed on each person's row, by id. */
  protected readonly flagEntries = signal<Record<number, { reason: string; until: string }>>({});
  /** The people whose flag has been sent and not yet answered. */
  private readonly flagging = new Set<number>();
  /** The approver typed on each person's row, by id. */
  protected readonly approverEntries = signal<Record<number, string>>({});
  /** The people whose approver has been sent and not yet answered. */
  private readonly approving = new Set<number>();
  /** The people whose hold has been sent and not yet answered. */
  private readonly holding = new Set<number>();
  /** The people whose watch has been sent and not yet answered. */
  private readonly watching = new Set<number>();
  /** The people whose statement has been sent and not yet answered. */
  private readonly stating = new Set<number>();
  /** The statement as-of date typed on each person's row, by id (blank: the statement is taken now). */
  protected readonly statementDates = signal<Record<number, string>>({});

  /** How many claims the last bulk open opened and refused; cleared while one runs. */
  protected readonly bulkResult = signal<{ opened: number; refused: number } | null>(null);
  /** How many claims the last bulk settle settled and refused; cleared while one runs. */
  protected readonly bulkSettleResult = signal<{ settled: number; refused: number } | null>(null);
  protected readonly bulkBusy = signal(false);
  /** The person the ticked claims are moved to; null until one is picked. */
  protected readonly bulkReassignTo = signal<number | null>(null);
  /** How many claims the last bulk move moved and refused; cleared while one runs. */
  protected readonly bulkReassignResult = signal<{ reassigned: number; refused: number } | null>(null);
  /** The date the ticked claims are re-dated to. */
  protected readonly bulkRedateDate = signal('');
  /** How many claims the last bulk re-date re-dated and refused; cleared while one runs. */
  protected readonly bulkRedateResult = signal<{ redated: number; refused: number } | null>(null);
  /** The void reason chosen for a bulk void ('' for none). */
  protected readonly bulkVoidReason = signal('');
  /** How many claims the last bulk void voided and refused; cleared while one runs. */
  protected readonly bulkVoidResult = signal<{ voided: number; refused: number } | null>(null);
  /** The ids of the people ticked for a bulk grade. */
  protected readonly selected = signal<ReadonlySet<number>>(new Set());
  protected readonly bulkGradeValue = signal<Grade>('A');
  /** The date the bulk grade applies from; blank takes the sheet's today. */
  protected readonly bulkGradeFrom = signal('');
  protected readonly bulkGradeBusy = signal(false);
  /** How many people the last bulk grade changed; null while one runs or before any. */
  protected readonly bulkGraded = signal<number | null>(null);
  protected readonly bulkGradeError = signal<string | null>(null);
  /** The date the bulk retire applies from; blank takes the sheet's today. */
  protected readonly bulkRetireFrom = signal('');
  protected readonly bulkRetireBusy = signal(false);
  /** How many people the last bulk retire retired; null while one runs or before any. */
  protected readonly bulkRetired = signal<number | null>(null);
  protected readonly bulkRetireError = signal<string | null>(null);
  /** The dates the bulk hold runs from (blank: the sheet's today) and to (blank: without end). */
  protected readonly bulkHoldFrom = signal('');
  protected readonly bulkHoldTo = signal('');
  protected readonly bulkHoldBusy = signal(false);
  /** How many people the last bulk hold held; null while one runs or before any. */
  protected readonly bulkHeld = signal<number | null>(null);
  protected readonly bulkHoldError = signal<string | null>(null);

  /** Download the person's row as CSV: one line per cell, with the value as the row shows it. */
  protected exportPerson(p: Person, event: Event): void {
    if (this.rowError()?.id === p.id) this.rowError.set(null);
    const row = (event.currentTarget as HTMLElement).closest('li');
    if (!row) return;
    const lines = ['cell,value'];
    for (const cell of PeopleSection.exportCells) {
      const value = row.querySelector(`[data-testid="${cell}"]`)?.textContent?.trim() ?? '';
      lines.push(`${cell},${PeopleSection.csvField(value)}`);
    }
    const blob = new Blob([lines.join('\n') + '\n'], { type: 'text/csv' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = `person-${p.id}.csv`;
    link.click();
    setTimeout(() => URL.revokeObjectURL(url));
  }

  private static readonly exportCells = [
    'person-name',
    'person-grade',
    'person-claimed',
    'person-due-total',
    'person-statement-count',
    'person-overdue-total',
    'person-hold',
    'person-retired',
    'person-aliases',
    'person-score',
  ];

  private static csvField(value: string): string {
    return /[",\r\n]/.test(value) ? `"${value.replace(/"/g, '""')}"` : value;
  }

  constructor() {
    // Re-read the people each time a sheet is loaded (or re-loaded).
    effect(() => {
      this.session.loads();
      untracked(() => {
        this.reset();
        this.bulkResult.set(null);
        this.bulkSettleResult.set(null);
        this.bulkReassignResult.set(null);
        this.bulkRedateResult.set(null);
        this.bulkVoidResult.set(null);
        this.selected.set(new Set());
        this.bulkGraded.set(null);
        this.bulkGradeError.set(null);
        this.bulkRetired.set(null);
        this.bulkRetireError.set(null);
        this.bulkHeld.set(null);
        this.bulkHoldError.set(null);
        this.quickError.set(null);
        this.quickAddedIds.set(new Set());
        this.pasteError.set(null);
        this.importError.set(null);
        this.importAdded.set(null);
        this.pasteAdded.set(null);
        this.generated.set(null);
        this.generateError.set(null);
        this.session.track(this.people.reload()).catch(() => this.error.set('The people could not be loaded.'));
      });
    });
  }

  /** Open the ticked claims in list order: the people as listed, each person's claims newest first. */
  protected async bulkOpen(): Promise<void> {
    if (this.bulkBusy()) return;
    this.bulkBusy.set(true);
    this.bulkResult.set(null);
    try {
      this.bulkResult.set(await this.claims.bulkOpen(this.people.list().map((p) => p.id)));
    } finally {
      this.bulkBusy.set(false);
    }
  }

  /** Settle the ticked claims in list order: the people as listed, each person's claims newest first. */
  protected async bulkSettle(): Promise<void> {
    if (this.bulkBusy()) return;
    this.bulkBusy.set(true);
    this.bulkSettleResult.set(null);
    try {
      this.bulkSettleResult.set(await this.claims.bulkSettle(this.people.list().map((p) => p.id)));
    } finally {
      this.bulkBusy.set(false);
    }
  }

  protected onBulkReassignTo(e: Event): void {
    const v = (e.target as HTMLSelectElement).value;
    this.bulkReassignTo.set(v === '' ? null : Number(v));
  }

  /** Move the ticked claims to the picked person in list order; each that cannot move is refused. */
  protected async bulkReassign(): Promise<void> {
    if (this.bulkBusy()) return;
    this.bulkBusy.set(true);
    this.bulkReassignResult.set(null);
    try {
      const to = this.bulkReassignTo();
      const order = this.people.list().map((p) => p.id);
      this.bulkReassignResult.set(
        to === null
          ? { reassigned: 0, refused: this.claims.selected().size }
          : await this.claims.bulkReassign(order, to),
      );
    } finally {
      this.bulkBusy.set(false);
    }
  }

  protected onBulkRedateDate(e: Event): void {
    this.bulkRedateDate.set((e.target as HTMLInputElement).value);
  }

  /** Re-date the ticked claims in list order, each as its row's re-date would; each the store refuses is counted. */
  protected async bulkRedate(): Promise<void> {
    if (this.bulkBusy()) return;
    this.bulkBusy.set(true);
    this.bulkRedateResult.set(null);
    try {
      const date = this.bulkRedateDate().trim();
      const order = this.people.list().map((p) => p.id);
      if (/^\d{4}-\d{2}-\d{2}$/.test(date)) {
        this.bulkRedateResult.set(await this.claims.bulkRedate(order, date));
      } else {
        const refused = this.claims.selected().size;
        this.claims.selected.set(new Set());
        this.bulkRedateResult.set({ redated: 0, refused });
      }
    } finally {
      this.bulkBusy.set(false);
    }
  }

  protected onBulkVoidReason(e: Event): void {
    this.bulkVoidReason.set((e.target as HTMLSelectElement).value);
  }

  /**
   * Void the ticked claims in list order, each as its row's void would. While the sheet has void
   * reasons one must be chosen; without it every ticked claim is refused.
   */
  protected async bulkVoid(): Promise<void> {
    if (this.bulkBusy()) return;
    this.bulkBusy.set(true);
    this.bulkVoidResult.set(null);
    try {
      const reasons = this.settings.voidReasons();
      const order = this.people.list().map((p) => p.id);
      if (reasons.length === 0) {
        this.bulkVoidResult.set(await this.claims.bulkVoid(order));
      } else if (reasons.includes(this.bulkVoidReason())) {
        this.bulkVoidResult.set(await this.claims.bulkVoid(order, this.bulkVoidReason()));
      } else {
        const refused = this.claims.selected().size;
        this.claims.selected.set(new Set());
        this.bulkVoidResult.set({ voided: 0, refused });
      }
    } finally {
      this.bulkBusy.set(false);
    }
  }

  protected onSelect(p: Person, e: Event): void {
    const checked = (e.target as HTMLInputElement).checked;
    this.selected.update((s) => {
      const next = new Set(s);
      if (checked) next.add(p.id);
      else next.delete(p.id);
      return next;
    });
    this.bulkGradeError.set(null);
    this.bulkRetireError.set(null);
    this.bulkHoldError.set(null);
  }

  protected onBulkHoldDate(which: 'from' | 'to', e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    (which === 'from' ? this.bulkHoldFrom : this.bulkHoldTo).set(value);
    this.bulkHoldError.set(null);
  }

  /** Hold the ticked people (those shown), in list order, as each row's hold would; shows how many were held. */
  protected async bulkHold(e: Event): Promise<void> {
    e.preventDefault();
    if (this.bulkHoldBusy()) return;
    this.bulkHoldBusy.set(true);
    this.bulkHeld.set(null);
    this.bulkHoldError.set(null);
    this.rowError.set(null); // the bulk hold is the next action on the selected rows
    try {
      const picked = this.selected();
      const ids = this.people.visible().filter((p) => picked.has(p.id)).map((p) => p.id);
      if (ids.length === 0) {
        this.bulkHoldError.set('Select at least one person to hold.');
        return;
      }
      this.bulkHeld.set(await this.people.bulkHold(ids, this.bulkHoldFrom(), this.bulkHoldTo()));
      this.selected.set(new Set());
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status >= 400 && err.status < 500 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.bulkHoldError.set(refusal ?? 'The selected people could not be held.');
    } finally {
      this.bulkHoldBusy.set(false);
    }
  }

  protected onBulkRetireFrom(e: Event): void {
    this.bulkRetireFrom.set((e.target as HTMLInputElement).value);
    this.bulkRetireError.set(null);
  }

  /** Retire the ticked people (those shown), in list order, from the date; shows how many were retired. */
  protected async bulkRetire(e: Event): Promise<void> {
    e.preventDefault();
    if (this.bulkRetireBusy()) return;
    this.bulkRetireBusy.set(true);
    this.bulkRetired.set(null);
    this.bulkRetireError.set(null);
    this.rowError.set(null); // the bulk retire is the next action on the selected rows
    try {
      const picked = this.selected();
      const ids = this.people.visible().filter((p) => picked.has(p.id)).map((p) => p.id);
      if (ids.length === 0) {
        this.bulkRetireError.set('Select at least one person to retire.');
        return;
      }
      this.bulkRetired.set(await this.people.bulkRetire(ids, this.bulkRetireFrom()));
      this.selected.set(new Set());
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status >= 400 && err.status < 500 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.bulkRetireError.set(refusal ?? 'The selected people could not be retired.');
    } finally {
      this.bulkRetireBusy.set(false);
    }
  }

  protected onBulkGrade(e: Event): void {
    this.bulkGradeValue.set((e.target as HTMLSelectElement).value as Grade);
    this.bulkGradeError.set(null);
  }

  protected onBulkGradeFrom(e: Event): void {
    this.bulkGradeFrom.set((e.target as HTMLInputElement).value);
    this.bulkGradeError.set(null);
  }

  /** Give the ticked people (those shown), in list order, the grade from the date; shows how many changed. */
  protected async bulkGrade(e: Event): Promise<void> {
    e.preventDefault();
    if (this.bulkGradeBusy()) return;
    this.bulkGradeBusy.set(true);
    this.bulkGraded.set(null);
    this.bulkGradeError.set(null);
    this.rowError.set(null); // the bulk grade is the next action on the selected rows
    try {
      const picked = this.selected();
      const ids = this.people.visible().filter((p) => picked.has(p.id)).map((p) => p.id);
      if (ids.length === 0) {
        this.bulkGradeError.set('Select at least one person to grade.');
        return;
      }
      this.bulkGraded.set(await this.people.bulkGrade(ids, this.bulkGradeValue(), this.bulkGradeFrom()));
      this.selected.set(new Set());
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status >= 400 && err.status < 500 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.bulkGradeError.set(refusal ?? 'The selected people could not be graded.');
    } finally {
      this.bulkGradeBusy.set(false);
    }
  }

  protected onName(e: Event): void {
    this.name.set((e.target as HTMLInputElement).value);
    this.error.set(null);
  }

  protected onGrade(e: Event): void {
    this.grade.set((e.target as HTMLSelectElement).value as Grade);
    this.error.set(null);
  }

  protected onGradeFrom(e: Event): void {
    this.gradeFrom.set((e.target as HTMLInputElement).value);
    this.error.set(null);
  }

  protected onTerms(e: Event): void {
    this.terms.set((e.target as HTMLInputElement).value);
    this.error.set(null);
  }

  protected onTermsFrom(e: Event): void {
    this.termsFrom.set((e.target as HTMLInputElement).value);
    this.error.set(null);
  }

  protected onTags(e: Event): void {
    this.tags.set((e.target as HTMLInputElement).value);
    this.error.set(null);
  }

  /** A person's tags as shown: sorted, comma and space separated. */
  protected personTags(p: Person): string {
    return p.tags ? p.tags.split(',').join(', ') : '';
  }

  protected onContact(e: Event): void {
    this.contact.set((e.target as HTMLInputElement).value);
    this.error.set(null);
  }

  /**
   * Download the people as CSV: a header, then one line per person in list order (retired people
   * included) with the grade in force today, the retired-from date or nothing, and the due-total as shown.
   */
  protected async exportCsv(): Promise<void> {
    await this.session.settled();
    const lines = [['name', 'grade', 'retired-from', 'due-total']];
    for (const p of this.people.list()) {
      lines.push([p.name, this.gradeNow(p), p.retiredFrom ?? '', this.claims.dueTotal(p.id, p.grades)]);
    }
    this.download(lines, `people-${this.session.sheet()?.id ?? 'sheet'}.csv`);
  }

  /**
   * Download the claims as CSV: a header, then one line per claim, people in list order (retired
   * people included) and each person's claims oldest first, with the figures as the rows show them.
   */
  protected async exportClaimsCsv(): Promise<void> {
    await this.session.settled();
    const lines = [['person', 'number', 'date', 'amount', 'due', 'status', 'period']];
    for (const p of this.people.list()) {
      const mine = [...(this.claims.byPerson().get(p.id) ?? [])].reverse();
      for (const c of mine) {
        lines.push([
          p.name,
          c.number ?? '',
          c.date,
          c.amount,
          this.claims.due(c, p.grades),
          c.status,
          this.periods.of(c.dueBy)?.name ?? '',
        ]);
      }
    }
    this.download(lines, `claims-${this.session.sheet()?.id ?? 'sheet'}.csv`);
  }

  /** Download rows as a CSV file, quoting a field holding a quote, comma or line end. */
  /** Download the person's statement: each claim their last statement bound, oldest first, with its bound figure. */
  protected async exportStatementCsv(p: Person): Promise<void> {
    await this.session.settled();
    const lines = [['number', 'date', 'amount', 'figure', 'status']];
    const mine = [...(this.claims.byPerson().get(p.id) ?? [])].reverse();
    for (const c of mine) {
      if (!c.stated || c.status === 'DELETED') continue;
      lines.push([c.number ?? '', c.date, c.amount, this.claims.due(c, p.grades), c.status]);
    }
    this.download(lines, `statement-${this.session.sheet()?.id ?? 'sheet'}-${p.id}.csv`);
  }

  private download(lines: string[][], name: string): void {
    const field = (v: string) => (/[",\r\n]/.test(v) ? `"${v.replace(/"/g, '""')}"` : v);
    const csv = lines.map((l) => l.map(field).join(',') + '\n').join('');
    const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }));
    const a = document.createElement('a');
    a.href = url;
    a.download = name;
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }

  protected onSortBy(e: Event): void {
    this.sortKey.set((e.target as HTMLSelectElement).value as SortKey);
  }

  private sortValue(p: Person, key: SortKey): string | number | null {
    switch (key) {
      case 'name':
        return p.name.toLowerCase();
      case 'grade':
        return this.gradeNow(p);
      case 'due-total':
        return this.claims.dueCents(p.id, p.grades);
      default:
        return 0;
    }
  }

  /** The grade in force on the sheet's today, as the row shows it. */
  protected gradeNow(p: Person): Grade {
    return (gradeOn(p.grades, this.session.figureToday() ?? '') ?? p.grade) as Grade;
  }

  /**
   * The person's timeline: one line per dated thing about them, by date; on one date their grade changes come
   * first, then their claims, then their holds, then their retirements, then their unretirements.
   */
  protected timeline(p: Person): string[] {
    const entries: { date: string; kind: number; text: string; seq: number }[] = [];
    const add = (date: string | null | undefined, kind: number, text: string) => {
      if (date) entries.push({ date, kind, text: `${date} ${text}`, seq: entries.length });
    };
    // the grades come the one from the start first, then by from-date: a change is a grade other than the last
    let was: string | null = null;
    for (const g of p.grades ?? []) {
      if (was !== null && g.grade !== was) add(g.from, 0, `grade ${g.grade}`);
      was = g.grade;
    }
    for (const c of this.claims.byPerson().get(p.id) ?? []) add(c.date, 1, `claim ${c.amount} ${c.status}`);
    for (const h of p.holds ?? []) add(h.from, 2, h.to ? `hold to ${h.to}` : 'hold');
    for (const r of p.retirements ?? []) add(r.from, 3, 'retired');
    add(p.retiredFrom, 3, 'retired');
    for (const r of p.retirements ?? []) add(r.to, 4, 'unretired');
    return entries
      .sort((a, b) =>
        a.date < b.date ? -1 : a.date > b.date ? 1
          : a.kind - b.kind || (a.kind === 1 ? (a.text < b.text ? -1 : a.text > b.text ? 1 : 0) : 0) || a.seq - b.seq)
      .map((e) => e.text);
  }

  /** The name as the screen shows it: "<name> (<grade in force on the sheet's today>)". */
  protected nameWithGrade(p: Person): string {
    return `${p.name} (${this.gradeNow(p)})`;
  }

  protected onQuickName(e: Event): void {
    this.quickName.set((e.target as HTMLInputElement).value);
    this.quickError.set(null);
  }

  protected onQuickAmount(e: Event): void {
    this.quickAmount.set((e.target as HTMLInputElement).value);
    this.quickError.set(null);
  }

  protected async quickAdd(e: Event): Promise<void> {
    e.preventDefault();
    if (this.quickBusy()) return; // a second submit before the first has answered
    this.quickError.set(null);
    const name = this.quickName();
    const amount = this.quickAmount();
    if (!name.trim()) {
      this.quickError.set('Type a name for the person.');
      return;
    }
    if (!amount.trim()) {
      this.quickError.set('Type an amount for the claim.');
      return;
    }
    this.quickBusy.set(true);
    try {
      const personId = await this.people.quickAdd(name, amount);
      if (personId !== null) this.quickAddedIds.update((ids) => new Set(ids).add(personId));
      this.quickName.set('');
      this.quickAmount.set('');
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.quickError.set(refusal ?? 'The claim could not be quick-added.');
    } finally {
      this.quickBusy.set(false);
    }
  }

  protected onImportText(e: Event): void {
    this.importText.set((e.target as HTMLTextAreaElement).value);
    this.importError.set(null);
  }

  protected async importPeople(e: Event): Promise<void> {
    e.preventDefault();
    if (this.importBusy()) return; // a second submit before the first has answered
    this.importError.set(null);
    this.importAdded.set(null);
    const text = this.importText();
    if (!text.trim()) {
      this.importError.set('Paste at least one line of name,grade,terms,contact.');
      return;
    }
    this.importBusy.set(true);
    try {
      this.importAdded.set(await this.people.importPeople(text));
      this.importText.set('');
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.importError.set(refusal ?? 'The people could not be imported.');
    } finally {
      this.importBusy.set(false);
    }
  }

  /** Make a DRAFT claim for every plan date due that has none yet. */
  protected async generatePlans(): Promise<void> {
    if (this.generateBusy()) return;
    this.generateError.set(null);
    this.generated.set(null);
    this.generateBusy.set(true);
    try {
      this.generated.set(await this.plans.generate());
    } catch (err: unknown) {
      const refusal = err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error ? err.error : null;
      this.generateError.set(refusal ?? 'The plans could not be generated.');
    } finally {
      this.generateBusy.set(false);
    }
  }

  protected onPasteText(e: Event): void {
    this.pasteText.set((e.target as HTMLTextAreaElement).value);
    this.pasteError.set(null);
  }

  protected async paste(e: Event): Promise<void> {
    e.preventDefault();
    if (this.pasteBusy()) return; // a second submit before the first has answered
    this.pasteError.set(null);
    this.pasteAdded.set(null);
    const text = this.pasteText();
    if (!text.trim()) {
      this.pasteError.set('Paste at least one line of name,amount,date,note.');
      return;
    }
    this.pasteBusy.set(true);
    try {
      this.pasteAdded.set(await this.people.pasteClaims(text));
      this.pasteText.set('');
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.pasteError.set(refusal ?? 'The claims could not be pasted.');
    } finally {
      this.pasteBusy.set(false);
    }
  }

  protected async statement(p: Person): Promise<void> {
    if (this.stating.has(p.id)) return; // a second press before the first has answered
    this.stating.add(p.id);
    this.rowError.set(null);
    this.patronError.set(null);
    const asOf = this.statementDates()[p.id] ?? '';
    this.statementDates.update((d) => ({ ...d, [p.id]: '' }));
    try {
      await this.people.statement(p.id, asOf);
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.rowError.set({ id: p.id, message: refusal ?? 'The statement could not be taken.' });
    } finally {
      this.stating.delete(p.id);
    }
  }

  protected async unstate(p: Person): Promise<void> {
    if (this.stating.has(p.id)) return; // a press before a statement change of the person has answered
    this.stating.add(p.id);
    this.rowError.set(null);
    this.patronError.set(null);
    try {
      await this.people.unstate(p.id);
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.rowError.set({ id: p.id, message: refusal ?? 'The statement could not be cancelled.' });
    } finally {
      this.stating.delete(p.id);
    }
  }

    protected onShowRetired(e: Event): void {
    this.people.showRetired.set((e.target as HTMLInputElement).checked);
  }

  protected onStatementDate(p: Person, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.statementDates.update((d) => ({ ...d, [p.id]: value }));
    if (this.rowError()?.id === p.id) this.rowError.set(null);
    if (this.patronError()?.id === p.id) this.patronError.set(null);
  }

  protected onRetireDate(p: Person, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.retireDates.update((d) => ({ ...d, [p.id]: value }));
    if (this.rowError()?.id === p.id) this.rowError.set(null);
    if (this.patronError()?.id === p.id) this.patronError.set(null);
  }

  /** The people whose move has been sent and not yet answered. */
  private readonly moving = new Set<number>();

  protected async move(p: Person, direction: 'up' | 'down'): Promise<void> {
    if (this.moving.has(p.id)) return; // a second press before the first has answered
    this.moving.add(p.id);
    this.rowError.set(null);
    this.patronError.set(null);
    try {
      await this.people.move(p.id, direction);
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.rowError.set({ id: p.id, message: refusal ?? 'The person could not be moved.' });
    } finally {
      this.moving.delete(p.id);
    }
  }

  protected onInlineGrade(p: Person, e: Event): void {
    const value = (e.target as HTMLSelectElement).value as Grade;
    this.inlineGrades.update((d) => ({ ...d, [p.id]: value }));
    if (this.rowError()?.id === p.id) this.rowError.set(null);
    if (this.patronError()?.id === p.id) this.patronError.set(null);
  }

  /** Save the grade chosen on the row from the sheet's today, as the person form's save would. */
  protected async saveInlineGrade(p: Person): Promise<void> {
    if (this.inlineGrading.has(p.id)) return; // a second press before the first has answered
    this.inlineGrading.add(p.id);
    this.rowError.set(null);
    this.patronError.set(null);
    try {
      await this.people.inlineGrade(p.id, this.inlineGrades()[p.id] ?? (this.gradeNow(p) as Grade));
      this.inlineGrades.update((d) => {
        const { [p.id]: _, ...rest } = d;
        return rest;
      });
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.rowError.set({ id: p.id, message: refusal ?? 'The grade could not be saved.' });
    } finally {
      this.inlineGrading.delete(p.id);
    }
  }

  protected async retire(p: Person): Promise<void> {
    if (this.retiring.has(p.id)) return; // a second press before the first has answered
    this.retiring.add(p.id);
    this.rowError.set(null);
    this.patronError.set(null);
    try {
      await this.people.retire(p.id, this.retireDates()[p.id] ?? '');
      this.retireDates.update((d) => ({ ...d, [p.id]: '' }));
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.rowError.set({ id: p.id, message: refusal ?? 'The person could not be retired.' });
    } finally {
      this.retiring.delete(p.id);
    }
  }

  protected async unretire(p: Person): Promise<void> {
    if (this.retiring.has(p.id)) return; // a second press before the first has answered
    this.retiring.add(p.id);
    this.rowError.set(null);
    this.patronError.set(null);
    try {
      await this.people.unretire(p.id);
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.rowError.set({ id: p.id, message: refusal ?? 'The person could not be unretired.' });
    } finally {
      this.retiring.delete(p.id);
    }
  }

  protected onHoldDate(p: Person, which: 'from' | 'to', e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.holdDates.update((d) => ({ ...d, [p.id]: { ...(d[p.id] ?? { from: '', to: '' }), [which]: value } }));
    if (this.rowError()?.id === p.id) this.rowError.set(null);
    if (this.patronError()?.id === p.id) this.patronError.set(null);
  }

  protected async hold(p: Person): Promise<void> {
    if (this.holding.has(p.id)) return; // a second press before the first has answered
    this.holding.add(p.id);
    this.rowError.set(null);
    this.patronError.set(null);
    try {
      const dates = this.holdDates()[p.id] ?? { from: '', to: '' };
      await this.people.hold(p.id, dates.from, dates.to);
      this.holdDates.update((d) => ({ ...d, [p.id]: { from: '', to: '' } }));
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.rowError.set({ id: p.id, message: refusal ?? 'The hold could not be changed.' });
    } finally {
      this.holding.delete(p.id);
    }
  }

  protected onFlagEntry(p: Person, which: 'reason' | 'until', e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.flagEntries.update((d) => ({ ...d, [p.id]: { ...(d[p.id] ?? { reason: '', until: '' }), [which]: value } }));
    if (this.rowError()?.id === p.id) this.rowError.set(null);
    if (this.patronError()?.id === p.id) this.patronError.set(null);
  }

  protected async flag(p: Person): Promise<void> {
    if (this.flagging.has(p.id)) return; // a second press before the first has answered
    this.flagging.add(p.id);
    this.rowError.set(null);
    this.patronError.set(null);
    try {
      const entry = this.flagEntries()[p.id] ?? { reason: '', until: '' };
      await this.people.flag(p.id, entry.reason, entry.until);
      this.flagEntries.update((d) => ({ ...d, [p.id]: { reason: '', until: '' } }));
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.rowError.set({ id: p.id, message: refusal ?? 'The person could not be flagged.' });
    } finally {
      this.flagging.delete(p.id);
    }
  }

  protected onApproverEntry(p: Person, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.approverEntries.update((d) => ({ ...d, [p.id]: value }));
    if (this.rowError()?.id === p.id) this.rowError.set(null);
    if (this.patronError()?.id === p.id) this.patronError.set(null);
  }

  protected async saveApprover(p: Person): Promise<void> {
    if (this.approving.has(p.id)) return; // a second press before the first has answered
    this.approving.add(p.id);
    this.rowError.set(null);
    this.patronError.set(null);
    try {
      await this.people.setApprover(p.id, this.approverEntries()[p.id] ?? '');
      this.approverEntries.update((d) => ({ ...d, [p.id]: '' }));
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.rowError.set({ id: p.id, message: refusal ?? 'The approver could not be set.' });
    } finally {
      this.approving.delete(p.id);
    }
  }

  protected async watch(p: Person): Promise<void> {
    if (this.watching.has(p.id)) return; // a second press before the first has answered
    this.watching.add(p.id);
    this.rowError.set(null);
    this.patronError.set(null);
    try {
      await this.people.watch(p.id, !this.people.watched().has(p.id));
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.rowError.set({ id: p.id, message: refusal ?? 'The watch could not be changed.' });
    } finally {
      this.watching.delete(p.id);
    }
  }

  protected onAliasInput(p: Person, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.aliasInputs.update((d) => ({ ...d, [p.id]: value }));
    if (this.rowError()?.id === p.id) this.rowError.set(null);
    if (this.patronError()?.id === p.id) this.patronError.set(null);
  }

  protected async addAlias(p: Person): Promise<void> {
    if (this.aliasing.has(p.id)) return; // a second press before the first has answered
    this.rowError.set(null);
    this.patronError.set(null);
    const alias = (this.aliasInputs()[p.id] ?? '').trim();
    if (!alias) {
      this.rowError.set({ id: p.id, message: 'Type an alias.' });
      return;
    }
    this.aliasing.add(p.id);
    try {
      await this.people.addAlias(p.id, alias);
      this.aliasInputs.update((d) => ({ ...d, [p.id]: '' }));
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.rowError.set({ id: p.id, message: refusal ?? 'The alias could not be added.' });
    } finally {
      this.aliasing.delete(p.id);
    }
  }

  protected patronNames(id: number): string {
    return (this.people.patrons().get(id) ?? []).map((o) => `${this.nameWithGrade(o.person)} ${formatCents(o.share)}`).join(', ');
  }

  protected onPatronPick(p: Person, e: Event): void {
    const value = (e.target as HTMLSelectElement).value;
    this.patronPicks.update((d) => ({ ...d, [p.id]: value }));
    if (this.patronError()?.id === p.id) this.patronError.set(null);
    if (this.rowError()?.id === p.id) this.rowError.set(null);
  }

  protected async addPatron(p: Person): Promise<void> {
    if (this.patroning.has(p.id)) return; // a second press before the first has answered
    this.rowError.set(null);
    this.patronError.set(null);
    const pick = this.patronPicks()[p.id] ?? '';
    if (!pick) {
      this.patronError.set({ id: p.id, message: 'Pick a person to name as patron.' });
      return;
    }
    const patronId = Number(pick);
    if (patronId === p.id) {
      this.patronError.set({ id: p.id, message: 'A person cannot be their own patron.' });
      return;
    }
    this.patroning.add(p.id);
    try {
      await this.people.addPatron(p.id, patronId);
      this.patronPicks.update((d) => ({ ...d, [p.id]: '' }));
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.patronError.set({ id: p.id, message: refusal ?? 'The patron could not be added.' });
    } finally {
      this.patroning.delete(p.id);
    }
  }

  protected onMergePick(p: Person, e: Event): void {
    const value = (e.target as HTMLSelectElement).value;
    this.mergePicks.update((d) => ({ ...d, [p.id]: value }));
    if (this.rowError()?.id === p.id) this.rowError.set(null);
    if (this.patronError()?.id === p.id) this.patronError.set(null);
  }

  protected async merge(p: Person): Promise<void> {
    if (this.merging.has(p.id)) return; // a second press before the first has answered
    this.rowError.set(null);
    this.patronError.set(null);
    const pick = this.mergePicks()[p.id] ?? '';
    if (!pick) {
      this.rowError.set({ id: p.id, message: 'Pick a person to merge into.' });
      return;
    }
    this.merging.add(p.id);
    try {
      await this.people.merge(p.id, Number(pick));
      this.mergePicks.update((d) => ({ ...d, [p.id]: '' }));
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.rowError.set({ id: p.id, message: refusal ?? 'The person could not be merged.' });
    } finally {
      this.merging.delete(p.id);
    }
  }

  protected async mergeUndo(p: Person): Promise<void> {
    if (this.merging.has(p.id)) return; // a second press before the first has answered
    this.rowError.set(null);
    this.patronError.set(null);
    this.merging.add(p.id);
    try {
      await this.people.mergeUndo(p.id);
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.rowError.set({ id: p.id, message: refusal ?? 'The merge could not be undone.' });
    } finally {
      this.merging.delete(p.id);
    }
  }

  protected onTransferInput(p: Person, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.transferTargets.update((d) => ({ ...d, [p.id]: value }));
    if (this.rowError()?.id === p.id) this.rowError.set(null);
    if (this.patronError()?.id === p.id) this.patronError.set(null);
  }

  protected async transfer(p: Person): Promise<void> {
    if (this.transferring.has(p.id)) return; // a second press before the first has answered
    this.rowError.set(null);
    this.patronError.set(null);
    const to = (this.transferTargets()[p.id] ?? '').trim();
    if (!to) {
      this.rowError.set({ id: p.id, message: 'Enter the id of the sheet to transfer to.' });
      return;
    }
    this.transferring.add(p.id);
    try {
      await this.people.transfer(p.id, to);
      this.transferTargets.update((d) => ({ ...d, [p.id]: '' }));
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.rowError.set({ id: p.id, message: refusal ?? 'The person could not be transferred.' });
    } finally {
      this.transferring.delete(p.id);
    }
  }

  protected async transferUndo(p: Person): Promise<void> {
    if (this.transferring.has(p.id)) return; // a second press before the first has answered
    this.rowError.set(null);
    this.patronError.set(null);
    this.transferring.add(p.id);
    try {
      await this.people.transferUndo(p.id);
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.rowError.set({ id: p.id, message: refusal ?? 'The transfer could not be undone.' });
    } finally {
      this.transferring.delete(p.id);
    }
  }

  protected open(p: Person): void {
    this.rowError.set(null);
    this.patronError.set(null);
    this.editingId.set(p.id);
    this.editingVersion.set(p.version);
    this.name.set(p.name);
    this.grade.set(this.gradeNow(p));
    this.gradeFrom.set('');
    this.termsFrom.set('');
    this.terms.set(p.terms === null || p.terms === undefined ? '' : String(p.terms));
    this.contact.set(p.contact ?? '');
    this.tags.set(p.tags ? p.tags.split(',').join(', ') : '');
    this.error.set(null);
  }

  protected cancel(): void {
    this.reset();
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return; // a second submit before the first has answered
    this.error.set(null);
    const name = this.name();
    const grade = this.grade();
    const gradeFrom = this.gradeFrom();
    const terms = this.terms().trim();
    const termsFrom = this.termsFrom().trim();
    const contact = this.contact().trim();
    const tags = this.tags().trim();
    if (!name.trim()) {
      this.error.set('Type a name for the person.');
      return;
    }
    if (!this.grades().includes(grade)) {
      this.error.set('Pick one of the sheet\'s grades.');
      return;
    }
    const id = this.editingId();
    if (terms && !/^\d{1,4}$/.test(terms)) {
      this.refuse(id, 'The terms must be a whole number of days from 0 to 9999, or blank for none.');
      return;
    }
    this.busy.set(true);
    try {
      if (id === null) await this.people.add(name, grade, terms, contact, tags);
      else await this.people.edit(id, name, grade, gradeFrom, terms, contact, this.editingVersion(), tags, termsFrom);
      this.reset();
    } catch (err: unknown) {
      if (err instanceof PersonConflict) {
        // show what is stored now; the editor stays open on that version
        this.editingVersion.set(err.current.version);
        this.name.set(err.current.name);
        this.grade.set(this.gradeNow(err.current));
        this.terms.set(err.current.terms === null || err.current.terms === undefined ? '' : String(err.current.terms));
        this.contact.set(err.current.contact ?? '');
        this.tags.set(err.current.tags ? err.current.tags.split(',').join(', ') : '');
        this.error.set(err.message);
        return;
      }
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.refuse(id, refusal ?? (id === null ? 'The person could not be added.' : 'The person could not be saved.'));
    } finally {
      this.busy.set(false);
    }
  }

  /** Show a refusal of the form; a refused edit closes the editor (nothing was saved), so the form adds again. */
  private refuse(editingId: number | null, message: string): void {
    if (editingId !== null) this.reset();
    this.error.set(message);
  }

  private reset(): void {
    this.rowError.set(null);
    this.patronError.set(null);
    this.retireDates.set({});
    this.statementDates.set({});
    this.holdDates.set({});
    this.flagEntries.set({});
    this.approverEntries.set({});
    this.patronPicks.set({});
    this.aliasInputs.set({});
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
}

type SortKey = 'added' | 'name' | 'grade' | 'due-total';

/** Ascending; null (n/a) sorts last. */
function compareKeys(a: string | number | null, b: string | number | null): number {
  if (a === b) return 0;
  if (a === null) return 1;
  if (b === null) return -1;
  return a < b ? -1 : 1;
}
