import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { BASE_GRADES, Grade, PersonDto, SheetStore } from '../../core/sheet-store';
import { downloadCsv } from '../../core/csv';
import { Claims } from '../claims/claims';
import { QuickAdd } from './quick-add';
import { BulkGrade } from './bulk-grade';
import { BulkHold } from './bulk-hold';
import { BulkRetire } from './bulk-retire';
import { ImportPeople } from './import-people';
import { PersonPlans } from '../plans/person-plans';
import { ColumnPrefs, PERSON_COLUMNS, PersonColumn } from '../../core/column-prefs';
import { Session } from '../../core/session';

// The sheet's people: a form that adds a person, or edits one whose editor is open, and the list
// of everyone in list order (each row moves up or down).
@Component({
  selector: 'app-people',
  imports: [Claims, QuickAdd, BulkGrade, BulkHold, BulkRetire, ImportPeople, PersonPlans],
  template: `
    <section aria-label="People">
      <h2>People</h2>
      <p>Claimed total: <strong data-testid="rollup-claimed-total">{{ claimedTotal() }}</strong></p>
      <p>Due total: <strong data-testid="rollup-due-total">{{ dueTotal() }}</strong></p>
      <p>
        Overdue: <strong data-testid="rollup-overdue-count">{{ overdueCount() }}</strong>
        totalling <strong data-testid="rollup-overdue-total">{{ overdueTotal() }}</strong>
      </p>
      <p>
        Settled total: <strong data-testid="rollup-settled-total">{{ settledTotal() }}</strong>
        — open total: <strong data-testid="rollup-open-total">{{ openTotal() }}</strong>
      </p>
      <p>Cut total: <strong data-testid="rollup-cut-total">{{ cutTotal() }}</strong></p>
      <p>
        Due by age: 0–30 days <strong data-testid="rollup-aged-0-30">{{ aged0to30() }}</strong>,
        31–60 days <strong data-testid="rollup-aged-31-60">{{ aged31to60() }}</strong>,
        61+ days <strong data-testid="rollup-aged-61">{{ aged61() }}</strong>
      </p>
      @if (tagTotals().length > 0) {
        <ul aria-label="Due total per tag">
          @for (t of tagTotals(); track t.tag) {
            <li>
              Tag {{ t.tag }}: <strong [attr.data-testid]="'tag-' + t.tag + '-due-total'">{{ t.due }}</strong>
            </li>
          }
        </ul>
      }
      @if (monthTotals().length > 0) {
        <ul aria-label="Due total per month">
          @for (m of monthTotals(); track m.month) {
            <li>
              Month {{ m.month }}: <strong [attr.data-testid]="'month-' + m.month + '-due-total'">{{ m.due }}</strong>
            </li>
          }
        </ul>
      }
      <form (submit)="submit($event)" [attr.aria-label]="editingId() === null ? 'Add person' : 'Edit person'">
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
        <label for="person-form-grade-from">Grade from (blank: today)</label>
        <input
          id="person-form-grade-from"
          type="date"
          data-testid="person-form-grade-from"
          [value]="gradeFrom()"
          (input)="onGradeFrom($event)"
        />
        <label for="person-form-terms">Own terms in days (blank: none)</label>
        <input
          id="person-form-terms"
          type="text"
          inputmode="numeric"
          data-testid="person-form-terms"
          [value]="terms()"
          (input)="onTerms($event)"
        />
        <label for="person-form-terms-from">Terms from (blank: always)</label>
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
          type="text"
          data-testid="person-form-contact"
          [value]="contact()"
          (input)="onContact($event)"
        />
        <label for="person-form-tags">Tags, comma separated (blank: none)</label>
        <input
          id="person-form-tags"
          type="text"
          data-testid="person-form-tags"
          [value]="tags()"
          (input)="onTags($event)"
        />
        <button type="submit" data-testid="person-form-submit">
          {{ editingId() === null ? 'Add person' : 'Save person' }}
        </button>
        @if (editingId() !== null) {
          <button type="button" data-testid="person-form-cancel" (click)="reset()">Cancel</button>
        }
        @if (error()) {
          <p role="alert" data-testid="person-form-error">{{ error() }}</p>
        }
      </form>
      <app-quick-add />
      <app-import-people />
      <button type="button" data-testid="export-people" (click)="exportCsv()">Export people (CSV)</button>
      <button type="button" data-testid="export-claims" (click)="exportClaims()">Export claims (CSV)</button>
      <button type="button" data-testid="export-periods" (click)="exportPeriods()">Export period figures (CSV)</button>
      <button type="button" data-testid="export-tree" (click)="exportTree()">Export tree people (CSV)</button>
      <label>
        <input
          type="checkbox"
          data-testid="show-retired"
          [checked]="showRetired()"
          (change)="onShowRetired($event)"
        />
        Show retired
      </label>
      <label>
        Sort by
        <select data-testid="sort-by" [value]="sortKey()" (change)="onSortBy($event)">
          <option value="added">Added</option>
          <option value="name">Name</option>
          <option value="grade">Grade</option>
          <option value="due-total">Due total</option>
        </select>
      </label>
      <fieldset aria-label="Columns shown">
        <legend>Columns shown</legend>
        @for (c of columns; track c) {
          <label>
            <input
              type="checkbox"
              [attr.data-testid]="'column-' + c"
              [checked]="col(c)"
              (change)="onColumn(c, $event)"
            />
            {{ c }}
          </label>
        }
      </fieldset>
      <app-bulk-grade />
      <app-bulk-retire />
      <app-bulk-hold />
      @if (people().length === 0) {
        <p data-testid="people-empty">No people yet.</p>
      } @else {
        <ul data-testid="people-list">
          @for (p of shownPeople(); track p.id) {
            <li [attr.data-testid]="'person-row-' + p.id">
              <input
                type="checkbox"
                data-testid="person-select"
                [attr.aria-label]="'Select ' + p.name"
                [checked]="isSelected(p)"
                (change)="onSelect(p, $event)"
              />
              <span data-testid="person-name">{{ p.name }} ({{ p.grade }})</span>
              — grade <span data-testid="person-grade">{{ p.grade }}</span>
              — open claims <span data-testid="person-claims-OPEN-count">{{ claimCount(p, 'OPEN') }}</span>,
              settled claims <span data-testid="person-claims-SETTLED-count">{{ claimCount(p, 'SETTLED') }}</span>
              @if (col('terms')) {— own terms <span data-testid="person-terms">{{ p.terms }}</span>}
              <label [for]="'person-inline-grade-' + p.id">Grade from today</label>
              <select
                [id]="'person-inline-grade-' + p.id"
                data-testid="person-inline-grade"
                (change)="onInlineGrade(p.id, $event)"
              >
                @for (g of grades(); track g) {
                  <option [value]="g" [selected]="g === (inlineGrades()[p.id] ?? p.grade)">{{ g }}</option>
                }
              </select>
              <button
                type="button"
                data-testid="person-inline-grade-save"
                [attr.aria-label]="'Save grade of ' + p.name"
                (click)="saveInlineGrade(p)"
              >
                Save grade
              </button>
              @if (col('contact')) {— contact <span data-testid="person-contact">{{ p.contact }}</span>}
              — tags <span data-testid="person-tags">{{ p.tags }}</span>
              — from sheet <span data-testid="person-origin">{{ p.origin }}</span>
              <button
                type="button"
                [attr.data-testid]="'person-edit-' + p.id"
                [attr.aria-label]="'Edit ' + p.name"
                (click)="openEditor(p)"
              >
                Edit
              </button>
              @if (col('claimed')) {— claimed <span data-testid="person-claimed">{{ p.claimed }}</span>}
              @if (col('due-total')) {— due <span data-testid="person-due-total">{{ p.dueTotal }}</span>}
              — settled <span data-testid="person-settled-total">{{ p.settledTotal }}</span>
              — score <span data-testid="person-score">{{ scoreOf(p.scoreSettledTotal, p.overdueCount) }}</span>
              <span data-testid="person-band">{{ bandOf(scoreOf(p.scoreSettledTotal, p.overdueCount)) }}</span>
              — open <span data-testid="person-open-total">{{ p.openTotal }}</span>
              — cut <span data-testid="person-cut-total">{{ cutOf(p.id) }}</span>
              @if (col('excess')) {— excess over cap <span data-testid="person-excess">{{ p.excess }}</span>}
              @for (t of p.periodTotals; track t.period) {
                — {{ t.period }} due
                <span [attr.data-testid]="'person-period-' + t.period + '-due-total'">{{ t.dueTotal }}</span>
                — {{ t.period }} carried
                <span [attr.data-testid]="'person-period-' + t.period + '-carried'">{{ t.carried }}</span>
              }
              @if (col('statement-count')) {— statements <span data-testid="person-statement-count">{{ p.statementCount }}</span>}
              @if (col('stated-total')) {@if (p.statementCount > 0) {— last }<span data-testid="person-stated-total">{{ p.statedTotal }}</span>}
              @if (col('statement-date')) {@if (p.statementCount > 0) {on }<span data-testid="person-statement-date">{{ p.statementDate }}</span>}
              <label [for]="'person-statement-asof-' + p.id">Statement as of</label>
              <input
                type="text"
                placeholder="yyyy-mm-dd"
                [id]="'person-statement-asof-' + p.id"
                data-testid="person-statement-asof"
                [value]="statementAsOfs()[p.id] ?? ''"
                (input)="onStatementAsOf(p.id, $event)"
              />
              <button
                type="button"
                data-testid="person-statement"
                [attr.aria-label]="'Take statement of ' + p.name"
                (click)="takeStatement(p)"
              >
                Statement
              </button>
              <button
                type="button"
                data-testid="person-unstate"
                [attr.aria-label]="'Cancel last statement of ' + p.name"
                (click)="cancelStatement(p)"
              >
                Cancel statement
              </button>
              <button
                type="button"
                data-testid="person-export-statement"
                [attr.aria-label]="'Download statement of ' + p.name + ' as CSV'"
                (click)="exportStatement(p)"
              >
                Export statement
              </button>
              <button
                type="button"
                data-testid="person-export"
                [attr.aria-label]="'Download row of ' + p.name + ' as CSV'"
                (click)="exportPerson(p)"
              >
                Export row
              </button>
              @if (col('retired')) {— retired <span data-testid="person-retired">{{ p.retired }}</span>}
              @if (p.retired === 'yes') {from }<span data-testid="person-retired-from">{{ p.retiredFrom }}</span>
              <label [for]="'person-retire-date-' + p.id">Retire from</label>
              <input
                type="text"
                placeholder="yyyy-mm-dd"
                [id]="'person-retire-date-' + p.id"
                data-testid="person-retire-date"
                [value]="retireDates()[p.id] ?? ''"
                (input)="onRetireDate(p.id, $event)"
              />
              <button
                type="button"
                data-testid="person-retire"
                [attr.aria-label]="'Retire ' + p.name"
                (click)="retire(p)"
              >
                Retire
              </button>
              <button
                type="button"
                data-testid="person-unretire"
                [attr.aria-label]="'Unretire ' + p.name"
                (click)="unretire(p)"
              >
                Unretire
              </button>
              @if (p.retirements.length > 0) {
                <ul class="past-retirements" [attr.aria-label]="'Past retirements of ' + p.name">
                  @for (line of p.retirements; track $index) {
                    <li data-testid="person-retirement-line">{{ line }}</li>
                  }
                </ul>
              }
              @if (p.timeline.length > 0) {
                <ul class="timeline" [attr.aria-label]="'Timeline of ' + p.name">
                  @for (line of p.timeline; track $index) {
                    <li data-testid="person-timeline-line">{{ line }}</li>
                  }
                </ul>
              }
              @if (p.statementLines.length > 0) {
                <ul class="statement-lines" [attr.aria-label]="'Statements of ' + p.name">
                  @for (line of p.statementLines; track $index) {
                    <li data-testid="person-statement-line-line">{{ line }}</li>
                  }
                </ul>
              }
              @if (p.snapshots.length > 0) {
                <ul class="snapshots" [attr.aria-label]="'Snapshots of ' + p.name">
                  @for (line of p.snapshots; track $index) {
                    <li data-testid="person-snapshot-line">{{ line }}</li>
                  }
                </ul>
              }
              <button
                type="button"
                data-testid="person-move-up"
                [attr.aria-label]="'Move ' + p.name + ' up the list'"
                (click)="move(p, 'up')"
              >
                Up
              </button>
              <button
                type="button"
                data-testid="person-move-down"
                [attr.aria-label]="'Move ' + p.name + ' down the list'"
                (click)="move(p, 'down')"
              >
                Down
              </button>
              @if (col('overdue-count')) {— overdue <span data-testid="person-overdue-count">{{ p.overdueCount }}</span>}
              @if (col('overdue-total')) {totalling <span data-testid="person-overdue-total">{{ p.overdueTotal }}</span>}
              — active <span data-testid="person-active">{{ p.active }}</span>
              — due by age: 0–30 days <span data-testid="person-aged-0-30">{{ p.aged0to30 }}</span>,
              31–60 days <span data-testid="person-aged-31-60">{{ p.aged31to60 }}</span>,
              61+ days <span data-testid="person-aged-61">{{ p.aged61 }}</span>
              @if (col('hold')) {— on hold <span data-testid="person-hold">{{ p.hold }}</span>}
              @if (p.holds.length > 0) {
                <ul [attr.aria-label]="'Holds of ' + p.name">
                  @for (h of p.holds; track $index) {
                    <li data-testid="person-hold-line">
                      from <span data-testid="person-hold-line-from">{{ h.from || 'the start' }}</span>
                      to <span data-testid="person-hold-line-to">{{ h.to || 'open-ended' }}</span>
                    </li>
                  }
                </ul>
              }
              <label [for]="'person-hold-from-' + p.id">Hold from</label>
              <input
                type="text"
                placeholder="yyyy-mm-dd"
                [id]="'person-hold-from-' + p.id"
                data-testid="person-hold-from"
                [value]="holdFroms()[p.id] ?? ''"
                (input)="onHoldFrom(p.id, $event)"
              />
              <label [for]="'person-hold-to-' + p.id">Hold to (optional)</label>
              <input
                type="text"
                placeholder="yyyy-mm-dd"
                [id]="'person-hold-to-' + p.id"
                data-testid="person-hold-to"
                [value]="holdTos()[p.id] ?? ''"
                (input)="onHoldTo(p.id, $event)"
              />
              <button
                type="button"
                data-testid="person-hold-toggle"
                [attr.aria-label]="'Hold ' + p.name"
                (click)="addHold(p)"
              >
                Hold
              </button>
              — flagged <span data-testid="person-flag-shown">{{ p.flag }}</span>
              <label [for]="'person-flag-reason-' + p.id">Flag reason</label>
              <input
                type="text"
                [id]="'person-flag-reason-' + p.id"
                data-testid="person-flag-reason"
                [value]="flagReasons()[p.id] ?? ''"
                (input)="onFlagReason(p.id, $event)"
              />
              <label [for]="'person-flag-until-' + p.id">Flag until</label>
              <input
                type="text"
                placeholder="yyyy-mm-dd"
                [id]="'person-flag-until-' + p.id"
                data-testid="person-flag-until"
                [value]="flagUntils()[p.id] ?? ''"
                (input)="onFlagUntil(p.id, $event)"
              />
              <button
                type="button"
                data-testid="person-flag"
                [attr.aria-label]="'Flag ' + p.name"
                (click)="addFlag(p)"
              >
                Flag
              </button>
              — approver <span data-testid="person-approver">{{ p.approver }}</span>
              <label [for]="'person-approver-input-' + p.id">Approver</label>
              <input
                type="text"
                [id]="'person-approver-input-' + p.id"
                data-testid="person-approver-input"
                [value]="approvers()[p.id] ?? ''"
                (input)="onApprover(p.id, $event)"
              />
              <button
                type="button"
                data-testid="person-approver-save"
                [attr.aria-label]="'Set approver of ' + p.name"
                (click)="saveApprover(p)"
              >
                Set approver
              </button>
              — watched <span data-testid="person-watched">{{ isWatched(p) ? 'yes' : 'no' }}</span>
              <button
                type="button"
                data-testid="person-watch"
                [attr.aria-pressed]="isWatched(p)"
                [attr.aria-label]="(isWatched(p) ? 'Stop watching ' : 'Watch ') + p.name"
                (click)="toggleWatch(p)"
              >
                {{ isWatched(p) ? 'Unwatch' : 'Watch' }}
              </button>
              @if (col('patrons')) {— patrons <span data-testid="person-patrons">{{ p.patrons }}</span>}
              @if (col('backing')) {backing <span data-testid="person-backing">{{ p.backing }}</span>}
              <label [for]="'person-patron-select-' + p.id">Add patron</label>
              <select
                [id]="'person-patron-select-' + p.id"
                data-testid="person-patron-select"
                (change)="onPatron(p.id, $event)"
              >
                <option value="" [selected]="!patronChoices()[p.id]">Choose…</option>
                @for (o of patronOptions(p); track o.id) {
                  <option [value]="o.id" [selected]="patronChoices()[p.id] === '' + o.id">{{ o.name }}</option>
                }
              </select>
              <button
                type="button"
                data-testid="person-patron-add"
                [attr.aria-label]="'Add patron of ' + p.name"
                (click)="addPatron(p)"
              >
                Add patron
              </button>
              @if (col('aliases')) {— aliases <span data-testid="person-aliases">{{ p.aliases }}</span>}
              — clashing <span data-testid="person-clashing">{{ isClashing(p) ? 'yes' : 'no' }}</span>
              <label [for]="'person-alias-input-' + p.id">Add alias</label>
              <input
                [id]="'person-alias-input-' + p.id"
                data-testid="person-alias-input"
                [value]="aliasInputs()[p.id] ?? ''"
                (input)="onAlias(p.id, $event)"
              />
              <button
                type="button"
                data-testid="person-alias-add"
                [attr.aria-label]="'Add alias of ' + p.name"
                (click)="addAlias(p)"
              >
                Add alias
              </button>
              — <label [for]="'person-merge-into-' + p.id">Merge into</label>
              <select
                [id]="'person-merge-into-' + p.id"
                data-testid="person-merge-into"
                (change)="onMergeInto(p.id, $event)"
              >
                <option value="" [selected]="!mergeChoices()[p.id]">Choose…</option>
                @for (o of mergeOptions(); track o.id) {
                  <option [value]="o.id" [selected]="mergeChoices()[p.id] === '' + o.id">{{ o.name }}</option>
                }
              </select>
              <button
                type="button"
                data-testid="person-merge"
                [attr.aria-label]="'Merge ' + p.name + ' into the chosen person'"
                (click)="merge(p)"
              >
                Merge
              </button>
              — <label [for]="'person-transfer-to-' + p.id">Transfer to sheet</label>
              <input
                [id]="'person-transfer-to-' + p.id"
                data-testid="person-transfer-to"
                [value]="transferInputs()[p.id] ?? ''"
                (input)="onTransferTo(p.id, $event)"
              />
              <button
                type="button"
                data-testid="person-transfer"
                [attr.aria-label]="'Transfer ' + p.name + ' to the sheet entered'"
                (click)="transfer(p)"
              >
                Transfer
              </button>
              <button
                type="button"
                data-testid="person-transfer-undo"
                [attr.aria-label]="'Undo the transfer that brought ' + p.name + ' to this sheet'"
                (click)="transferUndo(p)"
              >
                Undo transfer
              </button>
              <button
                type="button"
                data-testid="person-merge-undo"
                [attr.aria-label]="'Undo the last merge into ' + p.name"
                (click)="mergeUndo(p)"
              >
                Undo merge
              </button>
              @if (patronErrors()[p.id]; as patronError) {
                <p role="alert" data-testid="person-patron-error">{{ patronError }}</p>
              }
              @if (rowErrors()[p.id]; as rowError) {
                <p role="alert" data-testid="person-error">{{ rowError }}</p>
              }
              <app-person-plans [person]="p" />
              <app-claims [person]="p" />
            </li>
          }
        </ul>
      }
    </section>
  `,
})
export class People {
  private readonly sheets = inject(SheetStore);
  private readonly columnPrefs = inject(ColumnPrefs);
  private readonly session = inject(Session);
  /** The people-list columns this user's screen can switch off. */
  protected readonly columns = PERSON_COLUMNS;
  protected readonly grades = computed(() => this.sheets.current()?.grades ?? [...BASE_GRADES]);
  /** Whether retired people are listed; off when the screen opens, kept across sheet loads. */
  protected readonly showRetired = signal(false);
  protected readonly people = computed(() => {
    const all = this.sheets.current()?.people ?? [];
    return this.showRetired() ? all : all.filter((p) => p.retired !== 'yes');
  });
  /** How this user's screen orders the list; only the display changes, never the stored positions. */
  protected readonly sortKey = signal<SortKey>('added');
  /** The listed people in the screen's chosen order; equal keys keep list order (a stable sort). */
  /** The ids of the people a restricted user may see on the list (their own person and the leads and
   *  members of the crews that person leads or belongs to); null when the user is not restricted. */
  private readonly visibleIds = computed<Set<number> | null>(() => {
    const sheet = this.sheets.current();
    const key = nameKey(this.session.user());
    if (!sheet || !(sheet.roles ?? []).some((r) => nameKey(r.user) === key && r.role === 'restricted')) {
      return null;
    }
    const ids = new Set<number>(this.sheets.addedHere());
    const me = (sheet.people ?? []).find(
      (p) => nameKey(p.name) === key || (p.aliases !== '' && p.aliases.split(', ').some((a) => nameKey(a) === key)),
    );
    if (me === undefined) return ids;
    ids.add(me.id);
    for (const crew of sheet.crews ?? []) {
      if (crew.leadId === me.id || crew.members.some((m) => m.personId === me.id)) {
        ids.add(crew.leadId);
        for (const m of crew.members) ids.add(m.personId);
      }
    }
    return ids;
  });
  protected readonly shownPeople = computed(() => {
    const visible = this.visibleIds();
    const list = visible === null ? this.people() : this.people().filter((p) => visible.has(p.id));
    const key = this.sortKey();
    if (key === 'added') return list;
    return list
      .map((p, i) => ({ p, i }))
      .sort((a, b) => compareBy(key, a.p, b.p) || a.i - b.i)
      .map((e) => e.p);
  });
  /** Each person row's typed retirement date, by person id. */
  protected readonly retireDates = signal<Record<number, string>>({});
  /** The as-of date typed beside each person's statement button (blank: the statement now). */
  protected readonly statementAsOfs = signal<Record<number, string>>({});
  /** The hold from- and to-dates typed per person row, by person id. */
  protected readonly holdFroms = signal<Record<number, string>>({});
  protected readonly holdTos = signal<Record<number, string>>({});
  /** The flag reason and until-date typed per person row, by person id. */
  protected readonly flagReasons = signal<Record<number, string>>({});
  protected readonly flagUntils = signal<Record<number, string>>({});
  /** The approver typed per person row, by person id. */
  protected readonly approvers = signal<Record<number, string>>({});
  protected readonly claimedTotal = computed(() => this.sheets.current()?.claimedTotal ?? '0.00');
  protected readonly tagTotals = computed(() =>
    Object.entries(this.sheets.current()?.tagTotals ?? {}).map(([tag, due]) => ({ tag, due })),
  );
  protected readonly monthTotals = computed(() =>
    Object.entries(this.sheets.current()?.monthTotals ?? {}).map(([month, due]) => ({ month, due })),
  );
  protected readonly dueTotal = computed(() => this.sheets.current()?.dueTotal ?? '0.00');
  protected readonly settledTotal = computed(() => this.sheets.current()?.settledTotal ?? '0.00');
  protected readonly openTotal = computed(() => this.sheets.current()?.openTotal ?? '0.00');
  protected readonly aged0to30 = computed(() => this.sheets.current()?.aged0to30 ?? '0.00');
  protected readonly aged31to60 = computed(() => this.sheets.current()?.aged31to60 ?? '0.00');
  protected readonly aged61 = computed(() => this.sheets.current()?.aged61 ?? '0.00');
  /** Each person's cuts in cents, added up across every pool they are a member of (a pool showing no
   *  cuts adds nothing). */
  private readonly cutCents = computed(() => {
    const cents = new Map<number, number>();
    for (const pool of this.sheets.current()?.pools ?? []) {
      for (const m of pool.members) {
        if (m.memberPool || m.cut === '') continue;
        cents.set(m.personId, (cents.get(m.personId) ?? 0) + Math.round(Number(m.cut) * 100));
      }
    }
    return cents;
  });
  /** The sheet's cut total: everyone's cut totals (0.00 for a person in no pool) added up, leaving out
   *  the single highest and lowest when there are three or more, two decimals. */
  protected readonly cutTotal = computed(() => {
    const cents = this.cutCents();
    const figures = (this.sheets.current()?.people ?? []).map((p) => cents.get(p.id) ?? 0);
    let sum = figures.reduce((a, b) => a + b, 0);
    if (figures.length >= 3) {
      sum -= Math.max(...figures) + Math.min(...figures);
    }
    return (sum / 100).toFixed(2);
  });
  /** A person's cut total, two decimals. */
  /** The person's score: settled figures of claims that correct nothing / 100, minus 5 per overdue counting claim, rounded half to
   *  even to a whole number. Worked in exact integer hundredths of a cent-hundred (1/10000). */
  protected scoreOf(settledTotal: string, overdueCount: number): string {
    const m = /^(-?)(\d+)(?:\.(\d{0,2}))?$/.exec((settledTotal ?? '').trim());
    if (!m) {
      return '';
    }
    const cents = (m[1] ? -1 : 1) * (Number(m[2]) * 100 + Number((m[3] ?? '').padEnd(2, '0')));
    const scaled = cents - 5 * 10000 * (overdueCount ?? 0); // score × 10000
    let whole = Math.floor(scaled / 10000);
    const rest = scaled - whole * 10000;
    if (rest > 5000 || (rest === 5000 && whole % 2 !== 0)) {
      whole += 1;
    }
    return whole === 0 ? '0' : String(whole);
  }

