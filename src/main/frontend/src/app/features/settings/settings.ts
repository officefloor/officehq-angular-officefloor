import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { DEFAULT_FLOOR, DEFAULT_LATE_PCT, DEFAULT_TERMS, Session, errorText } from '../../core/session';
import { Role, SETTINGS_READ, Settings as SheetSettings, SettingsApi, valueOn } from './settings-api';
import { MyRoleApi } from './my-role-api';

const ROLES = ['clerk', 'steward', 'viewer', 'restricted'];
const LIMIT = /^\d{1,10}(\.\d{1,2})?$/;
const DAYS = /^\d{1,4}$/;
const PCT = /^\d{1,10}(\.\d{1,2})?$/;
const DATE = /^\d{4}-\d{2}-\d{2}$/;
/** The actions whose roles the permission matrix sets (setting key perm-<action>). */
const PERM_ACTIONS = ['open', 'settle', 'void', 'reassign', 'close', 'reopen', 'today'] as const;
const PERM_ROLES = /^\s*(clerk|steward)\s*(,\s*(clerk|steward)\s*)*$/i;
const NO_PERMS: Record<string, string> = { open: '', settle: '', void: '', reassign: '', close: '', reopen: '', today: '' };
const EMPTY: SheetSettings = { roles: [], clerkLimit: null, floor: DEFAULT_FLOOR, terms: DEFAULT_TERMS, latePct: DEFAULT_LATE_PCT, policyDate: null, periodNumberingFrom: null, termsA: null, termsB: null, termsC: null, cap: null, proofThreshold: null, noteThreshold: null, dated: {}, permissions: NO_PERMS, graceDays: null, entryDate: null, delegations: [], graceA: null, graceB: null, graceC: null, proofThresholdA: null, proofThresholdB: null, proofThresholdC: null, pot: null, parent: null, fiscalStartMonth: '1', alertThreshold: null, escalateAfter: null, rounding: null, reviewThreshold: null, reviewSla: null, pendingSla: null, scoreMid: null, scoreHigh: null, scoreLog: null, maxOpen: null, proofKinds: null, defaultGrade: null, clerkLimitA: null, clerkLimitB: null, clerkLimitC: null };
const GRADE_TERMS = ['A', 'B', 'C'] as const;
type Grade = (typeof GRADE_TERMS)[number];
/** The settings recorded from a from-date. */
const DATED_KEYS = ['clerk-limit', 'floor', 'terms', 'terms-A', 'terms-B', 'terms-C', 'late-pct', 'cap', 'proof-threshold', 'note-threshold', 'grace-A', 'grace-B', 'grace-C', 'proof-threshold-A', 'proof-threshold-B', 'proof-threshold-C', 'rounding', 'review-threshold', 'clerk-limit-A', 'clerk-limit-B', 'clerk-limit-C'] as const;
type DatedKey = (typeof DATED_KEYS)[number];
const NO_FROM: Record<DatedKey, string> = { 'clerk-limit': '', floor: '', terms: '', 'terms-A': '', 'terms-B': '', 'terms-C': '', 'late-pct': '', cap: '', 'proof-threshold': '', 'note-threshold': '', 'grace-A': '', 'grace-B': '', 'grace-C': '', 'proof-threshold-A': '', 'proof-threshold-B': '', 'proof-threshold-C': '', rounding: '', 'review-threshold': '', 'clerk-limit-A': '', 'clerk-limit-B': '', 'clerk-limit-C': '' };

