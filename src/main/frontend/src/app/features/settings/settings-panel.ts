import { Grades } from '../grades/grades';
import { FigPipe } from '../../core/locale';
import { Component, inject, linkedSignal, signal } from '@angular/core';
import { errorMessage } from '../../core/session';
import { PERM_ACTIONS, Settings } from './settings';
import { GRADES } from '../people/people';
import { PolicyVersions } from './policy-versions';

const MONEY = /^\d+(\.\d{1,2})?$/;
const DAYS = /^\d{1,4}$/;
const ISO_DATE = /^\d{4}-\d{2}-\d{2}$/;
const ROLES = ['clerk', 'steward', 'viewer', 'restricted'];
/** The rounding modes a sheet may set. */
const ROUNDING_MODES = ['half-up', 'half-even'];
/** The roles a permission matrix entry may name: a viewer is never permitted a change. */
const PERM_ROLES = ['clerk', 'steward'];
const PROOF_KINDS = ['receipt', 'photo'];
/** The settings saved from a from-date. */
const DATED = ['clerk-limit', 'cap', 'proof-threshold', 'note-threshold', 'review-threshold', 'floor', 'rounding', 'terms', ...GRADES.map((g) => 'terms-' + g), ...GRADES.map((g) => 'grace-' + g), ...GRADES.map((g) => 'proof-threshold-' + g), ...GRADES.map((g) => 'clerk-limit-' + g), 'late-pct'];

/** The sheet's settings (the clerk limit, the cap, the proof threshold, the floor, the terms, the late percent, each saved
 *  from a from-date, the policy date and the period numbering from-date) with the value of each in
 *  force on the sheet's today, and the roles of user names, with a form for each. */