  /** The person's band from their score while both score thresholds are set: HIGH at or above the
   *  high threshold, MID at or above the mid one, else LOW; '' while either is blank. */
  protected bandOf(score: string): string {
    const mid = this.sheets.current()?.scoreMid ?? '';
    const high = this.sheets.current()?.scoreHigh ?? '';
    if (mid === '' || high === '' || score === '') {
      return '';
    }
    const s = Number(score);
    return s >= Number(high) ? 'HIGH' : s >= Number(mid) ? 'MID' : 'LOW';
  }

  protected cutOf(id: number): string {
    return ((this.cutCents().get(id) ?? 0) / 100).toFixed(2);
  }
  protected readonly overdueCount = computed(() => this.sheets.current()?.overdueCount ?? 0);
  protected readonly overdueTotal = computed(() => this.sheets.current()?.overdueTotal ?? '0.00');
  protected readonly name = signal('');
  protected readonly grade = signal<Grade>('A');
  /** The from-date of the form's grade (yyyy-MM-dd; '' for the sheet's today). */
  protected readonly gradeFrom = signal('');
  /** The person's own terms in days ('' for none). */
  protected readonly terms = signal('');
  /** The from-date of the form's terms (yyyy-MM-dd; '' for from the beginning of time). */
  protected readonly termsFrom = signal('');
  /** The person's contact ('' for none). */
  protected readonly contact = signal('');
  /** The person's tags, comma separated ('' for none). */
  protected readonly tags = signal('');
  protected readonly editingId = signal<number | null>(null);
  protected readonly error = signal('');
  /** Each person row's error from its last refused action, by person id. */
  protected readonly rowErrors = signal<Record<number, string>>({});
  /** Each person row's chosen patron (a person id, '' for none), by person id. */
  protected readonly patronChoices = signal<Record<number, string>>({});
  /** Each person row's chosen grade in its inline grade select, by person id (absent: the row's grade). */
  protected readonly inlineGrades = signal<Record<number, Grade>>({});
  /** Each person row's alias being typed, by person id. */
  protected readonly aliasInputs = signal<Record<number, string>>({});
  /** Each person row's chosen person to merge into (a person id, '' for none), by person id. */
  protected readonly mergeChoices = signal<Record<number, string>>({});
  /** Each person row's sheet id to transfer to, being typed, by person id. */
  protected readonly transferInputs = signal<Record<number, string>>({});
  /** Each person row's error from its last refused patron, by person id. */
  protected readonly patronErrors = signal<Record<number, string>>({});
  /** The version of the person the open editor loaded. */
  private readonly version = signal(0);
  /** A submit is waiting for its answer: another submit meanwhile is ignored. */
  private busy = false;
  private readonly sheetId = computed(() => this.sheets.current()?.id ?? '');