// The sheet's settings: the role of each user name (clerk unless assigned), the clerk limit, the
// floor, the terms (the sheet's, and each grade's own), the late percent, the cap, the proof threshold and the note threshold — each recorded from a
// from-date (blank: the sheet's today). The setting fields and the display show the values in force on the
// sheet's today; saving sends only the fields touched since.
@Component({
  selector: 'app-settings',
  template: `
    <section aria-labelledby="settings-heading">
      <h2 id="settings-heading">Settings</h2>
      <form data-testid="settings-form" (submit)="saveSettings($event)">
        <label for="setting-clerk-limit">Clerk limit (blank: no limit)</label>
        <input
          id="setting-clerk-limit"
          data-testid="setting-clerk-limit"
          inputmode="decimal"
          [value]="limit()"
          (focus)="limitDirty = true"
          (input)="limit.set(asValue($event)); limitDirty = true; settingsError.set(null)"
        />
        <label for="setting-clerk-limit-from">Clerk limit from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-clerk-limit-from"
          data-testid="setting-clerk-limit-from"
          [value]="fromValue()['clerk-limit']"
          (input)="setFrom('clerk-limit', asValue($event))"
        />
        @for (g of gradeTerms; track g) {
          <label [for]="'setting-clerk-limit-' + g">Grade {{ g }} clerk limit (in place of the sheet's for its people's claims; blank: none)</label>
          <input
            [id]="'setting-clerk-limit-' + g"
            [attr.data-testid]="'setting-clerk-limit-' + g"
            inputmode="decimal"
            [value]="gradeLimitValue()[g]"
            (focus)="gradeLimitDirty[g] = true"
            (input)="setGradeLimit(g, asValue($event)); settingsError.set(null)"
          />
          <label [for]="'setting-clerk-limit-' + g + '-from'">Grade {{ g }} clerk limit from (yyyy-mm-dd; blank: the sheet's today)</label>
          <input
            [id]="'setting-clerk-limit-' + g + '-from'"
            [attr.data-testid]="'setting-clerk-limit-' + g + '-from'"
            [value]="fromValue()[limitKey(g)]"
            (input)="setFrom(limitKey(g), asValue($event))"
          />
        }
        <label for="setting-floor">Floor (the least a claim's live due can be)</label>
        <input
          id="setting-floor"
          data-testid="setting-floor"
          inputmode="decimal"
          [value]="floor()"
          (focus)="floorDirty = true"
          (input)="floor.set(asValue($event)); floorDirty = true; settingsError.set(null)"
        />
        <label for="setting-floor-from">Floor from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-floor-from"
          data-testid="setting-floor-from"
          [value]="fromValue()['floor']"
          (input)="setFrom('floor', asValue($event))"
        />
        <label for="setting-terms">Terms (business days after a claim's date it is due by)</label>
        <input
          id="setting-terms"
          data-testid="setting-terms"
          inputmode="numeric"
          [value]="terms()"
          (focus)="termsDirty = true"
          (input)="terms.set(asValue($event)); termsDirty = true; settingsError.set(null)"
        />
        <label for="setting-terms-from">Terms from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-terms-from"
          data-testid="setting-terms-from"
          [value]="fromValue()['terms']"
          (input)="setFrom('terms', asValue($event))"
        />
        @for (g of gradeTerms; track g) {
          <label [for]="'setting-terms-' + g">Grade {{ g }} terms (business days; blank: the sheet's terms)</label>
          <input
            [id]="'setting-terms-' + g"
            [attr.data-testid]="'setting-terms-' + g"
            inputmode="numeric"
            [value]="gradeTermsValue()[g]"
            (focus)="gradeTermsDirty[g] = true"
            (input)="setGradeTerms(g, asValue($event)); settingsError.set(null)"
          />
          <label [for]="'setting-terms-' + g + '-from'">Grade {{ g }} terms from (yyyy-mm-dd; blank: the sheet's today)</label>
          <input
            [id]="'setting-terms-' + g + '-from'"
            [attr.data-testid]="'setting-terms-' + g + '-from'"
            [value]="gradeFrom(g)"
            (input)="setFrom(gradeKey(g), asValue($event))"
          />
        }
        @for (g of gradeTerms; track g) {
          <label [for]="'setting-grace-' + g">Grade {{ g }} grace (days after a claim's due-by before it is overdue; blank: none)</label>
          <input
            [id]="'setting-grace-' + g"
            [attr.data-testid]="'setting-grace-' + g"
            inputmode="numeric"
            [value]="gradeGraceValue()[g]"
            (input)="setGradeGrace(g, asValue($event)); settingsError.set(null)"
          />
          <label [for]="'setting-grace-' + g + '-from'">Grade {{ g }} grace from (yyyy-mm-dd; blank: the sheet's today)</label>
          <input
            [id]="'setting-grace-' + g + '-from'"
            [attr.data-testid]="'setting-grace-' + g + '-from'"
            [value]="fromValue()[graceKey(g)]"
            (input)="setFrom(graceKey(g), asValue($event))"
          />
        }
        <label for="setting-late-pct">Late percent (charged per full 30 days a claim is overdue)</label>
        <input
          id="setting-late-pct"
          data-testid="setting-late-pct"
          inputmode="decimal"
          [value]="latePct()"
          (focus)="latePctDirty = true"
          (input)="latePct.set(asValue($event)); latePctDirty = true; settingsError.set(null)"
        />
        <label for="setting-late-pct-from">Late percent from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-late-pct-from"
          data-testid="setting-late-pct-from"
          [value]="fromValue()['late-pct']"
          (input)="setFrom('late-pct', asValue($event))"
        />
        <label for="setting-policy-date">Policy date (yyyy-mm-dd; claims dated before it round half up, others half to even; blank: the sheet's today)</label>
        <input
          id="setting-policy-date"
          data-testid="setting-policy-date"
          [value]="policyDate()"
          (focus)="policyDateDirty = true"
          (input)="policyDate.set(asValue($event)); policyDateDirty = true; settingsError.set(null)"
        />
        <label for="setting-rounding">Rounding mode (half-up or half-even; claims dated while it is in force round by it; blank: none, the policy date decides)</label>
        <input
          id="setting-rounding"
          data-testid="setting-rounding"
          [value]="rounding()"
          (focus)="roundingDirty = true"
          (input)="rounding.set(asValue($event)); roundingDirty = true; settingsError.set(null)"
        />
        <label for="setting-rounding-from">Rounding mode from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-rounding-from"
          data-testid="setting-rounding-from"
          [value]="fromValue()['rounding']"
          (input)="setFrom('rounding', asValue($event))"
        />
        <label for="setting-period-numbering-from">Period numbering from (yyyy-mm-dd; claims opened on or after it are numbered within their period; blank: off)</label>
        <input
          id="setting-period-numbering-from"
          data-testid="setting-period-numbering-from"
          [value]="periodNumberingFrom()"
          (focus)="periodNumberingFromDirty = true"
          (input)="periodNumberingFrom.set(asValue($event)); periodNumberingFromDirty = true; settingsError.set(null)"
        />
        <label for="setting-grace-days">Grace days (whole days after a period's to-date before a today change closes it; blank: off)</label>
        <input
          id="setting-grace-days"
          data-testid="setting-grace-days"
          inputmode="numeric"
          [value]="graceDays()"
          (focus)="graceDaysDirty = true"
          (input)="graceDays.set(asValue($event)); graceDaysDirty = true; settingsError.set(null)"
        />
        <label for="setting-pot">Pot (two decimals; shared out by each balanced pool; blank: none)</label>
        <input
          id="setting-pot"
          data-testid="setting-pot"
          inputmode="decimal"
          [value]="pot()"
          (focus)="potDirty = true"
          (input)="pot.set(asValue($event)); potDirty = true; settingsError.set(null)"
        />
        <label for="setting-alert-threshold">Alert threshold (two decimals; a due-total crossing above it is alerted; blank: off)</label>
        <input
          id="setting-alert-threshold"
          data-testid="setting-alert-threshold"
          inputmode="decimal"
          [value]="alertThreshold()"
          (focus)="alertThresholdDirty = true"
          (input)="alertThreshold.set(asValue($event)); alertThresholdDirty = true; settingsError.set(null)"
        />
        <label for="setting-escalate-after">Escalation gap (whole days between reminders at which a reminder escalates; blank: off)</label>
        <input
          id="setting-escalate-after"
          data-testid="setting-escalate-after"
          inputmode="numeric"
          [value]="escalateAfter()"
          (focus)="escalateAfterDirty = true"
          (input)="escalateAfter.set(asValue($event)); escalateAfterDirty = true; settingsError.set(null)"
        />
        <label for="setting-review-sla">Review SLA (whole days a claim may stay in review past the day it went there; blank: none)</label>
        <input
          id="setting-review-sla"
          data-testid="setting-review-sla"
          inputmode="numeric"
          [value]="reviewSla()"
          (focus)="reviewSlaDirty = true"
          (input)="reviewSla.set(asValue($event)); reviewSlaDirty = true; settingsError.set(null)"
        />
        <label for="setting-pending-sla">Pending SLA (whole days a claim may stay pending past the day it went there; blank: none)</label>
        <input
          id="setting-pending-sla"
          data-testid="setting-pending-sla"
          inputmode="numeric"
          [value]="pendingSla()"
          (focus)="pendingSlaDirty = true"
          (input)="pendingSla.set(asValue($event)); pendingSlaDirty = true; settingsError.set(null)"
        />
        <label for="setting-score-mid">Score mid threshold (whole number; a score at or above it is MID; blank: none)</label>
        <input
          id="setting-score-mid"
          data-testid="setting-score-mid"
          inputmode="numeric"
          [value]="scoreMid()"
          (focus)="scoreMidDirty = true"
          (input)="scoreMid.set(asValue($event)); scoreMidDirty = true; settingsError.set(null)"
        />
        <label for="setting-score-high">Score high threshold (whole number; a score at or above it is HIGH; blank: none)</label>
        <input
          id="setting-score-high"
          data-testid="setting-score-high"
          inputmode="numeric"
          [value]="scoreHigh()"
          (focus)="scoreHighDirty = true"
          (input)="scoreHigh.set(asValue($event)); scoreHighDirty = true; settingsError.set(null)"
        />
        <label for="setting-score-log">Score log (on: changing the sheet's today logs each person's score; blank: off)</label>
        <input
          id="setting-score-log"
          data-testid="setting-score-log"
          [value]="scoreLog()"
          (focus)="scoreLogDirty = true"
          (input)="scoreLog.set(asValue($event)); scoreLogDirty = true; settingsError.set(null)"
        />
        <label for="setting-max-open">Maximum open claims per person (whole number; opening one more OPEN or PENDING claim is refused; blank: none)</label>
        <input
          id="setting-max-open"
          data-testid="setting-max-open"
          inputmode="numeric"
          [value]="maxOpen()"
          (focus)="maxOpenDirty = true"
          (input)="maxOpen.set(asValue($event)); maxOpenDirty = true; settingsError.set(null)"
        />
        <label for="setting-proof-kinds">Proof kinds (comma separated: receipt, photo; a claim above the proof threshold needs a proof of each; blank: none)</label>
        <input
          id="setting-proof-kinds"
          data-testid="setting-proof-kinds"
          [value]="proofKinds()"
          (focus)="proofKindsDirty = true"
          (input)="proofKinds.set(asValue($event)); proofKindsDirty = true; settingsError.set(null)"
        />
        <label for="setting-default-grade">Default grade (A, B or C; a quick-added person, or an imported line with a blank grade, takes it; blank: A)</label>
        <input
          id="setting-default-grade"
          data-testid="setting-default-grade"
          [value]="defaultGrade()"
          (focus)="defaultGradeDirty = true"
          (input)="defaultGrade.set(asValue($event)); defaultGradeDirty = true; settingsError.set(null)"
        />
        <label for="setting-fiscal-start-month">Fiscal year start month (1 to 12)</label>
        <input
          id="setting-fiscal-start-month"
          data-testid="setting-fiscal-start-month"
          inputmode="numeric"
          [value]="fiscalStartMonth()"
          (focus)="fiscalStartMonthDirty = true"
          (input)="fiscalStartMonth.set(asValue($event)); fiscalStartMonthDirty = true; settingsError.set(null)"
        />
        <label for="setting-parent">Parent sheet (its rates apply where this sheet has none; blank: none)</label>
        <input
          id="setting-parent"
          data-testid="setting-parent"
          [value]="parent()"
          (focus)="parentDirty = true"
          (input)="parent.set(asValue($event)); parentDirty = true; settingsError.set(null)"
        />
        <label for="setting-entry-date">Entry date (yyyy-mm-dd; the default date of a new claim; blank: off, the sheet's today)</label>
        <input
          id="setting-entry-date"
          data-testid="setting-entry-date"
          [value]="entryDate()"
          (focus)="entryDateDirty = true"
          (input)="entryDate.set(asValue($event)); entryDateDirty = true; settingsError.set(null)"
        />
        <label for="setting-cap">Cap (the most a person's due-total can be; blank: none)</label>
        <input
          id="setting-cap"
          data-testid="setting-cap"
          inputmode="decimal"
          [value]="cap()"
          (focus)="capDirty = true"
          (input)="cap.set(asValue($event)); capDirty = true; settingsError.set(null)"
        />
        <label for="setting-cap-from">Cap from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-cap-from"
          data-testid="setting-cap-from"
          [value]="fromValue()['cap']"
          (input)="setFrom('cap', asValue($event))"
        />
        <label for="setting-proof-threshold">Proof threshold (a claim due above it needs a proof to be settled; blank: none)</label>
        <input
          id="setting-proof-threshold"
          data-testid="setting-proof-threshold"
          inputmode="decimal"
          [value]="proofThreshold()"
          (focus)="proofThresholdDirty = true"
          (input)="proofThreshold.set(asValue($event)); proofThresholdDirty = true; settingsError.set(null)"
        />
        <label for="setting-proof-threshold-from">Proof threshold from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-proof-threshold-from"
          data-testid="setting-proof-threshold-from"
          [value]="fromValue()['proof-threshold']"
          (input)="setFrom('proof-threshold', asValue($event))"
        />
        @for (g of gradeTerms; track g) {
          <label [for]="'setting-proof-threshold-' + g">Grade {{ g }} proof threshold (in place of the sheet's for its claims; blank: none)</label>
          <input
            [id]="'setting-proof-threshold-' + g"
            [attr.data-testid]="'setting-proof-threshold-' + g"
            inputmode="decimal"
            [value]="gradeThresholdValue()[g]"
            (input)="setGradeThreshold(g, asValue($event)); settingsError.set(null)"
          />
          <label [for]="'setting-proof-threshold-' + g + '-from'">Grade {{ g }} proof threshold from (yyyy-mm-dd; blank: the sheet's today)</label>
          <input
            [id]="'setting-proof-threshold-' + g + '-from'"
            [attr.data-testid]="'setting-proof-threshold-' + g + '-from'"
            [value]="fromValue()[thresholdKey(g)]"
            (input)="setFrom(thresholdKey(g), asValue($event))"
          />
        }
        <label for="setting-note-threshold">Note threshold (a claim due above it cannot be opened with an empty note; blank: none)</label>
        <input
          id="setting-note-threshold"
          data-testid="setting-note-threshold"
          inputmode="decimal"
          [value]="noteThreshold()"
          (focus)="noteThresholdDirty = true"
          (input)="noteThreshold.set(asValue($event)); noteThresholdDirty = true; settingsError.set(null)"
        />
        <label for="setting-note-threshold-from">Note threshold from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-note-threshold-from"
          data-testid="setting-note-threshold-from"
          [value]="fromValue()['note-threshold']"
          (input)="setFrom('note-threshold', asValue($event))"
        />
        <label for="setting-review-threshold">Review threshold (a claim due above it goes to review for a steward when opened; blank: none)</label>
        <input
          id="setting-review-threshold"
          data-testid="setting-review-threshold"
          inputmode="decimal"
          [value]="reviewThreshold()"
          (focus)="reviewThresholdDirty = true"
          (input)="reviewThreshold.set(asValue($event)); reviewThresholdDirty = true; settingsError.set(null)"
        />
        <label for="setting-review-threshold-from">Review threshold from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-review-threshold-from"
          data-testid="setting-review-threshold-from"
          [value]="fromValue()['review-threshold']"
          (input)="setFrom('review-threshold', asValue($event))"
        />
        <fieldset>
          <legend>Permissions (roles that may do each, comma separated: clerk, steward; blank: the standing rule)</legend>
          @for (a of permActions; track a) {
            <label [for]="'setting-perm-' + a">Who may {{ a }}</label>
            <input
              [id]="'setting-perm-' + a"
              [attr.data-testid]="'setting-perm-' + a"
              [value]="permValue()[a]"
              (focus)="permDirty[a] = true"
              (input)="setPerm(a, asValue($event))"
            />
          }
        </fieldset>
        <button type="submit" data-testid="settings-save">Save settings</button>
        @if (settingsError(); as err) {
          <p role="alert" data-testid="settings-error">{{ err }}</p>
        }
      </form>
      <p>Clerk limit in force: <strong data-testid="setting-clerk-limit-current">{{ inForce().clerkLimit ?? '' }}</strong></p>
      @for (g of gradeTerms; track g) {
        <p>Grade {{ g }} clerk limit: <strong [attr.data-testid]="'setting-clerk-limit-' + g + '-current'">{{ gradeLimitOf(inForce(), g) ?? '' }}</strong></p>
      }
      <p>Policy version: <strong data-testid="policy-version">{{ session.policyVersion() }}</strong></p>
      <button type="button" data-testid="policy-show" (click)="showPolicy()">Show policy versions</button>
      @if (policyShown()) {
        <ol aria-label="Policy versions (version, from-date, key=value, claims)">
          @for (line of policyLines(); track $index) {
            <li data-testid="policy-line">{{ line }}</li>
          }
        </ol>
        @if (policyError(); as err) {
          <p role="alert" data-testid="policy-error">{{ err }}</p>
        }
      }
      <p>Floor in force: <strong data-testid="setting-floor-current">{{ inForce().floor }}</strong></p>
      <p>Terms in force: <strong data-testid="setting-terms-current">{{ inForce().terms }}</strong></p>
      @for (g of gradeTerms; track g) {
        <p>Grade {{ g }} terms: <strong [attr.data-testid]="'setting-terms-' + g + '-current'">{{ gradeTermsOf(inForce(), g) ?? '' }}</strong></p>
      }
      @for (g of gradeTerms; track g) {
        <p>Grade {{ g }} grace: <strong [attr.data-testid]="'setting-grace-' + g + '-current'">{{ gradeGraceOf(inForce(), g) ?? '' }}</strong></p>
      }
      <p>Late percent in force: <strong data-testid="setting-late-pct-current">{{ inForce().latePct }}</strong></p>
      <p>Policy date in force: <strong data-testid="setting-policy-date-current">{{ current().policyDate ?? '' }}</strong></p>
      <p>Rounding mode in force: <strong data-testid="setting-rounding-current">{{ inForce().rounding ?? '' }}</strong></p>
      <p>Period numbering from: <strong data-testid="setting-period-numbering-from-current">{{ current().periodNumberingFrom ?? '' }}</strong></p>
      <p>Grace days: <strong data-testid="setting-grace-days-current">{{ current().graceDays ?? '' }}</strong></p>
      <p>Pot: <strong data-testid="setting-pot-current">{{ current().pot ?? '' }}</strong></p>
      <p>Alert threshold: <strong data-testid="setting-alert-threshold-current">{{ current().alertThreshold ?? '' }}</strong></p>
      <p>Escalation gap: <strong data-testid="setting-escalate-after-current">{{ current().escalateAfter ?? '' }}</strong></p>
      <p>Review SLA: <strong data-testid="setting-review-sla-current">{{ current().reviewSla ?? '' }}</strong></p>
      <p>Pending SLA: <strong data-testid="setting-pending-sla-current">{{ current().pendingSla ?? '' }}</strong></p>
      <p>Score mid threshold: <strong data-testid="setting-score-mid-current">{{ current().scoreMid ?? '' }}</strong></p>
      <p>Score high threshold: <strong data-testid="setting-score-high-current">{{ current().scoreHigh ?? '' }}</strong></p>
      <p>Score log: <strong data-testid="setting-score-log-current">{{ current().scoreLog ?? '' }}</strong></p>
      <p>Maximum open claims per person: <strong data-testid="setting-max-open-current">{{ current().maxOpen ?? '' }}</strong></p>
      <p>Proof kinds: <strong data-testid="setting-proof-kinds-current">{{ current().proofKinds ?? '' }}</strong></p>
      <p>Default grade: <strong data-testid="setting-default-grade-current">{{ current().defaultGrade ?? '' }}</strong></p>
      <p>Fiscal year start month: <strong data-testid="setting-fiscal-start-month-current">{{ current().fiscalStartMonth }}</strong></p>
      <p>Parent sheet: <strong data-testid="setting-parent-current">{{ current().parent ?? '' }}</strong></p>
      <p>Entry date: <strong data-testid="setting-entry-date-current">{{ current().entryDate ?? '' }}</strong></p>
      <p>Cap in force: <strong data-testid="setting-cap-current">{{ inForce().cap ?? '' }}</strong></p>
      <p>Proof threshold in force: <strong data-testid="setting-proof-threshold-current">{{ inForce().proofThreshold ?? '' }}</strong></p>
      @for (g of gradeTerms; track g) {
        <p>Grade {{ g }} proof threshold: <strong [attr.data-testid]="'setting-proof-threshold-' + g + '-current'">{{ gradeThresholdOf(inForce(), g) ?? '' }}</strong></p>
      }
      <p>Note threshold in force: <strong data-testid="setting-note-threshold-current">{{ inForce().noteThreshold ?? '' }}</strong></p>
      <p>Review threshold in force: <strong data-testid="setting-review-threshold-current">{{ inForce().reviewThreshold ?? '' }}</strong></p>
      @for (a of permActions; track a) {
        <p>Who may {{ a }}: <strong [attr.data-testid]="'setting-perm-' + a + '-current'">{{ current().permissions[a] ?? '' }}</strong></p>
      }
      <form data-testid="role-form" (submit)="saveRole($event)">
        <label for="role-form-user">User name</label>
        <input
          id="role-form-user"
          data-testid="role-form-user"
          [value]="user()"
          (input)="user.set(asValue($event)); roleError.set(null)"
        />
        <label for="role-form-role">Role (clerk, steward, viewer or restricted)</label>
        <input
          id="role-form-role"
          data-testid="role-form-role"
          list="role-options"
          [value]="role()"
          (input)="role.set(asValue($event)); roleError.set(null)"
        />
        <datalist id="role-options">
          @for (r of roles; track r) {
            <option [value]="r"></option>
          }
        </datalist>
        <button type="submit" data-testid="role-form-submit">Set role</button>
        @if (roleError(); as err) {
          <p role="alert" data-testid="role-form-error">{{ err }}</p>
        }
      </form>
      <table data-testid="role-list">
        <caption>Roles (any other name is a clerk)</caption>
        <thead>
          <tr><th scope="col">User</th><th scope="col">Role</th></tr>
        </thead>
        <tbody>
          @for (r of current().roles; track r.user) {
            <tr [attr.data-testid]="'role-row-' + r.user">
              <th scope="row" data-testid="role-user">{{ r.user }}</th>
              <td data-testid="role-value">{{ r.role }}</td>
            </tr>
          }
        </tbody>
      </table>
      <form data-testid="delegate-form" (submit)="saveDelegation($event)">
        <label for="delegate-user">Delegate the steward role to</label>
        <input
          id="delegate-user"
          data-testid="delegate-user"
          [value]="delegateUser()"
          (input)="delegateUser.set(asValue($event)); delegateError.set(null)"
        />
        <label for="delegate-from">From (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="delegate-from"
          data-testid="delegate-from"
          [value]="delegateFrom()"
          (input)="delegateFrom.set(asValue($event)); delegateError.set(null)"
        />
        <label for="delegate-to">To, inclusive (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="delegate-to"
          data-testid="delegate-to"
          [value]="delegateTo()"
          (input)="delegateTo.set(asValue($event)); delegateError.set(null)"
        />
        <button type="submit" data-testid="delegate-submit">Delegate</button>
        @if (delegateError(); as err) {
          <p role="alert" data-testid="delegate-error">{{ err }}</p>
        }
      </form>
      <ul data-testid="delegate-list" aria-label="Delegations of the steward role">
        @for (d of current().delegations ?? []; track $index) {
          <li data-testid="delegate-line">{{ d.steward }} delegated the steward role to {{ d.user }} from {{ d.from }} to {{ d.to }}</li>
        }
      </ul>
    </section>
  `,
})
export class Settings {
  protected readonly session = inject(Session);
  private readonly api = inject(SettingsApi);
  private readonly myRole = inject(MyRoleApi);
  protected readonly roles = ROLES;
  protected readonly gradeTerms = GRADE_TERMS;
  protected readonly permActions = PERM_ACTIONS;
  /** Each permission entry as typed. */
  protected readonly permValue = signal<Record<string, string>>(NO_PERMS);
  protected permDirty: Record<string, boolean> = {};