@Component({
  selector: 'app-settings-panel',
  imports: [FigPipe, PolicyVersions],
  template: `
    <section aria-labelledby="settings-heading">
      <h2 id="settings-heading">Settings</h2>
      <form (submit)="saveSettings($event)" aria-label="Settings">
        <label for="setting-clerk-limit">Clerk limit (blank: no limit)</label>
        <input
          id="setting-clerk-limit"
          data-testid="setting-clerk-limit"
          (focus)="focused = 'clerk-limit'"
          inputmode="decimal"
          [value]="limit()"
          (input)="onLimit($event)"
        />
        <label for="setting-clerk-limit-from">From (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-clerk-limit-from"
          data-testid="setting-clerk-limit-from"
          (focus)="focused = 'clerk-limit'"
          type="text"
          placeholder="yyyy-mm-dd"
          [value]="fromOf('clerk-limit')"
          (input)="onFrom('clerk-limit', $event)"
        />
        @for (g of grades; track g) {
          <label [for]="'setting-clerk-limit-' + g">Clerk limit for grade {{ g }} (blank: the sheet's clerk limit)</label>
          <input
            [id]="'setting-clerk-limit-' + g"
            [attr.data-testid]="'setting-clerk-limit-' + g"
            (focus)="focused = 'clerk-limit-' + g"
            inputmode="decimal"
            [value]="gradeLimit()[g] ?? ''"
            (input)="onGradeLimit(g, $event)"
          />
          <label [for]="'setting-clerk-limit-' + g + '-from'">From (yyyy-mm-dd; blank: the sheet's today)</label>
          <input
            [id]="'setting-clerk-limit-' + g + '-from'"
            [attr.data-testid]="'setting-clerk-limit-' + g + '-from'"
            (focus)="focused = 'clerk-limit-' + g"
            type="text"
            placeholder="yyyy-mm-dd"
            [value]="fromOf('clerk-limit-' + g)"
            (input)="onFrom('clerk-limit-' + g, $event)"
          />
        }
        <label for="setting-cap">Cap (the most a person's due-total can be; blank: no cap)</label>
        <input
          id="setting-cap"
          data-testid="setting-cap"
          (focus)="focused = 'cap'"
          inputmode="decimal"
          [value]="cap()"
          (input)="onCap($event)"
        />
        <label for="setting-cap-from">From (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-cap-from"
          data-testid="setting-cap-from"
          (focus)="focused = 'cap'"
          type="text"
          placeholder="yyyy-mm-dd"
          [value]="fromOf('cap')"
          (input)="onFrom('cap', $event)"
        />
        <label for="setting-proof-threshold">Proof threshold (a claim due above it needs a proof to settle; blank: none)</label>
        <input
          id="setting-proof-threshold"
          data-testid="setting-proof-threshold"
          (focus)="focused = 'proof-threshold'"
          inputmode="decimal"
          [value]="proofThreshold()"
          (input)="onProofThreshold($event)"
        />
        <label for="setting-proof-threshold-from">From (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-proof-threshold-from"
          data-testid="setting-proof-threshold-from"
          (focus)="focused = 'proof-threshold'"
          type="text"
          placeholder="yyyy-mm-dd"
          [value]="fromOf('proof-threshold')"
          (input)="onFrom('proof-threshold', $event)"
        />
        @for (g of grades; track g) {
          <label [for]="'setting-proof-threshold-' + g">Proof threshold for grade {{ g }} (blank: the sheet's proof threshold)</label>
          <input
            [id]="'setting-proof-threshold-' + g"
            [attr.data-testid]="'setting-proof-threshold-' + g"
            (focus)="focused = 'proof-threshold-' + g"
            inputmode="decimal"
            [value]="gradeProof()[g] ?? ''"
            (input)="onGradeProof(g, $event)"
          />
          <label [for]="'setting-proof-threshold-' + g + '-from'">From (yyyy-mm-dd; blank: the sheet's today)</label>
          <input
            [id]="'setting-proof-threshold-' + g + '-from'"
            [attr.data-testid]="'setting-proof-threshold-' + g + '-from'"
            (focus)="focused = 'proof-threshold-' + g"
            type="text"
            placeholder="yyyy-mm-dd"
            [value]="fromOf('proof-threshold-' + g)"
            (input)="onFrom('proof-threshold-' + g, $event)"
          />
        }
        <label for="setting-note-threshold">Note threshold (a claim due above it needs a note to open; blank: none)</label>
        <input
          id="setting-note-threshold"
          data-testid="setting-note-threshold"
          (focus)="focused = 'note-threshold'"
          inputmode="decimal"
          [value]="noteThreshold()"
          (input)="onNoteThreshold($event)"
        />
        <label for="setting-note-threshold-from">From (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-note-threshold-from"
          data-testid="setting-note-threshold-from"
          (focus)="focused = 'note-threshold'"
          type="text"
          placeholder="yyyy-mm-dd"
          [value]="fromOf('note-threshold')"
          (input)="onFrom('note-threshold', $event)"
        />
        <label for="setting-review-threshold">Review threshold (a claim due above it goes to review when opened; blank: none)</label>
        <input
          id="setting-review-threshold"
          data-testid="setting-review-threshold"
          (focus)="focused = 'review-threshold'"
          inputmode="decimal"
          [value]="reviewThreshold()"
          (input)="onReviewThreshold($event)"
        />
        <label for="setting-review-threshold-from">From (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-review-threshold-from"
          data-testid="setting-review-threshold-from"
          (focus)="focused = 'review-threshold'"
          type="text"
          placeholder="yyyy-mm-dd"
          [value]="fromOf('review-threshold')"
          (input)="onFrom('review-threshold', $event)"
        />
        <label for="setting-floor">Floor (the least a claim's due can be)</label>
        <input
          id="setting-floor"
          data-testid="setting-floor"
          (focus)="focused = 'floor'"
          inputmode="decimal"
          [value]="floor()"
          (input)="onFloor($event)"
        />
        <label for="setting-floor-from">From (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-floor-from"
          data-testid="setting-floor-from"
          (focus)="focused = 'floor'"
          type="text"
          placeholder="yyyy-mm-dd"
          [value]="fromOf('floor')"
          (input)="onFrom('floor', $event)"
        />
        <label for="setting-rounding">Rounding mode (half-up or half-even; blank: none, the policy date decides)</label>
        <input
          id="setting-rounding"
          data-testid="setting-rounding"
          (focus)="focused = 'rounding'"
          type="text"
          [value]="rounding()"
          (input)="onRounding($event)"
        />
        <label for="setting-rounding-from">From (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-rounding-from"
          data-testid="setting-rounding-from"
          (focus)="focused = 'rounding'"
          type="text"
          placeholder="yyyy-mm-dd"
          [value]="fromOf('rounding')"
          (input)="onFrom('rounding', $event)"
        />
        <label for="setting-terms">Terms (business days from a claim's date to its due-by)</label>
        <input
          id="setting-terms"
          data-testid="setting-terms"
          (focus)="focused = 'terms'"
          inputmode="numeric"
          [value]="terms()"
          (input)="onTerms($event)"
        />
        <label for="setting-terms-from">From (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-terms-from"
          data-testid="setting-terms-from"
          (focus)="focused = 'terms'"
          type="text"
          placeholder="yyyy-mm-dd"
          [value]="fromOf('terms')"
          (input)="onFrom('terms', $event)"
        />
        @for (g of grades; track g) {
          <label [for]="'setting-terms-' + g">Terms for grade {{ g }} (days; blank: the sheet's terms)</label>
          <input
            [id]="'setting-terms-' + g"
            [attr.data-testid]="'setting-terms-' + g"
            (focus)="focused = 'terms-' + g"
            inputmode="numeric"
            [value]="gradeTerms()[g] ?? ''"
            (input)="onGradeTerms(g, $event)"
          />
          <label [for]="'setting-terms-' + g + '-from'">From (yyyy-mm-dd; blank: the sheet's today)</label>
          <input
            [id]="'setting-terms-' + g + '-from'"
            [attr.data-testid]="'setting-terms-' + g + '-from'"
            (focus)="focused = 'terms-' + g"
            type="text"
            placeholder="yyyy-mm-dd"
            [value]="fromOf('terms-' + g)"
            (input)="onFrom('terms-' + g, $event)"
          />
        }
        @for (g of grades; track g) {
          <label [for]="'setting-grace-' + g">Grace for grade {{ g }} (days past the due-by before a claim is overdue; blank: none)</label>
          <input
            [id]="'setting-grace-' + g"
            [attr.data-testid]="'setting-grace-' + g"
            (focus)="focused = 'grace-' + g"
            inputmode="numeric"
            [value]="gradeGrace()[g] ?? ''"
            (input)="onGradeGrace(g, $event)"
          />
          <label [for]="'setting-grace-' + g + '-from'">From (yyyy-mm-dd; blank: the sheet's today)</label>
          <input
            [id]="'setting-grace-' + g + '-from'"
            [attr.data-testid]="'setting-grace-' + g + '-from'"
            (focus)="focused = 'grace-' + g"
            type="text"
            placeholder="yyyy-mm-dd"
            [value]="fromOf('grace-' + g)"
            (input)="onFrom('grace-' + g, $event)"
          />
        }
        <label for="setting-late-pct">Late percent (added per full 30 days overdue)</label>
        <input
          id="setting-late-pct"
          data-testid="setting-late-pct"
          (focus)="focused = 'late-pct'"
          inputmode="decimal"
          [value]="latePct()"
          (input)="onLatePct($event)"
        />
        <label for="setting-late-pct-from">From (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-late-pct-from"
          data-testid="setting-late-pct-from"
          (focus)="focused = 'late-pct'"
          type="text"
          placeholder="yyyy-mm-dd"
          [value]="fromOf('late-pct')"
          (input)="onFrom('late-pct', $event)"
        />
        <label for="setting-policy-date">Policy date (blank: the sheet's today; claims before it round half up)</label>
        <input
          id="setting-policy-date"
          data-testid="setting-policy-date"
          (focus)="focused = 'policy-date'"
          type="text"
          placeholder="yyyy-mm-dd"
          [value]="policyDate()"
          (input)="onPolicyDate($event)"
        />
        <label for="setting-period-numbering-from">Period numbering from (blank: off; claims opened from then are numbered within their period)</label>
        <input
          id="setting-period-numbering-from"
          data-testid="setting-period-numbering-from"
          (focus)="focused = 'period-numbering-from'"
          type="text"
          placeholder="yyyy-mm-dd"
          [value]="periodNumberingFrom()"
          (input)="onPeriodNumberingFrom($event)"
        />
        <label for="setting-entry-date">Entry date (blank: off; a new claim's date defaults to it instead of the sheet's today)</label>
        <input
          id="setting-entry-date"
          data-testid="setting-entry-date"
          (focus)="focused = 'entry-date'"
          type="text"
          placeholder="yyyy-mm-dd"
          [value]="entryDate()"
          (input)="onEntryDate($event)"
        />
        <label for="setting-pot">Pot (blank: none; each balanced pool splits it among its members by share)</label>
        <input
          id="setting-pot"
          data-testid="setting-pot"
          (focus)="focused = 'pot'"
          type="text"
          inputmode="decimal"
          [value]="pot()"
          (input)="onPot($event)"
        />
        <label for="setting-alert-threshold">Alert threshold (blank: off; a person whose due-total rises above it is alerted)</label>
        <input
          id="setting-alert-threshold"
          data-testid="setting-alert-threshold"
          (focus)="focused = 'alert-threshold'"
          type="text"
          inputmode="decimal"
          [value]="alertThreshold()"
          (input)="onAlertThreshold($event)"
        />
        <label for="setting-parent">Parent sheet (blank: none; its rates serve a grade with none in force here)</label>
        <input
          id="setting-parent"
          data-testid="setting-parent"
          (focus)="focused = 'parent'"
          type="text"
          [value]="parent()"
          (input)="onParent($event)"
        />
        <label for="setting-fiscal-start-month">Fiscal year start month (1 to 12)</label>
        <input
          id="setting-fiscal-start-month"
          data-testid="setting-fiscal-start-month"
          (focus)="focused = 'fiscal-start-month'"
          type="text"
          inputmode="numeric"
          [value]="fiscalStartMonth()"
          (input)="onFiscalStartMonth($event)"
        />
        <label for="setting-grace-days">Grace days (blank: off; a today change closes each open period this many days past its to-date)</label>
        <input
          id="setting-grace-days"
          data-testid="setting-grace-days"
          (focus)="focused = 'grace-days'"
          type="text"
          inputmode="numeric"
          [value]="graceDays()"
          (input)="onGraceDays($event)"
        />
        <label for="setting-escalate-after">Escalation gap in days (blank: off; reminding a claim this many days or more after its previous reminder escalates it)</label>
        <input
          id="setting-escalate-after"
          data-testid="setting-escalate-after"
          (focus)="focused = 'escalate-after'"
          type="text"
          inputmode="numeric"
          [value]="escalateAfter()"
          (input)="onEscalateAfter($event)"
        />
        <label for="setting-review-sla">Review SLA in days (blank: none; a claim in review longer than this is late)</label>
        <input
          id="setting-review-sla"
          data-testid="setting-review-sla"
          (focus)="focused = 'review-sla'"
          type="text"
          inputmode="numeric"
          [value]="reviewSla()"
          (input)="onReviewSla($event)"
        />
        <label for="setting-pending-sla">Pending SLA in days (blank: none; a claim pending longer than this is late)</label>
        <input
          id="setting-pending-sla"
          data-testid="setting-pending-sla"
          (focus)="focused = 'pending-sla'"
          type="text"
          inputmode="numeric"
          [value]="pendingSla()"
          (input)="onPendingSla($event)"
        />
        <label for="setting-max-open">Maximum open claims per person (whole number; blank: none; open and pending claims count)</label>
        <input
          id="setting-max-open"
          data-testid="setting-max-open"
          (focus)="focused = 'max-open'"
          type="text"
          inputmode="numeric"
          [value]="maxOpen()"
          (input)="onMaxOpen($event)"
        />
        <label for="setting-score-mid">Mid score threshold (whole number; blank: no bands)</label>
        <input
          id="setting-score-mid"
          data-testid="setting-score-mid"
          (focus)="focused = 'score-mid'"
          type="text"
          inputmode="numeric"
          [value]="scoreMid()"
          (input)="onScore($event, 'score-mid')"
        />
        <label for="setting-score-high">High score threshold (whole number; blank: no bands)</label>
        <input
          id="setting-score-high"
          data-testid="setting-score-high"
          (focus)="focused = 'score-high'"
          type="text"
          inputmode="numeric"
          [value]="scoreHigh()"
          (input)="onScore($event, 'score-high')"
        />
        <label for="setting-score-log">Score log (on, or blank: off)</label>
        <input
          id="setting-score-log"
          data-testid="setting-score-log"
          (focus)="focused = 'score-log'"
          type="text"
          [value]="scoreLog()"
          (input)="onScoreLog($event)"
        />
        <label for="setting-proof-kinds">Proof kinds (comma separated: receipt, photo; blank: none; a claim above the proof threshold needs one of each)</label>
        <input
          id="setting-proof-kinds"
          data-testid="setting-proof-kinds"
          (focus)="focused = 'proof-kinds'"
          type="text"
          [value]="proofKinds()"
          (input)="onProofKinds($event)"
        />
        <label for="setting-default-grade">Default grade (A, B or C; blank: A; the grade quick-add and an import line with a blank grade give a new person)</label>
        <input
          id="setting-default-grade"
          data-testid="setting-default-grade"
          (focus)="focused = 'default-grade'"
          type="text"
          [value]="defaultGrade()"
          (input)="onDefaultGrade($event)"
        />
        <fieldset>
          <legend>Permissions: which roles may take each action (comma separated; blank: the standing rule)</legend>
          @for (a of permActions; track a) {
            <label [for]="'setting-perm-' + a">Who may {{ a }} (standing: {{ standing[a] }})</label>
            <input
              [id]="'setting-perm-' + a"
              [attr.data-testid]="'setting-perm-' + a"
              (focus)="focused = 'perm-' + a"
              type="text"
              [value]="perms()[a] ?? ''"
              (input)="onPerm(a, $event)"
            />
          }
        </fieldset>
        <button type="submit" data-testid="settings-save" [disabled]="busy()">Save settings</button>
        @if (settingsError()) {
          <p role="alert" data-testid="settings-error">{{ settingsError() }}</p>
        }
      </form>
      <p>
        Clerk limit in force:
        <span data-testid="setting-clerk-limit-current">{{ (settings.pending() ? '' : (settings.clerkLimit() ?? '')) | fig }}</span>
      </p>
      @for (g of grades; track g) {
        <p>
          Clerk limit for grade {{ g }} (blank: the sheet's):
          <span [attr.data-testid]="'setting-clerk-limit-' + g + '-current'">{{ (settings.pending() ? '' : (settings.gradeClerkLimit()[g] ?? '')) | fig }}</span>
        </p>
      }
      <p>
        Policy version:
        <span data-testid="policy-version">{{ settings.pending() ? '' : settings.policyVersion() }}</span>
      </p>
      <app-policy-versions />
      <p>
        Cap in force (blank: no cap):
        <span data-testid="setting-cap-current">{{ (settings.pending() ? '' : (settings.cap() ?? '')) | fig }}</span>
      </p>
      <p>
        Proof threshold in force (blank: none):
        <span data-testid="setting-proof-threshold-current">{{ (settings.pending() ? '' : (settings.proofThreshold() ?? '')) | fig }}</span>
      </p>
      @for (g of grades; track g) {
        <p>
          Proof threshold for grade {{ g }} (blank: the sheet's):
          <span [attr.data-testid]="'setting-proof-threshold-' + g + '-current'">{{ (settings.pending() ? '' : (settings.gradeProofThreshold()[g] ?? '')) | fig }}</span>
        </p>
      }
      <p>
        Note threshold in force (blank: none):
        <span data-testid="setting-note-threshold-current">{{ (settings.pending() ? '' : (settings.noteThreshold() ?? '')) | fig }}</span>
      </p>
      <p>
        Review threshold in force (blank: none):
        <span data-testid="setting-review-threshold-current">{{ (settings.pending() ? '' : (settings.reviewThreshold() ?? '')) | fig }}</span>
      </p>
      <p>
        Floor in force:
        <span data-testid="setting-floor-current">{{ (settings.pending() ? '' : (settings.floor() ?? '')) | fig }}</span>
      </p>

      <p>
        Rounding mode in force (blank: none):
        <span data-testid="setting-rounding-current">{{ settings.pending() ? '' : (settings.rounding() ?? '') }}</span>
      </p>

      <p>
        Terms in force (days):
        <span data-testid="setting-terms-current">{{ settings.pending() ? '' : (settings.terms() ?? '') }}</span>
      </p>

      @for (g of grades; track g) {
        <p>
          Terms for grade {{ g }} (days; blank: the sheet's terms):
          <span [attr.data-testid]="'setting-terms-' + g + '-current'">{{
            settings.pending() ? '' : (settings.gradeTerms()?.[g] ?? '')
          }}</span>
        </p>
      }

      @for (g of grades; track g) {
        <p>
          Grace for grade {{ g }} (days; blank: none):
          <span [attr.data-testid]="'setting-grace-' + g + '-current'">{{
            settings.pending() ? '' : (settings.gradeGrace()?.[g] ?? '')
          }}</span>
        </p>
      }

      <p>
        Late percent in force:
        <span data-testid="setting-late-pct-current">{{ (settings.pending() ? '' : (settings.latePct() ?? '')) | fig }}</span>
      </p>

      <p>
        Policy date in force (blank: the sheet's today):
        <span data-testid="setting-policy-date-current">{{
          settings.pending() ? '' : (settings.policyDate() ?? '')
        }}</span>
      </p>

      <p>
        Period numbering from (blank: off):
        <span data-testid="setting-period-numbering-from-current">{{
          settings.pending() ? '' : (settings.periodNumberingFrom() ?? '')
        }}</span>
      </p>

      <p>
        Entry date (blank: off):
        <span data-testid="setting-entry-date-current">{{
          settings.pending() ? '' : (settings.entryDate() ?? '')
        }}</span>
      </p>

      <p>
        Pot (blank: none):
        <span data-testid="setting-pot-current">{{ (settings.pending() ? '' : (settings.pot() ?? '')) | fig }}</span>
      </p>

      <p>
        Alert threshold (blank: off):
        <span data-testid="setting-alert-threshold-current">{{ (settings.pending() ? '' : (settings.alertThreshold() ?? '')) | fig }}</span>
      </p>

      <p>
        Parent sheet (blank: none):
        <span data-testid="setting-parent-current">{{ settings.pending() ? '' : (settings.parent() ?? '') }}</span>
      </p>

      <p>
        Fiscal year start month:
        <span data-testid="setting-fiscal-start-month-current">{{
          settings.pending() ? '' : (settings.fiscalStartMonth() ?? '')
        }}</span>
      </p>

      <p>
        Grace days (blank: off):
        <span data-testid="setting-grace-days-current">{{
          settings.pending() ? '' : (settings.graceDays() ?? '')
        }}</span>
      </p>

      <p>
        Escalation gap in days (blank: off):
        <span data-testid="setting-escalate-after-current">{{
          settings.pending() ? '' : (settings.escalateAfter() ?? '')
        }}</span>
      </p>

      <p>
        Review SLA in days (blank: none):
        <span data-testid="setting-review-sla-current">{{
          settings.pending() ? '' : (settings.reviewSla() ?? '')
        }}</span>
      </p>

      <p>
        Pending SLA in days (blank: none):
        <span data-testid="setting-pending-sla-current">{{
          settings.pending() ? '' : (settings.pendingSla() ?? '')
        }}</span>
      </p>

      <p>
        Maximum open claims per person (blank: none):
        <span data-testid="setting-max-open-current">{{
          settings.pending() ? '' : (settings.maxOpen() ?? '')
        }}</span>
      </p>

      <p>
        Mid score threshold (blank: unset):
        <span data-testid="setting-score-mid-current">{{
          settings.pending() ? '' : (settings.scoreMid() ?? '')
        }}</span>
      </p>

      <p>
        High score threshold (blank: unset):
        <span data-testid="setting-score-high-current">{{
          settings.pending() ? '' : (settings.scoreHigh() ?? '')
        }}</span>
      </p>

      <p>
        Score log (blank: off):
        <span data-testid="setting-score-log-current">{{
          settings.pending() ? '' : (settings.scoreLog() ?? '')
        }}</span>
      </p>

      <p>
        Proof kinds (blank: none):
        <span data-testid="setting-proof-kinds-current">{{
          settings.pending() ? '' : (settings.proofKinds() ?? '')
        }}</span>
      </p>

      <p>
        Default grade (blank: A):
        <span data-testid="setting-default-grade-current">{{
          settings.pending() ? '' : (settings.defaultGrade() ?? '')
        }}</span>
      </p>

      @for (a of permActions; track a) {
        <p>
          Who may {{ a }} (blank: the standing rule, {{ standing[a] }}):
          <span [attr.data-testid]="'setting-perm-' + a + '-current'">{{
            settings.pending() ? '' : (settings.permissions()?.[a] ?? '')
          }}</span>
        </p>
      }

      <h3 id="roles-heading">Roles</h3>
      <form (submit)="saveRole($event)" aria-label="Set role">
        <label for="role-form-user">User name</label>
        <input id="role-form-user" data-testid="role-form-user" [value]="roleUser()" (input)="onRoleUser($event)" />
        <label for="role-form-role">Role (clerk, steward, viewer or restricted)</label>
        <input
          id="role-form-role"
          data-testid="role-form-role"
          list="role-options"
          [value]="role()"
          (input)="onRole($event)"
        />
        <datalist id="role-options">
          @for (r of roleOptions; track r) {
            <option [value]="r"></option>
          }
        </datalist>
        <button type="submit" data-testid="role-form-submit" [disabled]="busy()">Set role</button>
        @if (roleError()) {
          <p role="alert" data-testid="role-form-error">{{ roleError() }}</p>
        }
      </form>
      <table data-testid="role-list" aria-labelledby="roles-heading">
        <thead>
          <tr>
            <th scope="col">User</th>
            <th scope="col">Role</th>
          </tr>
        </thead>
        <tbody>
          @for (r of settings.roles(); track r.user) {
            <tr [attr.data-testid]="'role-row-' + r.user">
              <th scope="row" data-testid="role-user">{{ r.user }}</th>
              <td data-testid="role-value">{{ r.role }}</td>
            </tr>
          }
        </tbody>
      </table>
      <p>Anyone not listed is a clerk. A viewer sees everything and can change nothing.</p>

      <h3 id="delegations-heading">Delegations</h3>
      <form (submit)="saveDelegation($event)" aria-label="Delegate the steward role">
        <label for="delegate-user">User name</label>
        <input id="delegate-user" data-testid="delegate-user" [value]="delegateUser()" (input)="onDelegate($event, 'user')" />
        <label for="delegate-from">From (yyyy-mm-dd; blank: the sheet's today)</label>
        <input id="delegate-from" data-testid="delegate-from" [value]="delegateFrom()" (input)="onDelegate($event, 'from')" />
        <label for="delegate-to">To (yyyy-mm-dd, inclusive)</label>
        <input id="delegate-to" data-testid="delegate-to" [value]="delegateTo()" (input)="onDelegate($event, 'to')" />
        <button type="submit" data-testid="delegate-submit" [disabled]="busy()">Delegate</button>
        @if (delegateError()) {
          <p role="alert" data-testid="delegate-error">{{ delegateError() }}</p>
        }
      </form>
      <ul aria-labelledby="delegations-heading" data-testid="delegate-list">
        @for (d of settings.delegations(); track $index) {
          <li data-testid="delegate-line">{{ d.user }} acts as a steward {{ d.from }} to {{ d.to }}, for {{ d.by }}</li>
        }
      </ul>
    </section>
  `,
})
export class SettingsPanel {
  protected readonly settings = inject(Settings);
  protected readonly roleOptions = ROLES;
  protected readonly limit = signal('');
  protected readonly floor = signal('');
  protected readonly rounding = signal('');
  protected readonly cap = signal('');
  protected readonly proofThreshold = signal('');
  protected readonly noteThreshold = signal('');
  protected readonly reviewThreshold = signal('');
  protected readonly terms = signal('');
  protected readonly grades = GRADES;
  private readonly sheetGrades = inject(Grades);
  /** The terms typed per grade. */
  protected readonly gradeTerms = signal<Record<string, string>>({});
  /** The grace days typed per grade. */
  protected readonly gradeGrace = signal<Record<string, string>>({});
  /** The proof threshold typed per grade. */
  protected readonly gradeProof = signal<Record<string, string>>({});
  protected readonly gradeLimit = signal<Record<string, string>>({});
  protected readonly latePct = signal('');
  protected readonly permActions = PERM_ACTIONS;
  protected readonly standing: Record<string, string> = {
    open: 'clerk,steward', settle: 'clerk,steward', void: 'clerk,steward', close: 'clerk,steward',
    reassign: 'steward', reopen: 'steward', today: 'clerk,steward',
  };
  /** The roles typed per action of the permission matrix. */
  protected readonly perms = signal<Record<string, string>>({});
  /** The from-date typed per dated setting (blank: the sheet's today). */
  protected readonly froms = signal<Record<string, string>>({});
  /** The policy date typed; shows the one in force until typed into. */
  protected readonly policyDate = linkedSignal(() => this.settings.policyDate() ?? '');
  /** The period numbering from-date typed; shows the one set until typed into. */
  protected readonly periodNumberingFrom = linkedSignal(() => this.settings.periodNumberingFrom() ?? '');
  /** The grace days typed; shows the ones set until typed into. */
  protected readonly graceDays = linkedSignal(() => this.settings.graceDays() ?? '');
  /** The entry date typed; shows the one set until typed into. */
  protected readonly entryDate = linkedSignal(() => this.settings.entryDate() ?? '');
  /** The pot typed; shows the one set until typed into. */
  protected readonly pot = linkedSignal(() => this.settings.pot() ?? '');
  /** The alert threshold typed; shows the one set until typed into. */
  protected readonly alertThreshold = linkedSignal(() => this.settings.alertThreshold() ?? '');
  protected readonly escalateAfter = linkedSignal(() => this.settings.escalateAfter() ?? '');
  /** The review SLA typed; shows the one set until typed into. */
  protected readonly reviewSla = linkedSignal(() => this.settings.reviewSla() ?? '');
  protected readonly pendingSla = linkedSignal(() => this.settings.pendingSla() ?? '');
  /** The maximum of open claims typed; shows the one set until typed into. */
  protected readonly maxOpen = linkedSignal(() => this.settings.maxOpen() ?? '');
  /** The score thresholds typed; each shows the one set until typed into. */
  protected readonly scoreMid = linkedSignal(() => this.settings.scoreMid() ?? '');
  protected readonly scoreHigh = linkedSignal(() => this.settings.scoreHigh() ?? '');
  /** The score log switch typed; shows the one set until typed into. */
  protected readonly scoreLog = linkedSignal(() => this.settings.scoreLog() ?? '');
  /** The proof kinds typed; shows the ones set until typed into. */
  protected readonly proofKinds = linkedSignal(() => this.settings.proofKinds() ?? '');
  protected readonly defaultGrade = linkedSignal(() => this.settings.defaultGrade() ?? '');
  /** The parent sheet id typed; shows the one set until typed into. */
  protected readonly parent = linkedSignal(() => this.settings.parent() ?? '');
  /** The fiscal year start month typed; shows the one set until typed into. */
  protected readonly fiscalStartMonth = linkedSignal(() => String(this.settings.fiscalStartMonth() ?? ''));
  /** The settings typed into since the last save; only those are saved. */
  private readonly edited = new Set<string>();
  /** The setting field last focused: saved as it stands when nothing was typed into. */
  protected focused = 'clerk-limit';
  protected readonly roleUser = signal('');
  protected readonly role = signal('');
  protected readonly settingsError = signal('');
  protected readonly roleError = signal('');
  protected readonly delegateUser = signal('');
  protected readonly delegateFrom = signal('');
  protected readonly delegateTo = signal('');
  protected readonly delegateError = signal('');
  protected readonly busy = signal(false);