  constructor() {
    // A different sheet closes any open editor and empties the form.
    effect(() => {
      this.sheetId();
      untracked(() => this.reset());
    });
    // A change that went through (the sheet answered anew) clears the refusals left on the rows:
    // a refused action changes nothing, so it never answers a new sheet.
    effect(() => {
      this.sheets.current();
      untracked(() => this.rowErrors.set({}));
    });
  }

  private setRowError(id: number, message: string): void {
    this.rowErrors.update((errors) => {
      const next = { ...errors };
      if (message) next[id] = message;
      else delete next[id];
      return next;
    });
  }

  /** The people a person may name as patron: everyone else on the sheet. */
  protected patronOptions(p: PersonDto): PersonDto[] {
    return (this.sheets.current()?.people ?? []).filter((o) => o.id !== p.id);
  }

  private setPatronError(id: number, message: string): void {
    this.patronErrors.update((errors) => {
      const next = { ...errors };
      if (message) next[id] = message;
      else delete next[id];
      return next;
    });
  }

  protected onPatron(id: number, e: Event): void {
    const value = (e.target as HTMLSelectElement).value;
    this.patronChoices.update((choices) => ({ ...choices, [id]: value }));
    this.setPatronError(id, '');
  }

  protected async addPatron(p: PersonDto): Promise<void> {
    this.setPatronError(p.id, '');
    this.setRowError(p.id, '');
    const choice = this.patronChoices()[p.id] ?? '';
    if (choice === '') {
      this.setPatronError(p.id, 'Choose a person to name as patron.');
      return;
    }
    try {
      await this.sheets.addPatron(p.id, Number(choice));
      this.patronChoices.update((choices) => {
        const next = { ...choices };
        delete next[p.id];
        return next;
      });
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setPatronError(p.id, reason || 'The patron could not be added.');
    }
  }