  protected readonly current = signal<SheetSettings>(EMPTY);
  /** Each dated setting's from-date as typed (blank: the sheet's today). */
  protected readonly fromValue = signal<Record<DatedKey, string>>(NO_FROM);
  /** The settings in force on the sheet's today: for a dated key the value recorded latest on or before it,
   *  else the sheet's starting value (floor, late percent, terms) or nothing. */
  protected readonly inForce = computed<SheetSettings>(() => {
    const s = this.current();
    const today = this.session.today();
    if (today === null) return s;
    const on = (key: DatedKey): string | null => valueOn(s.dated[key], today) ?? null;
    return {
      ...s,
      clerkLimit: on('clerk-limit'),
      floor: on('floor') ?? DEFAULT_FLOOR,
      terms: on('terms') ?? DEFAULT_TERMS,
      termsA: on('terms-A'),
      termsB: on('terms-B'),
      termsC: on('terms-C'),
      latePct: on('late-pct') ?? DEFAULT_LATE_PCT,
      cap: on('cap'),
      proofThreshold: on('proof-threshold'),
      noteThreshold: on('note-threshold'),
      graceA: on('grace-A'),
      graceB: on('grace-B'),
      graceC: on('grace-C'),
      proofThresholdA: on('proof-threshold-A'),
      proofThresholdB: on('proof-threshold-B'),
      proofThresholdC: on('proof-threshold-C'),
      rounding: on('rounding'),
      reviewThreshold: on('review-threshold'),
      clerkLimitA: on('clerk-limit-A'),
      clerkLimitB: on('clerk-limit-B'),
      clerkLimitC: on('clerk-limit-C'),
    };
  });
  protected readonly limit = signal('');
  protected readonly floor = signal(DEFAULT_FLOOR);
  protected readonly terms = signal(DEFAULT_TERMS);
  protected readonly latePct = signal(DEFAULT_LATE_PCT);
  /** Each grade's own terms as typed (blank: none set). */
  protected readonly gradeTermsValue = signal<Record<Grade, string>>({ A: '', B: '', C: '' });
  protected readonly policyDate = signal('');
  /** Whether the policy versions are shown; their lines as last read from the store. */
  protected readonly policyShown = signal(false);
  protected readonly policyLines = signal<readonly string[]>([]);
  protected readonly policyError = signal<string | null>(null);
  protected readonly periodNumberingFrom = signal('');
  protected readonly graceDays = signal('');
  protected readonly pot = signal('');
  protected readonly alertThreshold = signal('');
  protected readonly escalateAfter = signal('');
  protected readonly reviewSla = signal('');
  protected readonly pendingSla = signal('');
  protected readonly scoreMid = signal('');
  protected readonly scoreHigh = signal('');
  protected readonly scoreLog = signal('');
  protected readonly maxOpen = signal('');
  protected readonly proofKinds = signal('');
  protected readonly defaultGrade = signal('');
  protected readonly fiscalStartMonth = signal('1');
  protected readonly parent = signal('');
  protected readonly entryDate = signal('');
  protected readonly cap = signal('');
  protected readonly proofThreshold = signal('');
  protected readonly noteThreshold = signal('');
  protected readonly reviewThreshold = signal('');
  protected readonly rounding = signal('');
  /** Whether each setting field was touched since the settings were last read or saved. */
  protected limitDirty = false;
  protected floorDirty = false;
  protected termsDirty = false;
  protected latePctDirty = false;
  protected gradeTermsDirty: Record<Grade, boolean> = { A: false, B: false, C: false };
  /** Each grade's grace days as typed (blank: none). */
  protected readonly gradeGraceValue = signal<Record<Grade, string>>({ A: '', B: '', C: '' });
  protected gradeGraceDirty: Record<Grade, boolean> = { A: false, B: false, C: false };
  /** Each grade's own proof threshold as typed (blank: none). */
  protected readonly gradeThresholdValue = signal<Record<Grade, string>>({ A: '', B: '', C: '' });
  protected gradeThresholdDirty: Record<Grade, boolean> = { A: false, B: false, C: false };
  /** Each grade's own clerk limit as typed (blank: none). */
  protected readonly gradeLimitValue = signal<Record<Grade, string>>({ A: '', B: '', C: '' });
  protected gradeLimitDirty: Record<Grade, boolean> = { A: false, B: false, C: false };
  protected policyDateDirty = false;
  protected periodNumberingFromDirty = false;
  protected graceDaysDirty = false;
  protected potDirty = false;
  protected alertThresholdDirty = false;
  protected escalateAfterDirty = false;
  protected reviewSlaDirty = false;
  protected pendingSlaDirty = false;
  protected scoreMidDirty = false;
  protected scoreHighDirty = false;
  protected scoreLogDirty = false;
  protected maxOpenDirty = false;
  protected proofKindsDirty = false;
  protected defaultGradeDirty = false;
  protected fiscalStartMonthDirty = false;
  protected parentDirty = false;
  protected entryDateDirty = false;
  protected capDirty = false;
  protected proofThresholdDirty = false;
  protected noteThresholdDirty = false;
  protected reviewThresholdDirty = false;
  protected roundingDirty = false;
  protected readonly user = signal('');
  protected readonly role = signal('');
  protected readonly settingsError = signal<string | null>(null);
  protected readonly roleError = signal<string | null>(null);
  protected readonly delegateUser = signal('');
  protected readonly delegateFrom = signal('');
  protected readonly delegateTo = signal('');
  protected readonly delegateError = signal<string | null>(null);
  private savingDelegation = false;
  private savingSettings = false;
  private savingRole = false;
  private loadSeq = 0;

