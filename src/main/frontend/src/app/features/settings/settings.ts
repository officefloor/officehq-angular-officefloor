import { HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject, signal, untracked } from '@angular/core';
import { Session } from '../../core/session';
import { FigurePipe } from '../../core/locale';
import { PolicyVersions } from './policy-versions';
import { AMOUNT_PATTERN, RATE_PATTERN } from '../claims/money';
import { GRADES, Grade, People } from '../people/people.service';
import { Grades } from '../grades/grades.service';
import { PERM_ACTIONS, PermAction, ROLES, Role, STANDING_PERMS, Settings, SettingsChange } from './settings.service';

function refusal(err: unknown): string | null {
  return err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
    ? err.error
    : null;
}

/** Whether a text is a real calendar date written yyyy-mm-dd. */
function validDate(text: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(text)) return false;
  const [y, m, d] = text.split('-').map(Number);
  const t = new Date(Date.UTC(y, m - 1, d));
  return t.getUTCFullYear() === y && t.getUTCMonth() === m - 1 && t.getUTCDate() === d;
}

// The sheet's settings: the clerk limit, the floor, the terms, the late percent, and the role given to each user name (clerk unless set).
type SettingKey = 'clerkLimit' | 'floor' | 'terms' | 'latePct' | 'policyDate' | 'periodNumberingFrom' | 'entryDate' | 'graceDays' | 'escalateAfter' | 'reviewSla' | 'pendingSla' | 'maxOpen' | 'scoreLog' | 'scoreMid' | 'scoreHigh' | 'proofKinds' | 'defaultGrade' | 'pot' | 'alertThreshold' | 'parent' | 'fiscalStartMonth' | 'cap' | 'proofThreshold' | 'noteThreshold' | 'reviewThreshold' | 'rounding';

/** The settings that carry a figure are dated: each is saved from a from-date (blank: the sheet's today). */
const DATED_KEYS: Partial<Record<SettingKey, string>> = {
  clerkLimit: 'clerk-limit',
  floor: 'floor',
  terms: 'terms',
  latePct: 'late-pct',
  cap: 'cap',
  rounding: 'rounding',
  proofThreshold: 'proof-threshold',
  noteThreshold: 'note-threshold',
  reviewThreshold: 'review-threshold',
};

