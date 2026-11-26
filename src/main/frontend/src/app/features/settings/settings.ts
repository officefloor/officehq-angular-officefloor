import { FigurePipe } from '../../shared/figure.pipe';
import { Component, computed, inject, linkedSignal, signal } from '@angular/core';
import { GRADES, Grade, Session } from '../../core/session';

/** A CSV cell: quoted when it holds a comma, quote or line break. */
function csvCell(v: string): string {
  return /[",\n\r]/.test(v) ? '"' + v.replace(/"/g, '""') + '"' : v;
}

// The sheet's settings: the permission matrix (not dated), the clerk limit (and each grade's own clerk limit, dated), the floor, the rounding mode, the terms (and each grade's own terms), each grade's grace days (dated), each grade's proof threshold (dated), the late percent, the policy date, the entry date (not dated), period numbering from, the grace days (not dated), the pot (not dated), the alert threshold (not dated), the fiscal year start month (not dated), the parent sheet (not dated), the default grade (not dated), the proof kinds (not dated), the cap, the proof threshold, and the roles assigned to user names (clerk by default, steward, viewer or restricted).
// All but the policy date and period numbering from are dated: each is saved from its from-date (blank: the sheet's
// today), and the value shown in force is the one in force on the sheet's today.
/** The actions of the permission matrix. */
const PERM_ACTIONS = ['open', 'settle', 'void', 'reassign', 'close', 'reopen', 'today'];

@Component({
  selector: 'app-settings',
  imports: [FigurePipe],
  template: `
    <section aria-labelledby="settings-heading">
      <h2 id="settings-heading">Settings</h2>
      <form (submit)="saveSettings($event)" aria-label="Settings">
        <label for="setting-clerk-limit">Clerk limit (blank: none)</label>
        <input
          id="setting-clerk-limit"
          data-testid="setting-clerk-limit"
          inputmode="decimal"
          [value]="limit()"
          (input)="limit.set($any($event.target).value); limitDirty = true; settingsError.set(null)"
        />
        <label for="setting-clerk-limit-from">Clerk limit from (yyyy-mm-dd; blank: today)</label>
        <input
          id="setting-clerk-limit-from"
          data-testid="setting-clerk-limit-from"
          placeholder="yyyy-mm-dd"
          [value]="fromInput()['clerk-limit'] ?? ''"
          (input)="setFrom('clerk-limit', $any($event.target).value)"
        />
        @for (g of grades; track g) {
          <label [for]="'setting-clerk-limit-' + g">Clerk limit for grade {{ g }} (blank: none; the sheet's applies)</label>
          <input
            [id]="'setting-clerk-limit-' + g"
            [attr.data-testid]="'setting-clerk-limit-' + g"
            inputmode="decimal"
            [value]="gradeClerkLimitInput()[g]"
            (input)="setGradeClerkLimitInput(g, $any($event.target).value)"
          />
          <label [for]="'setting-clerk-limit-' + g + '-from'">Clerk limit for grade {{ g }} from (yyyy-mm-dd; blank: today)</label>
          <input
            [id]="'setting-clerk-limit-' + g + '-from'"
            [attr.data-testid]="'setting-clerk-limit-' + g + '-from'"
            placeholder="yyyy-mm-dd"
            [value]="fromInput()['clerk-limit-' + g] ?? ''"
            (input)="setFrom('clerk-limit-' + g, $any($event.target).value)"
          />
        }
        <label for="setting-floor">Floor (least live due)</label>
        <input
          id="setting-floor"
          data-testid="setting-floor"
          inputmode="decimal"
          [value]="floorInput()"
          (input)="floorInput.set($any($event.target).value); floorDirty = true; settingsError.set(null)"
        />
        <label for="setting-floor-from">Floor from (yyyy-mm-dd; blank: today)</label>
        <input
          id="setting-floor-from"
          data-testid="setting-floor-from"
          placeholder="yyyy-mm-dd"
          [value]="fromInput()['floor'] ?? ''"
          (input)="setFrom('floor', $any($event.target).value)"
        />
        <label for="setting-rounding">Rounding mode (half-up or half-even; blank: none, the policy date decides)</label>
        <input
          id="setting-rounding"
          data-testid="setting-rounding"
          [value]="roundingInput()"
          (focus)="roundingDirty = true"
          (input)="roundingInput.set($any($event.target).value); roundingDirty = true; settingsError.set(null)"
        />
        <label for="setting-rounding-from">Rounding mode from (yyyy-mm-dd; blank: today)</label>
        <input
          id="setting-rounding-from"
          data-testid="setting-rounding-from"
          placeholder="yyyy-mm-dd"
          [value]="fromInput()['rounding'] ?? ''"
          (input)="setFrom('rounding', $any($event.target).value)"
        />
        <label for="setting-terms">Terms (days a claim is due by)</label>
        <input
          id="setting-terms"
          data-testid="setting-terms"
          inputmode="numeric"
          [value]="termsInput()"
          (input)="termsInput.set($any($event.target).value); termsDirty = true; settingsError.set(null)"
        />
        <label for="setting-terms-from">Terms from (yyyy-mm-dd; blank: today)</label>
        <input
          id="setting-terms-from"
          data-testid="setting-terms-from"
          placeholder="yyyy-mm-dd"
          [value]="fromInput()['terms'] ?? ''"
          (input)="setFrom('terms', $any($event.target).value)"
        />
        @for (g of grades; track g) {
          <label [for]="'setting-terms-' + g">Terms for grade {{ g }} (blank: the sheet's terms)</label>
          <input
            [id]="'setting-terms-' + g"
            [attr.data-testid]="'setting-terms-' + g"
            inputmode="numeric"
            [value]="gradeTermsInput()[g]"
            (input)="setGradeTermsInput(g, $any($event.target).value)"
          />
          <label [for]="'setting-terms-' + g + '-from'">Terms for grade {{ g }} from (yyyy-mm-dd; blank: today)</label>
          <input
            [id]="'setting-terms-' + g + '-from'"
            [attr.data-testid]="'setting-terms-' + g + '-from'"
            placeholder="yyyy-mm-dd"
            [value]="fromInput()['terms-' + g] ?? ''"
            (input)="setFrom('terms-' + g, $any($event.target).value)"
          />
        }
        @for (g of grades; track g) {
          <label [for]="'setting-grace-' + g">Grace days for grade {{ g }} (blank: none; a claim goes overdue only once past its due-by plus these days)</label>
          <input
            [id]="'setting-grace-' + g"
            [attr.data-testid]="'setting-grace-' + g"
            inputmode="numeric"
            [value]="gradeGraceInput()[g]"
            (input)="setGradeGraceInput(g, $any($event.target).value)"
          />
          <label [for]="'setting-grace-' + g + '-from'">Grace days for grade {{ g }} from (yyyy-mm-dd; blank: today)</label>
          <input
            [id]="'setting-grace-' + g + '-from'"
            [attr.data-testid]="'setting-grace-' + g + '-from'"
            placeholder="yyyy-mm-dd"
            [value]="fromInput()['grace-' + g] ?? ''"
            (input)="setFrom('grace-' + g, $any($event.target).value)"
          />
        }
        <label for="setting-late-pct">Late percent (per full 30 days overdue)</label>
        <input
          id="setting-late-pct"
          data-testid="setting-late-pct"
          inputmode="decimal"
          [value]="latePctInput()"
          (input)="latePctInput.set($any($event.target).value); latePctDirty = true; settingsError.set(null)"
        />
        <label for="setting-late-pct-from">Late percent from (yyyy-mm-dd; blank: today)</label>
        <input
          id="setting-late-pct-from"
          data-testid="setting-late-pct-from"
          placeholder="yyyy-mm-dd"
          [value]="fromInput()['late-pct'] ?? ''"
          (input)="setFrom('late-pct', $any($event.target).value)"
        />
        <label for="setting-policy-date">Policy date (blank: today; before it rounds half up, on or after half to even)</label>
        <input
          id="setting-policy-date"
          data-testid="setting-policy-date"
          placeholder="yyyy-mm-dd"
          [value]="policyDateInput()"
          (focus)="policyDateDirty = true"
          (input)="policyDateInput.set($any($event.target).value); policyDateDirty = true; settingsError.set(null)"
        />
        <label for="setting-entry-date">Entry date (blank: off; while set, the default date of a new claim)</label>
        <input
          id="setting-entry-date"
          data-testid="setting-entry-date"
          placeholder="yyyy-mm-dd"
          [value]="entryDateInput()"
          (focus)="entryDateDirty = true"
          (input)="entryDateInput.set($any($event.target).value); entryDateDirty = true; settingsError.set(null)"
        />
        <label for="setting-period-numbering-from">Period numbering from (blank: off; claims opened from then are numbered within their period)</label>
        <input
          id="setting-period-numbering-from"
          data-testid="setting-period-numbering-from"
          placeholder="yyyy-mm-dd"
          [value]="periodNumberingFromInput()"
          (focus)="periodNumberingFromDirty = true"
          (input)="periodNumberingFromInput.set($any($event.target).value); periodNumberingFromDirty = true; settingsError.set(null)"
        />
        <label for="setting-grace-days">Grace days (blank: off; open periods are closed once today is past their end plus these days)</label>
        <input
          id="setting-grace-days"
          data-testid="setting-grace-days"
          inputmode="numeric"
          [value]="graceDaysInput()"
          (focus)="graceDaysDirty = true"
          (input)="graceDaysInput.set($any($event.target).value); graceDaysDirty = true; settingsError.set(null)"
        />
        <label for="setting-escalate-after">Escalation gap in days (blank: off; reminding a claim whose previous reminder was at least this many days ago escalates it, once)</label>
        <input
          id="setting-escalate-after"
          data-testid="setting-escalate-after"
          inputmode="numeric"
          [value]="escalateAfterInput()"
          (focus)="escalateAfterDirty = true"
          (input)="escalateAfterInput.set($any($event.target).value); escalateAfterDirty = true; settingsError.set(null)"
        />
        <label for="setting-score-mid">Mid score threshold (blank: none; with both thresholds set, a score at or above it is MID)</label>
        <input
          id="setting-score-mid"
          data-testid="setting-score-mid"
          inputmode="numeric"
          [value]="scoreMidInput()"
          (focus)="scoreMidDirty = true"
          (input)="scoreMidInput.set($any($event.target).value); scoreMidDirty = true; settingsError.set(null)"
        />
        <label for="setting-score-high">High score threshold (blank: none; with both thresholds set, a score at or above it is HIGH)</label>
        <input
          id="setting-score-high"
          data-testid="setting-score-high"
          inputmode="numeric"
          [value]="scoreHighInput()"
          (focus)="scoreHighDirty = true"
          (input)="scoreHighInput.set($any($event.target).value); scoreHighDirty = true; settingsError.set(null)"
        />
        <label for="setting-score-log">Score log (on, or blank: off; while on, changing today logs each person's score)</label>
        <input
          id="setting-score-log"
          data-testid="setting-score-log"
          [value]="scoreLogInput()"
          (focus)="scoreLogDirty = true"
          (input)="scoreLogInput.set($any($event.target).value); scoreLogDirty = true; settingsError.set(null)"
        />
        <label for="setting-review-sla">Review SLA in days (blank: none; a claim in REVIEW longer than this is review-late)</label>
        <input
          id="setting-review-sla"
          data-testid="setting-review-sla"
          inputmode="numeric"
          [value]="reviewSlaInput()"
          (focus)="reviewSlaDirty = true"
          (input)="reviewSlaInput.set($any($event.target).value); reviewSlaDirty = true; settingsError.set(null)"
        />
        <label for="setting-pending-sla">Pending SLA in days (blank: none; a claim in PENDING longer than this is pending-late)</label>
        <input
          id="setting-pending-sla"
          data-testid="setting-pending-sla"
          inputmode="numeric"
          [value]="pendingSlaInput()"
          (focus)="pendingSlaDirty = true"
          (input)="pendingSlaInput.set($any($event.target).value); pendingSlaDirty = true; settingsError.set(null)"
        />
        <label for="setting-max-open">Maximum of open claims per person (blank: none; opening a claim is refused when its person already has this many OPEN or PENDING claims)</label>
        <input
          id="setting-max-open"
          data-testid="setting-max-open"
          inputmode="numeric"
          [value]="maxOpenInput()"
          (focus)="maxOpenDirty = true"
          (input)="maxOpenInput.set($any($event.target).value); maxOpenDirty = true; settingsError.set(null)"
        />
        <label for="setting-proof-kinds">Proof kinds (comma separated: receipt, photo; a claim above the proof threshold needs one of each; blank: none)</label>
        <input
          id="setting-proof-kinds"
          data-testid="setting-proof-kinds"
          [value]="proofKindsInput()"
          (focus)="proofKindsDirty = true"
          (input)="proofKindsInput.set($any($event.target).value); proofKindsDirty = true; settingsError.set(null)"
        />
        <label for="setting-default-grade">Default grade (a quick-added person, or an import line with a blank grade, gets it; blank: A)</label>
        <input
          id="setting-default-grade"
          data-testid="setting-default-grade"
          [value]="defaultGradeInput()"
          (focus)="defaultGradeDirty = true"
          (input)="defaultGradeInput.set($any($event.target).value); defaultGradeDirty = true; settingsError.set(null)"
        />
        <label for="setting-parent">Parent sheet (its rates apply to a grade with none here; blank: none)</label>
        <input
          id="setting-parent"
          data-testid="setting-parent"
          [value]="parentInput()"
          (focus)="parentDirty = true"
          (input)="parentInput.set($any($event.target).value); parentDirty = true; settingsError.set(null)"
        />
        <label for="setting-pot">Pot (shared out across each balanced pool; blank: none)</label>
        <input
          id="setting-pot"
          data-testid="setting-pot"
          inputmode="decimal"
          [value]="potInput()"
          (focus)="potDirty = true"
          (input)="potInput.set($any($event.target).value); potDirty = true; settingsError.set(null)"
        />
        <label for="setting-alert-threshold">Alert threshold (a person whose due-total goes above it is alerted; blank: off)</label>
        <input
          id="setting-alert-threshold"
          data-testid="setting-alert-threshold"
          inputmode="decimal"
          [value]="alertThresholdInput()"
          (focus)="alertThresholdDirty = true"
          (input)="alertThresholdInput.set($any($event.target).value); alertThresholdDirty = true; settingsError.set(null)"
        />
        <label for="setting-fiscal-start-month">Fiscal year start month (1 to 12)</label>
        <input
          id="setting-fiscal-start-month"
          data-testid="setting-fiscal-start-month"
          inputmode="numeric"
          [value]="fiscalStartMonthInput()"
          (focus)="fiscalStartMonthDirty = true"
          (input)="fiscalStartMonthInput.set($any($event.target).value); fiscalStartMonthDirty = true; settingsError.set(null)"
        />
        <label for="setting-cap">Cap (most a person's due-total is; blank: none)</label>
        <input
          id="setting-cap"
          data-testid="setting-cap"
          inputmode="decimal"
          [value]="capInput()"
          (focus)="capDirty = true"
          (input)="capInput.set($any($event.target).value); capDirty = true; settingsError.set(null)"
        />
        <label for="setting-cap-from">Cap from (yyyy-mm-dd; blank: today)</label>
        <input
          id="setting-cap-from"
          data-testid="setting-cap-from"
          placeholder="yyyy-mm-dd"
          [value]="fromInput()['cap'] ?? ''"
          (input)="setFrom('cap', $any($event.target).value)"
        />
        <label for="setting-proof-threshold">Proof threshold (a claim due above it needs a proof; blank: none)</label>
        <input
          id="setting-proof-threshold"
          data-testid="setting-proof-threshold"
          inputmode="decimal"
          [value]="proofThresholdInput()"
          (focus)="proofThresholdDirty = true"
          (input)="proofThresholdInput.set($any($event.target).value); proofThresholdDirty = true; settingsError.set(null)"
        />
        <label for="setting-proof-threshold-from">Proof threshold from (yyyy-mm-dd; blank: today)</label>
        <input
          id="setting-proof-threshold-from"
          data-testid="setting-proof-threshold-from"
          placeholder="yyyy-mm-dd"
          [value]="fromInput()['proof-threshold'] ?? ''"
          (input)="setFrom('proof-threshold', $any($event.target).value)"
        />
        @for (g of grades; track g) {
          <label [for]="'setting-proof-threshold-' + g">Proof threshold for grade {{ g }} (blank: none; the sheet's applies)</label>
          <input
            [id]="'setting-proof-threshold-' + g"
            [attr.data-testid]="'setting-proof-threshold-' + g"
            inputmode="decimal"
            [value]="gradeProofThresholdInput()[g]"
            (input)="setGradeProofThresholdInput(g, $any($event.target).value)"
          />
          <label [for]="'setting-proof-threshold-' + g + '-from'">Proof threshold for grade {{ g }} from (yyyy-mm-dd; blank: today)</label>
          <input
            [id]="'setting-proof-threshold-' + g + '-from'"
            [attr.data-testid]="'setting-proof-threshold-' + g + '-from'"
            placeholder="yyyy-mm-dd"
            [value]="fromInput()['proof-threshold-' + g] ?? ''"
            (input)="setFrom('proof-threshold-' + g, $any($event.target).value)"
          />
        }
        <label for="setting-note-threshold">Note threshold (a claim due above it needs a note to open; blank: none)</label>
        <input
          id="setting-note-threshold"
          data-testid="setting-note-threshold"
          inputmode="decimal"
          [value]="noteThresholdInput()"
          (focus)="noteThresholdDirty = true"
          (input)="noteThresholdInput.set($any($event.target).value); noteThresholdDirty = true; settingsError.set(null)"
        />
        <label for="setting-note-threshold-from">Note threshold from (yyyy-mm-dd; blank: today)</label>
        <input
          id="setting-note-threshold-from"
          data-testid="setting-note-threshold-from"
          placeholder="yyyy-mm-dd"
          [value]="fromInput()['note-threshold'] ?? ''"
          (input)="setFrom('note-threshold', $any($event.target).value)"
        />
        <label for="setting-review-threshold">Review threshold (a claim due above it goes to REVIEW when opened; blank: none)</label>
        <input
          id="setting-review-threshold"
          data-testid="setting-review-threshold"
          inputmode="decimal"
          [value]="reviewThresholdInput()"
          (focus)="reviewThresholdDirty = true"
          (input)="reviewThresholdInput.set($any($event.target).value); reviewThresholdDirty = true; settingsError.set(null)"
        />
        <label for="setting-review-threshold-from">Review threshold from (yyyy-mm-dd; blank: today)</label>
        <input
          id="setting-review-threshold-from"
          data-testid="setting-review-threshold-from"
          placeholder="yyyy-mm-dd"
          [value]="fromInput()['review-threshold'] ?? ''"
          (input)="setFrom('review-threshold', $any($event.target).value)"
        />
        <fieldset>
          <legend>Permissions (roles that may take each action, comma separated; blank: the standing rule)</legend>
          @for (a of actions; track a) {
            <label [for]="'setting-perm-' + a">May {{ a }} (standing: {{ standing[a] }})</label>
            <input
              [id]="'setting-perm-' + a"
              [attr.data-testid]="'setting-perm-' + a"
              [value]="permInput()[a] ?? ''"
              (input)="setPermInput(a, $any($event.target).value)"
            />
          }
        </fieldset>
        <button type="submit" data-testid="settings-save">Save settings</button>
        @if (settingsError(); as err) {
          <p role="alert" data-testid="settings-error">{{ err }}</p>
        }
      </form>
      <p>Clerk limit in force: <strong data-testid="setting-clerk-limit-current">{{ clerkLimit() | figure }}</strong></p>
      @for (g of grades; track g) {
        <p>Clerk limit for grade {{ g }} in force (blank: the sheet's):
          <strong [attr.data-testid]="'setting-clerk-limit-' + g + '-current'">{{ gradeClerkLimit()[g] | figure }}</strong></p>
      }
      <p>Policy version: <strong data-testid="policy-version">{{ policyVersion() }}</strong></p>
      <button type="button" data-testid="policy-show" [attr.aria-expanded]="policyShown()"
        (click)="policyShown.set(true)">Show policy versions</button>
      <button type="button" data-testid="export-policy" (click)="exportPolicy()">Export policy versions (CSV)</button>
      @if (policyShown()) {
        <ul aria-label="Policy versions (version, from, setting, claims)">
          @for (v of policyVersions(); track v.version) {
            <li data-testid="policy-line">{{ v.version }} {{ v.from }} {{ v.key }}={{ v.value }} {{ v.claims }}</li>
          }
        </ul>
      }
      <p>Floor in force: <strong data-testid="setting-floor-current">{{ floor() | figure }}</strong></p>
      <p>Rounding mode in force (blank: none): <strong data-testid="setting-rounding-current">{{ rounding() }}</strong></p>
      <p>Terms in force: <strong data-testid="setting-terms-current">{{ terms() }}</strong></p>
      @for (g of grades; track g) {
        <p>Terms for grade {{ g }} (blank: the sheet's terms):
          <strong [attr.data-testid]="'setting-terms-' + g + '-current'">{{ gradeTerms()[g] | figure }}</strong></p>
      }
      @for (g of grades; track g) {
        <p>Grace days for grade {{ g }} in force (blank: none):
          <strong [attr.data-testid]="'setting-grace-' + g + '-current'">{{ gradeGrace()[g] | figure }}</strong></p>
      }
      <p>Late percent in force: <strong data-testid="setting-late-pct-current">{{ latePct() | figure }}</strong></p>
      <p>Policy date in force (blank: today): <strong data-testid="setting-policy-date-current">{{ policyDate() }}</strong></p>
      <p>Entry date (blank: off): <strong data-testid="setting-entry-date-current">{{ entryDate() }}</strong></p>
      <p>Period numbering from (blank: off): <strong data-testid="setting-period-numbering-from-current">{{ periodNumberingFrom() }}</strong></p>
      <p>Grace days (blank: off): <strong data-testid="setting-grace-days-current">{{ graceDays() }}</strong></p>
      <p>Escalation gap (blank: off): <strong data-testid="setting-escalate-after-current">{{ escalateAfter() }}</strong></p>
      <p>Mid score threshold (blank: none): <strong data-testid="setting-score-mid-current">{{ scoreMid() }}</strong></p>
      <p>High score threshold (blank: none): <strong data-testid="setting-score-high-current">{{ scoreHigh() }}</strong></p>
      <p>Score log (blank: off): <strong data-testid="setting-score-log-current">{{ scoreLog() }}</strong></p>
      <p>Review SLA (blank: none): <strong data-testid="setting-review-sla-current">{{ reviewSla() }}</strong></p>
      <p>Pending SLA (blank: none): <strong data-testid="setting-pending-sla-current">{{ pendingSla() }}</strong></p>
      <p>Maximum of open claims per person (blank: none): <strong data-testid="setting-max-open-current">{{ maxOpen() }}</strong></p>
      <p>Proof kinds (blank: none): <strong data-testid="setting-proof-kinds-current">{{ proofKinds() }}</strong></p>
      <p>Default grade (blank: A): <strong data-testid="setting-default-grade-current">{{ defaultGrade() }}</strong></p>
      <p>Parent sheet (blank: none): <strong data-testid="setting-parent-current">{{ parent() }}</strong></p>
      <p>Pot (blank: none): <strong data-testid="setting-pot-current">{{ pot() }}</strong></p>
      <p>Alert threshold (blank: off): <strong data-testid="setting-alert-threshold-current">{{ alertThreshold() | figure }}</strong></p>
      <p>Fiscal year start month: <strong data-testid="setting-fiscal-start-month-current">{{ fiscalStartMonth() }}</strong></p>
      <p>Cap in force (blank: none): <strong data-testid="setting-cap-current">{{ cap() }}</strong></p>
      <p>Proof threshold in force (blank: none):
        <strong data-testid="setting-proof-threshold-current">{{ proofThreshold() | figure }}</strong></p>
      @for (g of grades; track g) {
        <p>Proof threshold for grade {{ g }} in force (blank: the sheet's):
          <strong [attr.data-testid]="'setting-proof-threshold-' + g + '-current'">{{ gradeProofThreshold()[g] | figure }}</strong></p>
      }
      <p>Note threshold in force (blank: none):
        <strong data-testid="setting-note-threshold-current">{{ noteThreshold() | figure }}</strong></p>
      <p>Review threshold in force (blank: none):
        <strong data-testid="setting-review-threshold-current">{{ reviewThreshold() | figure }}</strong></p>
      @for (a of actions; track a) {
        <p>May {{ a }} (blank: {{ standing[a] }}):
          <strong [attr.data-testid]="'setting-perm-' + a + '-current'">{{ permissions()[a] ?? '' }}</strong></p>
      }

      <h3>Roles</h3>
      <form (submit)="saveRole($event)" aria-label="Set role">
        <label for="role-form-user">User</label>
        <input
          id="role-form-user"
          data-testid="role-form-user"
          [value]="user()"
          (input)="user.set($any($event.target).value); roleError.set(null)"
        />
        <label for="role-form-role">Role (clerk, steward, viewer or restricted)</label>
        <input
          id="role-form-role"
          data-testid="role-form-role"
          list="role-options"
          [value]="role()"
          (input)="role.set($any($event.target).value); roleError.set(null)"
        />
        <datalist id="role-options">
          <option value="clerk"></option>
          <option value="steward"></option>
          <option value="viewer"></option>
          <option value="restricted"></option>
        </datalist>
        <button type="submit" data-testid="role-form-submit">Set role</button>
        @if (roleError(); as err) {
          <p role="alert" data-testid="role-form-error">{{ err }}</p>
        }
      </form>
      <table>
        <caption>Roles (anyone else is a clerk)</caption>
        <thead>
          <tr><th scope="col">User</th><th scope="col">Role</th></tr>
        </thead>
        <tbody>
          @for (r of roles(); track r.user) {
            <tr [attr.data-testid]="'role-row-' + r.user">
              <th scope="row" data-testid="role-user">{{ r.user }}</th>
              <td data-testid="role-value">{{ r.role }}</td>
            </tr>
          }
        </tbody>
      </table>

      <h3>Delegations</h3>
      <form (submit)="saveDelegation($event)" aria-label="Delegate the steward role">
        <label for="delegate-user">User</label>
        <input
          id="delegate-user"
          data-testid="delegate-user"
          [value]="delegateUser()"
          (input)="delegateUser.set($any($event.target).value); delegateError.set(null)"
        />
        <label for="delegate-from">From (blank: today)</label>
        <input
          id="delegate-from"
          data-testid="delegate-from"
          placeholder="yyyy-mm-dd"
          [value]="delegateFrom()"
          (input)="delegateFrom.set($any($event.target).value); delegateError.set(null)"
        />
        <label for="delegate-to">To</label>
        <input
          id="delegate-to"
          data-testid="delegate-to"
          placeholder="yyyy-mm-dd"
          [value]="delegateTo()"
          (input)="delegateTo.set($any($event.target).value); delegateError.set(null)"
        />
        <button type="submit" data-testid="delegate-submit">Delegate steward role</button>
        @if (delegateError(); as err) {
          <p role="alert" data-testid="delegate-error">{{ err }}</p>
        }
      </form>
      <ul aria-label="Delegations of the steward role">
        @for (d of delegations(); track $index) {
          <li data-testid="delegate-line">{{ d.user }} acts as steward for {{ d.by }} from {{ d.from }} to {{ d.to }}</li>
        }
      </ul>
    </section>
  `,
})
export class Settings {
  private readonly session = inject(Session);
  protected readonly roles = computed(() => this.session.sheet()?.roles ?? []);
  protected readonly delegations = computed(() => this.session.sheet()?.delegations ?? []);
  protected readonly delegateUser = signal('');
  protected readonly delegateFrom = signal('');
  protected readonly delegateTo = signal('');
  protected readonly delegateError = signal<string | null>(null);
  protected readonly clerkLimit = computed(() => this.session.sheet()?.clerkLimit ?? '');
  protected readonly floor = computed(() => this.session.sheet()?.floor ?? '');
  protected readonly terms = computed(() => this.session.sheet()?.terms?.toString() ?? '');
  protected readonly termsInput = signal('');
  protected termsDirty = false;
  protected readonly grades = GRADES;
  protected readonly gradeTerms = computed(() => {
    const own = this.session.sheet()?.gradeTerms ?? {};
    const shown: Record<string, string> = {};
    for (const g of GRADES) shown[g] = own[g]?.toString() ?? '';
    return shown;
  });
  protected readonly gradeTermsInput = signal<Record<string, string>>({ A: '', B: '', C: '' });
  /** The grades whose terms were edited since the last save. */
  private readonly gradeTermsDirty = new Set<Grade>();

  protected readonly gradeGrace = computed(() => {
    const own = this.session.sheet()?.gradeGrace ?? {};
    const shown: Record<string, string> = {};
    for (const g of GRADES) shown[g] = own[g]?.toString() ?? '';
    return shown;
  });
  protected readonly gradeGraceInput = signal<Record<string, string>>({ A: '', B: '', C: '' });
  /** The grades whose grace days were edited since the last save. */
  private readonly gradeGraceDirty = new Set<Grade>();

  protected setGradeGraceInput(grade: Grade, value: string): void {
    this.gradeGraceInput.update((v) => ({ ...v, [grade]: value }));
    this.gradeGraceDirty.add(grade);
    this.settingsError.set(null);
  }

  protected readonly gradeClerkLimit = computed(() => {
    const own = this.session.sheet()?.gradeClerkLimit ?? {};
    const shown: Record<string, string> = {};
    for (const g of GRADES) shown[g] = own[g] ?? '';
    return shown;
  });
  protected readonly gradeClerkLimitInput = signal<Record<string, string>>({ A: '', B: '', C: '' });
  /** The grades whose clerk limit was edited since the last save. */
  private readonly gradeClerkLimitDirty = new Set<Grade>();

  protected setGradeClerkLimitInput(grade: Grade, value: string): void {
    this.gradeClerkLimitInput.update((v) => ({ ...v, [grade]: value }));
    this.gradeClerkLimitDirty.add(grade);
    this.settingsError.set(null);
  }

  protected readonly gradeProofThreshold = computed(() => {
    const own = this.session.sheet()?.gradeProofThreshold ?? {};
    const shown: Record<string, string> = {};
    for (const g of GRADES) shown[g] = own[g] ?? '';
    return shown;
  });
  protected readonly gradeProofThresholdInput = signal<Record<string, string>>({ A: '', B: '', C: '' });
  /** The grades whose proof threshold was edited since the last save. */
  private readonly gradeProofThresholdDirty = new Set<Grade>();

  protected setGradeProofThresholdInput(grade: Grade, value: string): void {
    this.gradeProofThresholdInput.update((v) => ({ ...v, [grade]: value }));
    this.gradeProofThresholdDirty.add(grade);
    this.settingsError.set(null);
  }

  /** The from-date typed for each dated setting, by key; cleared once that setting is saved. */
  protected readonly fromInput = signal<Record<string, string>>({});

  /** A from-date typed: that setting is saved with it. */
  protected setFrom(key: string, value: string): void {
    this.fromInput.update((v) => ({ ...v, [key]: value }));
    switch (key) {
      case 'clerk-limit': this.limitDirty = true; break;
      case 'floor': this.floorDirty = true; break;
      case 'rounding': this.roundingDirty = true; break;
      case 'terms': this.termsDirty = true; break;
      case 'late-pct': this.latePctDirty = true; break;
      case 'cap': this.capDirty = true; break;
      case 'proof-threshold': this.proofThresholdDirty = true; break;
      case 'note-threshold': this.noteThresholdDirty = true; break;
      case 'review-threshold': this.reviewThresholdDirty = true; break;
      default:
        if (key.startsWith('clerk-limit-')) {
          this.gradeClerkLimitDirty.add(key.slice('clerk-limit-'.length) as Grade);
          break;
        }
        if (key.startsWith('proof-threshold-')) {
          this.gradeProofThresholdDirty.add(key.slice('proof-threshold-'.length) as Grade);
          break;
        }
        if (key.startsWith('grace-')) {
          this.gradeGraceDirty.add(key.slice('grace-'.length) as Grade);
          break;
        }
        this.gradeTermsDirty.add(key.slice('terms-'.length) as Grade);
    }
    this.settingsError.set(null);
  }

  private from(key: string): string {
    return this.fromInput()[key] ?? '';
  }

  private clearFrom(key: string): void {
    this.fromInput.update((v) => ({ ...v, [key]: '' }));
  }

  protected setGradeTermsInput(grade: Grade, value: string): void {
    this.gradeTermsInput.update((v) => ({ ...v, [grade]: value }));
    this.gradeTermsDirty.add(grade);
    this.settingsError.set(null);
  }
  protected readonly latePct = computed(() => this.session.sheet()?.latePct ?? '');
  protected readonly latePctInput = signal('');
  protected latePctDirty = false;
  protected readonly policyDate = computed(() => this.session.sheet()?.policyDate ?? '');
  /** Starts at the policy date in force, so clearing it is an edit; focusing it marks it to be saved (it starts at
   *  the value in force), so saving it blank when it already is still records the setting. */
  protected readonly policyDateInput = linkedSignal(() => this.policyDate());
  protected policyDateDirty = false;
  protected readonly entryDate = computed(() => this.session.sheet()?.entryDate ?? '');
  /** Starts at the entry date in force, so clearing it is an edit; focusing it marks it to be saved. */
  protected readonly entryDateInput = linkedSignal(() => this.entryDate());
  protected entryDateDirty = false;
  protected readonly periodNumberingFrom = computed(() => this.session.sheet()?.periodNumberingFrom ?? '');
  /** Starts at the date in force, so clearing it is an edit. */
  protected readonly periodNumberingFromInput = linkedSignal(() => this.periodNumberingFrom());
  protected periodNumberingFromDirty = false;
  protected readonly graceDays = computed(() => this.session.sheet()?.graceDays?.toString() ?? '');
  /** Starts at the grace days in force, so clearing them is an edit; focusing it marks it to be saved. */
  protected readonly graceDaysInput = linkedSignal(() => this.graceDays());
  protected graceDaysDirty = false;
  protected readonly escalateAfter = computed(() => this.session.sheet()?.escalateAfter?.toString() ?? '');
  /** Starts at the escalation gap, so clearing it is an edit; focusing it marks it to be saved. */
  protected readonly escalateAfterInput = linkedSignal(() => this.escalateAfter());
  protected escalateAfterDirty = false;
  protected readonly scoreMid = computed(() => this.session.sheet()?.scoreMid?.toString() ?? '');
  protected readonly scoreMidInput = linkedSignal(() => this.scoreMid());
  protected scoreMidDirty = false;
  protected readonly scoreHigh = computed(() => this.session.sheet()?.scoreHigh?.toString() ?? '');
  protected readonly scoreHighInput = linkedSignal(() => this.scoreHigh());
  protected scoreHighDirty = false;
  protected readonly scoreLog = computed(() => (this.session.sheet()?.scoreLog ? 'on' : ''));
  protected readonly scoreLogInput = linkedSignal(() => this.scoreLog());
  protected scoreLogDirty = false;
  protected readonly reviewSla = computed(() => this.session.sheet()?.reviewSla?.toString() ?? '');
  /** Starts at the review SLA, so clearing it is an edit; focusing it marks it to be saved. */
  protected readonly reviewSlaInput = linkedSignal(() => this.reviewSla());
  protected reviewSlaDirty = false;
  protected readonly pendingSla = computed(() => this.session.sheet()?.pendingSla?.toString() ?? '');
  /** Starts at the pending SLA, so clearing it is an edit; focusing it marks it to be saved. */
  protected readonly pendingSlaInput = linkedSignal(() => this.pendingSla());
  protected pendingSlaDirty = false;
  protected readonly maxOpen = computed(() => this.session.sheet()?.maxOpen?.toString() ?? '');
  protected readonly maxOpenInput = linkedSignal(() => this.maxOpen());
  protected maxOpenDirty = false;
  protected readonly proofKinds = computed(() => this.session.sheet()?.proofKinds ?? '');
  /** Starts at the proof kinds, so clearing them is an edit; focusing it marks it to be saved. */
  protected readonly proofKindsInput = linkedSignal(() => this.proofKinds());
  protected proofKindsDirty = false;
  protected readonly defaultGrade = computed(() => this.session.sheet()?.defaultGrade ?? '');
  /** Starts at the default grade, so clearing it is an edit; focusing it marks it to be saved. */
  protected readonly defaultGradeInput = linkedSignal(() => this.defaultGrade());
  protected defaultGradeDirty = false;
  protected readonly parent = computed(() => this.session.sheet()?.parent ?? '');
  /** Starts at the parent sheet, so clearing it is an edit; focusing it marks it to be saved. */
  protected readonly parentInput = linkedSignal(() => this.parent());
  protected parentDirty = false;
  protected readonly pot = computed(() => this.session.sheet()?.pot ?? '');
  /** Starts at the pot, so clearing it is an edit; focusing it marks it to be saved. */
  protected readonly potInput = linkedSignal(() => this.pot());
  protected potDirty = false;
  protected readonly alertThreshold = computed(() => this.session.sheet()?.alertThreshold ?? '');
  /** Starts at the alert threshold, so clearing it is an edit; focusing it marks it to be saved. */
  protected readonly alertThresholdInput = linkedSignal(() => this.alertThreshold());
  protected alertThresholdDirty = false;
  protected readonly fiscalStartMonth = computed(() => String(this.session.sheet()?.fiscalStartMonth ?? 1));
  /** Starts at the fiscal year start month; focusing it marks it to be saved. */
  protected readonly fiscalStartMonthInput = linkedSignal(() => this.fiscalStartMonth());
  protected fiscalStartMonthDirty = false;
  protected readonly cap = computed(() => this.session.sheet()?.cap ?? '');
  /** Starts at the cap in force, so clearing it is an edit; focusing it marks it to be saved. */
  protected readonly capInput = linkedSignal(() => this.cap());
  protected capDirty = false;
  protected readonly proofThreshold = computed(() => this.session.sheet()?.proofThreshold ?? '');
  /** Starts at the threshold in force, so clearing it is an edit; focusing it marks it to be saved. */
  protected readonly proofThresholdInput = linkedSignal(() => this.proofThreshold());
  protected proofThresholdDirty = false;
  protected readonly noteThreshold = computed(() => this.session.sheet()?.noteThreshold ?? '');
  protected readonly noteThresholdInput = linkedSignal(() => this.noteThreshold());
  protected noteThresholdDirty = false;
  protected readonly reviewThreshold = computed(() => this.session.sheet()?.reviewThreshold ?? '');
  protected readonly reviewThresholdInput = linkedSignal(() => this.reviewThreshold());
  protected reviewThresholdDirty = false;
  protected readonly actions = PERM_ACTIONS;
  protected readonly standing: Record<string, string> = {
    open: 'clerk,steward', settle: 'clerk,steward', void: 'clerk,steward', close: 'clerk,steward',
    reassign: 'steward', reopen: 'steward', today: 'clerk,steward',
  };
  protected readonly permissions = computed(() => this.session.sheet()?.permissions ?? {});
  protected readonly permInput = signal<Record<string, string>>({});
  /** The actions whose permission was edited since the last save. */
  private readonly permDirty = new Set<string>();

  protected setPermInput(action: string, value: string): void {
    this.permInput.update((v) => ({ ...v, [action]: value }));
    this.permDirty.add(action);
    this.settingsError.set(null);
  }
  protected readonly limit = signal('');
  protected readonly floorInput = signal('');
  protected readonly policyVersion = computed(() => this.session.sheet()?.policyVersion ?? 0);
  protected readonly policyVersions = computed(() => this.session.sheet()?.policyVersions ?? []);
  protected readonly policyShown = signal(false);

  /** Downloads the policy versions as a CSV file, oldest first: each with its claims' count and the due of those
   *  that count, added up. */
  protected exportPolicy(): void {
    const lines = ['version,from,key,value,claims,due-total'];
    for (const v of this.policyVersions()) {
      lines.push([String(v.version), v.from, v.key, v.value, String(v.claims), v.dueTotal].map(csvCell).join(','));
    }
    const blob = new Blob([lines.join('\n') + '\n'], { type: 'text/csv;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = 'policy-' + (this.session.sheet()?.id ?? 'sheet') + '.csv';
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }
  protected readonly rounding = computed(() => this.session.sheet()?.rounding ?? '');
  protected readonly roundingInput = signal('');
  protected roundingDirty = false;
  /** Which settings were edited since the last save: only those are saved. */
  protected limitDirty = false;
  protected floorDirty = false;
  protected readonly settingsError = signal<string | null>(null);
  protected readonly user = signal('');
  protected readonly role = signal('');
  protected readonly roleError = signal<string | null>(null);
  /** A submit is waiting for its answer; a second submit meanwhile is ignored. */
  private busy = false;

  protected async saveSettings(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.busy = true;
    this.settingsError.set(null);
    try {
      // only the settings edited since the last save are saved; with none edited, the clerk limit is
      const saveFloor = this.floorDirty;
      const saveRounding = this.roundingDirty;
      const saveTerms = this.termsDirty;
      const saveLatePct = this.latePctDirty;
      const savePolicyDate = this.policyDateDirty;
      const savePeriodNumbering = this.periodNumberingFromDirty;
      const saveEntryDate = this.entryDateDirty;
      const saveCap = this.capDirty;
      const saveGraceDays = this.graceDaysDirty;
      const saveEscalateAfter = this.escalateAfterDirty;
      const saveScoreMid = this.scoreMidDirty;
      const saveScoreHigh = this.scoreHighDirty;
      const saveScoreLog = this.scoreLogDirty;
      const saveReviewSla = this.reviewSlaDirty;
      const savePendingSla = this.pendingSlaDirty;
      const saveMaxOpen = this.maxOpenDirty;
      const savePot = this.potDirty;
      const saveAlertThreshold = this.alertThresholdDirty;
      const saveFiscalStartMonth = this.fiscalStartMonthDirty;
      const saveParent = this.parentDirty;
      const saveDefaultGrade = this.defaultGradeDirty;
      const saveProofKinds = this.proofKindsDirty;
      const saveProofThreshold = this.proofThresholdDirty;
      const saveNoteThreshold = this.noteThresholdDirty;
      const saveReviewThreshold = this.reviewThresholdDirty;
      const saveGradeTerms = GRADES.filter((g) => this.gradeTermsDirty.has(g));
      const saveGradeGrace = GRADES.filter((g) => this.gradeGraceDirty.has(g));
      const saveGradeProofThreshold = GRADES.filter((g) => this.gradeProofThresholdDirty.has(g));
      const saveGradeClerkLimit = GRADES.filter((g) => this.gradeClerkLimitDirty.has(g));
      const savePerms = PERM_ACTIONS.filter((a) => this.permDirty.has(a));
      const saveLimit = this.limitDirty
        || (!saveFloor && !saveRounding && !saveTerms && !saveLatePct && !savePolicyDate && !saveEntryDate && !savePeriodNumbering && !saveGraceDays && !saveEscalateAfter && !saveScoreMid && !saveScoreHigh && !saveScoreLog && !saveReviewSla && !savePendingSla && !saveMaxOpen && !savePot && !saveAlertThreshold && !saveFiscalStartMonth && !saveParent && !saveDefaultGrade && !saveProofKinds && !saveCap && !saveProofThreshold && !saveNoteThreshold && !saveReviewThreshold
          && saveGradeTerms.length === 0 && saveGradeGrace.length === 0 && saveGradeProofThreshold.length === 0 && saveGradeClerkLimit.length === 0 && savePerms.length === 0);
      if (saveLimit) {
        await this.session.setClerkLimit(this.limit(), this.from('clerk-limit'));
        this.limitDirty = false;
        this.clearFrom('clerk-limit');
      }
      for (const g of saveGradeClerkLimit) {
        await this.session.setGradeClerkLimit(g, this.gradeClerkLimitInput()[g], this.from('clerk-limit-' + g));
        this.gradeClerkLimitDirty.delete(g);
        this.clearFrom('clerk-limit-' + g);
      }
      if (saveFloor) {
        await this.session.setFloor(this.floorInput(), this.from('floor'));
        this.floorDirty = false;
        this.clearFrom('floor');
      }
      if (saveRounding) {
        await this.session.setRounding(this.roundingInput(), this.from('rounding'));
        this.roundingDirty = false;
        this.clearFrom('rounding');
      }
      if (saveTerms) {
        await this.session.setTerms(this.termsInput(), this.from('terms'));
        this.termsDirty = false;
        this.clearFrom('terms');
      }
      for (const g of saveGradeTerms) {
        await this.session.setGradeTerms(g, this.gradeTermsInput()[g], this.from('terms-' + g));
        this.gradeTermsDirty.delete(g);
        this.clearFrom('terms-' + g);
      }
      for (const g of saveGradeGrace) {
        await this.session.setGradeGrace(g, this.gradeGraceInput()[g], this.from('grace-' + g));
        this.gradeGraceDirty.delete(g);
        this.clearFrom('grace-' + g);
      }
      if (saveLatePct) {
        await this.session.setLatePct(this.latePctInput(), this.from('late-pct'));
        this.latePctDirty = false;
        this.clearFrom('late-pct');
      }
      if (savePolicyDate) {
        await this.session.setPolicyDate(this.policyDateInput());
        this.policyDateDirty = false;
      }
      if (saveEntryDate) {
        await this.session.setEntryDate(this.entryDateInput());
        this.entryDateDirty = false;
      }
      if (savePeriodNumbering) {
        await this.session.setPeriodNumberingFrom(this.periodNumberingFromInput());
        this.periodNumberingFromDirty = false;
      }
      if (saveGraceDays) {
        await this.session.setGraceDays(this.graceDaysInput());
        this.graceDaysDirty = false;
      }
      if (saveEscalateAfter) {
        await this.session.setEscalateAfter(this.escalateAfterInput());
        this.escalateAfterDirty = false;
      }
      if (saveScoreMid) {
        await this.session.setScoreThreshold('score-mid', this.scoreMidInput());
        this.scoreMidDirty = false;
      }
      if (saveScoreHigh) {
        await this.session.setScoreThreshold('score-high', this.scoreHighInput());
        this.scoreHighDirty = false;
      }
      if (saveScoreLog) {
        await this.session.setScoreLog(this.scoreLogInput());
        this.scoreLogDirty = false;
      }
      if (saveReviewSla) {
        await this.session.setReviewSla(this.reviewSlaInput());
        this.reviewSlaDirty = false;
      }
      if (savePendingSla) {
        await this.session.setPendingSla(this.pendingSlaInput());
        this.pendingSlaDirty = false;
      }
      if (saveMaxOpen) {
        await this.session.setMaxOpen(this.maxOpenInput());
        this.maxOpenDirty = false;
      }
      if (savePot) {
        await this.session.setPot(this.potInput());
        this.potDirty = false;
      }
      if (saveAlertThreshold) {
        await this.session.setAlertThreshold(this.alertThresholdInput());
        this.alertThresholdDirty = false;
      }
      if (saveFiscalStartMonth) {
        await this.session.setFiscalStartMonth(this.fiscalStartMonthInput());
        this.fiscalStartMonthDirty = false;
      }
      if (saveProofKinds) {
        await this.session.setProofKinds(this.proofKindsInput());
        this.proofKindsDirty = false;
      }
      if (saveDefaultGrade) {
        await this.session.setDefaultGrade(this.defaultGradeInput());
        this.defaultGradeDirty = false;
      }
      if (saveParent) {
        await this.session.setParent(this.parentInput());
        this.parentDirty = false;
      }
      if (saveCap) {
        await this.session.setCap(this.capInput(), this.from('cap'));
        this.capDirty = false;
        this.clearFrom('cap');
      }
      if (saveProofThreshold) {
        await this.session.setProofThreshold(this.proofThresholdInput(), this.from('proof-threshold'));
        this.proofThresholdDirty = false;
        this.clearFrom('proof-threshold');
      }
      for (const g of saveGradeProofThreshold) {
        await this.session.setGradeProofThreshold(g, this.gradeProofThresholdInput()[g], this.from('proof-threshold-' + g));
        this.gradeProofThresholdDirty.delete(g);
        this.clearFrom('proof-threshold-' + g);
      }
      if (saveNoteThreshold) {
        await this.session.setNoteThreshold(this.noteThresholdInput(), this.from('note-threshold'));
        this.noteThresholdDirty = false;
        this.clearFrom('note-threshold');
      }
      if (saveReviewThreshold) {
        await this.session.setReviewThreshold(this.reviewThresholdInput(), this.from('review-threshold'));
        this.reviewThresholdDirty = false;
        this.clearFrom('review-threshold');
      }
      for (const a of savePerms) {
        await this.session.setPermission(a, this.permInput()[a] ?? '');
        this.permDirty.delete(a);
      }
    } catch (e) {
      this.settingsError.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.busy = false;
    }
  }

  protected async saveRole(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.busy = true;
    this.roleError.set(null);
    try {
      await this.session.setRole(this.user(), this.role());
    } catch (e) {
      this.roleError.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.busy = false;
    }
  }

  protected async saveDelegation(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.busy = true;
    this.delegateError.set(null);
    try {
      await this.session.delegate(this.delegateUser(), this.delegateFrom(), this.delegateTo());
    } catch (e) {
      this.delegateError.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.busy = false;
    }
  }
}