  protected onLimit(e: Event): void {
    this.limit.set((e.target as HTMLInputElement).value);
    this.edited.add('clerk-limit');
    this.settingsError.set('');
  }

  protected onCap(e: Event): void {
    this.cap.set((e.target as HTMLInputElement).value);
    this.edited.add('cap');
    this.settingsError.set('');
  }

  protected onProofThreshold(e: Event): void {
    this.proofThreshold.set((e.target as HTMLInputElement).value);
    this.edited.add('proof-threshold');
    this.settingsError.set('');
  }

  protected onNoteThreshold(e: Event): void {
    this.noteThreshold.set((e.target as HTMLInputElement).value);
    this.edited.add('note-threshold');
    this.settingsError.set('');
  }

  protected onReviewThreshold(e: Event): void {
    this.reviewThreshold.set((e.target as HTMLInputElement).value);
    this.edited.add('review-threshold');
    this.settingsError.set('');
  }

  protected onFloor(e: Event): void {
    this.floor.set((e.target as HTMLInputElement).value);
    this.edited.add('floor');
    this.settingsError.set('');
  }

  protected onRounding(e: Event): void {
    this.rounding.set((e.target as HTMLInputElement).value);
    this.edited.add('rounding');
    this.settingsError.set('');
  }

  protected onTerms(e: Event): void {
    this.terms.set((e.target as HTMLInputElement).value);
    this.edited.add('terms');
    this.settingsError.set('');
  }