@Component({
  selector: 'app-settings',
  imports: [FigurePipe, PolicyVersions],
  template: `
    <section aria-labelledby="settings-heading">
      <h2 id="settings-heading">Settings</h2>
      <form (submit)="saveSettings($event)" aria-label="Sheet settings">
        <label for="setting-clerk-limit">Clerk limit (blank: no limit)</label>
        <input
          id="setting-clerk-limit"
          data-testid="setting-clerk-limit"
          inputmode="decimal"
          [value]="limit()"
          (input)="onLimit($event)"
          (focus)="onFocus('clerkLimit')"
        />
        <label for="setting-clerk-limit-from">From (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-clerk-limit-from"
          data-testid="setting-clerk-limit-from"
          [value]="froms()['clerk-limit'] ?? ''"
          (input)="onFrom('clerk-limit', $event)"
          (focus)="onFocus('clerkLimit')"
        />
        @for (g of grades; track g) {
          <label [for]="'setting-clerk-limit-' + g">Clerk limit for grade {{ g }} (blank: none, the sheet's applies)</label>
          <input
            [id]="'setting-clerk-limit-' + g"
            [attr.data-testid]="'setting-clerk-limit-' + g"
            inputmode="decimal"
            [value]="gradeLimit()[g] ?? ''"
            (input)="onGradeLimit(g, $event)"
            (focus)="onLimitFocus(g)"
          />
          <label [for]="'setting-clerk-limit-' + g + '-from'">From (yyyy-mm-dd; blank: the sheet's today)</label>
          <input
            [id]="'setting-clerk-limit-' + g + '-from'"
            [attr.data-testid]="'setting-clerk-limit-' + g + '-from'"
            [value]="froms()['clerk-limit-' + g] ?? ''"
            (input)="onLimitFrom(g, $event)"
            (focus)="onLimitFocus(g)"
          />
        }
        <label for="setting-floor">Floor (a claim's live due is at least this)</label>
        <input
          id="setting-floor"
          data-testid="setting-floor"
          inputmode="decimal"
          [value]="floor()"
          (input)="onFloor($event)"
          (focus)="onFocus('floor')"
        />
        <label for="setting-floor-from">From (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-floor-from"
          data-testid="setting-floor-from"
          [value]="froms()['floor'] ?? ''"
          (input)="onFrom('floor', $event)"
          (focus)="onFocus('floor')"
        />
        <label for="setting-terms">Terms (business days from a claim's date to its due-by)</label>
        <input
          id="setting-terms"
          data-testid="setting-terms"
          inputmode="numeric"
          [value]="terms()"
          (input)="onTerms($event)"
          (focus)="onFocus('terms')"
        />
        <label for="setting-terms-from">From (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-terms-from"
          data-testid="setting-terms-from"
          [value]="froms()['terms'] ?? ''"
          (input)="onFrom('terms', $event)"
          (focus)="onFocus('terms')"
        />
        @for (g of grades; track g) {
          <label [for]="'setting-terms-' + g">Terms for grade {{ g }} (business days; blank: the sheet's terms)</label>
          <input
            [id]="'setting-terms-' + g"
            [attr.data-testid]="'setting-terms-' + g"
            inputmode="numeric"
            [value]="gradeTerms()[g] ?? ''"
            (input)="onGradeTerms(g, $event)"
            (focus)="onGradeFocus(g)"
          />
          <label [for]="'setting-terms-' + g + '-from'">From (yyyy-mm-dd; blank: the sheet's today)</label>
          <input
            [id]="'setting-terms-' + g + '-from'"
            [attr.data-testid]="'setting-terms-' + g + '-from'"
            [value]="froms()['terms-' + g] ?? ''"
            (input)="onGradeFrom(g, $event)"
            (focus)="onGradeFocus(g)"
          />
        }
        <label for="setting-late-pct">Late percent (for every full 30 days a claim is overdue, the percent in force on that boundary date is added)</label>
        <input
          id="setting-late-pct"
          data-testid="setting-late-pct"
          inputmode="decimal"
          [value]="latePct()"
          (input)="onLatePct($event)"
          (focus)="onFocus('latePct')"
        />
        <label for="setting-late-pct-from">From (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-late-pct-from"
          data-testid="setting-late-pct-from"
          [value]="froms()['late-pct'] ?? ''"
          (input)="onFrom('late-pct', $event)"
          (focus)="onFocus('latePct')"
        />
        <label for="setting-policy-date">Policy date (yyyy-mm-dd; a claim dated before it rounds half up, on or after it half to even; blank: the sheet's today)</label>
        <input
          id="setting-policy-date"
          data-testid="setting-policy-date"
          [value]="policyDate()"
          (input)="onPolicyDate($event)"
          (focus)="onFocus('policyDate')"
        />
        <label for="setting-period-numbering-from">Period numbering from (yyyy-mm-dd; from this day a claim opened is numbered within its period; blank: off)</label>
        <input
          id="setting-period-numbering-from"
          data-testid="setting-period-numbering-from"
          [value]="periodNumberingFrom()"
          (input)="onPeriodNumberingFrom($event)"
          (focus)="onFocus('periodNumberingFrom')"
        />
        <label for="setting-entry-date">Entry date (yyyy-mm-dd; while set, the default date of a new claim in place of the sheet's today; blank: off)</label>
        <input
          id="setting-entry-date"
          data-testid="setting-entry-date"
          [value]="entryDate()"
          (input)="onEntryDate($event)"
          (focus)="onFocus('entryDate')"
        />
        <label for="setting-grace-days">Grace days (whole days after a period's to-date before it closes itself when the today changes; blank: off)</label>
        <input
          id="setting-grace-days"
          data-testid="setting-grace-days"
          inputmode="numeric"
          [value]="graceDays()"
          (input)="onGraceDays($event)"
          (focus)="onFocus('graceDays')"
        />
        <label for="setting-escalate-after">Escalate after (whole days since a claim's previous reminder that escalate it when reminded again; blank: off)</label>
        <input
          id="setting-escalate-after"
          data-testid="setting-escalate-after"
          inputmode="numeric"
          [value]="escalateAfter()"
          (input)="onEscalateAfter($event)"
          (focus)="onFocus('escalateAfter')"
        />
        <label for="setting-review-sla">Review SLA (whole days after a claim's review day before a claim still in REVIEW is late; blank: none)</label>
        <input
          id="setting-review-sla"
          data-testid="setting-review-sla"
          inputmode="numeric"
          [value]="reviewSla()"
          (input)="onReviewSla($event)"
          (focus)="onFocus('reviewSla')"
        />
        <label for="setting-pending-sla">Pending SLA (whole days after a claim's pending day before a claim still PENDING is late; blank: none)</label>
        <input
          id="setting-pending-sla"
          data-testid="setting-pending-sla"
          inputmode="numeric"
          [value]="pendingSla()"
          (input)="onPendingSla($event)"
          (focus)="onFocus('pendingSla')"
        />
        <label for="setting-max-open">Max open claims (the most OPEN or PENDING claims a person may have; blank: none)</label>
        <input
          id="setting-max-open"
          data-testid="setting-max-open"
          inputmode="numeric"
          [value]="maxOpen()"
          (input)="onMaxOpen($event)"
          (focus)="onFocus('maxOpen')"
        />
        <label for="setting-score-log">Score log (on: changing today writes each person's score; blank: off)</label>
        <input
          id="setting-score-log"
          data-testid="setting-score-log"
          [value]="scoreLog()"
          (input)="onScoreLog($event)"
          (focus)="onFocus('scoreLog')"
        />
        <label for="setting-score-mid">Mid score threshold (whole number; a score at or above it is MID; blank: unset)</label>
        <input
          id="setting-score-mid"
          data-testid="setting-score-mid"
          inputmode="numeric"
          [value]="scoreMid()"
          (input)="onScoreMid($event)"
          (focus)="onFocus('scoreMid')"
        />
        <label for="setting-score-high">High score threshold (whole number; a score at or above it is HIGH; blank: unset)</label>
        <input
          id="setting-score-high"
          data-testid="setting-score-high"
          inputmode="numeric"
          [value]="scoreHigh()"
          (input)="onScoreHigh($event)"
          (focus)="onFocus('scoreHigh')"
        />
        <label for="setting-proof-kinds">Proof kinds (comma separated: receipt, photo; a claim above the proof threshold needs a proof of each to be settled or approved; blank: none)</label>
        <input
          id="setting-proof-kinds"
          data-testid="setting-proof-kinds"
          [value]="proofKinds()"
          (input)="onProofKinds($event)"
          (focus)="onFocus('proofKinds')"
        />
        <label for="setting-default-grade">Default grade (one of the sheet's grades: the grade a quick-added person, or an import line with a blank grade, takes; blank: A)</label>
        <input
          id="setting-default-grade"
          data-testid="setting-default-grade"
          [value]="defaultGrade()"
          (input)="onDefaultGrade($event)"
          (focus)="onFocus('defaultGrade')"
        />
        @for (g of grades; track g) {
          <label [for]="'setting-grace-' + g">Grace days for grade {{ g }} (whole days after a claim's due-by before it is overdue; blank: none)</label>
          <input
            [id]="'setting-grace-' + g"
            [attr.data-testid]="'setting-grace-' + g"
            inputmode="numeric"
            [value]="gradeGrace()[g] ?? ''"
            (input)="onGradeGrace(g, $event)"
            (focus)="onGraceFocus(g)"
          />
          <label [for]="'setting-grace-' + g + '-from'">From (yyyy-mm-dd; blank: the sheet's today)</label>
          <input
            [id]="'setting-grace-' + g + '-from'"
            [attr.data-testid]="'setting-grace-' + g + '-from'"
            [value]="froms()['grace-' + g] ?? ''"
            (input)="onGraceFrom(g, $event)"
            (focus)="onGraceFocus(g)"
          />
        }
        <label for="setting-pot">Pot (shared out among the members of each balanced pool by their shares; blank: none)</label>
        <input
          id="setting-pot"
          data-testid="setting-pot"
          inputmode="decimal"
          [value]="pot()"
          (input)="onPot($event)"
          (focus)="onFocus('pot')"
        />
        <label for="setting-alert-threshold">Alert threshold (a person whose due-total rises above it is alerted; blank: off)</label>
        <input
          id="setting-alert-threshold"
          data-testid="setting-alert-threshold"
          inputmode="decimal"
          [value]="alertThreshold()"
          (input)="onAlertThreshold($event)"
          (focus)="onFocus('alertThreshold')"
        />
        <label for="setting-fiscal-start-month">Fiscal year start month (1 to 12)</label>
        <input
          id="setting-fiscal-start-month"
          data-testid="setting-fiscal-start-month"
          inputmode="numeric"
          [value]="fiscalStartMonth()"
          (input)="onFiscalStartMonth($event)"
          (focus)="onFocus('fiscalStartMonth')"
        />
        <label for="setting-parent">Parent sheet id (its rates are used for a grade with none in force here; blank: none)</label>
        <input
          id="setting-parent"
          data-testid="setting-parent"
          [value]="parent()"
          (input)="onParent($event)"
          (focus)="onFocus('parent')"
        />
        <label for="setting-cap">Cap (a person's due-total is at most this; blank: no cap)</label>
        <input
          id="setting-cap"
          data-testid="setting-cap"
          inputmode="decimal"
          [value]="cap()"
          (input)="onCap($event)"
          (focus)="onFocus('cap')"
        />
        <label for="setting-cap-from">From (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-cap-from"
          data-testid="setting-cap-from"
          [value]="froms()['cap'] ?? ''"
          (input)="onFrom('cap', $event)"
          (focus)="onFocus('cap')"
        />
        <label for="setting-rounding">Rounding mode (half-up or half-even; a claim dated while one is in force rounds by it; blank: none, the policy date decides)</label>
        <input
          id="setting-rounding"
          data-testid="setting-rounding"
          [value]="rounding()"
          (input)="onRounding($event)"
          (focus)="onFocus('rounding')"
        />
        <label for="setting-rounding-from">From (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-rounding-from"
          data-testid="setting-rounding-from"
          [value]="froms()['rounding'] ?? ''"
          (input)="onFrom('rounding', $event)"
          (focus)="onFocus('rounding')"
        />
        <label for="setting-proof-threshold">Proof threshold (a claim due above this needs a proof to be settled; blank: none)</label>
        <input
          id="setting-proof-threshold"
          data-testid="setting-proof-threshold"
          inputmode="decimal"
          [value]="proofThreshold()"
          (input)="onProofThreshold($event)"
          (focus)="onFocus('proofThreshold')"
        />
        <label for="setting-proof-threshold-from">From (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-proof-threshold-from"
          data-testid="setting-proof-threshold-from"
          [value]="froms()['proof-threshold'] ?? ''"
          (input)="onFrom('proof-threshold', $event)"
          (focus)="onFocus('proofThreshold')"
        />
        @for (g of grades; track g) {
          <label [for]="'setting-proof-threshold-' + g">Proof threshold for grade {{ g }} (blank: none, the sheet's applies)</label>
          <input
            [id]="'setting-proof-threshold-' + g"
            [attr.data-testid]="'setting-proof-threshold-' + g"
            inputmode="decimal"
            [value]="gradeProof()[g] ?? ''"
            (input)="onGradeProof(g, $event)"
            (focus)="onProofFocus(g)"
          />
          <label [for]="'setting-proof-threshold-' + g + '-from'">From (yyyy-mm-dd; blank: the sheet's today)</label>
          <input
            [id]="'setting-proof-threshold-' + g + '-from'"
            [attr.data-testid]="'setting-proof-threshold-' + g + '-from'"
            [value]="froms()['proof-threshold-' + g] ?? ''"
            (input)="onProofFrom(g, $event)"
            (focus)="onProofFocus(g)"
          />
        }
        <label for="setting-note-threshold">Note threshold (a claim due above this needs a note to be opened; blank: none)</label>
        <input
          id="setting-note-threshold"
          data-testid="setting-note-threshold"
          inputmode="decimal"
          [value]="noteThreshold()"
          (input)="onNoteThreshold($event)"
          (focus)="onFocus('noteThreshold')"
        />
        <label for="setting-note-threshold-from">From (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-note-threshold-from"
          data-testid="setting-note-threshold-from"
          [value]="froms()['note-threshold'] ?? ''"
          (input)="onFrom('note-threshold', $event)"
          (focus)="onFocus('noteThreshold')"
        />
        <label for="setting-review-threshold">Review threshold (a claim due above this goes to REVIEW when opened; blank: none)</label>
        <input
          id="setting-review-threshold"
          data-testid="setting-review-threshold"
          inputmode="decimal"
          [value]="reviewThreshold()"
          (input)="onReviewThreshold($event)"
          (focus)="onFocus('reviewThreshold')"
        />
        <label for="setting-review-threshold-from">From (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-review-threshold-from"
          data-testid="setting-review-threshold-from"
          [value]="froms()['review-threshold'] ?? ''"
          (input)="onFrom('review-threshold', $event)"
          (focus)="onFocus('reviewThreshold')"
        />
        <fieldset>
          <legend>Permissions (roles that may take each action, comma separated: clerk, steward; blank: the standing rule)</legend>
          @for (a of permActions; track a) {
            <label [for]="'setting-perm-' + a">Who may {{ a }} (blank: {{ standingPerms[a] }})</label>
            <input
              [id]="'setting-perm-' + a"
              [attr.data-testid]="'setting-perm-' + a"
              [value]="perms()[a] ?? ''"
              (input)="onPerm(a, $event)"
              (focus)="onPermFocus(a)"
            />
          }
        </fieldset>
        <button type="submit" data-testid="settings-save" [disabled]="busy()">Save settings</button>
        @if (settingsError(); as err) {
          <p role="alert" data-testid="settings-error">{{ err }}</p>
        }
      </form>
      <p>
        Clerk limit in force:
        <span data-testid="setting-clerk-limit-current">{{ settings.clerkLimit() ?? '' | fig }}</span>
        @if (settings.clerkLimit() === null) {
          <span>(no limit)</span>
        }
      </p>
      @for (g of grades; track g) {
        <p>
          Clerk limit for grade {{ g }} in force:
          <span [attr.data-testid]="'setting-clerk-limit-' + g + '-current'">{{ settings.gradeClerkLimit()[g] ?? '' | fig }}</span>
          @if (settings.gradeClerkLimit()[g] === undefined) {
            <span>(none)</span>
          }
        </p>
      }
      <p>
        Floor in force:
        <span data-testid="setting-floor-current">{{ settings.floor() ?? '' | fig }}</span>
      </p>
      <p>
        Terms in force:
        <span data-testid="setting-terms-current">{{ settings.terms() ?? '' }}</span>
      </p>
      @for (g of grades; track g) {
        <p>
          Terms for grade {{ g }} in force:
          <span [attr.data-testid]="'setting-terms-' + g + '-current'">{{ settings.gradeTerms()[g] ?? '' }}</span>
          @if (settings.gradeTerms()[g] === undefined) {
            <span>(the sheet's terms)</span>
          }
        </p>
      }
      <p>
        Late percent in force:
        <span data-testid="setting-late-pct-current">{{ settings.latePct() ?? '' | fig }}</span>
      </p>
      <p>
        Policy date in force:
        <span data-testid="setting-policy-date-current">{{ settings.policyDate() ?? '' }}</span>
        @if (settings.policyDate() === null) {
          <span>(the sheet's today)</span>
        }
      </p>
      <p>
        Period numbering from:
        <span data-testid="setting-period-numbering-from-current">{{ settings.periodNumberingFrom() ?? '' }}</span>
        @if (settings.periodNumberingFrom() === null) {
          <span>(off)</span>
        }
      </p>
      <p>
        Entry date:
        <span data-testid="setting-entry-date-current">{{ settings.entryDate() ?? '' }}</span>
        @if (settings.entryDate() === null) {
          <span>(off)</span>
        }
      </p>
      <p>
        Grace days:
        <span data-testid="setting-grace-days-current">{{ settings.graceDays() ?? '' }}</span>
        @if (settings.graceDays() === null) {
          <span>(off)</span>
        }
      </p>
      <p>
        Escalate after:
        <span data-testid="setting-escalate-after-current">{{ settings.escalateAfter() ?? '' }}</span>
        @if (settings.escalateAfter() === null) {
          <span>(off)</span>
        }
      </p>
      <p>
        Review SLA:
        <span data-testid="setting-review-sla-current">{{ settings.reviewSla() ?? '' }}</span>
        @if (settings.reviewSla() === null) {
          <span>(none)</span>
        }
      </p>
      <p>
        Pending SLA:
        <span data-testid="setting-pending-sla-current">{{ settings.pendingSla() ?? '' }}</span>
        @if (settings.pendingSla() === null) {
          <span>(none)</span>
        }
      </p>
      <p>
        Max open claims:
        <span data-testid="setting-max-open-current">{{ settings.maxOpen() ?? '' }}</span>
        @if (settings.maxOpen() === null) {
          <span>(none)</span>
        }
      </p>
      <p>
        Score log:
        <span data-testid="setting-score-log-current">{{ settings.scoreLog() ?? '' }}</span>
        @if (settings.scoreLog() === null) {
          <span>(off)</span>
        }
      </p>
      <p>
        Mid score threshold:
        <span data-testid="setting-score-mid-current">{{ settings.scoreMid() ?? '' }}</span>
        @if (settings.scoreMid() === null) {
          <span>(unset)</span>
        }
      </p>
      <p>
        High score threshold:
        <span data-testid="setting-score-high-current">{{ settings.scoreHigh() ?? '' }}</span>
        @if (settings.scoreHigh() === null) {
          <span>(unset)</span>
        }
      </p>
      <p>
        Proof kinds:
        <span data-testid="setting-proof-kinds-current">{{ settings.proofKinds() ?? '' }}</span>
        @if (settings.proofKinds() === null) {
          <span>(none)</span>
        }
      </p>
      <p>
        Default grade:
        <span data-testid="setting-default-grade-current">{{ settings.defaultGrade() ?? '' }}</span>
        @if (settings.defaultGrade() === null) {
          <span>(blank: A)</span>
        }
      </p>
      @for (g of grades; track g) {
        <p>
          Grace days for grade {{ g }} in force:
          <span [attr.data-testid]="'setting-grace-' + g + '-current'">{{ settings.gradeGrace()[g] ?? '' }}</span>
          @if (settings.gradeGrace()[g] === undefined) {
            <span>(none)</span>
          }
        </p>
      }
      <p>
        Pot:
        <span data-testid="setting-pot-current">{{ settings.pot() ?? '' | fig }}</span>
        @if (settings.pot() === null) {
          <span>(none)</span>
        }
      </p>
      <p>
        Alert threshold:
        <span data-testid="setting-alert-threshold-current">{{ settings.alertThreshold() ?? '' | fig }}</span>
        @if (settings.alertThreshold() === null) {
          <span>(off)</span>
        }
      </p>
      <p>
        Fiscal year starts in month:
        <span data-testid="setting-fiscal-start-month-current">{{ settings.fiscalStartMonth() }}</span>
      </p>
      <p>
        Parent sheet:
        <span data-testid="setting-parent-current">{{ settings.parent() ?? '' }}</span>
        @if (settings.parent() === null) {
          <span>(none)</span>
        }
      </p>
      <p>
        Cap in force:
        <span data-testid="setting-cap-current">{{ settings.cap() ?? '' | fig }}</span>
        @if (settings.cap() === null) {
          <span>(no cap)</span>
        }
      </p>
      <p>
        Policy version:
        <span data-testid="policy-version">{{ settings.policyVersion() }}</span>
      </p>
      <app-policy-versions />
      <p>
        Rounding mode in force:
        <span data-testid="setting-rounding-current">{{ settings.rounding() ?? '' }}</span>
        @if (settings.rounding() === null) {
          <span>(none: the policy date decides)</span>
        }
      </p>
      <p>
        Proof threshold in force:
        <span data-testid="setting-proof-threshold-current">{{ settings.proofThreshold() ?? '' | fig }}</span>
        @if (settings.proofThreshold() === null) {
          <span>(none)</span>
        }
      </p>
      @for (g of grades; track g) {
        <p>
          Proof threshold for grade {{ g }} in force:
          <span [attr.data-testid]="'setting-proof-threshold-' + g + '-current'">{{ settings.gradeProofThreshold()[g] ?? '' | fig }}</span>
          @if (settings.gradeProofThreshold()[g] === undefined) {
            <span>(none)</span>
          }
        </p>
      }
      <p>
        Note threshold in force:
        <span data-testid="setting-note-threshold-current">{{ settings.noteThreshold() ?? '' | fig }}</span>
        @if (settings.noteThreshold() === null) {
          <span>(none)</span>
        }
      </p>
      <p>
        Review threshold in force:
        <span data-testid="setting-review-threshold-current">{{ settings.reviewThreshold() ?? '' | fig }}</span>
        @if (settings.reviewThreshold() === null) {
          <span>(none)</span>
        }
      </p>
      @for (a of permActions; track a) {
        <p>
          Who may {{ a }}:
          <span [attr.data-testid]="'setting-perm-' + a + '-current'">{{ settings.permissions()[a] ?? '' }}</span>
          @if (!settings.permissions()[a]) {
            <span>(standing rule: {{ standingPerms[a] }})</span>
          }
        </p>
      }
      <form (submit)="saveRole($event)" aria-label="Assign a role">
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
          @for (r of roles; track r) {
            <option [value]="r"></option>
          }
        </datalist>
        <button type="submit" data-testid="role-form-submit" [disabled]="busy()">Set role</button>
        @if (roleError(); as err) {
          <p role="alert" data-testid="role-form-error">{{ err }}</p>
        }
      </form>
      <ul aria-label="Roles (anyone else is a clerk)">
        @for (r of settings.roles(); track r.user) {
          <li [attr.data-testid]="'role-row-' + r.user">
            <span data-testid="role-user">{{ r.user }}</span>:
            <span data-testid="role-value">{{ r.role }}</span>
          </li>
        }
      </ul>
      <form (submit)="addHoliday($event)" aria-label="Add a holiday">
        <label for="holiday-date">Holiday</label>
        <input id="holiday-date" type="date" data-testid="holiday-date" [value]="holidayDate()" (input)="onHolidayDate($event)" />
        <button type="submit" data-testid="holiday-add" [disabled]="busy()">Add holiday</button>
        @if (holidayError(); as err) {
          <p role="alert" data-testid="holiday-error">{{ err }}</p>
        }
      </form>
      <ul aria-label="Holidays (a due-by falling on one moves to the next day that is not)">
        @for (h of settings.holidays(); track h) {
          <li [attr.data-testid]="'holiday-row-' + h"><span data-testid="holiday-value">{{ h }}</span></li>
        }
      </ul>
    </section>
  `,
})
export class SettingsSection {
  protected readonly settings = inject(Settings);
  private readonly session = inject(Session);
  private readonly people = inject(People);
  protected readonly roles = ROLES;
  protected readonly grades = GRADES;
  private readonly sheetGrades = inject(Grades).codes;
  protected readonly permActions = PERM_ACTIONS;
  protected readonly standingPerms = STANDING_PERMS;
  /** The permission entries typed in, by action. */
  protected readonly perms = signal<Partial<Record<PermAction, string>>>({});
  /** The actions whose permission entry was typed in since the last save. */
  private readonly permsTouched = new Set<PermAction>();
  /** The permission field last focused since the last save. */
  private focusedPerm: PermAction | null = null;
  /** The terms typed in for each grade. */
  protected readonly gradeTerms = signal<Partial<Record<Grade, string>>>({});
  /** The grades whose terms were typed in since the last save. */
  private readonly gradesTouched = new Set<Grade>();
  /** The grade terms field last focused since the last save. */
  private focusedGrade: Grade | null = null;
  /** The grace days typed in for each grade. */
  protected readonly gradeGrace = signal<Partial<Record<Grade, string>>>({});
  /** The grades whose grace days were typed in since the last save. */
  private readonly graceTouched = new Set<Grade>();
  /** The grade grace field last focused since the last save. */
  private focusedGrace: Grade | null = null;
  /** The clerk limit typed in for each grade. */
  protected readonly gradeLimit = signal<Partial<Record<Grade, string>>>({});
  /** The grades whose clerk limit was typed in since the last save. */
  private readonly limitTouched = new Set<Grade>();
  /** The grade clerk limit field last focused since the last save. */
  private focusedLimit: Grade | null = null;
  /** The proof threshold typed in for each grade. */
  protected readonly gradeProof = signal<Partial<Record<Grade, string>>>({});
  /** The grades whose proof threshold was typed in since the last save. */
  private readonly proofTouched = new Set<Grade>();
  /** The grade proof threshold field last focused since the last save. */
  private focusedProof: Grade | null = null;
  protected readonly limit = signal('');
  protected readonly floor = signal('');
  protected readonly terms = signal('');
  protected readonly latePct = signal('');
  protected readonly policyDate = signal('');
  protected readonly periodNumberingFrom = signal('');
  protected readonly entryDate = signal('');
  protected readonly graceDays = signal('');
  protected readonly escalateAfter = signal('');
  protected readonly reviewSla = signal('');
  protected readonly pendingSla = signal('');
  protected readonly maxOpen = signal('');
  protected readonly scoreLog = signal('');
  protected readonly scoreMid = signal('');
  protected readonly scoreHigh = signal('');
  protected readonly proofKinds = signal('');
  protected readonly defaultGrade = signal('');
  protected readonly pot = signal('');
  protected readonly alertThreshold = signal('');
  protected readonly parent = signal('');
  protected readonly fiscalStartMonth = signal('');
  protected readonly cap = signal('');
  protected readonly rounding = signal('');
  protected readonly proofThreshold = signal('');
  protected readonly noteThreshold = signal('');
  protected readonly reviewThreshold = signal('');
  /** The from-date typed in for each dated setting, by its key (floor, late-pct, terms, terms-A, clerk-limit, cap). */
  protected readonly froms = signal<Record<string, string>>({});
  /** The settings typed in since the last save. */
  private readonly touched = new Set<SettingKey>();
  /** The setting field last focused since the last save: filling a field with what it already shows reports no typing. */
  private focused: SettingKey | null = null;
  protected readonly roleUser = signal('');
  protected readonly role = signal('');
  protected readonly settingsError = signal<string | null>(null);
  protected readonly roleError = signal<string | null>(null);
  protected readonly holidayDate = signal('');
  protected readonly holidayError = signal<string | null>(null);
  protected readonly busy = signal(false);