  /** The people a person may be merged into: everyone on the sheet (the person themselves is refused). */
  protected mergeOptions(): PersonDto[] {
    return this.sheets.current()?.people ?? [];
  }

  protected onMergeInto(id: number, e: Event): void {
    const value = (e.target as HTMLSelectElement).value;
    this.mergeChoices.update((choices) => ({ ...choices, [id]: value }));
    this.setRowError(id, '');
  }

  protected async merge(p: PersonDto): Promise<void> {
    this.setRowError(p.id, '');
    this.setPatronError(p.id, '');
    const choice = this.mergeChoices()[p.id] ?? '';
    if (choice === '') {
      this.setRowError(p.id, 'Choose a person to merge into.');
      return;
    }
    try {
      await this.sheets.merge(p.id, Number(choice));
      this.mergeChoices.update((choices) => {
        const next = { ...choices };
        delete next[p.id];
        return next;
      });
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(p.id, reason || 'The person could not be merged.');
    }
  }

  protected onTransferTo(id: number, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.transferInputs.update((inputs) => ({ ...inputs, [id]: value }));
    this.setRowError(id, '');
  }

  protected async transfer(p: PersonDto): Promise<void> {
    this.setRowError(p.id, '');
    this.setPatronError(p.id, '');
    const to = (this.transferInputs()[p.id] ?? '').trim();
    if (to === '') {
      this.setRowError(p.id, 'Enter the id of the sheet to transfer to.');
      return;
    }
    try {
      await this.sheets.transfer(p.id, to);
      this.transferInputs.update((inputs) => {
        const next = { ...inputs };
        delete next[p.id];
        return next;
      });
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(p.id, reason || 'The person could not be transferred.');
    }
  }