  protected onGradeTerms(grade: string, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.gradeTerms.update((t) => ({ ...t, [grade]: value }));
    this.edited.add('terms-' + grade);
    this.settingsError.set('');
  }

  protected onGradeGrace(grade: string, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.gradeGrace.update((t) => ({ ...t, [grade]: value }));
    this.edited.add('grace-' + grade);
    this.settingsError.set('');
  }

  protected onGradeLimit(grade: string, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.gradeLimit.update((t) => ({ ...t, [grade]: value }));
    this.edited.add('clerk-limit-' + grade);
    this.settingsError.set('');
  }

  protected onGradeProof(grade: string, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.gradeProof.update((t) => ({ ...t, [grade]: value }));
    this.edited.add('proof-threshold-' + grade);
    this.settingsError.set('');
  }

  protected onLatePct(e: Event): void {
    this.latePct.set((e.target as HTMLInputElement).value);
    this.edited.add('late-pct');
    this.settingsError.set('');
  }

  protected onPerm(action: string, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.perms.update((p) => ({ ...p, [action]: value }));
    this.edited.add('perm-' + action);
    this.settingsError.set('');
  }

  protected onPolicyDate(e: Event): void {
    this.policyDate.set((e.target as HTMLInputElement).value);
    this.edited.add('policy-date');
    this.settingsError.set('');
  }