  constructor() {
    // A newly loaded sheet starts with empty forms.
    effect(() => {
      this.session.loads();
      untracked(() => {
        this.limit.set('');
        this.floor.set('');
        this.terms.set('');
        this.latePct.set('');
        this.policyDate.set('');
        this.periodNumberingFrom.set('');
        this.entryDate.set('');
        this.graceDays.set('');
        this.escalateAfter.set('');
        this.reviewSla.set('');
        this.pendingSla.set('');
        this.maxOpen.set('');
        this.scoreLog.set('');
        this.scoreMid.set('');
        this.scoreHigh.set('');
        this.proofKinds.set('');
        this.defaultGrade.set('');
        this.pot.set('');
        this.alertThreshold.set('');
        this.parent.set('');
        this.fiscalStartMonth.set('');
        this.cap.set('');
        this.rounding.set('');
        this.proofThreshold.set('');
        this.noteThreshold.set('');
        this.reviewThreshold.set('');
        this.froms.set({});
        this.gradeTerms.set({});
        this.gradesTouched.clear();
        this.focusedGrade = null;
        this.gradeGrace.set({});
        this.graceTouched.clear();
        this.focusedGrace = null;
        this.gradeProof.set({});
        this.proofTouched.clear();
        this.focusedProof = null;
        this.gradeLimit.set({});
        this.limitTouched.clear();
        this.focusedLimit = null;
        this.perms.set({});
        this.permsTouched.clear();
        this.focusedPerm = null;
        this.touched.clear();
        this.focused = null;
        this.roleUser.set('');
        this.role.set('');
        this.settingsError.set(null);
        this.roleError.set(null);
        this.holidayDate.set('');
        this.holidayError.set(null);
      });
    });
  }