  protected async transferUndo(p: PersonDto): Promise<void> {
    this.setRowError(p.id, '');
    this.setPatronError(p.id, '');
    try {
      await this.sheets.transferUndo(p.id);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(p.id, reason || 'The transfer could not be undone.');
    }
  }

  protected async mergeUndo(p: PersonDto): Promise<void> {
    this.setRowError(p.id, '');
    this.setPatronError(p.id, '');
    try {
      await this.sheets.mergeUndo(p.id);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(p.id, reason || 'The merge could not be undone.');
    }
  }

  protected onAlias(id: number, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.aliasInputs.update((inputs) => ({ ...inputs, [id]: value }));
    this.setRowError(id, '');
  }

  protected async addAlias(p: PersonDto): Promise<void> {
    this.setRowError(p.id, '');
    this.setPatronError(p.id, '');
    const alias = (this.aliasInputs()[p.id] ?? '').trim();
    if (alias === '') {
      this.setRowError(p.id, 'Give the alias.');
      return;
    }
    try {
      await this.sheets.addAlias(p.id, alias);
      this.aliasInputs.update((inputs) => {
        const next = { ...inputs };
        delete next[p.id];
        return next;
      });
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(p.id, reason || 'The alias could not be added.');
    }
  }

  /** Downloads everyone on the sheet (retired included, in list order) as a CSV file. */
  protected exportCsv(): void {
    const all = this.sheets.current()?.people ?? [];
    const lines = [['name', 'grade', 'retired-from', 'due-total']].concat(
      all.map((p) => [p.name, p.grade, p.retiredFrom, p.dueTotal]),
    );
    downloadCsv(lines, 'people-' + (this.sheetId() || 'sheet') + '.csv');
  }