  constructor() {
    effect(() => {
      this.session.loads();
      const sheet = this.session.sheetId();
      const seq = ++this.loadSeq;
      const load = untracked(() => this.session.loads());
      this.showSettings(EMPTY);
      this.settingsError.set(null);
      this.delegateError.set(null);
      if (!sheet) return;
      this.api.load(sheet).subscribe({
        next: (s) => {
          if (seq !== this.loadSeq) return;
          // whatever was typed before the sheet's settings arrived is kept, not wiped by them
          const restore = this.keepTyped();
          this.showSettings(s);
          restore();
          this.session.markRead(SETTINGS_READ, load);
        },
        error: () => {
          if (seq === this.loadSeq) this.session.markRead(SETTINGS_READ, load);
        },
      });
    });
  }

  /** Remember every setting field touched since the settings were last read; the function puts them back. */
  private keepTyped(): () => void {
    const plain = [
      [this.limit, () => this.limitDirty, () => (this.limitDirty = true)],
      [this.floor, () => this.floorDirty, () => (this.floorDirty = true)],
      [this.terms, () => this.termsDirty, () => (this.termsDirty = true)],
      [this.latePct, () => this.latePctDirty, () => (this.latePctDirty = true)],
      [this.policyDate, () => this.policyDateDirty, () => (this.policyDateDirty = true)],
      [this.periodNumberingFrom, () => this.periodNumberingFromDirty, () => (this.periodNumberingFromDirty = true)],
      [this.graceDays, () => this.graceDaysDirty, () => (this.graceDaysDirty = true)],
      [this.pot, () => this.potDirty, () => (this.potDirty = true)],
      [this.alertThreshold, () => this.alertThresholdDirty, () => (this.alertThresholdDirty = true)],
      [this.escalateAfter, () => this.escalateAfterDirty, () => (this.escalateAfterDirty = true)],
      [this.reviewSla, () => this.reviewSlaDirty, () => (this.reviewSlaDirty = true)],
      [this.pendingSla, () => this.pendingSlaDirty, () => (this.pendingSlaDirty = true)],
      [this.scoreMid, () => this.scoreMidDirty, () => (this.scoreMidDirty = true)],
      [this.scoreHigh, () => this.scoreHighDirty, () => (this.scoreHighDirty = true)],
      [this.scoreLog, () => this.scoreLogDirty, () => (this.scoreLogDirty = true)],
      [this.maxOpen, () => this.maxOpenDirty, () => (this.maxOpenDirty = true)],
      [this.proofKinds, () => this.proofKindsDirty, () => (this.proofKindsDirty = true)],
      [this.defaultGrade, () => this.defaultGradeDirty, () => (this.defaultGradeDirty = true)],
      [this.fiscalStartMonth, () => this.fiscalStartMonthDirty, () => (this.fiscalStartMonthDirty = true)],
      [this.parent, () => this.parentDirty, () => (this.parentDirty = true)],
      [this.entryDate, () => this.entryDateDirty, () => (this.entryDateDirty = true)],
      [this.cap, () => this.capDirty, () => (this.capDirty = true)],
      [this.proofThreshold, () => this.proofThresholdDirty, () => (this.proofThresholdDirty = true)],
      [this.noteThreshold, () => this.noteThresholdDirty, () => (this.noteThresholdDirty = true)],
      [this.reviewThreshold, () => this.reviewThresholdDirty, () => (this.reviewThresholdDirty = true)],
      [this.rounding, () => this.roundingDirty, () => (this.roundingDirty = true)],
    ] as const;
    const kept = plain.filter(([, dirty]) => dirty()).map(([field, , mark]) => ({ field, value: field(), mark }));
    const graded = [
      [this.gradeTermsValue, this.gradeTermsDirty],
      [this.gradeGraceValue, this.gradeGraceDirty],
      [this.gradeThresholdValue, this.gradeThresholdDirty],
      [this.gradeLimitValue, this.gradeLimitDirty],
    ] as const;
    const keptGraded = graded.map(([field, dirty]) => ({ value: { ...field() }, dirty: { ...dirty } }));
    const froms = this.fromValue();
    const perms = this.permValue();
    const permDirty = { ...this.permDirty };
    return () => {
      for (const k of kept) {
        k.field.set(k.value);
        k.mark();
      }
      keptGraded.forEach((k, i) => {
        const [field] = graded[i];
        const dirtyNow = [this.gradeTermsDirty, this.gradeGraceDirty, this.gradeThresholdDirty, this.gradeLimitDirty][i];
        for (const g of ['A', 'B', 'C'] as Grade[]) {
          if (!k.dirty[g]) continue;
          field.update((v) => ({ ...v, [g]: k.value[g] }));
          dirtyNow[g] = true;
        }
      });
      this.fromValue.set(froms);
      for (const a of Object.keys(permDirty)) {
        this.permValue.update((v) => ({ ...v, [a]: perms[a] }));
        this.permDirty[a] = true;
      }
    };
  }

