import { Grades } from '../grades/grades';
import { SheetReads } from '../../core/sheet-reads';
import { FigPipe, UserLocale, showFigure } from '../../core/locale';
import { csvField, downloadCsv } from '../../core/csv';
import { Component, computed, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { Claims, bound, money } from '../claims/claims';
import { PersonClaims } from '../claims/person-claims';
import { PersonForm } from './person-form';
import { QuickAdd } from './quick-add';
import { PasteClaims } from '../claims/paste-claims';
import { PersonPlans } from '../plans/person-plans';
import { GeneratePlans } from '../plans/generate-plans';
import { ImportPeople } from './import-people';
import { People, Person, flagShownOn, gradeOn } from './people';
import { Statements } from './statements';
import { PeopleColumns } from './people-columns';
import { SnapshotCompare } from './snapshot-compare';
import { DueTotals, trimmedSum } from '../summary/due-totals';
import { Periods, periodOf } from '../periods/periods';
import { Rates, claimDueCents } from '../rates/rates';
import { Settings } from '../settings/settings';
import { VoidReasons } from '../settings/void-reasons';
import { Pools } from '../pools/pools';
import { Crews } from '../crews/crews';
import { Session, errorMessage } from '../../core/session';

/** The sheet's people in the order they were added, each with an edit button, their claims and
 *  claimed and due-total; and the sheet's claimed-total and due-total. */
@Component({
  selector: 'app-people-list',
  imports: [FigPipe, PersonForm, PersonClaims, QuickAdd, PasteClaims, ImportPeople, PersonPlans, GeneratePlans, SnapshotCompare],
  template: `
    <section aria-labelledby="people-heading">
      <h2 id="people-heading">People</h2>
      <app-person-form #form />
      <app-quick-add />
      <app-import-people />
      <app-paste-claims />
      <app-generate-plans />
      <app-snapshot-compare />
      <label>
        <input
          type="checkbox"
          data-testid="show-retired"
          [checked]="people.showRetired()"
          (change)="people.showRetired.set(checked($event))"
        />
        Show retired
      </label>
      <label>
        Sort by
        <select data-testid="sort-by" [value]="sortKey()" (change)="sortKey.set(sortValue($event))">
          <option value="added">Added</option>
          <option value="name">Name</option>
          <option value="grade">Grade</option>
          <option value="due-total">Due-total</option>
        </select>
      </label>
      <button type="button" data-testid="export-people" (click)="exportCsv()">Export people (CSV)</button>
      <button type="button" data-testid="export-tree" (click)="exportTree()">Export tree people (CSV)</button>
      <button type="button" data-testid="export-claims" (click)="exportClaims()">Export claims (CSV)</button>
      <button type="button" data-testid="export-periods" (click)="exportPeriods()">Export period figures (CSV)</button>
      <fieldset>
        <legend>Columns</legend>
        @for (c of columnChoices; track c.key) {
          <label>
            <input
              type="checkbox"
              [attr.data-testid]="'column-' + c.key"
              [checked]="col(c.key)"
              (change)="columns.set(c.key, checked($event))"
            />
            {{ c.label }}
          </label>
        }
      </fieldset>
      <table data-testid="people-list">
        <thead>
          <tr>
            <th scope="col"><span class="visually-hidden">Select</span></th>
            <th scope="col">Name</th>
            <th scope="col">Came from</th>
            <th scope="col">Grade</th>
            @if (col('terms')) { <th scope="col">Terms</th> }
            @if (col('contact')) { <th scope="col">Contact</th> }
            <th scope="col">Tags</th>
            @if (col('claimed')) { <th scope="col">Claimed</th> }
            @if (col('due-total')) { <th scope="col">Due</th> }
            <th scope="col">Settled total</th>
            <th scope="col">Open total</th>
            <th scope="col">Open claims</th>
            <th scope="col">Settled claims</th>
            <th scope="col">Due aged 0–30 days</th>
            <th scope="col">Due aged 31–60 days</th>
            <th scope="col">Due aged 61+ days</th>
            @for (pd of periods.list(); track pd.name) {
              <th scope="col">Due in {{ pd.name }}</th>
              <th scope="col">Carried into {{ pd.name }}</th>
            }
            @if (col('excess')) { <th scope="col">Excess</th> }
            <th scope="col">Cut total</th>
            @if (col('statement-count')) { <th scope="col">Statements</th> }
            @if (col('stated-total')) { <th scope="col">Last stated</th> }
            @if (col('statement-date')) { <th scope="col">Stated on</th> }
            <th scope="col">Statement lines</th>
            <th scope="col">Watched</th>
            <th scope="col">Active</th>
            @if (col('retired')) { <th scope="col">Retired</th> }
            <th scope="col">Retired from</th>
            <th scope="col">Past retirements</th>
            <th scope="col">Timeline</th>
            <th scope="col">Snapshots</th>
            @if (col('hold')) { <th scope="col">On hold</th> }
            @if (col('overdue-count')) { <th scope="col">Overdue</th> }
            @if (col('overdue-total')) { <th scope="col">Overdue total</th> }
            @if (col('score')) { <th scope="col">Score</th><th scope="col">Band</th> }
            @if (col('aliases')) { <th scope="col">Aliases</th> }
            <th scope="col">Clashing</th>
            @if (col('patrons')) { <th scope="col">Patrons</th> }
            @if (col('backing')) { <th scope="col">Backing</th> }
            <th scope="col">Claims</th>
            <th scope="col">Plans</th>
            <th scope="col"><span class="visually-hidden">Actions</span></th>
          </tr>
        </thead>
        <tbody>
          @for (p of shown(); track p.id) {
            <tr [attr.data-testid]="'person-row-' + p.id">
              <td>
                <input
                  type="checkbox"
                  data-testid="person-select"
                  [attr.aria-label]="'Select ' + p.name"
                  [checked]="people.selected().has(p.id)"
                  (change)="people.select(p.id, checked($event)); bulkGradeError.set(''); bulkRetireError.set(''); bulkHoldError.set('')"
                />
              </td>
              <td data-testid="person-name">{{ p.name }} ({{ gradeToday(p) }})</td>
              <td data-testid="person-origin">{{ p.origin ?? '' }}</td>
              <td data-testid="person-grade">{{ gradeToday(p) }}</td>
              @if (col('terms')) { <td data-testid="person-terms">{{ p.terms ?? '' }}</td> }
              @if (col('contact')) { <td data-testid="person-contact">{{ p.contact ?? '' }}</td> }
              <td data-testid="person-tags">{{ (p.tags ?? []).join(', ') }}</td>
              @if (col('claimed')) { <td data-testid="person-claimed">{{ (claimed(p.id)) | fig }}</td> }
              @if (col('due-total')) { <td data-testid="person-due-total">{{ (dueTotal(p.id)) | fig }}</td> }
              <td data-testid="person-settled-total">{{ (money(splitOf(p.id).settled)) | fig }}</td>
              <td data-testid="person-open-total">{{ (money(splitOf(p.id).open)) | fig }}</td>
              <td data-testid="person-claims-OPEN-count">{{ statusCountOf(p.id, 'OPEN') }}</td>
              <td data-testid="person-claims-SETTLED-count">{{ statusCountOf(p.id, 'SETTLED') }}</td>
              <td data-testid="person-aged-0-30">{{ (money(agedOf(p.id).d30)) | fig }}</td>
              <td data-testid="person-aged-31-60">{{ (money(agedOf(p.id).d60)) | fig }}</td>
              <td data-testid="person-aged-61">{{ (money(agedOf(p.id).d61)) | fig }}</td>
              @for (pd of periods.list(); track pd.name) {
                <td [attr.data-testid]="'person-period-' + pd.name + '-due-total'">{{ (periodTotals.personPeriodShown(pd, p.id)) | fig }}</td>
                <td [attr.data-testid]="'person-period-' + pd.name + '-carried'">{{ (periodTotals.personPeriodCarried(pd, p.id)) | fig }}</td>
              }
              @if (col('excess')) { <td data-testid="person-excess">{{ (money(excessOf(p.id))) | fig }}</td> }
              <td data-testid="person-cut-total">{{ (money(cutTotals().get(p.id) ?? 0)) | fig }}</td>
              @if (col('statement-count')) { <td data-testid="person-statement-count">{{ statements.byPerson().get(p.id)?.count ?? 0 }}</td> }
              @if (col('stated-total')) { <td data-testid="person-stated-total">{{ (statements.byPerson().get(p.id)?.dueTotal ?? '') | fig }}</td> }
              @if (col('statement-date')) { <td data-testid="person-statement-date">{{ statements.byPerson().get(p.id)?.date ?? '' }}</td> }
              <td>
                @if (statements.byPerson().get(p.id)?.lines; as lines) {
                  @if (lines.length) {
                    <ul class="statement-lines">
                      @for (l of lines; track $index) {
                        <li data-testid="person-statement-line-line">{{ l.date }} {{ l.dueTotal | fig }}</li>
                      }
                    </ul>
                  }
                }
              </td>
              <td>
                <span data-testid="person-watched">{{ people.watched().has(p.id) ? 'yes' : 'no' }}</span>
                <button
                  type="button"
                  data-testid="person-watch"
                  [attr.aria-label]="(people.watched().has(p.id) ? 'Stop watching ' : 'Watch ') + p.name"
                  [attr.aria-pressed]="people.watched().has(p.id)"
                  [disabled]="watching() === p.id"
                  (click)="watch(p.id, !people.watched().has(p.id))"
                >
                  {{ people.watched().has(p.id) ? 'Unwatch' : 'Watch' }}
                </button>
              </td>
              <td data-testid="person-active">{{ activeIds().has(p.id) ? 'yes' : 'no' }}</td>
              @if (col('retired')) { <td data-testid="person-retired">{{ p.retiredFrom ? 'yes' : 'no' }}</td> }
              <td data-testid="person-retired-from">{{ p.retiredFrom ?? '' }}</td>
              <td>
                @if (p.retirements?.length) {
                  <ul class="retirements">
                    @for (r of p.retirements; track $index) {
                      <li data-testid="person-retirement-line">{{ r.from }} to {{ r.to }}</li>
                    }
                  </ul>
                }
              </td>
              <td>
                @if (timelineOf(p); as lines) {
                  @if (lines.length) {
                    <ol class="person-timeline" [attr.aria-label]="'Timeline of ' + p.name">
                      @for (l of lines; track $index) {
                        <li data-testid="person-timeline-line">{{ l }}</li>
                      }
                    </ol>
                  }
                }
              </td>
              <td>
                @if (people.snapshots().get(p.id); as lines) {
                  <ul class="snapshots">
                    @for (s of lines; track $index) {
                      <li data-testid="person-snapshot-line">{{ s.day }} {{ s.dueTotal }}</li>
                    }
                  </ul>
                }
              </td>
              @if (col('hold')) {
              <td>
                <span data-testid="person-hold">{{ p.held ? 'yes' : 'no' }}</span>
                @if (p.holds?.length) {
                  <ul class="holds">
                    @for (h of p.holds; track $index) {
                      <li data-testid="person-hold-line">{{ h.from ?? 'always' }} – {{ h.to ?? 'open' }}</li>
                    }
                  </ul>
                }
              </td>
              }
              @if (col('overdue-count')) { <td data-testid="person-overdue-count">{{ overdueOf(p.id).count }}</td> }
              @if (col('overdue-total')) { <td data-testid="person-overdue-total">{{ (money(overdueOf(p.id).cents)) | fig }}</td> }
              @if (col('score')) {
                <td data-testid="person-score">{{ scoreOf(p.id) }}</td>
                <td data-testid="person-band">{{ bandOf(p.id) }}</td>
              }
              @if (col('aliases')) { <td data-testid="person-aliases">{{ aliasNames(p) }}</td> }
              <td data-testid="person-clashing">{{ p.clashing ? 'yes' : 'no' }}</td>
              @if (col('patrons')) { <td data-testid="person-patrons">{{ patronNames(p) }}</td> }
              @if (col('backing')) { <td data-testid="person-backing">{{ backing(p) }}</td> }
              <td><app-person-claims [personId]="p.id" [personName]="p.name" [person]="p" /></td>
              <td><app-person-plans [personId]="p.id" [personName]="p.name" /></td>
              <td>
                <button
                  type="button"
                  data-testid="person-move-up"
                  [attr.aria-label]="'Move ' + p.name + ' up'"
                  [disabled]="moving() === p.id"
                  (click)="move(p.id, 'up')"
                >
                  Up
                </button>
                <button
                  type="button"
                  data-testid="person-move-down"
                  [attr.aria-label]="'Move ' + p.name + ' down'"
                  [disabled]="moving() === p.id"
                  (click)="move(p.id, 'down')"
                >
                  Down
                </button>
                <button
                  type="button"
                  [attr.data-testid]="'person-edit-' + p.id"
                  [attr.aria-label]="'Edit ' + p.name"
                  (click)="rowError.set(null); clearPatronError(p.id); form.open(p)"
                >
                  Edit
                </button>
                <label>
                  <span class="visually-hidden">Grade of {{ p.name }}</span>
                  <select
                    data-testid="person-inline-grade"
                    #inlineGrade
                    [value]="gradeToday(p)"
                    (change)="clearRowError(p.id)"
                  >
                    @for (g of grades(); track g) {
                      <option [value]="g" [selected]="g === gradeToday(p)">{{ g }}</option>
                    }
                  </select>
                </label>
                <button
                  type="button"
                  data-testid="person-inline-grade-save"
                  [attr.aria-label]="'Save grade of ' + p.name"
                  [disabled]="grading() === p.id"
                  (click)="saveGrade(p, inlineGrade.value)"
                >
                  Save grade
                </button>
                <label>
                  <span class="visually-hidden">Statement of {{ p.name }} as of</span>
                  <input
                    type="date"
                    data-testid="person-statement-asof"
                    #statementAsOf
                    (input)="clearRowError(p.id)"
                  />
                </label>
                <button
                  type="button"
                  data-testid="person-statement"
                  [attr.aria-label]="'Take statement of ' + p.name"
                  [disabled]="stating() === p.id"
                  (click)="statement(p.id, statementAsOf)"
                >
                  Statement
                </button>
                <button
                  type="button"
                  data-testid="person-unstate"
                  [attr.aria-label]="'Cancel last statement of ' + p.name"
                  [disabled]="stating() === p.id"
                  (click)="unstate(p.id)"
                >
                  Cancel statement
                </button>
                <button
                  type="button"
                  data-testid="person-export-statement"
                  [attr.aria-label]="'Download last statement of ' + p.name + ' (CSV)'"
                  (click)="exportStatement(p)"
                >
                  Statement (CSV)
                </button>
                <button
                  type="button"
                  data-testid="person-export"
                  [attr.aria-label]="'Download row of ' + p.name + ' (CSV)'"
                  (click)="exportPerson(p)"
                >
                  Row (CSV)
                </button>
                <label>
                  <span class="visually-hidden">Retire {{ p.name }} from</span>
                  <input
                    type="date"
                    data-testid="person-retire-date"
                    #retireDate
                    (input)="clearRowError(p.id)"
                  />
                </label>
                <button
                  type="button"
                  data-testid="person-retire"
                  [attr.aria-label]="'Retire ' + p.name"
                  [disabled]="retiring() === p.id"
                  (click)="retire(p.id, retireDate.value)"
                >
                  Retire
                </button>
                <button
                  type="button"
                  data-testid="person-unretire"
                  [attr.aria-label]="'Unretire ' + p.name"
                  [disabled]="retiring() === p.id"
                  (click)="unretire(p.id)"
                >
                  Unretire
                </button>
                <label>
                  <span class="visually-hidden">Hold {{ p.name }} from</span>
                  <input type="date" data-testid="person-hold-from" #holdFrom (input)="clearRowError(p.id)" />
                </label>
                <label>
                  <span class="visually-hidden">Hold {{ p.name }} to</span>
                  <input type="date" data-testid="person-hold-to" #holdTo (input)="clearRowError(p.id)" />
                </label>
                <button
                  type="button"
                  data-testid="person-hold-toggle"
                  [attr.aria-label]="'Hold ' + p.name"
                  [disabled]="holding() === p.id"
                  (click)="hold(p.id, holdFrom.value, holdTo.value)"
                >
                  Hold
                </button>
                <span data-testid="person-flag-shown">{{ flagShown(p) }}</span>
                <label>
                  <span class="visually-hidden">Flag reason for {{ p.name }}</span>
                  <input type="text" data-testid="person-flag-reason" #flagReason placeholder="Flag reason" (input)="clearRowError(p.id)" />
                </label>
                <label>
                  <span class="visually-hidden">Flag {{ p.name }} until</span>
                  <input type="date" data-testid="person-flag-until" #flagUntil (input)="clearRowError(p.id)" />
                </label>
                <button
                  type="button"
                  data-testid="person-flag"
                  [attr.aria-label]="'Flag ' + p.name"
                  [disabled]="flagging() === p.id"
                  (click)="flag(p.id, flagReason.value, flagUntil.value)"
                >
                  Flag
                </button>
                <span data-testid="person-approver">{{ p.approver ?? '' }}</span>
                <label>
                  <span class="visually-hidden">Approver for {{ p.name }}</span>
                  <input type="text" data-testid="person-approver-input" #approverInput placeholder="Approver" (input)="clearRowError(p.id)" />
                </label>
                <button
                  type="button"
                  data-testid="person-approver-save"
                  [attr.aria-label]="'Set approver for ' + p.name"
                  [disabled]="approving() === p.id"
                  (click)="setApprover(p.id, approverInput.value)"
                >
                  Set approver
                </button>
                <label>
                  <span class="visually-hidden">Patron for {{ p.name }}</span>
                  <select data-testid="person-patron-select" #patronSelect (change)="clearPatronError(p.id)">
                    <option value="">Choose a patron</option>
                    @for (o of patronOptions(p); track o.id) {
                      <option [value]="o.id">{{ o.name }}</option>
                    }
                  </select>
                </label>
                <button
                  type="button"
                  data-testid="person-patron-add"
                  [attr.aria-label]="'Add patron for ' + p.name"
                  [disabled]="patroning() === p.id"
                  (click)="addPatron(p.id, patronSelect)"
                >
                  Add patron
                </button>
                <label>
                  <span class="visually-hidden">Alias for {{ p.name }}</span>
                  <input type="text" data-testid="person-alias-input" #aliasInput (input)="clearRowError(p.id)" />
                </label>
                <button
                  type="button"
                  data-testid="person-alias-add"
                  [attr.aria-label]="'Add alias for ' + p.name"
                  [disabled]="aliasing() === p.id"
                  (click)="addAlias(p.id, aliasInput)"
                >
                  Add alias
                </button>
                <label>
                  <span class="visually-hidden">Merge {{ p.name }} into</span>
                  <select data-testid="person-merge-into" #mergeInto (change)="clearRowError(p.id)">
                    <option value="">Merge into…</option>
                    @for (o of people.list(); track o.id) {
                      <option [value]="o.id">{{ o.name }}</option>
                    }
                  </select>
                </label>
                <button
                  type="button"
                  data-testid="person-merge"
                  [attr.aria-label]="'Merge ' + p.name + ' into the chosen person'"
                  [disabled]="merging() === p.id"
                  (click)="merge(p.id, mergeInto)"
                >
                  Merge
                </button>
                <button
                  type="button"
                  data-testid="person-merge-undo"
                  [attr.aria-label]="'Undo the last merge into ' + p.name"
                  [disabled]="merging() === p.id"
                  (click)="mergeUndo(p.id)"
                >
                  Undo merge
                </button>
                <label>
                  <span class="visually-hidden">Transfer {{ p.name }} to sheet</span>
                  <input
                    type="text"
                    data-testid="person-transfer-to"
                    placeholder="Sheet id"
                    #transferTo
                    (input)="clearRowError(p.id)"
                  />
                </label>
                <button
                  type="button"
                  data-testid="person-transfer"
                  [attr.aria-label]="'Transfer ' + p.name + ' to the sheet entered'"
                  [disabled]="transferring() === p.id"
                  (click)="transfer(p.id, transferTo)"
                >
                  Transfer
                </button>
                <button
                  type="button"
                  data-testid="person-transfer-undo"
                  [attr.aria-label]="'Undo the transfer of ' + p.name + ' to this sheet'"
                  [disabled]="transferring() === p.id"
                  (click)="transferUndo(p.id)"
                >
                  Undo transfer
                </button>
                @if (patronError()?.id === p.id) {
                  <p role="alert" data-testid="person-patron-error">{{ patronError()?.message }}</p>
                }
                @if (rowError()?.id === p.id) {
                  <p role="alert" data-testid="person-error">{{ rowError()?.message }}</p>
                }
              </td>
            </tr>
          }
        </tbody>
      </table>
      <div class="bulk-grade">
        <label for="bulk-grade">Grade</label>
        <select id="bulk-grade" data-testid="bulk-grade" #bulkGradeSel (change)="bulkGradeError.set('')">
          @for (g of grades(); track g) {
            <option [value]="g">{{ g }}</option>
          }
        </select>
        <label for="bulk-grade-from">From</label>
        <input
          id="bulk-grade-from"
          type="date"
          data-testid="bulk-grade-from"
          #bulkGradeFrom
          (input)="bulkGradeError.set('')"
        />
        <button
          type="button"
          data-testid="bulk-grade-apply"
          [disabled]="bulkGrading()"
          (click)="bulkGrade(bulkGradeSel.value, bulkGradeFrom.value)"
        >
          Grade selected people
        </button>
        @if (bulkGraded() !== null) {
          <p role="status">Changed: <strong data-testid="bulk-graded">{{ bulkGraded() }}</strong></p>
        }
        @if (bulkGradeError()) {
          <p role="alert" data-testid="person-error">{{ bulkGradeError() }}</p>
        }
      </div>
      <div class="bulk-retire">
        <label for="bulk-retire-date">Retire from</label>
        <input
          id="bulk-retire-date"
          type="date"
          data-testid="bulk-retire-date"
          #bulkRetireDate
          (input)="bulkRetireError.set('')"
        />
        <button
          type="button"
          data-testid="bulk-retire"
          [disabled]="bulkRetiring()"
          (click)="bulkRetire(bulkRetireDate.value)"
        >
          Retire selected people
        </button>
        @if (bulkRetired() !== null) {
          <p role="status">Retired: <strong data-testid="bulk-retired">{{ bulkRetired() }}</strong></p>
        }
        @if (bulkRetireError()) {
          <p role="alert" data-testid="person-error">{{ bulkRetireError() }}</p>
        }
      </div>
      <div class="bulk-hold">
        <label for="bulk-hold-from">Hold from</label>
        <input
          id="bulk-hold-from"
          type="date"
          data-testid="bulk-hold-from"
          #bulkHoldFrom
          (input)="bulkHoldError.set('')"
        />
        <label for="bulk-hold-to">to</label>
        <input
          id="bulk-hold-to"
          type="date"
          data-testid="bulk-hold-to"
          #bulkHoldTo
          (input)="bulkHoldError.set('')"
        />
        <button
          type="button"
          data-testid="bulk-hold"
          [disabled]="bulkHolding()"
          (click)="bulkHold(bulkHoldFrom.value, bulkHoldTo.value)"
        >
          Hold selected people
        </button>
        @if (bulkHeld() !== null) {
          <p role="status">Held: <strong data-testid="bulk-held">{{ bulkHeld() }}</strong></p>
        }
        @if (bulkHoldError()) {
          <p role="alert" data-testid="person-error">{{ bulkHoldError() }}</p>
        }
      </div>
      <div class="bulk-open">
        <button type="button" data-testid="bulk-open" [disabled]="bulkOpening()" (click)="bulkOpen()">
          Open selected claims
        </button>
        @if (bulkResult(); as r) {
          <p role="status">
            Opened: <strong data-testid="bulk-opened">{{ r.opened }}</strong>
            Refused: <strong data-testid="bulk-refused">{{ r.refused }}</strong>
          </p>
        }
        @if (bulkError()) {
          <p role="alert" data-testid="bulk-open-error">{{ bulkError() }}</p>
        }
      </div>
      <div class="bulk-settle">
        <button type="button" data-testid="bulk-settle" [disabled]="bulkSettling()" (click)="bulkSettle()">
          Settle selected claims
        </button>
        <span>Last batch: <strong data-testid="bulk-settle-batch">{{ claims.lastBatch() ?? '' }}</strong></span>
        @if (bulkSettleResult(); as r) {
          <p role="status">
            Settled: <strong data-testid="bulk-settled">{{ r.settled }}</strong>
            Refused: <strong data-testid="bulk-settle-refused">{{ r.refused }}</strong>
          </p>
        }
        @if (bulkSettleError()) {
          <p role="alert" data-testid="bulk-settle-error">{{ bulkSettleError() }}</p>
        }
      </div>
      <div class="bulk-void">
        @if (voidReasons.list().length) {
          <label for="bulk-void-reason">Void reason</label>
          <select id="bulk-void-reason" data-testid="bulk-void-reason" (change)="setBulkVoidReason($any($event.target).value)">
            <option value="">Choose a reason…</option>
            @for (r of voidReasons.list(); track r.reason) {
              <option [value]="r.reason" [selected]="bulkVoidReason() === r.reason">{{ r.reason }}</option>
            }
          </select>
        }
        <button type="button" data-testid="bulk-void" [disabled]="bulkVoiding()" (click)="bulkVoid()">
          Void selected claims
        </button>
        @if (bulkVoidResult(); as r) {
          <p role="status">
            Voided: <strong data-testid="bulk-voided">{{ r.voided }}</strong>
            Refused: <strong data-testid="bulk-void-refused">{{ r.refused }}</strong>
          </p>
        }
        @if (bulkVoidError()) {
          <p role="alert" data-testid="bulk-void-error">{{ bulkVoidError() }}</p>
        }
      </div>
      <div class="bulk-reassign">
        <label for="bulk-reassign-to">Move selected claims to</label>
        <select id="bulk-reassign-to" data-testid="bulk-reassign-to" #bulkReassignSel (change)="bulkReassignError.set('')">
          <option value="">Choose a person…</option>
          @for (p of people.list(); track p.id) {
            <option [value]="p.id">{{ p.name }}</option>
          }
        </select>
        <button
          type="button"
          data-testid="bulk-reassign"
          [disabled]="bulkReassigning()"
          (click)="bulkReassign(bulkReassignSel.value)"
        >
          Move selected claims
        </button>
        @if (bulkReassignResult(); as r) {
          <p role="status">
            Moved: <strong data-testid="bulk-reassigned">{{ r.reassigned }}</strong>
            Refused: <strong data-testid="bulk-reassign-refused">{{ r.refused }}</strong>
          </p>
        }
        @if (bulkReassignError()) {
          <p role="alert" data-testid="bulk-reassign-error">{{ bulkReassignError() }}</p>
        }
      </div>
      <div class="bulk-redate">
        <label for="bulk-redate-date">Re-date selected claims to</label>
        <input
          id="bulk-redate-date"
          type="date"
          data-testid="bulk-redate-date"
          #bulkRedateDate
          (input)="bulkRedateError.set('')"
        />
        <button
          type="button"
          data-testid="bulk-redate"
          [disabled]="bulkRedating()"
          (click)="bulkRedate(bulkRedateDate.value)"
        >
          Re-date selected claims
        </button>
        @if (bulkRedateResult(); as r) {
          <p role="status">
            Re-dated: <strong data-testid="bulk-redated">{{ r.redated }}</strong>
            Refused: <strong data-testid="bulk-redate-refused">{{ r.refused }}</strong>
          </p>
        }
        @if (bulkRedateError()) {
          <p role="alert" data-testid="bulk-redate-error">{{ bulkRedateError() }}</p>
        }
      </div>
      <p>Claimed total: <strong data-testid="rollup-claimed-total">{{ (total()) | fig }}</strong></p>
      <p>Due total: <strong data-testid="rollup-due-total">{{ (dueRollup()) | fig }}</strong></p>
      <p>Due aged 0–30 days: <strong data-testid="rollup-aged-0-30">{{ (money(agedRollup().d30)) | fig }}</strong></p>
      <p>Due aged 31–60 days: <strong data-testid="rollup-aged-31-60">{{ (money(agedRollup().d60)) | fig }}</strong></p>
      <p>Due aged 61+ days: <strong data-testid="rollup-aged-61">{{ (money(agedRollup().d61)) | fig }}</strong></p>
      <p>Settled total: <strong data-testid="rollup-settled-total">{{ (money(splitRollup().settled)) | fig }}</strong></p>
      <p>Open total: <strong data-testid="rollup-open-total">{{ (money(splitRollup().open)) | fig }}</strong></p>
      <p>Overdue claims: <strong data-testid="rollup-overdue-count">{{ overdueRollup().count }}</strong></p>
      <p>Overdue total: <strong data-testid="rollup-overdue-total">{{ (money(overdueRollup().cents)) | fig }}</strong></p>
      <p>Cut total: <strong data-testid="rollup-cut-total">{{ (money(cutRollup())) | fig }}</strong></p>
    </section>
  `,
})
export class PeopleList {
  protected readonly columns = inject(PeopleColumns);
  protected readonly columnChoices = [
    { key: 'claimed', label: 'Claimed' },
    { key: 'due-total', label: 'Due' },
    { key: 'statement-count', label: 'Statements' },
    { key: 'stated-total', label: 'Last stated' },
    { key: 'statement-date', label: 'Stated on' },
    { key: 'overdue-count', label: 'Overdue' },
    { key: 'overdue-total', label: 'Overdue total' },
    { key: 'score', label: 'Score' },
    { key: 'patrons', label: 'Patrons' },
    { key: 'backing', label: 'Backing' },
    { key: 'hold', label: 'On hold' },
    { key: 'retired', label: 'Retired' },
    { key: 'terms', label: 'Terms' },
    { key: 'contact', label: 'Contact' },
    { key: 'aliases', label: 'Aliases' },
    { key: 'excess', label: 'Excess' },
  ] as const;
  /** Whether this user's screen shows the people-list column `key`. */
  protected col(key: string): boolean {
    return !this.columns.hidden().has(key);
  }
  protected readonly people = inject(People);
  protected readonly statements = inject(Statements);
  private readonly pools = inject(Pools);
  /** The refusal of the last action taken on a person's row, shown on that row. */
  protected readonly rowError = signal<{ id: number; message: string } | null>(null);
  protected readonly stating = signal<number | null>(null);
  protected readonly retiring = signal<number | null>(null);
  protected readonly grading = signal<number | null>(null);
  protected readonly merging = signal<number | null>(null);
  protected readonly transferring = signal<number | null>(null);
  protected readonly holding = signal<number | null>(null);
  protected readonly flagging = signal<number | null>(null);
  protected readonly approving = signal<number | null>(null);
  protected readonly watching = signal<number | null>(null);
  protected readonly moving = signal<number | null>(null);
  /** The refusal of the last patron added on a person's row, shown on that row. */
  protected readonly patronError = signal<{ id: number; message: string } | null>(null);
  protected readonly patroning = signal<number | null>(null);

  protected readonly aliasing = signal<number | null>(null);

  /** The person's aliases, sorted as names are compared, comma and space separated. */
  /** The person's timeline: one line per dated thing about them, by date, and on one date their
   *  grade changes, then claims, then holds, then retirements, then unretirements (ties by text). */
  protected timelineOf(p: Person): string[] {
    const items: { date: string; rank: number; text: string }[] = [];
    const add = (date: string | null | undefined, rank: number, text: string) => {
      if (date) items.push({ date, rank, text: `${date} ${text}` });
    };
    for (const g of p.grades ?? []) add(g.from, 0, `grade ${g.grade}`);
    for (const c of this.claims.byPerson().get(p.id) ?? []) add(c.date, 1, `claim ${c.amount} ${c.status}`);
    for (const h of p.holds ?? []) add(h.from, 2, h.to ? `hold to ${h.to}` : 'hold');
    for (const r of p.retirements ?? []) {
      add(r.from, 3, 'retired');
      add(r.to, 4, 'unretired');
    }
    add(p.retiredFrom, 3, 'retired');
    items.sort((a, b) =>
      a.date < b.date ? -1 : a.date > b.date ? 1 : a.rank !== b.rank ? a.rank - b.rank : a.text < b.text ? -1 : a.text > b.text ? 1 : 0,
    );
    return items.map((i) => i.text);
  }

  protected aliasNames(p: Person): string {
    return [...(p.aliases ?? [])]
      .sort((a, b) => {
        const x = a.trim().toLowerCase();
        const y = b.trim().toLowerCase();
        return x < y ? -1 : x > y ? 1 : 0;
      })
      .join(', ');
  }

  /** Add the alias entered to the person; a refusal is shown on the row. */
  protected async addAlias(personId: number, input: HTMLInputElement): Promise<void> {
    if (this.aliasing() !== null) return;
    this.rowError.set(null);
    this.clearPatronError(personId);
    const alias = input.value.trim();
    if (!alias) {
      this.rowError.set({ id: personId, message: 'Enter an alias.' });
      return;
    }
    this.aliasing.set(personId);
    try {
      await this.people.addAlias(personId, alias);
      input.value = '';
    } catch (err) {
      this.rowError.set({ id: personId, message: errorMessage(err, 'Could not add the alias.') });
    } finally {
      this.aliasing.set(null);
    }
  }

  /** Each person's cut total in cents (see DueTotals.cutByPerson). */
  protected readonly cutTotals = inject(DueTotals).cutByPerson;

  /** The sheet's cut total in cents: everyone's cut total (0 with none) added up, trimmed (see
   *  trimmedSum). */
  protected readonly cutRollup = computed(() => {
    const cuts = this.cutTotals();
    return trimmedSum(this.people.list().map((p) => cuts.get(p.id) ?? 0));
  });

  private readonly byId = computed(() => new Map(this.people.list().map((p) => [p.id, p])));

  /** The other people on the sheet the person could still name as a patron. */
  protected patronOptions(p: Person): Person[] {
    return this.people.list().filter((o) => o.id !== p.id && !p.patrons.includes(o.id));
  }

  /** The person's patrons as "<name> (<grade in force today>) <share>", sorted by name, comma and
   *  space separated. */
  protected patronNames(p: Person): string {
    const byId = this.byId();
    const shares = patronShares(p.patrons.length);
    return p.patrons
      .map((id, i) => ({ patron: byId.get(id), share: shares[i] }))
      .filter((x): x is { patron: Person; share: number } => !!x.patron?.name)
      .sort((a, b) => (a.patron.name < b.patron.name ? -1 : a.patron.name > b.patron.name ? 1 : 0))
      .map((x) => `${x.patron.name} (${this.gradeToday(x.patron)}) ${money(x.share)}`)
      .join(', ');
  }

  /** How far the person's figures add up above the sheet's cap, in cents; 0 when not above it. */
  protected excessOf(personId: number): number {
    return this.excess().get(personId) ?? 0;
  }

  /** The sum over the person's patrons of the patron's settled figures over their SETTLED claims
   *  dated within the 90 days up to and including the sheet's today (each at its frozen figure)
   *  times the patron's share / 100, rounded half to even; 0.00 with none. */
  protected backing(p: Person): string {
    const settled = this.recentSettled();
    const shares = patronShares(p.patrons.length);
    let n = 0n;
    p.patrons.forEach((id, i) => (n += BigInt(settled.get(id) ?? 0) * BigInt(shares[i])));
    return money(divHalfEven(n, 10000n));
  }

  protected clearPatronError(personId: number): void {
    if (this.patronError()?.id === personId) this.patronError.set(null);
  }

  /** Name the chosen person as a patron; a refusal is shown on the row. */
  protected async addPatron(personId: number, select: HTMLSelectElement): Promise<void> {
    if (this.patroning() !== null) return;
    this.patronError.set(null);
    this.rowError.set(null);
    const patronId = Number(select.value);
    if (!select.value || !Number.isFinite(patronId)) {
      this.patronError.set({ id: personId, message: 'Choose a patron.' });
      return;
    }
    this.patroning.set(personId);
    try {
      await this.people.addPatron(personId, patronId);
      select.value = '';
    } catch (err) {
      this.patronError.set({ id: personId, message: errorMessage(err, 'Could not add the patron.') });
    } finally {
      this.patroning.set(null);
    }
  }

  /** The people listed: retired people only when "show retired" is on. Totals count everyone. */
  protected readonly shown = computed(() => {
    const all = this.people.showRetired() ? this.people.list() : this.people.list().filter((p) => !p.retiredFrom);
    const visible = this.visibleIds();
    const listed = visible === null ? all : all.filter((p) => visible.has(p.id));
    return sortPeople(listed, this.sortKey(), (p) => this.gradeToday(p), (id) => this.dueTotals().get(id));
  });

  /** The ids a restricted user may see on the list (their own person, found by name or alias, and
   *  the leads and members of the crews that person leads or belongs to, plus anyone they added on
   *  this screen since the sheet was loaded); null when the user sees
   *  everyone. While the user's role is not yet known no row is shown. */
  private readonly visibleIds = computed<ReadonlySet<number> | null>(() => {
    const restricted = this.settings.restricted();
    if (restricted === false) return null;
    const out = new Set<number>();
    const user = this.session.user();
    if (restricted === null || !user) return out;
    // Someone this user just added stays on their screen until the sheet is loaded again.
    this.people.addedHere().forEach((id) => out.add(id));
    const key = user.trim().toLowerCase();
    const named = (n: string) => n.trim().toLowerCase() === key;
    const me = this.people.list().find((p) => named(p.name) || (p.aliases ?? []).some(named));
    if (!me) return out;
    out.add(me.id);
    for (const c of this.crews.list()) {
      const ids = [...(c.lead ? [c.lead.personId] : []), ...c.members.map((m) => m.personId)];
      if (ids.includes(me.id)) ids.forEach((id) => out.add(id));
    }
    return out;
  });
  private readonly crews = inject(Crews);

  /** How this user's screen orders the list; only what is shown changes, never the list order. */
  protected readonly sortKey = signal<SortKey>('added');

  protected sortValue(e: Event): SortKey {
    const v = (e.target as HTMLSelectElement).value;
    return v === 'name' || v === 'grade' || v === 'due-total' ? v : 'added';
  }

  protected checked(e: Event): boolean {
    return (e.target as HTMLInputElement).checked;
  }

  protected clearRowError(personId: number): void {
    if (this.rowError()?.id === personId) this.rowError.set(null);
  }

  /** Swap the person with the one above or below in the list; a refusal is shown on their row. */
  protected async move(personId: number, direction: 'up' | 'down'): Promise<void> {
    if (this.moving() !== null) return;
    this.rowError.set(null);
    this.clearPatronError(personId);
    this.moving.set(personId);
    try {
      await this.people.move(personId, direction);
    } catch (err) {
      this.rowError.set({ id: personId, message: errorMessage(err, 'Could not move the person.') });
    } finally {
      this.moving.set(null);
    }
  }

  /** Record the chosen grade from the sheet's today, exactly as the person form would save it with
   *  the person's other values unchanged; a refusal is shown on their row. */
  protected async saveGrade(p: Person, grade: string): Promise<void> {
    if (this.grading() !== null) return;
    this.rowError.set(null);
    this.clearPatronError(p.id);
    this.grading.set(p.id);
    try {
      await this.people.edit(
        p.id,
        p.version,
        p.name,
        grade,
        '',
        p.terms == null ? '' : String(p.terms),
        p.contact ?? '',
        (p.tags ?? []).join(', '),
      );
    } catch (err) {
      this.rowError.set({ id: p.id, message: errorMessage(err, 'Could not save the grade.') });
    } finally {
      this.grading.set(null);
    }
  }

  /** Unretire the person on the sheet's today; a refusal (they are not retired) is shown on their row. */
  protected async unretire(personId: number): Promise<void> {
    if (this.retiring() !== null) return;
    this.rowError.set(null);
    this.clearPatronError(personId);
    this.retiring.set(personId);
    try {
      await this.people.unretire(personId);
    } catch (err) {
      this.rowError.set({ id: personId, message: errorMessage(err, 'Could not unretire the person.') });
    } finally {
      this.retiring.set(null);
    }
  }

  /** Retire the person from the date entered (blank: the sheet's today); a refusal is shown on their row. */
  protected async retire(personId: number, date: string): Promise<void> {
    if (this.retiring() !== null) return;
    this.rowError.set(null);
    this.clearPatronError(personId);
    this.retiring.set(personId);
    try {
      await this.people.retire(personId, date.trim());
    } catch (err) {
      this.rowError.set({ id: personId, message: errorMessage(err, 'Could not retire the person.') });
    } finally {
      this.retiring.set(null);
    }
  }

  /** Merge the person into the chosen person; a refusal is shown on the row. */
  protected async merge(personId: number, select: HTMLSelectElement): Promise<void> {
    if (this.merging() !== null) return;
    this.rowError.set(null);
    this.clearPatronError(personId);
    const intoId = Number(select.value);
    if (!select.value || !Number.isFinite(intoId)) {
      this.rowError.set({ id: personId, message: 'Choose the person to merge into.' });
      return;
    }
    this.merging.set(personId);
    const sheet = this.session.sheetId();
    try {
      await this.people.merge(personId, intoId);
    } catch (err) {
      this.rowError.set({ id: personId, message: errorMessage(err, 'Could not merge the person.') });
      this.merging.set(null);
      return;
    }
    try {
      if (sheet) {
        // the merged person's claims and memberships are the other's now; the row goes last
        await Promise.all([this.claims.refetch(sheet), this.pools.reload(sheet)]);
        this.statements.drop(personId);
        await this.people.refetch(sheet);
      }
    } catch {
      // could not re-read: load the whole sheet again
      this.session.loads.update((n) => n + 1);
    } finally {
      this.merging.set(null);
    }
  }

  /** Undo the last merge into the person; a refusal is shown on the row. */
  protected async mergeUndo(personId: number): Promise<void> {
    if (this.merging() !== null) return;
    this.rowError.set(null);
    this.clearPatronError(personId);
    this.merging.set(personId);
    const sheet = this.session.sheetId();
    try {
      await this.people.mergeUndo(personId);
    } catch (err) {
      this.rowError.set({ id: personId, message: errorMessage(err, 'Could not undo the merge.') });
      this.merging.set(null);
      return;
    }
    try {
      if (sheet) {
        // the claims that came from the merged person are theirs again; they are back at the end
        await Promise.all([this.claims.refetch(sheet), this.pools.reload(sheet)]);
        this.statements.drop(personId);
        await this.people.refetch(sheet);
      }
    } catch {
      this.session.loads.update((n) => n + 1);
    } finally {
      this.merging.set(null);
    }
  }

  /** Transfer the person to the sheet whose id was entered; a refusal is shown on the row. */
  protected async transfer(personId: number, input: HTMLInputElement): Promise<void> {
    if (this.transferring() !== null) return;
    this.rowError.set(null);
    this.clearPatronError(personId);
    const to = input.value.trim();
    if (!to) {
      this.rowError.set({ id: personId, message: 'Enter the id of the sheet to transfer to.' });
      return;
    }
    this.transferring.set(personId);
    const sheet = this.session.sheetId();
    try {
      await this.people.transfer(personId, to);
    } catch (err) {
      this.rowError.set({ id: personId, message: errorMessage(err, 'Could not transfer the person.') });
      this.transferring.set(null);
      return;
    }
    try {
      if (sheet) {
        // the person left with their claims, patron links and pool memberships
        await Promise.all([this.claims.refetch(sheet), this.pools.reload(sheet)]);
        this.statements.drop(personId);
        await this.people.refetch(sheet);
      }
    } catch {
      this.session.loads.update((n) => n + 1);
    } finally {
      this.transferring.set(null);
    }
  }

  /** Undo the transfer that brought the person here; a refusal is shown on the row. */
  protected async transferUndo(personId: number): Promise<void> {
    if (this.transferring() !== null) return;
    this.rowError.set(null);
    this.clearPatronError(personId);
    this.transferring.set(personId);
    const sheet = this.session.sheetId();
    try {
      await this.people.transferUndo(personId);
    } catch (err) {
      this.rowError.set({ id: personId, message: errorMessage(err, 'Could not undo the transfer.') });
      this.transferring.set(null);
      return;
    }
    try {
      if (sheet) {
        await Promise.all([this.claims.refetch(sheet), this.pools.reload(sheet)]);
        this.statements.drop(personId);
        await this.people.refetch(sheet);
      }
    } catch {
      this.session.loads.update((n) => n + 1);
    } finally {
      this.transferring.set(null);
    }
  }

  /** Start or stop watching the person as the signed-in user; a refusal is shown on their row. */
  protected async watch(personId: number, on: boolean): Promise<void> {
    if (this.watching() !== null) return;
    this.rowError.set(null);
    this.clearPatronError(personId);
    this.watching.set(personId);
    try {
      await this.people.watch(personId, on);
    } catch (err) {
      this.rowError.set({ id: personId, message: errorMessage(err, 'Could not change watching the person.') });
    } finally {
      this.watching.set(null);
    }
  }

  /** The reason of the person's flag while it is in force on the sheet's today; '' otherwise. */
  protected flagShown(p: Person): string {
    return flagShownOn(p, this.session.today());
  }

  /** Flag the person with the reason entered until the date entered; a refusal is shown on their row. */
  protected async flag(personId: number, reason: string, until: string): Promise<void> {
    if (this.flagging() !== null) return;
    this.rowError.set(null);
    this.clearPatronError(personId);
    this.flagging.set(personId);
    try {
      await this.people.flag(personId, reason.trim(), until.trim());
    } catch (err) {
      this.rowError.set({ id: personId, message: errorMessage(err, 'Could not flag the person.') });
    } finally {
      this.flagging.set(null);
    }
  }

  /** Name the user entered as the person's approver; a refusal is shown on their row. */
  protected async setApprover(personId: number, approver: string): Promise<void> {
    if (this.approving() !== null) return;
    this.rowError.set(null);
    this.clearPatronError(personId);
    this.approving.set(personId);
    try {
      await this.people.setApprover(personId, approver.trim());
    } catch (err) {
      this.rowError.set({ id: personId, message: errorMessage(err, 'Could not set the approver.') });
    } finally {
      this.approving.set(null);
    }
  }

  /** Add a hold on the person from the dates entered (blank from: the sheet's today; blank to:
   *  open-ended); a refusal is shown on their row. */
  protected async hold(personId: number, from: string, to: string): Promise<void> {
    if (this.holding() !== null) return;
    this.rowError.set(null);
    this.clearPatronError(personId);
    this.holding.set(personId);
    try {
      await this.people.hold(personId, from.trim(), to.trim());
    } catch (err) {
      this.rowError.set({ id: personId, message: errorMessage(err, 'Could not hold the person.') });
    } finally {
      this.holding.set(null);
    }
  }

  /** Take the person's statement, as of the date entered beside it (blank: now); a refusal is shown on their row. */
  protected async statement(personId: number, asOfInput: HTMLInputElement): Promise<void> {
    if (this.stating() !== null) return;
    this.rowError.set(null);
    this.clearPatronError(personId);
    this.stating.set(personId);
    try {
      await this.statements.take(personId, asOfInput.value.trim());
    } catch (err) {
      this.rowError.set({ id: personId, message: errorMessage(err, 'Could not take the statement.') });
    } finally {
      // the date entered belongs to this attempt only: it never carries into the next one
      asOfInput.value = '';
      this.stating.set(null);
    }
  }

  /** Cancel the person's last statement; a refusal is shown on their row. */
  protected async unstate(personId: number): Promise<void> {
    if (this.stating() !== null) return;
    this.rowError.set(null);
    this.clearPatronError(personId);
    this.stating.set(personId);
    try {
      await this.statements.cancel(personId);
    } catch (err) {
      this.rowError.set({ id: personId, message: errorMessage(err, 'Could not cancel the statement.') });
    } finally {
      this.stating.set(null);
    }
  }
  protected readonly claims = inject(Claims);
  /** How many the last bulk open opened and refused; cleared while the next one runs. */
  protected readonly bulkResult = signal<{ opened: number; refused: number } | null>(null);
  protected readonly bulkError = signal('');
  protected readonly bulkOpening = signal(false);

  /** Open the selected claims together; a failure of the whole request is shown as an error. */
  protected async bulkOpen(): Promise<void> {
    if (this.bulkOpening()) return;
    this.bulkResult.set(null);
    this.bulkError.set('');
    this.bulkOpening.set(true);
    try {
      this.bulkResult.set(await this.claims.bulkOpen());
    } catch (err) {
      this.bulkError.set(errorMessage(err, 'Could not open the claims.'));
    } finally {
      this.bulkOpening.set(false);
    }
  }
  /** How many the last bulk settle settled and refused; cleared while the next one runs. */
  protected readonly bulkSettleResult = signal<{ settled: number; refused: number } | null>(null);
  protected readonly bulkSettleError = signal('');
  protected readonly bulkSettling = signal(false);

  /** Settle the selected claims together; a failure of the whole request is shown as an error. */
  protected readonly grades = inject(Grades).codes;
  /** How many people the last bulk grade changed; null while it runs or before the first. */
  protected readonly bulkGraded = signal<number | null>(null);
  protected readonly bulkGradeError = signal('');
  protected readonly bulkGrading = signal(false);

  /** Give the ticked people a grade from a date together; shows how many were changed. */
  protected async bulkGrade(grade: string, from: string): Promise<void> {
    if (this.bulkGrading()) return;
    this.bulkGraded.set(null);
    this.bulkGradeError.set('');
    this.bulkRetireError.set('');
    this.bulkHoldError.set('');
    this.rowError.set(null);
    this.bulkGrading.set(true);
    try {
      this.bulkGraded.set(await this.people.bulkGrade(grade, from.trim()));
    } catch (err) {
      this.bulkGradeError.set(errorMessage(err, 'Could not grade the people.'));
    } finally {
      this.bulkGrading.set(false);
    }
  }

  /** How many people the last bulk retire retired; null while it runs or before the first. */
  protected readonly bulkRetired = signal<number | null>(null);
  protected readonly bulkRetireError = signal('');
  protected readonly bulkRetiring = signal(false);

  /** Retire the ticked people from a date together; shows how many were retired. */
  protected async bulkRetire(date: string): Promise<void> {
    if (this.bulkRetiring()) return;
    this.bulkRetired.set(null);
    this.bulkRetireError.set('');
    this.bulkGradeError.set('');
    this.bulkHoldError.set('');
    this.rowError.set(null);
    this.bulkRetiring.set(true);
    try {
      this.bulkRetired.set(await this.people.bulkRetire(date.trim()));
    } catch (err) {
      this.bulkRetireError.set(errorMessage(err, 'Could not retire the people.'));
    } finally {
      this.bulkRetiring.set(false);
    }
  }

  /** How many people the last bulk hold held; null while it runs or before the first. */
  protected readonly bulkHeld = signal<number | null>(null);
  protected readonly bulkHoldError = signal('');
  protected readonly bulkHolding = signal(false);

  /** Hold the ticked people from a from-date to an optional to-date together; shows how many were held. */
  protected async bulkHold(from: string, to: string): Promise<void> {
    if (this.bulkHolding()) return;
    this.bulkHeld.set(null);
    this.bulkHoldError.set('');
    this.bulkGradeError.set('');
    this.bulkRetireError.set('');
    this.rowError.set(null);
    this.bulkHolding.set(true);
    try {
      this.bulkHeld.set(await this.people.bulkHold(from.trim(), to.trim()));
    } catch (err) {
      this.bulkHoldError.set(errorMessage(err, 'Could not hold the people.'));
    } finally {
      this.bulkHolding.set(false);
    }
  }

  protected async bulkSettle(): Promise<void> {
    if (this.bulkSettling()) return;
    this.bulkSettleResult.set(null);
    this.bulkSettleError.set('');
    this.bulkSettling.set(true);
    try {
      this.bulkSettleResult.set(await this.claims.bulkSettle());
    } catch (err) {
      this.bulkSettleError.set(errorMessage(err, 'Could not settle the claims.'));
    } finally {
      this.bulkSettling.set(false);
    }
  }
  protected readonly voidReasons = inject(VoidReasons);
  /** How many the last bulk void voided and refused; cleared while the next one runs. */
  protected readonly bulkVoidResult = signal<{ voided: number; refused: number } | null>(null);
  protected readonly bulkVoidError = signal('');
  protected readonly bulkVoiding = signal(false);
  /** The reason chosen for the next bulk void; blank for none. */
  protected readonly bulkVoidReason = signal('');

  protected setBulkVoidReason(reason: string): void {
    this.bulkVoidReason.set(reason);
    this.bulkVoidError.set('');
  }

  /** Void the selected claims together with the chosen reason; a failure of the whole request is shown as an error. */
  protected async bulkVoid(): Promise<void> {
    const reason = this.voidReasons.list().some((r) => r.reason === this.bulkVoidReason()) ? this.bulkVoidReason() : '';
    if (this.bulkVoiding()) return;
    this.bulkVoidResult.set(null);
    this.bulkVoidError.set('');
    this.bulkVoiding.set(true);
    try {
      this.bulkVoidResult.set(await this.claims.bulkVoid(reason));
      void this.voidReasons.reload();
    } catch (err) {
      this.bulkVoidError.set(errorMessage(err, 'Could not void the claims.'));
    } finally {
      this.bulkVoiding.set(false);
    }
  }
  /** How many the last bulk move moved and refused; cleared while the next one runs. */
  protected readonly bulkReassignResult = signal<{ reassigned: number; refused: number } | null>(null);
  protected readonly bulkReassignError = signal('');
  protected readonly bulkReassigning = signal(false);

  /** Move the selected claims to the chosen person together; a failure of the whole request is shown as an error. */
  protected async bulkReassign(personId: string): Promise<void> {
    if (this.bulkReassigning()) return;
    this.bulkReassignResult.set(null);
    this.bulkReassignError.set('');
    if (!personId) {
      this.bulkReassignError.set('Choose the person to move the claims to.');
      return;
    }
    this.bulkReassigning.set(true);
    try {
      this.bulkReassignResult.set(await this.claims.bulkReassign(Number(personId)));
    } catch (err) {
      this.bulkReassignError.set(errorMessage(err, 'Could not move the claims.'));
    } finally {
      this.bulkReassigning.set(false);
    }
  }
  /** How many the last bulk re-date re-dated and refused; cleared while the next one runs. */
  protected readonly bulkRedateResult = signal<{ redated: number; refused: number } | null>(null);
  protected readonly bulkRedateError = signal('');
  protected readonly bulkRedating = signal(false);

  /** Re-date the selected claims to the entered date together; a failure of the whole request is shown as an error. */
  protected async bulkRedate(date: string): Promise<void> {
    if (this.bulkRedating()) return;
    this.bulkRedateResult.set(null);
    this.bulkRedateError.set('');
    this.bulkRedating.set(true);
    try {
      this.bulkRedateResult.set(await this.claims.bulkRedate(date.trim()));
    } catch (err) {
      this.bulkRedateError.set(errorMessage(err, 'Could not re-date the claims.'));
    } finally {
      this.bulkRedating.set(false);
    }
  }
  protected readonly total = computed(() => money(this.claims.totalCents()));

  /** Each person's due-total in cents; null (n/a) as the shared due-totals say. */
  private readonly dueTotals = inject(DueTotals).byPerson;
  private readonly recentSettled = inject(DueTotals).recentSettledByPerson;
  /** The sheet's periods, each shown as a column of per-person due-totals. */
  protected readonly periods = inject(Periods);
  protected readonly periodTotals = inject(DueTotals);

  /** The people who are active (an OPEN or PENDING claim that counts, dated in the last 30 days). */
  protected readonly activeIds = inject(DueTotals).activeIds;
  /** Each person's excess over the sheet's cap in cents. */
  private readonly excess = inject(DueTotals).excessByPerson;

  private readonly session = inject(Session);
  protected readonly money = money;

  /** The person's grade in force on the sheet's today. */
  protected gradeToday(p: Person): string {
    return gradeOn(p, this.session.today());
  }

  /** Each person's overdue claims that count: how many, and their due figures in cents. */
  private readonly overdues = inject(DueTotals).overdueByPerson;

  /** The sheet's overdue count and overdue-total: everyone's added up. */
  protected readonly overdueRollup = inject(DueTotals).sheetOverdue;

  /** Each person's due of OPEN and PENDING claims that count, split by age, in cents. */
  private readonly aged = inject(DueTotals).agedByPerson;

  protected agedOf(personId: number): { d30: number; d60: number; d61: number } {
    return this.aged().get(personId) ?? { d30: 0, d60: 0, d61: 0 };
  }

  /** Each person's settled-total and open-total in cents. */
  private readonly splits = inject(DueTotals).splitByPerson;

  /** The sheet's settled-total and open-total: everyone's added up, not trimmed. */
  protected readonly splitRollup = inject(DueTotals).sheetSplit;
  protected readonly agedRollup = inject(DueTotals).sheetAged;

  /** How many of each person's claims are in each status, keyed by person id then status. */
  private readonly statusCounts = computed(() => {
    const out = new Map<number, Map<string, number>>();
    for (const c of this.claims.list()) {
      let m = out.get(c.personId);
      if (!m) out.set(c.personId, (m = new Map()));
      m.set(c.status, (m.get(c.status) ?? 0) + 1);
    }
    return out;
  });

  /** How many of the person's claims are in the given status. */
  protected statusCountOf(personId: number, status: string): number {
    return this.statusCounts().get(personId)?.get(status) ?? 0;
  }

  protected splitOf(personId: number): { settled: number; open: number; scored: number } {
    return this.splits().get(personId) ?? { settled: 0, open: 0, scored: 0 };
  }

  /** The person's score: their settled figures (due of SETTLED claims that count and correct
   *  nothing) divided by 100,
   *  minus 5 for every overdue claim that counts, rounded half to even to a whole number. */
  protected scoreOf(personId: number): string {
    // In units of 1/10000 of the score: settled cents minus 5 * 100 * 100 per overdue claim.
    const n = this.splitOf(personId).scored - 50000 * this.overdueOf(personId).count;
    let q = Math.floor(n / 10000);
    const r = n - q * 10000;
    if (r > 5000 || (r === 5000 && q % 2 !== 0)) q++;
    return String(q === 0 ? 0 : q);
  }

  /** The person's band while both score thresholds are set: HIGH at or above the high one, MID at
   *  or above the mid one, else LOW; blank while either is blank. */
  protected bandOf(personId: number): string {
    const mid = this.settings.scoreMid();
    const high = this.settings.scoreHigh();
    if (!mid || !high) return '';
    const score = Number(this.scoreOf(personId));
    return score >= Number(high) ? 'HIGH' : score >= Number(mid) ? 'MID' : 'LOW';
  }

  protected overdueOf(personId: number): { count: number; cents: number } {
    return this.overdues().get(personId) ?? { count: 0, cents: 0 };
  }

  /** Everyone's due-total added up, skipping those shown as n/a. */
  private readonly sheetDueCents = inject(DueTotals).sheetDueCents;
  protected readonly dueRollup = computed(() => money(this.sheetDueCents()));

  /** The sum of the person's already-rounded claim due figures; n/a as in dueTotals. */
  protected dueTotal(personId: number): string {
    const v = this.dueTotals().get(personId);
    return v === null || v === undefined ? 'n/a' : money(v);
  }

  /** Download everyone (retired included), in list order, as CSV: name, grade in force today,
   *  retired-from date or nothing, and due-total as shown; taken once the sheet's reads have
   *  settled, so while an as-of date is set the figures are the as-of ones, and while a
   *  preview date is set they are the preview figures. */
  protected async exportCsv(): Promise<void> {
    await this.reads.settled();
    const lines = ['name,grade,retired-from,due-total'];
    for (const p of this.people.list()) {
      lines.push([p.name, this.gradeToday(p), p.retiredFrom ?? '', this.dueTotal(p.id)].map(csvField).join(','));
    }
    downloadCsv(lines, 'people.csv');
  }

  private readonly http = inject(HttpClient);

  /** Download the people of the sheet's whole tree as CSV: this sheet first (list order, figures as
   *  shown), then the tree's other sheets by sheet id, each in its list order, as the server reports. */
  protected async exportTree(): Promise<void> {
    await this.reads.settled();
    const sheet = this.session.sheetId() ?? '';
    const lines = ['sheet,name,grade,due-total'];
    for (const p of this.people.list()) {
      lines.push([sheet, p.name, this.gradeToday(p), this.dueTotal(p.id)].map(csvField).join(','));
    }
    const others = await firstValueFrom(
      this.http.get<{ sheet: string; name: string; grade: string | null; dueTotal: string | null }[]>(
        `/api/sheets/${encodeURIComponent(sheet)}/tree/people`,
      ),
    );
    for (const o of others) {
      lines.push([o.sheet, o.name, o.grade ?? '', o.dueTotal ?? 'n/a'].map(csvField).join(','));
    }
    downloadCsv(lines, 'tree-people.csv');
  }

  private readonly rates = inject(Rates);
  private readonly settings = inject(Settings);
  private readonly reads = inject(SheetReads);

  /** Download the period figures as CSV: one line per person (list order, retired included) and
   *  period (in the order added), with the figure and carried amount as the rows show them. */
  protected async exportPeriods(): Promise<void> {
    await this.reads.settled();
    const lines = ['person,period,figure,carried'];
    for (const p of this.people.list()) {
      for (const pd of this.periods.list()) {
        lines.push(
          [p.name, pd.name, this.periodTotals.personPeriodShown(pd, p.id), this.periodTotals.personPeriodCarried(pd, p.id)]
            .map(csvField)
            .join(','),
        );
      }
    }
    downloadCsv(lines, 'periods.csv');
  }

  /** Download every claim as CSV: people in list order (retired included), each person's claims
   *  oldest first, with number, date, amount, due, status and period as the screen shows them;
   *  taken once the sheet's reads have settled, so while an as-of date is set they are as of it, and while a preview date is set
   *  the due figures are the preview ones. */
  protected async exportClaims(): Promise<void> {
    await this.reads.settled();
    const lines = ['person,number,date,amount,due,status,period'];
    const byPerson = this.claims.byPerson();
    const chain = this.rates.chain();
    const floorOn = this.settings.floorOn();
    const late = this.settings.late();
    const periods = this.periods.list();
    for (const p of this.people.list()) {
      const list = [...(byPerson.get(p.id) ?? [])].reverse();
      for (const c of list) {
        const cents = claimDueCents(c, gradeOn(p, c.date), chain, floorOn, late);
        lines.push(
          [
            p.name,
            c.number === null || c.number === undefined ? '' : String(c.number),
            c.date,
            c.amount,
            cents === undefined ? 'n/a' : money(cents),
            c.status,
            periodOf(periods, c.dueBy)?.name ?? '',
          ]
            .map(csvField)
            .join(','),
        );
      }
    }
    downloadCsv(lines, 'claims.csv');
  }

  private readonly userLocale = inject(UserLocale);

  /** Download the person's row as CSV: a cell,value header, then one line per cell (name, grade,
   *  claimed, due-total, statement count, overdue total, hold, retired, aliases, score), each with
   *  the value as the row shows it; taken once the sheet's reads have settled. */
  protected async exportPerson(p: Person): Promise<void> {
    await this.reads.settled();
    const fig = (v: unknown) => showFigure(v, this.userLocale.locale());
    const cells: [string, string][] = [
      ['person-name', `${p.name} (${this.gradeToday(p)})`],
      ['person-grade', this.gradeToday(p)],
      ['person-claimed', fig(this.claimed(p.id))],
      ['person-due-total', fig(this.dueTotal(p.id))],
      ['person-statement-count', String(this.statements.byPerson().get(p.id)?.count ?? 0)],
      ['person-overdue-total', fig(money(this.overdueOf(p.id).cents))],
      ['person-hold', p.held ? 'yes' : 'no'],
      ['person-retired', p.retiredFrom ? 'yes' : 'no'],
      ['person-aliases', this.aliasNames(p)],
      ['person-score', String(this.scoreOf(p.id))],
    ];
    const lines = ['cell,value', ...cells.map((c) => c.map(csvField).join(','))];
    downloadCsv(lines, `person-${p.id}.csv`);
  }

  /** Download the person's last statement as CSV: each claim of theirs it binds, oldest first,
   *  with number, date, amount, the bound figure as the claim shows it, and status. */
  protected async exportStatement(p: Person): Promise<void> {
    await this.reads.settled();
    const lines = ['number,date,amount,figure,status'];
    const chain = this.rates.chain();
    const floorOn = this.settings.floorOn();
    const late = this.settings.late();
    const list = [...(this.claims.byPerson().get(p.id) ?? [])].filter((c) => bound(c)).reverse();
    for (const c of list) {
      const cents = claimDueCents(c, gradeOn(p, c.date), chain, floorOn, late);
      lines.push(
        [c.number ?? '', c.date, c.amount, cents === undefined ? 'n/a' : money(cents), c.status].map(csvField).join(','),
      );
    }
    downloadCsv(lines, `statement-${p.name}.csv`);
  }

  protected claimed(personId: number): string {
    return money(this.claims.claimedCents().get(personId) ?? 0);
  }
}

/** A CSV field: wrapped in double quotes (inner quotes doubled) when it holds a comma, quote or line break. */
/** The patrons' shares in hundredths, in the order they were named: 100.00 split equally, each
 *  share rounded half to even to two decimals, the remainder going to the first-named. */
export function patronShares(count: number): number[] {
  if (count <= 0) return [];
  const each = Number(divHalfEven(10000n, BigInt(count)));
  const shares = new Array<number>(count).fill(each);
  shares[0] = 10000 - each * (count - 1);
  return shares;
}

/** n / d (d > 0) rounded half to even; a negative n rounds its size the same way. */
function divHalfEven(n: bigint, d: bigint): number {
  if (n < 0n) return -divHalfEven(-n, d);
  const q = n / d;
  const r2 = (n % d) * 2n;
  return Number(r2 > d || (r2 === d && q % 2n === 1n) ? q + 1n : q);
}

type SortKey = 'added' | 'name' | 'grade' | 'due-total';

/** The people in the order of the key; equal keys keep list order (the sort is stable). Names
 *  compare trimmed and lower-cased; a due-total of n/a goes last. */
function sortPeople(
  list: Person[],
  key: SortKey,
  grade: (p: Person) => string,
  due: (id: number) => number | null | undefined,
): Person[] {
  if (key === 'added') return list;
  const cmp = (x: string, y: string) => (x < y ? -1 : x > y ? 1 : 0);
  const out = [...list];
  if (key === 'name') {
    out.sort((a, b) => cmp(a.name.trim().toLowerCase(), b.name.trim().toLowerCase()));
  } else if (key === 'grade') {
    out.sort((a, b) => cmp(grade(a), grade(b)));
  } else {
    const val = (p: Person) => {
      const v = due(p.id);
      return v === null || v === undefined ? Number.POSITIVE_INFINITY : v;
    };
    out.sort((a, b) => {
      const x = val(a);
      const y = val(b);
      return x === y ? 0 : x < y ? -1 : 1;
    });
  }
  return out;
}