  /** Downloads every claim (retired people included; people in list order, each person's claims
   *  oldest first) as a CSV file, with the figures as the screen shows them. */
  protected exportClaims(): void {
    const all = this.sheets.current()?.people ?? [];
    const lines = [['person', 'number', 'date', 'amount', 'due', 'status', 'period']];
    for (const p of all) {
      for (const c of [...p.claims].reverse()) {
        lines.push([p.name, c.number, c.date, c.amount, c.due, c.status, c.period]);
      }
    }
    downloadCsv(lines, 'claims-' + (this.sheetId() || 'sheet') + '.csv');
  }

  /** Downloads the people of the sheet's whole tree (this sheet first in list order, then the other
   *  sheets of the tree by sheet id) as a CSV file, re-read from the store. */
  protected async exportTree(): Promise<void> {
    const id = this.sheets.current()?.id;
    if (!id) return;
    const rows = await this.sheets.treeExport(id);
    downloadCsv([['sheet', 'name', 'grade', 'due-total'], ...rows], 'tree-people-' + id + '.csv');
  }

  /** Downloads the period figures (people in list order, each person's periods in the order they
   *  were added) as a CSV file, with the figures as the rows show them. */
  protected exportPeriods(): void {
    const all = this.sheets.current()?.people ?? [];
    const lines = [['person', 'period', 'figure', 'carried']];
    for (const p of all) {
      for (const t of p.periodTotals) {
        lines.push([p.name, t.period, t.dueTotal, t.carried]);
      }
    }
    downloadCsv(lines, 'periods-' + (this.sheetId() || 'sheet') + '.csv');
  }

  /** Downloads the person's statement as a CSV file: each claim their last statement binds, oldest
   *  first, with its bound figure as the claim shows it. */
  protected exportStatement(p: PersonDto): void {
    this.setRowError(p.id, '');
    this.setPatronError(p.id, '');
    const person = this.sheets.current()?.people.find((q) => q.id === p.id) ?? p;
    const lines = [['number', 'date', 'amount', 'figure', 'status']];
    for (const c of [...person.claims].reverse()) {
      if (c.stated === 'yes') {
        lines.push([c.number, c.date, c.amount, c.due, c.status]);
      }
    }
    downloadCsv(lines, 'statement-' + (this.sheetId() || 'sheet') + '-' + p.name + '.csv');
  }

  /** Downloads the person's row as a CSV file: one line per cell, with the value as the row shows it. */
  protected exportPerson(p: PersonDto): void {
    this.setRowError(p.id, '');
    this.setPatronError(p.id, '');
    const q = this.sheets.current()?.people.find((x) => x.id === p.id) ?? p;
    const lines = [
      ['cell', 'value'],
      ['person-name', q.name + ' (' + q.grade + ')'],
      ['person-grade', q.grade],
      ['person-claimed', String(q.claimed)],
      ['person-due-total', String(q.dueTotal)],
      ['person-statement-count', String(q.statementCount)],
      ['person-overdue-total', String(q.overdueTotal)],
      ['person-hold', q.hold],
      ['person-retired', q.retired],
      ['person-aliases', q.aliases],
      ['person-score', this.scoreOf(q.scoreSettledTotal, q.overdueCount)],
    ];
    downloadCsv(lines, 'person-' + (this.sheetId() || 'sheet') + '-' + q.name + '.csv');
  }