  protected onFocus(key: SettingKey): void {
    this.focusedLimit = null;
    this.focusedProof = null;
    this.focused = key;
    this.focusedGrade = null;
    this.focusedPerm = null;
    this.focusedGrace = null;
  }

  protected onGradeFocus(grade: Grade): void {
    this.focusedLimit = null;
    this.focusedProof = null;
    this.focusedGrade = grade;
    this.focused = null;
    this.focusedPerm = null;
    this.focusedGrace = null;
  }

  protected onGraceFocus(grade: Grade): void {
    this.focusedLimit = null;
    this.focusedProof = null;
    this.focusedGrace = grade;
    this.focused = null;
    this.focusedGrade = null;
    this.focusedPerm = null;
  }

  protected onPermFocus(action: PermAction): void {
    this.focusedLimit = null;
    this.focusedProof = null;
    this.focusedPerm = action;
    this.focused = null;
    this.focusedGrade = null;
    this.focusedGrace = null;
  }

  protected onLimitFocus(grade: Grade): void {
    this.focusedLimit = grade;
    this.focusedProof = null;
    this.focused = null;
    this.focusedGrade = null;
    this.focusedGrace = null;
    this.focusedPerm = null;
  }

  protected onGradeLimit(grade: Grade, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.gradeLimit.update((t) => ({ ...t, [grade]: value }));
    this.limitTouched.add(grade);
    this.settingsError.set(null);
  }