  /** Show the settings in force, in the display and in the setting fields. */
  private showSettings(s: SheetSettings): void {
    this.current.set(s);
    this.limit.set(s.clerkLimit ?? '');
    this.floor.set(s.floor);
    this.limitDirty = false;
    this.terms.set(s.terms);
    this.floorDirty = false;
    this.termsDirty = false;
    this.latePct.set(s.latePct);
    this.latePctDirty = false;
    this.policyDate.set(s.policyDate ?? '');
    this.policyDateDirty = false;
    this.periodNumberingFrom.set(s.periodNumberingFrom ?? '');
    this.periodNumberingFromDirty = false;
    this.session.setPolicyDate(s.policyDate);
    this.session.setFloor(s.floor);
    this.gradeTermsValue.set({ A: s.termsA ?? '', B: s.termsB ?? '', C: s.termsC ?? '' });
    this.gradeTermsDirty = { A: false, B: false, C: false };
    this.gradeGraceValue.set({ A: s.graceA ?? '', B: s.graceB ?? '', C: s.graceC ?? '' });
    this.gradeGraceDirty = { A: false, B: false, C: false };
    this.gradeThresholdValue.set({ A: s.proofThresholdA ?? '', B: s.proofThresholdB ?? '', C: s.proofThresholdC ?? '' });
    this.gradeThresholdDirty = { A: false, B: false, C: false };
    this.gradeLimitValue.set({ A: s.clerkLimitA ?? '', B: s.clerkLimitB ?? '', C: s.clerkLimitC ?? '' });
    this.gradeLimitDirty = { A: false, B: false, C: false };
    this.session.setLatePct(s.latePct);
    this.graceDays.set(s.graceDays ?? '');
    this.graceDaysDirty = false;
    this.pot.set(s.pot ?? '');
    this.potDirty = false;
    this.alertThreshold.set(s.alertThreshold ?? '');
    this.alertThresholdDirty = false;
    this.escalateAfter.set(s.escalateAfter ?? '');
    this.escalateAfterDirty = false;
    this.reviewSla.set(s.reviewSla ?? '');
    this.reviewSlaDirty = false;
    this.pendingSla.set(s.pendingSla ?? '');
    this.pendingSlaDirty = false;
    this.scoreMid.set(s.scoreMid ?? '');
    this.scoreMidDirty = false;
    this.scoreHigh.set(s.scoreHigh ?? '');
    this.scoreHighDirty = false;
    this.scoreLog.set(s.scoreLog ?? '');
    this.scoreLogDirty = false;
    this.maxOpen.set(s.maxOpen ?? '');
    this.maxOpenDirty = false;
    this.session.setScoreThresholds(s.scoreMid ?? null, s.scoreHigh ?? null);
    this.proofKinds.set(s.proofKinds ?? '');
    this.proofKindsDirty = false;
    this.defaultGrade.set(s.defaultGrade ?? '');
    this.defaultGradeDirty = false;
    this.session.setReviewSla(s.reviewSla ?? null);
    this.session.setPendingSla(s.pendingSla ?? null);
    this.session.setPot(s.pot ?? null);
    this.fiscalStartMonth.set(s.fiscalStartMonth ?? '1');
    this.fiscalStartMonthDirty = false;
    this.session.setFiscalStartMonth(Number(s.fiscalStartMonth ?? '1') || 1);
    this.parent.set(s.parent ?? '');
    this.parentDirty = false;
    this.session.setParent(s.parent ?? null);
    this.entryDate.set(s.entryDate ?? '');
    this.entryDateDirty = false;
    this.cap.set(s.cap ?? '');
    this.capDirty = false;
    this.session.setCap(s.cap);
    this.proofThreshold.set(s.proofThreshold ?? '');
    this.proofThresholdDirty = false;
    this.noteThreshold.set(s.noteThreshold ?? '');
    this.noteThresholdDirty = false;
    this.reviewThreshold.set(s.reviewThreshold ?? '');
    this.reviewThresholdDirty = false;
    this.rounding.set(s.rounding ?? '');
    this.roundingDirty = false;
    this.session.setDated(s.dated ?? {});
    this.session.setPolicyVersions(s.policyVersions ?? []);
    if (this.policyShown()) this.loadPolicyLines();
    this.fromValue.set(NO_FROM);
    this.permValue.set({ ...NO_PERMS, ...(s.permissions ?? {}) });
    this.permDirty = {};
  }