  protected onPeriodNumberingFrom(e: Event): void {
    this.periodNumberingFrom.set((e.target as HTMLInputElement).value);
    this.edited.add('period-numbering-from');
    this.settingsError.set('');
  }

  protected onEntryDate(e: Event): void {
    this.entryDate.set((e.target as HTMLInputElement).value);
    this.edited.add('entry-date');
    this.settingsError.set('');
  }

  protected onAlertThreshold(e: Event): void {
    this.alertThreshold.set((e.target as HTMLInputElement).value);
    this.edited.add('alert-threshold');
    this.settingsError.set('');
  }

  protected onPot(e: Event): void {
    this.pot.set((e.target as HTMLInputElement).value);
    this.edited.add('pot');
    this.settingsError.set('');
  }

  protected onParent(e: Event): void {
    this.parent.set((e.target as HTMLInputElement).value);
    this.edited.add('parent');
    this.settingsError.set('');
  }

  protected onFiscalStartMonth(e: Event): void {
    this.fiscalStartMonth.set((e.target as HTMLInputElement).value);
    this.edited.add('fiscal-start-month');
    this.settingsError.set('');
  }

  protected onScore(e: Event, key: 'score-mid' | 'score-high'): void {
    (key === 'score-mid' ? this.scoreMid : this.scoreHigh).set((e.target as HTMLInputElement).value);
    this.edited.add(key);
    this.settingsError.set('');
  }