  protected onLimitFrom(grade: Grade, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.froms.update((f) => ({ ...f, [`clerk-limit-${grade}`]: value }));
    this.limitTouched.add(grade);
    this.settingsError.set(null);
  }

  protected onProofFocus(grade: Grade): void {
    this.focusedLimit = null;
    this.focusedProof = grade;
    this.focused = null;
    this.focusedGrade = null;
    this.focusedGrace = null;
    this.focusedPerm = null;
  }

  protected onGradeProof(grade: Grade, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.gradeProof.update((t) => ({ ...t, [grade]: value }));
    this.proofTouched.add(grade);
    this.settingsError.set(null);
  }

  protected onProofFrom(grade: Grade, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.froms.update((f) => ({ ...f, [`proof-threshold-${grade}`]: value }));
    this.proofTouched.add(grade);
    this.settingsError.set(null);
  }

  protected onGradeGrace(grade: Grade, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.gradeGrace.update((t) => ({ ...t, [grade]: value }));
    this.graceTouched.add(grade);
    this.settingsError.set(null);
  }

  protected onGraceFrom(grade: Grade, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.froms.update((f) => ({ ...f, [`grace-${grade}`]: value }));
    this.graceTouched.add(grade);
    this.settingsError.set(null);
  }

  protected onPerm(action: PermAction, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.perms.update((p) => ({ ...p, [action]: value }));
    this.permsTouched.add(action);
    this.settingsError.set(null);
  }

  protected onGradeTerms(grade: Grade, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.gradeTerms.update((t) => ({ ...t, [grade]: value }));
    this.gradesTouched.add(grade);
    this.settingsError.set(null);
  }

  /** A from-date typed for a dated setting: saving it records the setting's value from that date. */
  protected onFrom(key: string, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.froms.update((f) => ({ ...f, [key]: value }));
    const setting = (Object.keys(DATED_KEYS) as SettingKey[]).find((k) => DATED_KEYS[k] === key);
    if (setting) this.touched.add(setting);
    this.settingsError.set(null);
  }

  protected onGradeFrom(grade: Grade, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.froms.update((f) => ({ ...f, [`terms-${grade}`]: value }));
    this.gradesTouched.add(grade);
    this.settingsError.set(null);
  }

  protected onLimit(e: Event): void {
    this.limit.set((e.target as HTMLInputElement).value);
    this.touched.add('clerkLimit');
    this.settingsError.set(null);
  }

  protected onFloor(e: Event): void {
    this.floor.set((e.target as HTMLInputElement).value);
    this.touched.add('floor');
    this.settingsError.set(null);
  }

  protected onTerms(e: Event): void {
    this.terms.set((e.target as HTMLInputElement).value);
    this.touched.add('terms');
    this.settingsError.set(null);
  }

  protected onLatePct(e: Event): void {
    this.latePct.set((e.target as HTMLInputElement).value);
    this.touched.add('latePct');
    this.settingsError.set(null);
  }