  /** Show the policy versions, read afresh from the store. */
  protected showPolicy(): void {
    this.policyShown.set(true);
    this.loadPolicyLines();
  }

  private loadPolicyLines(): void {
    const sheet = this.session.sheetId();
    this.policyError.set(null);
    if (!sheet) {
      this.policyLines.set([]);
      return;
    }
    this.api.policyVersions(sheet).subscribe({
      next: (lines) => {
        if (this.session.sheetId() !== sheet) return;
        this.policyLines.set(lines);
      },
      error: () => {
        if (this.session.sheetId() !== sheet) return;
        this.policyError.set('Could not read the policy versions.');
      },
    });
  }

  protected setPerm(action: string, value: string): void {
    this.permValue.update((v) => ({ ...v, [action]: value }));
    this.permDirty[action] = true;
    this.settingsError.set(null);
  }

  protected gradeKey(g: Grade): DatedKey {
    return `terms-${g}`;
  }

  protected gradeFrom(g: Grade): string {
    return this.fromValue()[this.gradeKey(g)];
  }

  protected setFrom(key: DatedKey, value: string): void {
    this.fromValue.update((v) => ({ ...v, [key]: value }));
    this.settingsError.set(null);
  }

  protected gradeTermsOf(s: SheetSettings, g: Grade): string | null {
    return g === 'A' ? s.termsA : g === 'B' ? s.termsB : s.termsC;
  }

  protected graceKey(g: Grade): DatedKey {
    return `grace-${g}`;
  }

  protected gradeGraceOf(s: SheetSettings, g: Grade): string | null {
    return g === 'A' ? s.graceA : g === 'B' ? s.graceB : s.graceC;
  }

  protected setGradeGrace(g: Grade, value: string): void {
    this.gradeGraceValue.update((v) => ({ ...v, [g]: value }));
    this.gradeGraceDirty[g] = true;
  }

  protected thresholdKey(g: Grade): DatedKey {
    return `proof-threshold-${g}`;
  }

  protected gradeThresholdOf(s: SheetSettings, g: Grade): string | null {
    return g === 'A' ? s.proofThresholdA : g === 'B' ? s.proofThresholdB : s.proofThresholdC;
  }

  protected setGradeThreshold(g: Grade, value: string): void {
    this.gradeThresholdValue.update((v) => ({ ...v, [g]: value }));
    this.gradeThresholdDirty[g] = true;
  }

  protected limitKey(g: Grade): DatedKey {
    return `clerk-limit-${g}`;
  }

  protected gradeLimitOf(s: SheetSettings, g: Grade): string | null {
    return (g === 'A' ? s.clerkLimitA : g === 'B' ? s.clerkLimitB : s.clerkLimitC) ?? null;
  }

  protected setGradeLimit(g: Grade, value: string): void {
    this.gradeLimitValue.update((v) => ({ ...v, [g]: value }));
    this.gradeLimitDirty[g] = true;
  }

  protected setGradeTerms(g: Grade, value: string): void {
    this.gradeTermsValue.update((v) => ({ ...v, [g]: value }));
    this.gradeTermsDirty[g] = true;
  }