  protected onScoreLog(e: Event): void {
    this.scoreLog.set((e.target as HTMLInputElement).value);
    this.edited.add('score-log');
    this.settingsError.set('');
  }

  protected onReviewSla(e: Event): void {
    this.reviewSla.set((e.target as HTMLInputElement).value);
    this.edited.add('review-sla');
    this.settingsError.set('');
  }

  protected onPendingSla(e: Event): void {
    this.pendingSla.set((e.target as HTMLInputElement).value);
    this.edited.add('pending-sla');
    this.settingsError.set('');
  }

  protected onMaxOpen(e: Event): void {
    this.maxOpen.set((e.target as HTMLInputElement).value);
    this.edited.add('max-open');
    this.settingsError.set('');
  }

  protected onProofKinds(e: Event): void {
    this.proofKinds.set((e.target as HTMLInputElement).value);
    this.edited.add('proof-kinds');
    this.settingsError.set('');
  }

  protected onDefaultGrade(e: Event): void {
    this.defaultGrade.set((e.target as HTMLInputElement).value);
    this.edited.add('default-grade');
    this.settingsError.set('');
  }

  protected onEscalateAfter(e: Event): void {
    this.escalateAfter.set((e.target as HTMLInputElement).value);
    this.edited.add('escalate-after');
    this.settingsError.set('');
  }

  protected onGraceDays(e: Event): void {
    this.graceDays.set((e.target as HTMLInputElement).value);
    this.edited.add('grace-days');
    this.settingsError.set('');
  }

  protected fromOf(key: string): string {
    return this.froms()[key] ?? '';
  }

  protected onFrom(key: string, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.froms.update((f) => ({ ...f, [key]: value }));
    this.edited.add(key);
    this.settingsError.set('');
  }

  protected onRoleUser(e: Event): void {
    this.roleUser.set((e.target as HTMLInputElement).value);
    this.roleError.set('');
  }

  protected onRole(e: Event): void {
    this.role.set((e.target as HTMLInputElement).value);
    this.roleError.set('');
  }