  protected onSortBy(e: Event): void {
    this.sortKey.set((e.target as HTMLSelectElement).value as SortKey);
  }

  protected onShowRetired(e: Event): void {
    this.showRetired.set((e.target as HTMLInputElement).checked);
  }

  protected onStatementAsOf(id: number, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.statementAsOfs.update((dates) => ({ ...dates, [id]: value }));
    this.setRowError(id, '');
  }

  protected onRetireDate(id: number, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.retireDates.update((dates) => ({ ...dates, [id]: value }));
    this.setRowError(id, '');
  }

  /** Swap the person with the one above or below in the list; the server refuses the top moving up
   *  and the bottom moving down. */
  protected async move(p: PersonDto, direction: 'up' | 'down'): Promise<void> {
    this.setRowError(p.id, '');
    try {
      await this.sheets.movePerson(p.id, direction);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(p.id, reason || 'The person could not be moved.');
    }
  }

  protected async retire(p: PersonDto): Promise<void> {
    this.setRowError(p.id, '');
    this.setPatronError(p.id, '');
    const from = (this.retireDates()[p.id] ?? '').trim();
    if (from !== '' && !/^\d{4}-\d{2}-\d{2}$/.test(from)) {
      this.setRowError(p.id, 'The retirement date must be a real date (yyyy-mm-dd).');
      return;
    }
    try {
      await this.sheets.retire(p.id, from);
      this.retireDates.update((dates) => {
        const next = { ...dates };
        delete next[p.id];
        return next;
      });
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(p.id, reason || 'The person could not be retired.');
    }
  }

  protected async unretire(p: PersonDto): Promise<void> {
    this.setRowError(p.id, '');
    this.setPatronError(p.id, '');
    try {
      await this.sheets.unretire(p.id);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(p.id, reason || 'The person could not be unretired.');
    }
  }

  protected onHoldFrom(id: number, event: Event): void {
    const value = (event.target as HTMLInputElement).value;
    this.holdFroms.update((dates) => ({ ...dates, [id]: value }));
    this.setRowError(id, '');
  }

  protected onHoldTo(id: number, event: Event): void {
    const value = (event.target as HTMLInputElement).value;
    this.holdTos.update((dates) => ({ ...dates, [id]: value }));
    this.setRowError(id, '');
  }

  protected async addHold(p: PersonDto): Promise<void> {
    this.setRowError(p.id, '');
    this.setPatronError(p.id, '');
    const from = (this.holdFroms()[p.id] ?? '').trim();
    const to = (this.holdTos()[p.id] ?? '').trim();
    const iso = /^\d{4}-\d{2}-\d{2}$/;
    if ((from !== '' && !iso.test(from)) || (to !== '' && !iso.test(to))) {
      this.setRowError(p.id, 'The hold dates must be real dates (yyyy-mm-dd).');
      return;
    }
    try {
      await this.sheets.hold(p.id, from, to);
      const drop = (dates: Record<number, string>) => {
        const next = { ...dates };
        delete next[p.id];
        return next;
      };
      this.holdFroms.update(drop);
      this.holdTos.update(drop);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(p.id, reason || 'The person could not be put on hold.');
    }
  }

  protected onFlagReason(id: number, event: Event): void {
    const value = (event.target as HTMLInputElement).value;
    this.flagReasons.update((v) => ({ ...v, [id]: value }));
    this.setRowError(id, '');
  }

  protected onFlagUntil(id: number, event: Event): void {
    const value = (event.target as HTMLInputElement).value;
    this.flagUntils.update((v) => ({ ...v, [id]: value }));
    this.setRowError(id, '');
  }

  protected async addFlag(p: PersonDto): Promise<void> {
    this.setRowError(p.id, '');
    this.setPatronError(p.id, '');
    const reason = (this.flagReasons()[p.id] ?? '').trim();
    const until = (this.flagUntils()[p.id] ?? '').trim();
    if (reason === '') {
      this.setRowError(p.id, 'Give the reason the person is flagged.');
      return;
    }
    if (!/^\d{4}-\d{2}-\d{2}$/.test(until)) {
      this.setRowError(p.id, "The flag's until-date must be a real date (yyyy-mm-dd).");
      return;
    }
    try {
      await this.sheets.flag(p.id, reason, until);
      const drop = (values: Record<number, string>) => {
        const next = { ...values };
        delete next[p.id];
        return next;
      };
      this.flagReasons.update(drop);
      this.flagUntils.update(drop);
    } catch (err) {
      const message =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(p.id, message || 'The person could not be flagged.');
    }
  }

  protected onApprover(id: number, event: Event): void {
    const value = (event.target as HTMLInputElement).value;
    this.approvers.update((v) => ({ ...v, [id]: value }));
    this.setRowError(id, '');
  }

  protected async saveApprover(p: PersonDto): Promise<void> {
    this.setRowError(p.id, '');
    this.setPatronError(p.id, '');
    const user = (this.approvers()[p.id] ?? '').trim();
    if (/\s/.test(user)) {
      this.setRowError(p.id, 'An approver is a single user name.');
      return;
    }
    try {
      await this.sheets.setApprover(p.id, user);
      this.approvers.update((values) => {
        const next = { ...values };
        delete next[p.id];
        return next;
      });
    } catch (err) {
      const message =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(p.id, message || 'The approver could not be set.');
    }
  }

  /** How many of the person's claims are in the given status. */
  protected claimCount(p: PersonDto, status: 'OPEN' | 'SETTLED'): number {
    return p.claims.filter((c) => c.status === status).length;
  }

  protected isSelected(p: PersonDto): boolean {
    return this.sheets.selectedPeople().has(p.id);
  }

  protected onSelect(p: PersonDto, e: Event): void {
    this.sheets.selectPerson(p.id, (e.target as HTMLInputElement).checked);
  }

  /** Whether the signed-in user watches the person. */
  protected isWatched(p: PersonDto): boolean {
    return this.sheets.current()?.watched?.includes(p.id) ?? false;
  }

  /** Whether the person's name or an alias is used on another sheet of the sheet's tree. */
  protected isClashing(p: PersonDto): boolean {
    return this.sheets.current()?.clashing?.includes(p.id) ?? false;
  }