  protected onPolicyDate(e: Event): void {
    this.policyDate.set((e.target as HTMLInputElement).value);
    this.touched.add('policyDate');
    this.settingsError.set(null);
  }

  protected onPeriodNumberingFrom(e: Event): void {
    this.periodNumberingFrom.set((e.target as HTMLInputElement).value);
    this.touched.add('periodNumberingFrom');
    this.settingsError.set(null);
  }

  protected onEntryDate(e: Event): void {
    this.entryDate.set((e.target as HTMLInputElement).value);
    this.touched.add('entryDate');
    this.settingsError.set(null);
  }

  protected onGraceDays(e: Event): void {
    this.graceDays.set((e.target as HTMLInputElement).value);
    this.touched.add('graceDays');
    this.settingsError.set(null);
  }

  protected onEscalateAfter(e: Event): void {
    this.escalateAfter.set((e.target as HTMLInputElement).value);
    this.touched.add('escalateAfter');
    this.settingsError.set(null);
  }

  protected onScoreLog(e: Event): void {
    this.scoreLog.set((e.target as HTMLInputElement).value);
    this.touched.add('scoreLog');
    this.settingsError.set(null);
  }

  protected onScoreMid(e: Event): void {
    this.scoreMid.set((e.target as HTMLInputElement).value);
    this.touched.add('scoreMid');
    this.settingsError.set(null);
  }

  protected onScoreHigh(e: Event): void {
    this.scoreHigh.set((e.target as HTMLInputElement).value);
    this.touched.add('scoreHigh');
    this.settingsError.set(null);
  }

  protected onMaxOpen(e: Event): void {
    this.maxOpen.set((e.target as HTMLInputElement).value);
    this.touched.add('maxOpen');
    this.settingsError.set(null);
  }

  protected onPendingSla(e: Event): void {
    this.pendingSla.set((e.target as HTMLInputElement).value);
    this.touched.add('pendingSla');
  }

  protected onReviewSla(e: Event): void {
    this.reviewSla.set((e.target as HTMLInputElement).value);
    this.touched.add('reviewSla');
    this.settingsError.set(null);
  }

  protected onProofKinds(e: Event): void {
    this.proofKinds.set((e.target as HTMLInputElement).value);
    this.touched.add('proofKinds');
    this.settingsError.set(null);
  }

  protected onDefaultGrade(e: Event): void {
    this.defaultGrade.set((e.target as HTMLInputElement).value);
    this.touched.add('defaultGrade');
    this.settingsError.set(null);
  }

  protected onPot(e: Event): void {
    this.pot.set((e.target as HTMLInputElement).value);
    this.touched.add('pot');
    this.settingsError.set(null);
  }

  protected onAlertThreshold(e: Event): void {
    this.alertThreshold.set((e.target as HTMLInputElement).value);
    this.touched.add('alertThreshold');
    this.settingsError.set(null);
  }

  protected onFiscalStartMonth(e: Event): void {
    this.fiscalStartMonth.set((e.target as HTMLInputElement).value);
    this.touched.add('fiscalStartMonth');
    this.settingsError.set(null);
  }

  protected onParent(e: Event): void {
    this.parent.set((e.target as HTMLInputElement).value);
    this.touched.add('parent');
    this.settingsError.set(null);
  }

  protected onCap(e: Event): void {
    this.cap.set((e.target as HTMLInputElement).value);
    this.touched.add('cap');
    this.settingsError.set(null);
  }

  protected onRounding(e: Event): void {
    this.rounding.set((e.target as HTMLInputElement).value);
    this.touched.add('rounding');
    this.settingsError.set(null);
  }

  protected onProofThreshold(e: Event): void {
    this.proofThreshold.set((e.target as HTMLInputElement).value);
    this.touched.add('proofThreshold');
    this.settingsError.set(null);
  }

  protected onReviewThreshold(e: Event): void {
    this.reviewThreshold.set((e.target as HTMLInputElement).value);
    this.touched.add('reviewThreshold');
    this.settingsError.set(null);
  }

  protected onNoteThreshold(e: Event): void {
    this.noteThreshold.set((e.target as HTMLInputElement).value);
    this.touched.add('noteThreshold');
    this.settingsError.set(null);
  }

  protected onRoleUser(e: Event): void {
    this.roleUser.set((e.target as HTMLInputElement).value);
    this.roleError.set(null);
  }

  protected onHolidayDate(e: Event): void {
    this.holidayDate.set((e.target as HTMLInputElement).value);
    this.holidayError.set(null);
  }

  protected async addHoliday(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.holidayError.set(null);
    const date = this.holidayDate().trim();
    if (date && this.settings.holidays().includes(date)) {
      this.holidayError.set(`The holiday ${date} is already on the list.`);
      return;
    }
    this.busy.set(true);
    try {
      await this.settings.addHoliday(date);
    } catch (err: unknown) {
      this.holidayError.set(refusal(err) ?? 'The holiday could not be added.');
    } finally {
      this.busy.set(false);
    }
  }

  protected onRole(e: Event): void {
    this.role.set((e.target as HTMLInputElement).value);
    this.roleError.set(null);
  }