  protected async saveSettings(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.settingsError.set('');
    // With nothing typed into, the setting last focused (else the clerk limit) is saved as it stands.
    const keys = this.edited.size === 0 ? [this.focused] : ['clerk-limit', 'cap', 'proof-threshold', 'note-threshold', 'review-threshold', 'floor', 'rounding', 'terms', ...GRADES.map((g) => 'terms-' + g), ...GRADES.map((g) => 'grace-' + g), ...GRADES.map((g) => 'proof-threshold-' + g), ...GRADES.map((g) => 'clerk-limit-' + g), 'late-pct', 'policy-date', 'period-numbering-from', 'entry-date', 'pot', 'alert-threshold', 'parent', 'fiscal-start-month', 'grace-days', 'escalate-after', 'review-sla', 'pending-sla', 'max-open', 'score-mid', 'score-high', 'score-log', 'proof-kinds', 'default-grade', ...PERM_ACTIONS.map((a) => 'perm-' + a)].filter((k) => this.edited.has(k));
    const value = this.limit().trim();
    const floor = this.floor().trim();
    const cap = this.cap().trim();
    const rounding = this.rounding().trim();
    const proofThreshold = this.proofThreshold().trim();
    const noteThreshold = this.noteThreshold().trim();
    const reviewThreshold = this.reviewThreshold().trim();
    const terms = this.terms().trim();
    const latePct = this.latePct().trim();
    const policyDate = this.policyDate().trim();
    const periodNumberingFrom = this.periodNumberingFrom().trim();
    const graceDays = this.graceDays().trim();
    const entryDate = this.entryDate().trim();
    const pot = this.pot().trim();
    const alertThreshold = this.alertThreshold().trim();
    if (keys.includes('clerk-limit') && value && !MONEY.test(value)) {
      this.settingsError.set('Enter a clerk limit of 0.00 or more, with up to two decimals, or leave it blank.');
      return;
    }
    if (keys.includes('cap') && cap && !MONEY.test(cap)) {
      this.settingsError.set('Enter a cap of 0.00 or more, with up to two decimals, or leave it blank.');
      return;
    }
    if (keys.includes('proof-threshold') && proofThreshold && !MONEY.test(proofThreshold)) {
      this.settingsError.set('Enter a proof threshold of 0.00 or more, with up to two decimals, or leave it blank.');
      return;
    }
    if (keys.includes('note-threshold') && noteThreshold && !MONEY.test(noteThreshold)) {
      this.settingsError.set('Enter a note threshold of 0.00 or more, with up to two decimals, or leave it blank.');
      return;
    }
    if (keys.includes('review-threshold') && reviewThreshold && !MONEY.test(reviewThreshold)) {
      this.settingsError.set('Enter a review threshold of 0.00 or more, with up to two decimals, or leave it blank.');
      return;
    }
    if (keys.includes('floor') && !MONEY.test(floor)) {
      this.settingsError.set('Enter a floor of 0.00 or more, with up to two decimals.');
      return;
    }
    if (keys.includes('rounding') && rounding && !ROUNDING_MODES.includes(rounding)) {
      this.settingsError.set('Enter a rounding mode of half-up or half-even, or leave it blank for none.');
      return;
    }
    if (keys.includes('terms') && !DAYS.test(terms)) {
      this.settingsError.set('Enter terms as a whole number of days, 0 or more.');
      return;
    }
    for (const g of GRADES) {
      const t = (this.gradeTerms()[g] ?? '').trim();
      if (keys.includes('terms-' + g) && t && !DAYS.test(t)) {
        this.settingsError.set(`Enter terms for grade ${g} as a whole number of days, 0 or more, or leave them blank.`);
        return;
      }
    }
    for (const g of GRADES) {
      const t = (this.gradeGrace()[g] ?? '').trim();
      if (keys.includes('grace-' + g) && t && !DAYS.test(t)) {
        this.settingsError.set(`Enter grace days for grade ${g} as a whole number of days, 0 or more, or leave them blank.`);
        return;
      }
    }
    for (const g of GRADES) {
      const t = (this.gradeLimit()[g] ?? '').trim();
      if (keys.includes('clerk-limit-' + g) && t && !MONEY.test(t)) {
        this.settingsError.set(`Enter a clerk limit for grade ${g} of 0.00 or more, with up to two decimals, or leave it blank.`);
        return;
      }
    }
    for (const g of GRADES) {
      const t = (this.gradeProof()[g] ?? '').trim();
      if (keys.includes('proof-threshold-' + g) && t && !MONEY.test(t)) {
        this.settingsError.set(`Enter a proof threshold for grade ${g} of 0.00 or more, with up to two decimals, or leave it blank.`);
        return;
      }
    }
    if (keys.includes('late-pct') && !MONEY.test(latePct)) {
      this.settingsError.set('Enter a late percent of 0.00 or more, with up to two decimals.');
      return;
    }
    if (keys.includes('policy-date') && policyDate && !ISO_DATE.test(policyDate)) {
      this.settingsError.set('Enter a policy date as yyyy-mm-dd, or leave it blank.');
      return;
    }
    if (keys.includes('period-numbering-from') && periodNumberingFrom && !ISO_DATE.test(periodNumberingFrom)) {
      this.settingsError.set('Enter a period numbering date as yyyy-mm-dd, or leave it blank.');
      return;
    }
    if (keys.includes('entry-date') && entryDate && !ISO_DATE.test(entryDate)) {
      this.settingsError.set('Enter an entry date as yyyy-mm-dd, or leave it blank.');
      return;
    }
    if (keys.includes('pot') && pot && !MONEY.test(pot)) {
      this.settingsError.set('Enter a pot of 0.00 or more, with up to two decimals, or leave it blank.');
      return;
    }
    if (keys.includes('alert-threshold') && alertThreshold && !MONEY.test(alertThreshold)) {
      this.settingsError.set('Enter an alert threshold of 0.00 or more, with up to two decimals, or leave it blank.');
      return;
    }
    const fiscalStartMonth = this.fiscalStartMonth().trim();
    if (keys.includes('fiscal-start-month') && !/^(0?[1-9]|1[0-2])$/.test(fiscalStartMonth)) {
      this.settingsError.set('Enter a fiscal year start month as a whole number from 1 to 12.');
      return;
    }
    const escalateAfter = this.escalateAfter().trim();
    if (keys.includes('escalate-after') && escalateAfter && !DAYS.test(escalateAfter)) {
      this.settingsError.set('Enter an escalation gap as a whole number of days, 0 or more, or leave it blank.');
      return;
    }
    const reviewSla = this.reviewSla().trim();
    if (keys.includes('review-sla') && reviewSla && !DAYS.test(reviewSla)) {
      this.settingsError.set('Enter a review SLA as a whole number of days, 0 or more, or leave it blank.');
      return;
    }
    const pendingSla = this.pendingSla().trim();
    if (keys.includes('pending-sla') && pendingSla && !DAYS.test(pendingSla)) {
      this.settingsError.set('Enter a pending SLA as a whole number of days, 0 or more, or leave it blank.');
      return;
    }
    const maxOpen = this.maxOpen().trim();
    if (keys.includes('max-open') && maxOpen && !DAYS.test(maxOpen)) {
      this.settingsError.set('Enter a maximum of open claims as a whole number, 0 or more, or leave it blank.');
      return;
    }
    const scoreMid = this.scoreMid().trim();
    const scoreHigh = this.scoreHigh().trim();
    for (const [key, v] of [['score-mid', scoreMid], ['score-high', scoreHigh]] as const) {
      if (keys.includes(key) && v && !/^-?\d{1,9}$/.test(v)) {
        this.settingsError.set('Enter a score threshold as a whole number, or leave it blank.');
        return;
      }
    }
    const scoreLog = this.scoreLog().trim();
    if (keys.includes('score-log') && scoreLog && scoreLog !== 'on') {
      this.settingsError.set('Enter on for the score log, or leave it blank for off.');
      return;
    }
    const proofKinds = this.proofKinds().trim();
    if (keys.includes('proof-kinds') && proofKinds && proofKinds.split(',').some((k) => !PROOF_KINDS.includes(k.trim()))) {
      this.settingsError.set('Enter proof kinds as a comma separated list of receipt and photo, or leave it blank.');
      return;
    }
    const defaultGrade = this.defaultGrade().trim();
    if (keys.includes('default-grade') && defaultGrade && !this.sheetGrades.codes().includes(defaultGrade)) {
      this.settingsError.set("Choose a default grade from the sheet's grades, or leave it blank for A.");
      return;
    }
    if (keys.includes('grace-days') && graceDays && !DAYS.test(graceDays)) {
      this.settingsError.set('Enter grace days as a whole number of days, 0 or more, or leave them blank.');
      return;
    }
    for (const a of PERM_ACTIONS) {
      const roles = (this.perms()[a] ?? '').split(',').map((r) => r.trim()).filter((r) => r);
      if (keys.includes('perm-' + a) && roles.some((r) => !PERM_ROLES.includes(r))) {
        this.settingsError.set(`Enter who may ${a} as a comma separated list of roles (clerk, steward), or leave it blank.`);
        return;
      }
    }
    for (const key of keys) {
      const from = (this.froms()[key] ?? '').trim();
      if (DATED.includes(key) && from && !ISO_DATE.test(from)) {
        this.settingsError.set("Enter a from-date as yyyy-mm-dd, or leave it blank for the sheet's today.");
        return;
      }
    }
    const values: Record<string, string> = {
      'clerk-limit': value,
      floor,
      rounding,
      cap,
      'proof-threshold': proofThreshold,
      'note-threshold': noteThreshold,
      'review-threshold': reviewThreshold,
      terms,
      'late-pct': latePct,
      'policy-date': policyDate,
      'period-numbering-from': periodNumberingFrom,
      'entry-date': entryDate,
      pot,
      'alert-threshold': alertThreshold,
      parent: this.parent().trim(),
      'grace-days': graceDays,
      'escalate-after': escalateAfter,
      'review-sla': reviewSla,
      'pending-sla': pendingSla,
      'max-open': maxOpen,
      'score-mid': scoreMid,
      'score-high': scoreHigh,
      'score-log': scoreLog,
      'proof-kinds': proofKinds,
      'default-grade': defaultGrade,
      'fiscal-start-month': fiscalStartMonth,
    };
    for (const g of GRADES) values['terms-' + g] = (this.gradeTerms()[g] ?? '').trim();
    for (const g of GRADES) values['grace-' + g] = (this.gradeGrace()[g] ?? '').trim();
    for (const g of GRADES) values['proof-threshold-' + g] = (this.gradeProof()[g] ?? '').trim();
    for (const g of GRADES) values['clerk-limit-' + g] = (this.gradeLimit()[g] ?? '').trim();
    for (const a of PERM_ACTIONS) values['perm-' + a] = (this.perms()[a] ?? '').trim();
    this.busy.set(true);
    try {
      for (const key of keys) {
        await this.settings.setSetting(key, values[key], DATED.includes(key) ? (this.froms()[key] ?? '').trim() : '');
        this.edited.delete(key);
      }
    } catch (err) {
      this.settingsError.set(errorMessage(err, 'Could not save the settings.'));
    } finally {
      this.busy.set(false);
    }
  }