  protected async toggleWatch(p: PersonDto): Promise<void> {
    this.setRowError(p.id, '');
    this.setPatronError(p.id, '');
    try {
      await this.sheets.toggleWatch(p.id);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(p.id, reason || 'The watch could not be changed.');
    }
  }

  protected onInlineGrade(id: number, e: Event): void {
    const value = (e.target as HTMLSelectElement).value as Grade;
    this.inlineGrades.update((grades) => ({ ...grades, [id]: value }));
    this.setRowError(id, '');
  }

  /** Save the row's chosen grade from the sheet's today, exactly as the person form would: the
   *  person's other values as the row shows them, with the version the row was loaded at. */
  protected async saveInlineGrade(p: PersonDto): Promise<void> {
    this.setRowError(p.id, '');
    this.setPatronError(p.id, '');
    const grade = this.inlineGrades()[p.id] ?? p.grade;
    try {
      await this.sheets.editPerson(p.id, {
        name: p.name, grade, gradeFrom: '', terms: p.terms ?? '', contact: p.contact ?? '',
        tags: p.tags ?? '', version: p.version,
      });
      this.inlineGrades.update((grades) => {
        const next = { ...grades };
        delete next[p.id];
        return next;
      });
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && (err.status === 400 || err.status === 409) && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(p.id, reason || 'The grade could not be saved.');
    }
  }

  protected async takeStatement(p: PersonDto): Promise<void> {
    this.setRowError(p.id, '');
    this.setPatronError(p.id, '');
    try {
      const asOf = (this.statementAsOfs()[p.id] ?? '').trim();
      this.statementAsOfs.update((dates) => {
        const next = { ...dates };
        delete next[p.id];
        return next;
      });
      await this.sheets.takeStatement(p.id, asOf);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(p.id, reason || 'The statement could not be taken.');
    }
  }

  protected async cancelStatement(p: PersonDto): Promise<void> {
    this.setRowError(p.id, '');
    this.setPatronError(p.id, '');
    try {
      await this.sheets.cancelStatement(p.id);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(p.id, reason || 'The statement could not be cancelled.');
    }
  }

  protected onName(e: Event): void {
    this.name.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected onGrade(e: Event): void {
    this.grade.set((e.target as HTMLSelectElement).value as Grade);
    this.error.set('');
  }

  protected onGradeFrom(e: Event): void {
    this.gradeFrom.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected onTerms(e: Event): void {
    this.terms.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected onTermsFrom(e: Event): void {
    this.termsFrom.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected onTags(e: Event): void {
    this.tags.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected onContact(e: Event): void {
    this.contact.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected openEditor(p: PersonDto): void {
    this.contact.set(p.contact ?? '');
    this.tags.set(p.tags ?? '');
    this.gradeFrom.set('');
    this.termsFrom.set('');
    this.terms.set(p.terms ?? '');
    this.editingId.set(p.id);
    this.name.set(p.name);
    this.grade.set(p.grade);
    this.version.set(p.version);
    this.error.set('');
  }

  /** After an edit conflict: re-read the sheet and fill the open editor with the person as stored. */
  private async showCurrent(id: number | null): Promise<void> {
    const sheet = this.sheets.current();
    if (sheet === null || id === null) return;
    try {
      await this.sheets.load(sheet.id);
    } catch {
      return;
    }
    const p = (this.sheets.current()?.people ?? []).find((x) => x.id === id);
    if (p && this.editingId() === id) {
      this.name.set(p.name);
      this.grade.set(p.grade);
      this.terms.set(p.terms ?? '');
      this.contact.set(p.contact ?? '');
    this.tags.set(p.tags ?? '');
      this.version.set(p.version);
    }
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
    this.error.set('');
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy) return;
    this.busy = true;
    try {
      await this.save();
    } finally {
      this.busy = false;
    }
  }

  private async save(): Promise<void> {
    this.error.set('');
    const person = { name: this.name().trim(), grade: this.grade(), gradeFrom: this.gradeFrom(),
      terms: this.terms().trim(), termsFrom: this.termsFrom(), contact: this.contact().trim(), tags: this.tags() };
    if (person.name.trim() === '') {
      this.error.set('Type a name for the person.');
      return;
    }
    const id = this.editingId();
    try {
      if (id === null) {
        await this.sheets.addPerson(person);
      } else {
        await this.sheets.editPerson(id, { ...person, version: this.version() });
      }
      this.reset();
    } catch (err) {
      if (err instanceof HttpErrorResponse && err.status === 409) {
        await this.showCurrent(id);
        this.error.set(
          typeof err.error === 'string' && err.error
            ? err.error
            : 'Someone else saved this person since you opened it.',
        );
        return;
      }
      // A refusal (400) carries its reason, e.g. a name already in use on the sheet.
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      // a refused edit closes the editor (nothing was saved), leaving its reason showing
      if (id !== null) this.reset();
      this.error.set(
        reason || (id === null ? 'The person could not be added.' : 'The person could not be saved.'),
      );
    }
  }

  /** Whether this user's screen shows the given people-list column. */
  protected col(column: PersonColumn): boolean {
    return this.columnPrefs.isShown(column);
  }

  protected onColumn(column: PersonColumn, event: Event): void {
    this.columnPrefs.setShown(column, (event.target as HTMLInputElement).checked);
  }
}

/** The orders the screen can list people in. */
type SortKey = 'added' | 'name' | 'grade' | 'due-total';

/** A name's comparison key, as the server compares names: trimmed and lower-cased. */
function nameKey(name: string): string {
  return name.trim().toLowerCase();
}

function compareText(a: string, b: string): number {
  return a < b ? -1 : a > b ? 1 : 0;
}

/** Compares two people by the key; 0 when the keys are equal. A due total of n/a goes last. */
function compareBy(key: SortKey, a: PersonDto, b: PersonDto): number {
  switch (key) {
    case 'name':
      return compareText(nameKey(a.name), nameKey(b.name));
    case 'grade':
      return compareText(a.grade, b.grade);
    case 'due-total': {
      const x = Number.parseFloat(a.dueTotal);
      const y = Number.parseFloat(b.dueTotal);
      const xNa = Number.isNaN(x);
      const yNa = Number.isNaN(y);
      if (xNa || yNa) return xNa === yNa ? 0 : xNa ? 1 : -1;
      return x - y;
    }
    default:
      return 0;
  }
}