  protected async saveSettings(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.settingsError.set(null);
    const change: SettingsChange = {};
    // The floor and the terms are saved only when typed in (they cannot be blank). With nothing typed in, the
    // clerk limit and the policy date are saved when what is shown differs from what is in force (a field cleared
    // by filling it with nothing may report no typing); when neither does, the clerk limit is saved as shown
    // (blank: no limit).
    if (this.touched.size === 0 && this.gradesTouched.size === 0 && this.permsTouched.size === 0 && this.graceTouched.size === 0 && this.proofTouched.size === 0 && this.limitTouched.size === 0) {
      if (this.focused !== null) this.touched.add(this.focused);
      else if (this.focusedGrade !== null) this.gradesTouched.add(this.focusedGrade);
      else if (this.focusedPerm !== null) this.permsTouched.add(this.focusedPerm);
      else if (this.focusedGrace !== null) this.graceTouched.add(this.focusedGrace);
      else if (this.focusedProof !== null) this.proofTouched.add(this.focusedProof);
      else if (this.focusedLimit !== null) this.limitTouched.add(this.focusedLimit);
    }
    const typed = this.touched.size > 0 || this.gradesTouched.size > 0 || this.permsTouched.size > 0 || this.graceTouched.size > 0 || this.proofTouched.size > 0 || this.limitTouched.size > 0;
    const limitDiffers = this.limit().trim() !== (this.settings.clerkLimit() ?? '');
    const policyDiffers = this.policyDate().trim() !== (this.settings.policyDate() ?? '');
    const numberingDiffers = this.periodNumberingFrom().trim() !== (this.settings.periodNumberingFrom() ?? '');
    if (!typed && policyDiffers) this.touched.add('policyDate');
    const graceDiffers = this.graceDays().trim() !== (this.settings.graceDays() ?? '');
    if (!typed && numberingDiffers) this.touched.add('periodNumberingFrom');
    if (!typed && graceDiffers) this.touched.add('graceDays');
    const escalateDiffers = this.escalateAfter().trim() !== (this.settings.escalateAfter() ?? '');
    if (!typed && escalateDiffers) this.touched.add('escalateAfter');
    const slaDiffers = this.reviewSla().trim() !== (this.settings.reviewSla() ?? '');
    if (!typed && slaDiffers) this.touched.add('reviewSla');
    const pendingSlaDiffers = this.pendingSla().trim() !== (this.settings.pendingSla() ?? '');
    if (!typed && pendingSlaDiffers) this.touched.add('pendingSla');
    const maxOpenDiffers = this.maxOpen().trim() !== (this.settings.maxOpen() ?? '');
    if (!typed && maxOpenDiffers) this.touched.add('maxOpen');
    const scoreLogDiffers = this.scoreLog().trim() !== (this.settings.scoreLog() ?? '');
    if (!typed && scoreLogDiffers) this.touched.add('scoreLog');
    const scoreMidDiffers = this.scoreMid().trim() !== (this.settings.scoreMid() ?? '');
    if (!typed && scoreMidDiffers) this.touched.add('scoreMid');
    const scoreHighDiffers = this.scoreHigh().trim() !== (this.settings.scoreHigh() ?? '');
    if (!typed && scoreHighDiffers) this.touched.add('scoreHigh');
    const kindsDiffers = this.proofKinds().trim() !== (this.settings.proofKinds() ?? '');
    if (!typed && kindsDiffers) this.touched.add('proofKinds');
    const defaultGradeDiffers = this.defaultGrade().trim() !== (this.settings.defaultGrade() ?? '');
    if (!typed && defaultGradeDiffers) this.touched.add('defaultGrade');
    const entryDiffers = this.entryDate().trim() !== (this.settings.entryDate() ?? '');
    if (!typed && entryDiffers) this.touched.add('entryDate');
    const potDiffers = this.pot().trim() !== (this.settings.pot() ?? '');
    if (!typed && potDiffers) this.touched.add('pot');
    const alertDiffers = this.alertThreshold().trim() !== (this.settings.alertThreshold() ?? '');
    if (!typed && alertDiffers) this.touched.add('alertThreshold');
    const parentDiffers = this.parent().trim() !== (this.settings.parent() ?? '');
    if (!typed && parentDiffers) this.touched.add('parent');
    if (this.touched.has('clerkLimit') || (!typed && (limitDiffers || (!policyDiffers && !numberingDiffers && !graceDiffers && !escalateDiffers && !slaDiffers && !scoreLogDiffers && !scoreMidDiffers && !scoreHighDiffers && !kindsDiffers && !defaultGradeDiffers && !entryDiffers && !potDiffers && !alertDiffers && !parentDiffers)))) {
      const limit = this.limit().trim();
      if (limit && !AMOUNT_PATTERN.test(limit)) {
        this.settingsError.set('The clerk limit must be 0.00 or more with up to two decimals, or blank for no limit.');
        return;
      }
      change.clerkLimit = limit;
    }
    for (const g of GRADES) {
      if (!this.limitTouched.has(g)) continue;
      const limit = (this.gradeLimit()[g] ?? '').trim();
      if (limit && !AMOUNT_PATTERN.test(limit)) {
        this.settingsError.set(`The clerk limit of grade ${g} must be 0.00 or more with up to two decimals, or blank for none.`);
        return;
      }
      change.gradeClerkLimit = { ...change.gradeClerkLimit, [g]: limit };
    }
    if (this.touched.has('floor')) {
      const floor = this.floor().trim();
      if (!AMOUNT_PATTERN.test(floor)) {
        this.settingsError.set('The floor must be 0.00 or more with up to two decimals.');
        return;
      }
      change.floor = floor;
    }
    if (this.touched.has('terms')) {
      const terms = this.terms().trim();
      if (!/^\d{1,4}$/.test(terms)) {
        this.settingsError.set('The terms must be a whole number of days from 0 to 9999.');
        return;
      }
      change.terms = terms;
    }
    for (const g of GRADES) {
      if (!this.gradesTouched.has(g)) continue;
      const terms = (this.gradeTerms()[g] ?? '').trim();
      if (terms && !/^\d{1,4}$/.test(terms)) {
        this.settingsError.set(`The terms of grade ${g} must be a whole number of days from 0 to 9999, or blank for the sheet's terms.`);
        return;
      }
      change.gradeTerms = { ...change.gradeTerms, [g]: terms };
    }
    for (const g of GRADES) {
      if (!this.graceTouched.has(g)) continue;
      const days = (this.gradeGrace()[g] ?? '').trim();
      if (days && !/^\d{1,4}$/.test(days)) {
        this.settingsError.set(`The grace days of grade ${g} must be a whole number of days from 0 to 9999, or blank for none.`);
        return;
      }
      change.gradeGrace = { ...change.gradeGrace, [g]: days };
    }
    if (this.touched.has('latePct')) {
      const pct = this.latePct().trim();
      if (!RATE_PATTERN.test(pct) || Number(pct) > 100) {
        this.settingsError.set('The late percent must be from 0.00 to 100.00 with up to two decimals.');
        return;
      }
      change.latePct = pct;
    }
    if (this.touched.has('policyDate')) {
      const date = this.policyDate().trim();
      if (date && !validDate(date)) {
        this.settingsError.set("The policy date must be a date (yyyy-mm-dd), or blank for the sheet's today.");
        return;
      }
      change.policyDate = date;
    }
    if (this.touched.has('periodNumberingFrom')) {
      const date = this.periodNumberingFrom().trim();
      if (date && !validDate(date)) {
        this.settingsError.set('Period numbering from must be a date (yyyy-mm-dd), or blank for off.');
        return;
      }
      change.periodNumberingFrom = date;
    }
    if (this.touched.has('entryDate')) {
      const date = this.entryDate().trim();
      if (date && !validDate(date)) {
        this.settingsError.set('The entry date must be a date (yyyy-mm-dd), or blank for off.');
        return;
      }
      change.entryDate = date;
    }
    if (this.touched.has('graceDays')) {
      const days = this.graceDays().trim();
      if (days && !/^\d{1,4}$/.test(days)) {
        this.settingsError.set('The grace days must be a whole number of days from 0 to 9999, or blank for off.');
        return;
      }
      change.graceDays = days;
    }
    if (this.touched.has('escalateAfter')) {
      const days = this.escalateAfter().trim();
      if (days && !/^\d{1,4}$/.test(days)) {
        this.settingsError.set('The escalation gap must be a whole number of days from 0 to 9999, or blank for off.');
        return;
      }
      change.escalateAfter = days;
    }
    if (this.touched.has('reviewSla')) {
      const days = this.reviewSla().trim();
      if (days && !/^\d{1,4}$/.test(days)) {
        this.settingsError.set('The review SLA must be a whole number of days from 0 to 9999, or blank for none.');
        return;
      }
      change.reviewSla = days;
    }
    if (this.touched.has('pendingSla')) {
      const days = this.pendingSla().trim();
      if (days && !/^\d{1,4}$/.test(days)) {
        this.settingsError.set('The pending SLA must be a whole number of days from 0 to 9999, or blank for none.');
        return;
      }
      change.pendingSla = days;
    }
    if (this.touched.has('maxOpen')) {
      const max = this.maxOpen().trim();
      if (max && !/^\d{1,4}$/.test(max)) {
        this.settingsError.set('The maximum of open claims must be a whole number from 0 to 9999, or blank for none.');
        return;
      }
      change.maxOpen = max;
    }
    if (this.touched.has('scoreLog')) {
      const value = this.scoreLog().trim();
      if (value && value !== 'on') {
        this.settingsError.set('The score log must be on, or blank for off.');
        return;
      }
      change.scoreLog = value;
    }
    if (this.touched.has('scoreMid')) {
      const value = this.scoreMid().trim();
      if (value && !/^-?\d{1,6}$/.test(value)) {
        this.settingsError.set('The mid score threshold must be a whole number, or blank for unset.');
        return;
      }
      change.scoreMid = value;
    }
    if (this.touched.has('scoreHigh')) {
      const value = this.scoreHigh().trim();
      if (value && !/^-?\d{1,6}$/.test(value)) {
        this.settingsError.set('The high score threshold must be a whole number, or blank for unset.');
        return;
      }
      change.scoreHigh = value;
    }
    if (this.touched.has('proofKinds')) {
      const kinds = this.proofKinds().split(',').map((k) => k.trim()).filter((k) => k !== '');
      if (kinds.some((k) => k !== 'receipt' && k !== 'photo')) {
        this.settingsError.set('Each proof kind must be receipt or photo, comma separated, or blank for none.');
        return;
      }
      change.proofKinds = kinds.join(',');
    }
    if (this.touched.has('defaultGrade')) {
      const grade = this.defaultGrade().trim();
      if (grade && !this.sheetGrades().includes(grade)) {
        this.settingsError.set('The default grade must be one of the sheet\'s grades, or blank for A.');
        return;
      }
      change.defaultGrade = grade;
    }
    if (this.touched.has('pot')) {
      const pot = this.pot().trim();
      if (pot && !AMOUNT_PATTERN.test(pot)) {
        this.settingsError.set('The pot must be 0.00 or more with up to two decimals, or blank for none.');
        return;
      }
      change.pot = pot;
    }
    if (this.touched.has('alertThreshold')) {
      const threshold = this.alertThreshold().trim();
      if (threshold && !AMOUNT_PATTERN.test(threshold)) {
        this.settingsError.set('The alert threshold must be 0.00 or more with up to two decimals, or blank for off.');
        return;
      }
      change.alertThreshold = threshold;
    }
    if (this.touched.has('parent')) {
      change.parent = this.parent().trim();
    }
    if (this.touched.has('fiscalStartMonth')) {
      const month = this.fiscalStartMonth().trim();
      if (!/^\d{1,2}$/.test(month) || Number(month) < 1 || Number(month) > 12) {
        this.settingsError.set('The fiscal start month must be a whole month from 1 to 12.');
        return;
      }
      change.fiscalStartMonth = month;
    }
    if (this.touched.has('cap')) {
      const cap = this.cap().trim();
      if (cap && !AMOUNT_PATTERN.test(cap)) {
        this.settingsError.set('The cap must be 0.00 or more with up to two decimals, or blank for no cap.');
        return;
      }
      change.cap = cap;
    }
    if (this.touched.has('rounding')) {
      const rounding = this.rounding().trim();
      if (rounding && rounding !== 'half-up' && rounding !== 'half-even') {
        this.settingsError.set('The rounding mode must be half-up or half-even, or blank for none.');
        return;
      }
      change.rounding = rounding;
    }
    if (this.touched.has('proofThreshold')) {
      const threshold = this.proofThreshold().trim();
      if (threshold && !AMOUNT_PATTERN.test(threshold)) {
        this.settingsError.set('The proof threshold must be 0.00 or more with up to two decimals, or blank for none.');
        return;
      }
      change.proofThreshold = threshold;
    }
    for (const g of GRADES) {
      if (!this.proofTouched.has(g)) continue;
      const threshold = (this.gradeProof()[g] ?? '').trim();
      if (threshold && !AMOUNT_PATTERN.test(threshold)) {
        this.settingsError.set(`The proof threshold of grade ${g} must be 0.00 or more with up to two decimals, or blank for none.`);
        return;
      }
      change.gradeProofThreshold = { ...change.gradeProofThreshold, [g]: threshold };
    }
    if (this.touched.has('noteThreshold')) {
      const threshold = this.noteThreshold().trim();
      if (threshold && !AMOUNT_PATTERN.test(threshold)) {
        this.settingsError.set('The note threshold must be 0.00 or more with up to two decimals, or blank for none.');
        return;
      }
      change.noteThreshold = threshold;
    }
    if (this.touched.has('reviewThreshold')) {
      const threshold = this.reviewThreshold().trim();
      if (threshold && !AMOUNT_PATTERN.test(threshold)) {
        this.settingsError.set('The review threshold must be 0.00 or more with up to two decimals, or blank for none.');
        return;
      }
      change.reviewThreshold = threshold;
    }
    for (const a of PERM_ACTIONS) {
      if (!this.permsTouched.has(a)) continue;
      const parts = (this.perms()[a] ?? '').trim() === '' ? [] : (this.perms()[a] ?? '').split(',').map((r) => r.trim());
      if (parts.some((r) => r !== 'clerk' && r !== 'steward')) {
        this.settingsError.set(`The roles that may ${a} must be clerk or steward, comma separated, or blank for the standing rule.`);
        return;
      }
      change.permissions = { ...change.permissions, [a]: parts.filter((r, i) => parts.indexOf(r) === i).join(',') };
    }
    // Each dated setting being saved goes with its from-date, when one was typed in.
    const from: Record<string, string> = {};
    const dated = [
      ...(Object.keys(DATED_KEYS) as SettingKey[])
        .filter((k) => change[k as keyof SettingsChange] !== undefined)
        .map((k) => DATED_KEYS[k] as string),
      ...Object.keys(change.gradeTerms ?? {}).map((g) => `terms-${g}`),
      ...Object.keys(change.gradeGrace ?? {}).map((g) => `grace-${g}`),
      ...Object.keys(change.gradeProofThreshold ?? {}).map((g) => `proof-threshold-${g}`),
      ...Object.keys(change.gradeClerkLimit ?? {}).map((g) => `clerk-limit-${g}`),
    ];
    for (const key of dated) {
      const date = (this.froms()[key] ?? '').trim();
      if (!date) continue;
      if (!validDate(date)) {
        this.settingsError.set("The from-date must be a date (yyyy-mm-dd), or blank for the sheet's today.");
        return;
      }
      from[key] = date;
    }
    if (Object.keys(from).length > 0) change.from = from;
    this.busy.set(true);
    try {
      await this.settings.save(change);
      // A new parent moves the rates that grades without their own fall back to: re-read them.
      if (change.parent !== undefined) void this.people.reload().catch(() => undefined);
      this.touched.clear();
      this.focused = null;
      this.gradesTouched.clear();
      this.focusedGrade = null;
      this.graceTouched.clear();
      this.focusedGrace = null;
      this.proofTouched.clear();
      this.focusedProof = null;
      this.limitTouched.clear();
      this.focusedLimit = null;
      this.permsTouched.clear();
      this.focusedPerm = null;
    } catch (err: unknown) {
      this.settingsError.set(refusal(err) ?? 'The settings could not be saved.');
    } finally {
      this.busy.set(false);
    }
  }

  protected async saveRole(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.roleError.set(null);
    const name = this.roleUser().trim();
    const role = this.role().trim();
    if (!name) {
      this.roleError.set('Type the user name to give a role.');
      return;
    }
    if (!ROLES.includes(role as Role)) {
      this.roleError.set('The role must be clerk, steward, viewer or restricted.');
      return;
    }
    this.busy.set(true);
    try {
      await this.settings.setRole(name, role);
    } catch (err: unknown) {
      this.roleError.set(refusal(err) ?? 'The role could not be set.');
    } finally {
      this.busy.set(false);
    }
  }
}