  protected asValue(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected saveSettings(event: Event): void {
    event.preventDefault();
    if (this.savingSettings) return;
    this.settingsError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.settingsError.set('Load a sheet first.');
      return;
    }
    const value = this.limit().trim();
    if (this.limitDirty && value && !LIMIT.test(value)) {
      this.settingsError.set('Enter a clerk limit with up to two decimals, or leave it blank.');
      return;
    }
    const floor = this.floor().trim();
    if (this.floorDirty && !LIMIT.test(floor)) {
      this.settingsError.set('Enter a floor of 0.00 or more with up to two decimals.');
      return;
    }
    const terms = this.terms().trim();
    if (this.termsDirty && !DAYS.test(terms)) {
      this.settingsError.set('Enter terms as a whole number of days (0 or more).');
      return;
    }
    const gradeTerms = this.gradeTermsValue();
    // a grade's own terms left blank are left as they are
    const gradeChange = (g: Grade): string | null => {
      const v = gradeTerms[g].trim();
      return this.gradeTermsDirty[g] && v ? v : null;
    };
    for (const g of GRADE_TERMS) {
      const v = gradeChange(g);
      if (v !== null && !DAYS.test(v)) {
        this.settingsError.set(`Enter grade ${g} terms as a whole number of days (0 or more).`);
        return;
      }
    }
    const gradeTouched = GRADE_TERMS.some((g) => gradeChange(g) !== null);
    // a grade's grace is sent once touched; blank means none
    const graceChange = (g: Grade): string | null => (this.gradeGraceDirty[g] ? this.gradeGraceValue()[g].trim() : null);
    for (const g of GRADE_TERMS) {
      const v = graceChange(g);
      if (v && !DAYS.test(v)) {
        this.settingsError.set(`Enter grade ${g} grace days as a whole number of days (0 or more), or leave it blank.`);
        return;
      }
    }
    const graceTouched = GRADE_TERMS.some((g) => graceChange(g) !== null);
    // a grade's proof threshold is sent once touched; blank means none
    const thresholdChange = (g: Grade): string | null =>
      this.gradeThresholdDirty[g] ? this.gradeThresholdValue()[g].trim() : null;
    for (const g of GRADE_TERMS) {
      const v = thresholdChange(g);
      if (v && !LIMIT.test(v)) {
        this.settingsError.set(`Enter a grade ${g} proof threshold with up to two decimals, or leave it blank.`);
        return;
      }
    }
    const thresholdTouched = GRADE_TERMS.some((g) => thresholdChange(g) !== null);
    // a grade's clerk limit is sent once touched; blank means none
    const limitChange = (g: Grade): string | null =>
      this.gradeLimitDirty[g] ? this.gradeLimitValue()[g].trim() : null;
    for (const g of GRADE_TERMS) {
      const v = limitChange(g);
      if (v && !LIMIT.test(v)) {
        this.settingsError.set(`Enter a grade ${g} clerk limit with up to two decimals, or leave it blank.`);
        return;
      }
    }
    const limitTouched = GRADE_TERMS.some((g) => limitChange(g) !== null);
    const latePct = this.latePct().trim();
    if (this.latePctDirty && !PCT.test(latePct)) {
      this.settingsError.set('Enter a late percent of 0.00 or more with up to two decimals.');
      return;
    }
    const policyDate = this.policyDate().trim();
    if (this.policyDateDirty && policyDate && !DATE.test(policyDate)) {
      this.settingsError.set('Enter a policy date as yyyy-mm-dd, or leave it blank.');
      return;
    }
    const numberingFrom = this.periodNumberingFrom().trim();
    if (this.periodNumberingFromDirty && numberingFrom && !DATE.test(numberingFrom)) {
      this.settingsError.set('Enter a period numbering from-date as yyyy-mm-dd, or leave it blank.');
      return;
    }
    const graceDays = this.graceDays().trim();
    if (this.graceDaysDirty && graceDays && !DAYS.test(graceDays)) {
      this.settingsError.set('Enter grace days as a whole number of days (0 or more), or leave it blank.');
      return;
    }
    const pot = this.pot().trim();
    if (this.potDirty && pot && !LIMIT.test(pot)) {
      this.settingsError.set('Enter a pot with up to two decimals, or leave it blank.');
      return;
    }
    const alertThreshold = this.alertThreshold().trim();
    if (this.alertThresholdDirty && alertThreshold && !LIMIT.test(alertThreshold)) {
      this.settingsError.set('Enter an alert threshold with up to two decimals, or leave it blank.');
      return;
    }
    const escalateAfter = this.escalateAfter().trim();
    if (this.escalateAfterDirty && escalateAfter && !/^\d{1,4}$/.test(escalateAfter)) {
      this.settingsError.set('Enter an escalation gap as a whole number of days (0 or more), or leave it blank.');
      return;
    }
    const reviewSla = this.reviewSla().trim();
    if (this.reviewSlaDirty && reviewSla && !/^\d{1,4}$/.test(reviewSla)) {
      this.settingsError.set('Enter a review SLA as a whole number of days (0 or more), or leave it blank.');
      return;
    }
    const pendingSla = this.pendingSla().trim();
    if (this.pendingSlaDirty && pendingSla && !/^\d{1,4}$/.test(pendingSla)) {
      this.settingsError.set('Enter a pending SLA as a whole number of days (0 or more), or leave it blank.');
      return;
    }
    const scoreMid = this.scoreMid().trim();
    const scoreHigh = this.scoreHigh().trim();
    if ((this.scoreMidDirty && scoreMid && !/^-?\d{1,9}$/.test(scoreMid))
      || (this.scoreHighDirty && scoreHigh && !/^-?\d{1,9}$/.test(scoreHigh))) {
      this.settingsError.set('Enter a score threshold as a whole number, or leave it blank.');
      return;
    }
    const scoreLog = this.scoreLog().trim();
    if (this.scoreLogDirty && scoreLog && scoreLog !== 'on') {
      this.settingsError.set('Enter the score log as on, or leave it blank.');
      return;
    }
    const maxOpen = this.maxOpen().trim();
    if (this.maxOpenDirty && maxOpen && !/^\d{1,9}$/.test(maxOpen)) {
      this.settingsError.set('Enter the maximum of open claims as a whole number (0 or more), or leave it blank.');
      return;
    }
    const proofKinds = this.proofKinds().trim();
    if (this.proofKindsDirty && proofKinds && !proofKinds.split(',').every((k) => k.trim() === 'receipt' || k.trim() === 'photo')) {
      this.settingsError.set('Enter the proof kinds as a comma separated list of receipt and photo, or leave it blank.');
      return;
    }
    const defaultGrade = this.defaultGrade().trim().toUpperCase();
    if (this.defaultGradeDirty && defaultGrade && !['A', 'B', 'C'].includes(defaultGrade)) {
      this.settingsError.set('Choose a default grade of A, B or C, or leave it blank.');
      return;
    }
    const fiscalStartMonth = this.fiscalStartMonth().trim();
    if (this.fiscalStartMonthDirty && !/^(0?[1-9]|1[0-2])$/.test(fiscalStartMonth)) {
      this.settingsError.set('Enter a fiscal year start month from 1 to 12.');
      return;
    }
    const parent = this.parent().trim();
    if (this.parentDirty && parent === sheet) {
      this.settingsError.set('A sheet cannot be its own parent.');
      return;
    }
    const entryDate = this.entryDate().trim();
    if (this.entryDateDirty && entryDate && !DATE.test(entryDate)) {
      this.settingsError.set('Enter an entry date as yyyy-mm-dd, or leave it blank.');
      return;
    }
    const cap = this.cap().trim();
    if (this.capDirty && cap && !LIMIT.test(cap)) {
      this.settingsError.set('Enter a cap with up to two decimals, or leave it blank.');
      return;
    }
    const threshold = this.proofThreshold().trim();
    if (this.proofThresholdDirty && threshold && !LIMIT.test(threshold)) {
      this.settingsError.set('Enter a proof threshold with up to two decimals, or leave it blank.');
      return;
    }
    const noteThreshold = this.noteThreshold().trim();
    if (this.noteThresholdDirty && noteThreshold && !LIMIT.test(noteThreshold)) {
      this.settingsError.set('Enter a note threshold with up to two decimals, or leave it blank.');
      return;
    }
    const reviewThreshold = this.reviewThreshold().trim();
    if (this.reviewThresholdDirty && reviewThreshold && !LIMIT.test(reviewThreshold)) {
      this.settingsError.set('Enter a review threshold with up to two decimals, or leave it blank.');
      return;
    }
    const rounding = this.rounding().trim();
    if (this.roundingDirty && rounding && rounding !== 'half-up' && rounding !== 'half-even') {
      this.settingsError.set('Enter a rounding mode of half-up or half-even, or leave it blank.');
      return;
    }
    const froms = this.fromValue();
    for (const key of DATED_KEYS) {
      const f = froms[key].trim();
      if (f && !DATE.test(f)) {
        this.settingsError.set(`Enter the ${key} from-date as yyyy-mm-dd, or leave it blank.`);
        return;
      }
    }
    const permissions: Record<string, string> = {};
    for (const a of PERM_ACTIONS) {
      if (!this.permDirty[a]) continue;
      const v = this.permValue()[a].trim();
      if (v && !PERM_ROLES.test(v)) {
        this.settingsError.set(`Enter who may ${a} as a comma separated list of clerk and steward, or leave it blank.`);
        return;
      }
      permissions[a] = v;
    }
    const permTouched = Object.keys(permissions).length > 0;
    const from = (key: DatedKey, sent: boolean): string | null => (sent ? froms[key].trim() : null);
    if (!this.limitDirty && !this.floorDirty && !this.termsDirty && !this.latePctDirty && !this.policyDateDirty
      && !this.periodNumberingFromDirty && !this.graceDaysDirty && !this.potDirty && !this.alertThresholdDirty && !this.escalateAfterDirty && !this.reviewSlaDirty && !this.pendingSlaDirty && !this.scoreMidDirty && !this.scoreHighDirty && !this.scoreLogDirty && !this.maxOpenDirty && !this.proofKindsDirty && !this.defaultGradeDirty && !this.fiscalStartMonthDirty && !this.parentDirty && !this.entryDateDirty && !gradeTouched && !graceTouched && !thresholdTouched && !limitTouched && !this.capDirty
      && !this.proofThresholdDirty && !this.noteThresholdDirty && !this.reviewThresholdDirty && !this.roundingDirty && !permTouched) return;
    this.savingSettings = true;
    this.api.save(sheet, {
      clerkLimit: this.limitDirty ? value : null,
      floor: this.floorDirty ? floor : null,
      terms: this.termsDirty ? terms : null,
      latePct: this.latePctDirty ? latePct : null,
      policyDate: this.policyDateDirty ? policyDate : null,
      periodNumberingFrom: this.periodNumberingFromDirty ? numberingFrom : null,
      termsA: gradeChange('A'),
      termsB: gradeChange('B'),
      termsC: gradeChange('C'),
      cap: this.capDirty ? cap : null,
      clerkLimitFrom: from('clerk-limit', this.limitDirty),
      floorFrom: from('floor', this.floorDirty),
      termsFrom: from('terms', this.termsDirty),
      latePctFrom: from('late-pct', this.latePctDirty),
      termsAFrom: from('terms-A', gradeChange('A') !== null),
      termsBFrom: from('terms-B', gradeChange('B') !== null),
      termsCFrom: from('terms-C', gradeChange('C') !== null),
      capFrom: from('cap', this.capDirty),
      proofThreshold: this.proofThresholdDirty ? threshold : null,
      proofThresholdFrom: from('proof-threshold', this.proofThresholdDirty),
      noteThreshold: this.noteThresholdDirty ? noteThreshold : null,
      noteThresholdFrom: from('note-threshold', this.noteThresholdDirty),
      reviewThreshold: this.reviewThresholdDirty ? reviewThreshold : null,
      reviewThresholdFrom: from('review-threshold', this.reviewThresholdDirty),
      rounding: this.roundingDirty ? rounding : null,
      roundingFrom: from('rounding', this.roundingDirty),
      permissions,
      graceDays: this.graceDaysDirty ? graceDays : null,
      entryDate: this.entryDateDirty ? entryDate : null,
      graceA: graceChange('A'),
      graceB: graceChange('B'),
      graceC: graceChange('C'),
      graceAFrom: from('grace-A', graceChange('A') !== null),
      graceBFrom: from('grace-B', graceChange('B') !== null),
      graceCFrom: from('grace-C', graceChange('C') !== null),
      proofThresholdA: thresholdChange('A'),
      proofThresholdB: thresholdChange('B'),
      proofThresholdC: thresholdChange('C'),
      proofThresholdAFrom: from('proof-threshold-A', thresholdChange('A') !== null),
      proofThresholdBFrom: from('proof-threshold-B', thresholdChange('B') !== null),
      proofThresholdCFrom: from('proof-threshold-C', thresholdChange('C') !== null),
      pot: this.potDirty ? pot : null,
      parent: this.parentDirty ? parent : null,
      fiscalStartMonth: this.fiscalStartMonthDirty ? fiscalStartMonth : null,
      alertThreshold: this.alertThresholdDirty ? alertThreshold : null,
      escalateAfter: this.escalateAfterDirty ? escalateAfter : null,
      reviewSla: this.reviewSlaDirty ? reviewSla : null,
      pendingSla: this.pendingSlaDirty ? pendingSla : null,
      scoreMid: this.scoreMidDirty ? scoreMid : null,
      scoreHigh: this.scoreHighDirty ? scoreHigh : null,
      scoreLog: this.scoreLogDirty ? scoreLog : null,
      maxOpen: this.maxOpenDirty ? maxOpen : null,
      proofKinds: this.proofKindsDirty ? proofKinds : null,
      defaultGrade: this.defaultGradeDirty ? defaultGrade : null,
      clerkLimitA: limitChange('A'),
      clerkLimitB: limitChange('B'),
      clerkLimitC: limitChange('C'),
      clerkLimitAFrom: from('clerk-limit-A', limitChange('A') !== null),
      clerkLimitBFrom: from('clerk-limit-B', limitChange('B') !== null),
      clerkLimitCFrom: from('clerk-limit-C', limitChange('C') !== null),
    }).subscribe({
      next: (s) => {
        this.savingSettings = false;
        if (this.session.sheetId() !== sheet) return;
        const parentSent = this.parentDirty;
        this.showSettings(s);
        if (parentSent) this.session.parentSaved();
      },
      error: (e: unknown) => {
        this.savingSettings = false;
        this.settingsError.set(errorText(e));
      },
    });
  }