  protected async saveRole(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.roleError.set('');
    const name = this.roleUser().trim();
    const role = this.role().trim();
    if (!name) {
      this.roleError.set('Enter a user name.');
      return;
    }
    if (!ROLES.includes(role)) {
      this.roleError.set('Choose a role: clerk, steward, viewer or restricted.');
      return;
    }
    this.busy.set(true);
    try {
      await this.settings.setRole(name, role);
    } catch (err) {
      this.roleError.set(errorMessage(err, 'Could not set the role.'));
    } finally {
      this.busy.set(false);
    }
  }

  protected onDelegate(e: Event, field: 'user' | 'from' | 'to'): void {
    const value = (e.target as HTMLInputElement).value;
    (field === 'user' ? this.delegateUser : field === 'from' ? this.delegateFrom : this.delegateTo).set(value);
    this.delegateError.set('');
  }

  protected async saveDelegation(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.delegateError.set('');
    const name = this.delegateUser().trim();
    const from = this.delegateFrom().trim();
    const to = this.delegateTo().trim();
    if (!name) {
      this.delegateError.set('Enter a user name.');
      return;
    }
    if ((from && !ISO_DATE.test(from)) || !ISO_DATE.test(to)) {
      this.delegateError.set('Enter the dates as yyyy-mm-dd.');
      return;
    }
    if (from && to < from) {
      this.delegateError.set('The to-date cannot be before the from-date.');
      return;
    }
    this.busy.set(true);
    try {
      await this.settings.delegate(name, from, to);
    } catch (err) {
      this.delegateError.set(errorMessage(err, 'Could not delegate the steward role.'));
    } finally {
      this.busy.set(false);
    }
  }
}