  protected saveRole(event: Event): void {
    event.preventDefault();
    if (this.savingRole) return;
    this.roleError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.roleError.set('Load a sheet first.');
      return;
    }
    const input: Role = { user: this.user().trim(), role: this.role().trim().toLowerCase() };
    if (!input.user) {
      this.roleError.set('Enter a user name.');
      return;
    }
    if (!ROLES.includes(input.role)) {
      this.roleError.set('Choose a role of clerk, steward, viewer or restricted.');
      return;
    }
    this.savingRole = true;
    this.api.setRole(sheet, input).subscribe({
      next: (s) => {
        this.savingRole = false;
        if (this.session.sheetId() !== sheet) return;
        this.current.set(s);
        this.user.set('');
        this.role.set('');
        this.myRole.reload();
      },
      error: (e: unknown) => {
        this.savingRole = false;
        this.roleError.set(errorText(e));
      },
    });
  }

  protected saveDelegation(event: Event): void {
    event.preventDefault();
    if (this.savingDelegation) return;
    this.delegateError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.delegateError.set('Load a sheet first.');
      return;
    }
    const input = { user: this.delegateUser().trim(), from: this.delegateFrom().trim(), to: this.delegateTo().trim() };
    if (!input.user) {
      this.delegateError.set('Enter a user name.');
      return;
    }
    if ((input.from && !DATE.test(input.from)) || (input.to && !DATE.test(input.to))) {
      this.delegateError.set('Enter the dates as yyyy-mm-dd, or leave them blank.');
      return;
    }
    this.savingDelegation = true;
    this.api.delegate(sheet, input).subscribe({
      next: (s) => {
        this.savingDelegation = false;
        if (this.session.sheetId() !== sheet) return;
        this.current.set(s);
        this.delegateUser.set('');
        this.delegateFrom.set('');
        this.delegateTo.set('');
      },
      error: (e: unknown) => {
        this.savingDelegation = false;
        this.delegateError.set(errorText(e));
      },
    });
  }
}
