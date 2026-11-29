import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { DatedValue, Session, valueIn } from '../../core/session';

export interface RoleAssignment {
  user: string;
  /** clerk, steward, viewer or restricted. */
  role: string;
}

/** One policy version: its number, from-date (yyyy-mm-dd; null: none, in force from the start), key, value and its claim count. */
interface PolicyVersionLine {
  version: number;
  from: string | null;
  key: string;
  value: string;
  claims: number;
}

interface SettingsResponse {
  roles: RoleAssignment[];
  /** Two decimals; null when there is no limit. */
  clerkLimit: string | null;
  /** Two decimals: a claim's live due is at least this. */
  floor: string;
  /** Days: a claim's due-by is its date plus these. */
  terms: number;
  /** Two decimals: an overdue claim gains this percent of its figure for every full 30 days overdue. */
  latePct: string;
  /** yyyy-mm-dd; null when blank (the policy date is then the sheet's today). */
  policyDate: string | null;
  /** yyyy-mm-dd; null when blank (period numbering off: claims take sheet-wide numbers). */
  periodNumberingFrom: string | null;
  /** yyyy-mm-dd; null when blank (off): while set, the default date of a new claim instead of the sheet's today. */
  entryDate: string | null;
  /** Each grade's own terms (days), by grade; a grade without its own uses the sheet's terms. */
  gradeTerms: Record<string, number>;
  /** Two decimals; null when blank (no cap): a person's due-total is at most this. */
  cap: string | null;
  /** Each dated setting's recorded values by from-date, earliest first, by key. */
  dated: Record<string, DatedValue[]>;
  /** Each action's permission entry: comma separated roles; '' when blank (the standing rule). */
  perms: Record<string, string>;
  /** Whole days; null when blank (off): a change of today closes every open period whose to-date plus these is before it. */
  graceDays: number | null;
  /** Whole days; null when blank (off): a reminder at least this many days after the previous one escalates the claim. */
  escalateAfter?: number | null;
  /** Whole days; null when blank (none): a REVIEW claim whose review day plus these is before the sheet's today is review-late. */
  reviewSla?: number | null;
  /** Whole days; null when blank (none): a PENDING claim whose pending day plus these is before the sheet's today is pending-late. */
  pendingSla?: number | null;
  /** A whole number; null when blank (none): opening a claim is refused while its person has this many OPEN or PENDING claims. */
  maxOpen?: number | null;
  /** A whole number; null when blank: a person whose score is at or above it is MID (while both thresholds are set). */
  scoreMid?: number | null;
  /** A whole number; null when blank: a person whose score is at or above it is HIGH (while both thresholds are set). */
  scoreHigh?: number | null;
  /** Whether the score log is on: while on, a change of today writes each person's score to the audit file. */
  scoreLog?: boolean;
  /** One of the grades; null when blank (A): the grade the quick-add bar and a blank import grade give a new person. */
  defaultGrade?: string | null;
  /** The proof kinds, comma separated; '' when blank (none): a claim above the proof threshold needs a proof of each. */
  proofKinds?: string;
  /** Two decimals; null when blank (none): split among a balanced pool's members as their cuts. */
  pot?: string | null;
  /** Two decimals; null when blank (off): a person whose due-total crosses above it is audited as ALERT. */
  alertThreshold?: string | null;
  fiscalStartMonth?: number;
  /** The parent sheet's id; null when none: a grade with no rate in force takes its ancestors'. */
  parent?: string | null;
  /** Each policy version's from-date (yyyy-mm-dd; null: none, in force always), in version order. */
  policyVersions?: (string | null)[];
}

/** The actions of the permission matrix (setting perm-<action>). */
const PERM_ACTIONS = ['open', 'settle', 'void', 'reassign', 'close', 'reopen', 'today'] as const;

/** The standing rule of an action whose permission entry is blank. */
function defaultPerm(action: string): string {
  return action === 'reassign' || action === 'reopen' ? 'steward' : 'clerk,steward';
}

/** How an action of the permission matrix reads after "Roles that may". */
function permLabel(action: string): string {
  return action === 'today' ? "change the sheet's today" : action;
}

/** The grades that may have their own terms. */
const GRADES = ['A', 'B', 'C'] as const;

/** The settings that carry a figure: each is saved from a from-date. */
const DATED: ReadonlySet<string> = new Set(['clerk-limit', 'floor', 'terms', 'late-pct', 'cap', 'rounding', 'proof-threshold', 'note-threshold', 'review-threshold', ...GRADES.map((g) => `terms-${g}`), ...GRADES.map((g) => `grace-${g}`), ...GRADES.map((g) => `proof-threshold-${g}`), ...GRADES.map((g) => `clerk-limit-${g}`)]);

const AMOUNT = /^\d{1,9}(\.\d{1,2})?$/;

/** Whether a yyyy-mm-dd text is a real calendar date. */
function validDate(s: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(s)) return false;
  const [y, m, d] = s.split('-').map(Number);
  const t = new Date(Date.UTC(y, m - 1, d));
  return t.getUTCFullYear() === y && t.getUTCMonth() === m - 1 && t.getUTCDate() === d;
}

function errorText(err: unknown, fallback: string): string {
  return err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== '' ? err.error : fallback;
}

// The sheet's settings: each user's role (clerk unless assigned), the clerk limit, the floor, the terms, the late percent
// and the policy date (a claim dated before it rounds half up, on or after it half to even), and the period
// numbering from-date (from it on, a claim settled is numbered within its period).
@Component({
  selector: 'app-settings',
  template: `
    <section aria-labelledby="settings-heading">
      <h2 id="settings-heading">Settings</h2>
      <form aria-label="Role" (submit)="saveRole($event)">
        <label for="role-form-user">User name</label>
        <input
          id="role-form-user"
          data-testid="role-form-user"
          [value]="roleUser()"
          (input)="roleUser.set(inputValue($event)); roleError.set(null)"
        />
        <label for="role-form-role">Role (clerk, steward, viewer or restricted)</label>
        <input
          id="role-form-role"
          data-testid="role-form-role"
          list="role-options"
          [value]="roleName()"
          (input)="roleName.set(inputValue($event)); roleError.set(null)"
        />
        <datalist id="role-options">
          <option value="clerk"></option>
          <option value="steward"></option>
          <option value="viewer"></option>
          <option value="restricted"></option>
        </datalist>
        <button type="submit" data-testid="role-form-submit" [disabled]="roleBusy()">Set role</button>
        @if (roleError(); as err) {
          <p role="alert" data-testid="role-form-error">{{ err }}</p>
        }
      </form>
      <ul aria-label="Roles">
        @for (r of roles(); track r.user) {
          <li [attr.data-testid]="'role-row-' + r.user">
            <span data-testid="role-user">{{ r.user }}</span>:
            <span data-testid="role-value">{{ r.role }}</span>
          </li>
        }
      </ul>
      <form aria-label="Sheet settings" (submit)="saveSetting($event)">
        <label for="setting-clerk-limit">Clerk limit (blank: no limit)</label>
        <input
          id="setting-clerk-limit"
          data-testid="setting-clerk-limit"
          inputmode="decimal"
          [value]="limitInput()"
          (input)="limitInput.set(inputValue($event)); limitTouched.set(true); settingsError.set(null)"
        />
        <label for="setting-clerk-limit-from">Clerk limit from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-clerk-limit-from"
          data-testid="setting-clerk-limit-from"
          [value]="fromInputs()['clerk-limit'] ?? ''"
          (input)="setFrom('clerk-limit', inputValue($event))"
        />
        @for (g of grades; track g) {
          <label [for]="'setting-clerk-limit-' + g">Clerk limit for grade {{ g }} (in place of the sheet's for this grade; blank: none)</label>
          <input
            [id]="'setting-clerk-limit-' + g"
            [attr.data-testid]="'setting-clerk-limit-' + g"
            inputmode="decimal"
            [value]="gradeLimitInput()[g] ?? ''"
            (input)="setGradeLimit(g, inputValue($event))"
            (keydown.delete)="touchGradeLimit(g)"
            (keydown.backspace)="touchGradeLimit(g)"
          />
          <label [for]="'setting-clerk-limit-' + g + '-from'">Clerk limit for grade {{ g }} from (yyyy-mm-dd; blank: the sheet's today)</label>
          <input
            [id]="'setting-clerk-limit-' + g + '-from'"
            [attr.data-testid]="'setting-clerk-limit-' + g + '-from'"
            [value]="fromInputs()['clerk-limit-' + g] ?? ''"
            (input)="setFrom('clerk-limit-' + g, inputValue($event))"
          />
        }
        <label for="setting-floor">Floor (a claim's rate figure is held to at least this before its late charge)</label>
        <input
          id="setting-floor"
          data-testid="setting-floor"
          inputmode="decimal"
          [value]="floorInput()"
          (input)="floorInput.set(inputValue($event)); floorTouched.set(true); settingsError.set(null)"
        />
        <label for="setting-floor-from">Floor from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-floor-from"
          data-testid="setting-floor-from"
          [value]="fromInputs()['floor'] ?? ''"
          (input)="setFrom('floor', inputValue($event))"
        />
        <label for="setting-terms">Terms (days from a claim's date to its due-by)</label>
        <input
          id="setting-terms"
          data-testid="setting-terms"
          inputmode="numeric"
          [value]="termsInput()"
          (input)="termsInput.set(inputValue($event)); termsTouched.set(true); settingsError.set(null)"
        />
        <label for="setting-terms-from">Terms from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-terms-from"
          data-testid="setting-terms-from"
          [value]="fromInputs()['terms'] ?? ''"
          (input)="setFrom('terms', inputValue($event))"
        />
        @for (g of grades; track g) {
          <label [for]="'setting-terms-' + g">Terms for grade {{ g }} (days; blank: the sheet's terms)</label>
          <input
            [id]="'setting-terms-' + g"
            [attr.data-testid]="'setting-terms-' + g"
            inputmode="numeric"
            [value]="gradeTermsInput()[g] ?? ''"
            (input)="setGradeTerms(g, inputValue($event))"
            (keydown.delete)="touchGradeTerms(g)"
            (keydown.backspace)="touchGradeTerms(g)"
          />
          <label [for]="'setting-terms-' + g + '-from'">Terms for grade {{ g }} from (yyyy-mm-dd; blank: the sheet's today)</label>
          <input
            [id]="'setting-terms-' + g + '-from'"
            [attr.data-testid]="'setting-terms-' + g + '-from'"
            [value]="fromInputs()['terms-' + g] ?? ''"
            (input)="setFrom('terms-' + g, inputValue($event))"
          />
        }
        @for (g of grades; track g) {
          <label [for]="'setting-grace-' + g">Grace days for grade {{ g }} (a claim is overdue this many days after its due-by; blank: none)</label>
          <input
            [id]="'setting-grace-' + g"
            [attr.data-testid]="'setting-grace-' + g"
            inputmode="numeric"
            [value]="gradeGraceInput()[g] ?? ''"
            (input)="setGradeGrace(g, inputValue($event))"
            (keydown.delete)="touchGradeGrace(g)"
            (keydown.backspace)="touchGradeGrace(g)"
          />
          <label [for]="'setting-grace-' + g + '-from'">Grace days for grade {{ g }} from (yyyy-mm-dd; blank: the sheet's today)</label>
          <input
            [id]="'setting-grace-' + g + '-from'"
            [attr.data-testid]="'setting-grace-' + g + '-from'"
            [value]="fromInputs()['grace-' + g] ?? ''"
            (input)="setFrom('grace-' + g, inputValue($event))"
          />
        }
        <label for="setting-late-pct">Late percent (per full 30 days a claim is overdue)</label>
        <input
          id="setting-late-pct"
          data-testid="setting-late-pct"
          inputmode="decimal"
          [value]="lateInput()"
          (input)="lateInput.set(inputValue($event)); lateTouched.set(true); settingsError.set(null)"
        />
        <label for="setting-late-pct-from">Late percent from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-late-pct-from"
          data-testid="setting-late-pct-from"
          [value]="fromInputs()['late-pct'] ?? ''"
          (input)="setFrom('late-pct', inputValue($event))"
        />
        <label for="setting-policy-date">Policy date (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-policy-date"
          data-testid="setting-policy-date"
          [value]="policyInput()"
          (input)="policyInput.set(inputValue($event)); policyTouched.set(true); settingsError.set(null)"
          (keydown.delete)="policyTouched.set(true); settingsError.set(null)"
          (keydown.backspace)="policyTouched.set(true); settingsError.set(null)"
        />
        <label for="setting-period-numbering-from">Period numbering from (yyyy-mm-dd; blank: off)</label>
        <input
          id="setting-period-numbering-from"
          data-testid="setting-period-numbering-from"
          [value]="numberingInput()"
          (input)="numberingInput.set(inputValue($event)); numberingTouched.set(true); settingsError.set(null)"
          (keydown.delete)="numberingTouched.set(true); settingsError.set(null)"
          (keydown.backspace)="numberingTouched.set(true); settingsError.set(null)"
        />
        <label for="setting-entry-date">Entry date (a new claim's default date, yyyy-mm-dd; blank: off)</label>
        <input
          id="setting-entry-date"
          data-testid="setting-entry-date"
          [value]="entryInput()"
          (input)="entryInput.set(inputValue($event)); entryTouched.set(true); settingsError.set(null)"
          (keydown.delete)="entryTouched.set(true); settingsError.set(null)"
          (keydown.backspace)="entryTouched.set(true); settingsError.set(null)"
        />
        <label for="setting-cap">Cap (a person's due-total is at most this; blank: none)</label>
        <input
          id="setting-cap"
          data-testid="setting-cap"
          inputmode="decimal"
          [value]="capInput()"
          (input)="capInput.set(inputValue($event)); capTouched.set(true); settingsError.set(null)"
          (keydown.delete)="capTouched.set(true); settingsError.set(null)"
          (keydown.backspace)="capTouched.set(true); settingsError.set(null)"
        />
        <label for="setting-cap-from">Cap from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-cap-from"
          data-testid="setting-cap-from"
          [value]="fromInputs()['cap'] ?? ''"
          (input)="setFrom('cap', inputValue($event))"
        />
        <label for="setting-rounding">Rounding mode (half-up or half-even; blank: none, the policy date decides)</label>
        <input
          id="setting-rounding"
          data-testid="setting-rounding"
          [value]="roundingInput()"
          (input)="roundingInput.set(inputValue($event)); roundingTouched.set(true); settingsError.set(null)"
          (keydown.delete)="roundingTouched.set(true); settingsError.set(null)"
          (keydown.backspace)="roundingTouched.set(true); settingsError.set(null)"
        />
        <label for="setting-rounding-from">Rounding mode from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-rounding-from"
          data-testid="setting-rounding-from"
          [value]="fromInputs()['rounding'] ?? ''"
          (input)="setFrom('rounding', inputValue($event))"
        />
        <label for="setting-proof-threshold">Proof threshold (a claim due above this needs a proof to be settled; blank: none)</label>
        <input
          id="setting-proof-threshold"
          data-testid="setting-proof-threshold"
          inputmode="decimal"
          [value]="proofInput()"
          (input)="proofInput.set(inputValue($event)); proofTouched.set(true); settingsError.set(null)"
          (keydown.delete)="proofTouched.set(true); settingsError.set(null)"
          (keydown.backspace)="proofTouched.set(true); settingsError.set(null)"
        />
        <label for="setting-proof-threshold-from">Proof threshold from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-proof-threshold-from"
          data-testid="setting-proof-threshold-from"
          [value]="fromInputs()['proof-threshold'] ?? ''"
          (input)="setFrom('proof-threshold', inputValue($event))"
        />
        @for (g of grades; track g) {
          <label [for]="'setting-proof-threshold-' + g">Proof threshold for grade {{ g }} (in place of the sheet's for this grade; blank: none)</label>
          <input
            [id]="'setting-proof-threshold-' + g"
            [attr.data-testid]="'setting-proof-threshold-' + g"
            inputmode="decimal"
            [value]="gradeProofInput()[g] ?? ''"
            (input)="setGradeProof(g, inputValue($event))"
            (keydown.delete)="touchGradeProof(g)"
            (keydown.backspace)="touchGradeProof(g)"
          />
          <label [for]="'setting-proof-threshold-' + g + '-from'">Proof threshold for grade {{ g }} from (yyyy-mm-dd; blank: the sheet's today)</label>
          <input
            [id]="'setting-proof-threshold-' + g + '-from'"
            [attr.data-testid]="'setting-proof-threshold-' + g + '-from'"
            [value]="fromInputs()['proof-threshold-' + g] ?? ''"
            (input)="setFrom('proof-threshold-' + g, inputValue($event))"
          />
        }
        <label for="setting-note-threshold">Note threshold (a claim due above this needs a note to be opened; blank: none)</label>
        <input
          id="setting-note-threshold"
          data-testid="setting-note-threshold"
          inputmode="decimal"
          [value]="noteInput()"
          (input)="noteInput.set(inputValue($event)); noteTouched.set(true); settingsError.set(null)"
          (keydown.delete)="noteTouched.set(true); settingsError.set(null)"
          (keydown.backspace)="noteTouched.set(true); settingsError.set(null)"
        />
        <label for="setting-note-threshold-from">Note threshold from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-note-threshold-from"
          data-testid="setting-note-threshold-from"
          [value]="fromInputs()['note-threshold'] ?? ''"
          (input)="setFrom('note-threshold', inputValue($event))"
        />
        <label for="setting-review-threshold">Review threshold (a claim due above this goes to REVIEW when opened; blank: none)</label>
        <input
          id="setting-review-threshold"
          data-testid="setting-review-threshold"
          inputmode="decimal"
          [value]="reviewInput()"
          (input)="reviewInput.set(inputValue($event)); reviewTouched.set(true); settingsError.set(null)"
          (keydown.delete)="reviewTouched.set(true); settingsError.set(null)"
          (keydown.backspace)="reviewTouched.set(true); settingsError.set(null)"
        />
        <label for="setting-review-threshold-from">Review threshold from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-review-threshold-from"
          data-testid="setting-review-threshold-from"
          [value]="fromInputs()['review-threshold'] ?? ''"
          (input)="setFrom('review-threshold', inputValue($event))"
        />
        <label for="setting-pot">Pot (split among a balanced pool's members as their cuts; blank: none)</label>
        <input
          id="setting-pot"
          data-testid="setting-pot"
          inputmode="decimal"
          [value]="potInput()"
          (input)="potInput.set(inputValue($event)); potTouched.set(true); settingsError.set(null)"
          (keydown.delete)="potTouched.set(true); settingsError.set(null)"
          (keydown.backspace)="potTouched.set(true); settingsError.set(null)"
        />
        <label for="setting-alert-threshold">Alert threshold (a due-total crossing above it is alerted; blank: off)</label>
        <input
          id="setting-alert-threshold"
          data-testid="setting-alert-threshold"
          inputmode="decimal"
          [value]="alertInput()"
          (input)="alertInput.set(inputValue($event)); alertTouched.set(true); settingsError.set(null)"
          (keydown.delete)="alertTouched.set(true); settingsError.set(null)"
          (keydown.backspace)="alertTouched.set(true); settingsError.set(null)"
        />
        <label for="setting-fiscal-start-month">Fiscal year start month (1 to 12)</label>
        <input
          id="setting-fiscal-start-month"
          data-testid="setting-fiscal-start-month"
          inputmode="numeric"
          [value]="fiscalInput()"
          (input)="fiscalInput.set(inputValue($event)); fiscalTouched.set(true); settingsError.set(null)"
          (keydown.delete)="fiscalTouched.set(true); settingsError.set(null)"
          (keydown.backspace)="fiscalTouched.set(true); settingsError.set(null)"
        />
        <label for="setting-parent">Parent sheet id (a grade with no rate in force takes its rate; blank: none)</label>
        <input
          id="setting-parent"
          data-testid="setting-parent"
          [value]="parentInput()"
          (input)="parentInput.set(inputValue($event)); parentTouched.set(true); settingsError.set(null)"
          (keydown.delete)="parentTouched.set(true); settingsError.set(null)"
          (keydown.backspace)="parentTouched.set(true); settingsError.set(null)"
        />
        <label for="setting-grace-days">Grace days (a change of today closes a period this many days after its to-date; blank: off)</label>
        <input
          id="setting-grace-days"
          data-testid="setting-grace-days"
          inputmode="numeric"
          [value]="graceInput()"
          (input)="graceInput.set(inputValue($event)); graceTouched.set(true); settingsError.set(null)"
          (keydown.delete)="graceTouched.set(true); settingsError.set(null)"
          (keydown.backspace)="graceTouched.set(true); settingsError.set(null)"
        />
        <label for="setting-escalate-after">Escalation gap (a reminder this many days after the previous one escalates the claim; blank: off)</label>
        <input
          id="setting-escalate-after"
          data-testid="setting-escalate-after"
          inputmode="numeric"
          [value]="escalateInput()"
          (input)="escalateInput.set(inputValue($event)); escalateTouched.set(true); settingsError.set(null)"
          (keydown.delete)="escalateTouched.set(true); settingsError.set(null)"
          (keydown.backspace)="escalateTouched.set(true); settingsError.set(null)"
        />
        <label for="setting-review-sla">Review SLA (days a claim may stay in REVIEW before it is late; blank: none)</label>
        <input
          id="setting-review-sla"
          data-testid="setting-review-sla"
          inputmode="numeric"
          [value]="reviewSlaInput()"
          (input)="reviewSlaInput.set(inputValue($event)); reviewSlaTouched.set(true); settingsError.set(null)"
          (keydown.delete)="reviewSlaTouched.set(true); settingsError.set(null)"
          (keydown.backspace)="reviewSlaTouched.set(true); settingsError.set(null)"
        />
        <label for="setting-pending-sla">Pending SLA (days a claim may stay in PENDING before it is late; blank: none)</label>
        <input
          id="setting-pending-sla"
          data-testid="setting-pending-sla"
          inputmode="numeric"
          [value]="pendingSlaInput()"
          (input)="pendingSlaInput.set(inputValue($event)); pendingSlaTouched.set(true); settingsError.set(null)"
          (keydown.delete)="pendingSlaTouched.set(true); settingsError.set(null)"
          (keydown.backspace)="pendingSlaTouched.set(true); settingsError.set(null)"
        />
        <label for="setting-max-open">Maximum open claims per person (OPEN or PENDING; whole number; blank: none)</label>
        <input
          id="setting-max-open"
          data-testid="setting-max-open"
          inputmode="numeric"
          [value]="maxOpenInput()"
          (input)="maxOpenInput.set(inputValue($event)); maxOpenTouched.set(true); settingsError.set(null)"
          (keydown.delete)="maxOpenTouched.set(true); settingsError.set(null)"
          (keydown.backspace)="maxOpenTouched.set(true); settingsError.set(null)"
        />
        <label for="setting-score-mid">Score mid threshold (whole number; a score at or above it is MID; blank: no bands)</label>
        <input
          id="setting-score-mid"
          data-testid="setting-score-mid"
          inputmode="numeric"
          [value]="scoreMidInput()"
          (input)="scoreMidInput.set(inputValue($event)); scoreMidTouched.set(true); settingsError.set(null)"
          (keydown.delete)="scoreMidTouched.set(true); settingsError.set(null)"
          (keydown.backspace)="scoreMidTouched.set(true); settingsError.set(null)"
        />
        <label for="setting-score-high">Score high threshold (whole number; a score at or above it is HIGH; blank: no bands)</label>
        <input
          id="setting-score-high"
          data-testid="setting-score-high"
          inputmode="numeric"
          [value]="scoreHighInput()"
          (input)="scoreHighInput.set(inputValue($event)); scoreHighTouched.set(true); settingsError.set(null)"
          (keydown.delete)="scoreHighTouched.set(true); settingsError.set(null)"
          (keydown.backspace)="scoreHighTouched.set(true); settingsError.set(null)"
        />
        <label for="setting-score-log">Score log (on, or blank: off; while on, a change of today logs each person's score)</label>
        <input
          id="setting-score-log"
          data-testid="setting-score-log"
          [value]="scoreLogInput()"
          (input)="scoreLogInput.set(inputValue($event)); scoreLogTouched.set(true); settingsError.set(null)"
          (keydown.delete)="scoreLogTouched.set(true); settingsError.set(null)"
          (keydown.backspace)="scoreLogTouched.set(true); settingsError.set(null)"
        />
        <label for="setting-default-grade">Default grade (one of the sheet's grades; a new person from the quick-add bar or an import line with a blank grade; blank: A)</label>
        <input
          id="setting-default-grade"
          data-testid="setting-default-grade"
          [value]="defaultGradeInput()"
          (input)="defaultGradeInput.set(inputValue($event)); defaultGradeTouched.set(true); settingsError.set(null)"
          (keydown.delete)="defaultGradeTouched.set(true); settingsError.set(null)"
          (keydown.backspace)="defaultGradeTouched.set(true); settingsError.set(null)"
        />
        <label for="setting-proof-kinds">Proof kinds (comma separated: receipt, photo; a claim above the proof threshold needs a proof of each; blank: none)</label>
        <input
          id="setting-proof-kinds"
          data-testid="setting-proof-kinds"
          [value]="proofKindsInput()"
          (input)="proofKindsInput.set(inputValue($event)); proofKindsTouched.set(true); settingsError.set(null)"
          (keydown.delete)="proofKindsTouched.set(true); settingsError.set(null)"
          (keydown.backspace)="proofKindsTouched.set(true); settingsError.set(null)"
        />
        <fieldset>
          <legend>Permissions (comma separated roles: clerk, steward; blank: the standing rule)</legend>
          @for (a of permActions; track a) {
            <label [for]="'setting-perm-' + a">Roles that may {{ permLabel(a) }} (blank: {{ defaultPerm(a) }})</label>
            <input
              [id]="'setting-perm-' + a"
              [attr.data-testid]="'setting-perm-' + a"
              [value]="permInputs()[a] ?? ''"
              (input)="setPerm(a, inputValue($event))"
              (keydown.delete)="touchPerm(a)"
              (keydown.backspace)="touchPerm(a)"
            />
          }
        </fieldset>
        <button type="submit" data-testid="settings-save" [disabled]="settingsBusy()">Save settings</button>
        @if (settingsError(); as err) {
          <p role="alert" data-testid="settings-error">{{ err }}</p>
        }
      </form>
      <p>Policy version (every change to the rounding mode, floor, cap, terms, late percent or clerk limit is a new one):
        <span data-testid="policy-version">{{ session.policyVersion() }}</span></p>
      <button type="button" data-testid="policy-show" (click)="showPolicy()">Show policy versions</button>
      @if (policyLines(); as lines) {
        <ul aria-label="Policy versions, oldest first: version, from-date, setting, claims on it">
          @for (l of lines; track l.version) {
            <li data-testid="policy-line">{{ l.version }} {{ l.from ?? 'start' }} {{ l.key }}={{ l.value }} {{ l.claims }}</li>
          }
        </ul>
      }
      <p>Clerk limit in force: <span data-testid="setting-clerk-limit-current">{{ session.clerkLimit() ?? '' }}</span></p>
      @for (g of grades; track g) {
        <p>Clerk limit in force for grade {{ g }} (blank: none, the sheet's applies):
          <span [attr.data-testid]="'setting-clerk-limit-' + g + '-current'">{{ gradeClerkLimit()[g] ?? '' }}</span></p>
      }
      <p>Floor in force: <span data-testid="setting-floor-current">{{ session.floor() }}</span></p>
      <p>Terms in force (days): <span data-testid="setting-terms-current">{{ session.terms() }}</span></p>
      @for (g of grades; track g) {
        <p>Terms in force for grade {{ g }} (days):
          <span [attr.data-testid]="'setting-terms-' + g + '-current'">{{ session.gradeTerms()[g] ?? session.terms() }}</span></p>
      }
      @for (g of grades; track g) {
        <p>Grace days in force for grade {{ g }} (blank: none):
          <span [attr.data-testid]="'setting-grace-' + g + '-current'">{{ session.gradeGrace()[g] ?? '' }}</span></p>
      }
      <p>Late percent in force: <span data-testid="setting-late-pct-current">{{ session.latePct() }}</span></p>
      <p>Policy date set (blank: the sheet's today): <span data-testid="setting-policy-date-current">{{ session.policyDateSet() ?? '' }}</span></p>
      <p>Cap in force (blank: none): <span data-testid="setting-cap-current">{{ session.cap() ?? '' }}</span></p>
      <p>Rounding mode in force (blank: none): <span data-testid="setting-rounding-current">{{ session.rounding() }}</span></p>
      <p>Proof threshold in force (blank: none): <span data-testid="setting-proof-threshold-current">{{ proofThreshold() ?? '' }}</span></p>
      @for (g of grades; track g) {
        <p>Proof threshold in force for grade {{ g }} (blank: none, the sheet's applies):
          <span [attr.data-testid]="'setting-proof-threshold-' + g + '-current'">{{ gradeProofThreshold()[g] ?? '' }}</span></p>
      }
      <p>Note threshold in force (blank: none): <span data-testid="setting-note-threshold-current">{{ noteThreshold() ?? '' }}</span></p>
      <p>Review threshold in force (blank: none): <span data-testid="setting-review-threshold-current">{{ reviewThreshold() ?? '' }}</span></p>
      @for (a of permActions; track a) {
        <p>Roles that may {{ permLabel(a) }} (blank: {{ defaultPerm(a) }}):
          <span [attr.data-testid]="'setting-perm-' + a + '-current'">{{ perms()[a] ?? '' }}</span></p>
      }
      <p>Pot (blank: none): <span data-testid="setting-pot-current">{{ session.pot() ?? '' }}</span></p>
      <p>Alert threshold (blank: off): <span data-testid="setting-alert-threshold-current">{{ alertThreshold() ?? '' }}</span></p>
      <p>Fiscal year start month: <span data-testid="setting-fiscal-start-month-current">{{ session.fiscalStartMonth() }}</span></p>
      <p>Parent sheet (blank: none): <span data-testid="setting-parent-current">{{ session.parent() ?? '' }}</span></p>
      <p>Grace days (blank: off): <span data-testid="setting-grace-days-current">{{ graceDays() ?? '' }}</span></p>
      <p>Escalation gap (blank: off): <span data-testid="setting-escalate-after-current">{{ escalateAfter() ?? '' }}</span></p>
      <p>Review SLA (blank: none): <span data-testid="setting-review-sla-current">{{ session.reviewSla() ?? '' }}</span></p>
      <p>Pending SLA (blank: none): <span data-testid="setting-pending-sla-current">{{ session.pendingSla() ?? '' }}</span></p>
      <p>Maximum open claims per person (blank: none): <span data-testid="setting-max-open-current">{{ maxOpen() ?? '' }}</span></p>
      <p>Score mid threshold (blank: none): <span data-testid="setting-score-mid-current">{{ session.scoreMid() ?? '' }}</span></p>
      <p>Score high threshold (blank: none): <span data-testid="setting-score-high-current">{{ session.scoreHigh() ?? '' }}</span></p>
      <p>Score log (blank: off): <span data-testid="setting-score-log-current">{{ scoreLog() ? 'on' : '' }}</span></p>
      <p>Default grade (blank: A): <span data-testid="setting-default-grade-current">{{ defaultGrade() ?? '' }}</span></p>
      <p>Proof kinds (blank: none): <span data-testid="setting-proof-kinds-current">{{ proofKinds() }}</span></p>
      <p>Period numbering from (blank: off): <span data-testid="setting-period-numbering-from-current">{{ numberingFrom() ?? '' }}</span></p>
      <p>Entry date (blank: off): <span data-testid="setting-entry-date-current">{{ entryDate() ?? '' }}</span></p>
    </section>
  `,
})
export class Settings {
  private readonly http = inject(HttpClient);
  protected readonly session = inject(Session);

  protected readonly roles = signal<RoleAssignment[]>([]);
  protected readonly roleUser = signal('');
  protected readonly roleName = signal('');
  protected readonly roleError = signal<string | null>(null);
  protected readonly roleBusy = signal(false);
  protected readonly limitInput = signal('');
  /** Whether the clerk limit was typed since the last save (only typed settings are saved). */
  protected readonly limitTouched = signal(false);
  protected readonly floorInput = signal('');
  protected readonly floorTouched = signal(false);
  protected readonly termsInput = signal('');
  protected readonly termsTouched = signal(false);
  protected readonly grades = GRADES;
  /** The grade terms typed since the last save, by grade. */
  protected readonly gradeTermsInput = signal<Record<string, string>>({});
  /** The grace days typed per grade since the last save, by grade (absent: untouched). */
  protected readonly gradeGraceInput = signal<Record<string, string>>({});
  protected readonly lateInput = signal('');
  protected readonly lateTouched = signal(false);
  protected readonly policyInput = signal('');
  protected readonly policyTouched = signal(false);
  protected readonly capInput = signal('');
  protected readonly capTouched = signal(false);
  protected readonly roundingInput = signal('');
  protected readonly roundingTouched = signal(false);
  protected readonly proofInput = signal('');
  protected readonly proofTouched = signal(false);
  /** The proof threshold in force on the sheet's today; null when blank (none). */
  protected readonly proofThreshold = computed(() => {
    const v = valueIn(this.session.dated(), 'proof-threshold', this.session.today());
    return v === null || v === '' ? null : v;
  });
  /** The proof threshold typed per grade since the last save, by grade (absent: untouched). */
  protected readonly gradeProofInput = signal<Record<string, string>>({});
  /** Each grade's own proof threshold in force on the sheet's today, by grade; absent when blank (none). */
  protected readonly gradeProofThreshold = computed(() => {
    const out: Record<string, string> = {};
    for (const g of GRADES) {
      const v = valueIn(this.session.dated(), `proof-threshold-${g}`, this.session.today());
      if (v !== null && v !== '') out[g] = v;
    }
    return out;
  });
  /** The clerk limit typed per grade since the last save, by grade (absent: untouched). */
  protected readonly gradeLimitInput = signal<Record<string, string>>({});
  /** Each grade's own clerk limit in force on the sheet's today, by grade; absent when blank (none). */
  protected readonly gradeClerkLimit = computed(() => {
    const out: Record<string, string> = {};
    for (const g of GRADES) {
      const v = valueIn(this.session.dated(), `clerk-limit-${g}`, this.session.today());
      if (v !== null && v !== '') out[g] = v;
    }
    return out;
  });
  protected readonly noteInput = signal('');
  protected readonly noteTouched = signal(false);
  /** The note threshold in force on the sheet's today; null when blank (none). */
  protected readonly noteThreshold = computed(() => {
    const v = valueIn(this.session.dated(), 'note-threshold', this.session.today());
    return v === null || v === '' ? null : v;
  });
  protected readonly reviewInput = signal('');
  protected readonly reviewTouched = signal(false);
  /** The review threshold in force on the sheet's today; null when blank (none). */
  protected readonly reviewThreshold = computed(() => {
    const v = valueIn(this.session.dated(), 'review-threshold', this.session.today());
    return v === null || v === '' ? null : v;
  });
  protected readonly potInput = signal('');
  protected readonly potTouched = signal(false);
  protected readonly alertInput = signal('');
  protected readonly alertTouched = signal(false);
  protected readonly alertThreshold = signal<string | null>(null);
  protected readonly fiscalInput = signal('');
  protected readonly fiscalTouched = signal(false);
  protected readonly parentInput = signal('');
  protected readonly parentTouched = signal(false);
  protected readonly graceInput = signal('');
  protected readonly graceTouched = signal(false);
  /** The grace days as set; null when blank (off). */
  protected readonly graceDays = signal<number | null>(null);
  protected readonly escalateInput = signal('');
  protected readonly escalateTouched = signal(false);
  /** The escalation gap as set; null when blank (off). */
  protected readonly escalateAfter = signal<number | null>(null);
  protected readonly reviewSlaInput = signal('');
  protected readonly reviewSlaTouched = signal(false);
  protected readonly pendingSlaInput = signal('');
  protected readonly pendingSlaTouched = signal(false);
  protected readonly maxOpenInput = signal('');
  protected readonly maxOpenTouched = signal(false);
  /** The maximum of OPEN or PENDING claims per person as set; null when blank (none). */
  protected readonly maxOpen = signal<number | null>(null);
  protected readonly scoreMidInput = signal('');
  protected readonly scoreMidTouched = signal(false);
  protected readonly scoreHighInput = signal('');
  protected readonly scoreHighTouched = signal(false);
  protected readonly scoreLogInput = signal('');
  protected readonly scoreLogTouched = signal(false);
  /** Whether the score log is on. */
  protected readonly scoreLog = signal(false);
  protected readonly defaultGradeInput = signal('');
  protected readonly defaultGradeTouched = signal(false);
  /** The default grade as set; null when blank (A). */
  protected readonly defaultGrade = signal<string | null>(null);
  protected readonly proofKindsInput = signal('');
  protected readonly proofKindsTouched = signal(false);
  /** The proof kinds as set, comma separated; '' when blank (none). */
  protected readonly proofKinds = signal('');
  protected readonly permActions = PERM_ACTIONS;
  protected readonly defaultPerm = defaultPerm;
  protected readonly permLabel = permLabel;
  /** The permission entries typed since the last save, by action. */
  protected readonly permInputs = signal<Record<string, string>>({});
  /** Each action's permission entry as set; '' when blank. */
  protected readonly perms = signal<Record<string, string>>({});
  protected readonly numberingInput = signal('');
  protected readonly numberingTouched = signal(false);
  /** The period numbering from-date as set; null when blank (off). */
  protected readonly numberingFrom = signal<string | null>(null);
  protected readonly entryInput = signal('');
  protected readonly entryTouched = signal(false);
  /** The entry date as set; null when blank (off). */
  protected readonly entryDate = signal<string | null>(null);
  /** The from-dates typed for the dated settings since the last save, by key (blank: the sheet's today). */
  protected readonly fromInputs = signal<Record<string, string>>({});
  protected readonly settingsError = signal<string | null>(null);
  protected readonly settingsBusy = signal(false);
  private fetches = 0;
  /** The policy versions last shown (null: not shown, or being re-read). */
  protected readonly policyLines = signal<PolicyVersionLine[] | null>(null);
  private policyFetches = 0;

  constructor() {
    // Re-read the settings whenever a sheet is (re-)loaded.
    effect(() => {
      const sheet = this.session.sheet();
      this.session.loads();
      untracked(() => {
        this.roles.set([]);
        this.session.dated.set({});
        this.session.policyVersions.set([]);
        this.session.policyDateSet.set(null);
        this.policyLines.set(null);
        this.policyFetches++;
        this.numberingFrom.set(null);
        this.entryDate.set(null);
        this.perms.set({});
        this.graceDays.set(null);
        this.escalateAfter.set(null);
        this.session.reviewSla.set(null);
        this.session.pendingSla.set(null);
        this.maxOpen.set(null);
        this.session.scoreMid.set(null);
        this.session.scoreHigh.set(null);
        this.scoreLog.set(false);
        this.defaultGrade.set(null);
        this.proofKinds.set('');
        this.session.pot.set(null);
        this.alertThreshold.set(null);
        this.session.fiscalStartMonth.set(1);
        this.session.parent.set(null);
        this.parentInput.set('');
        this.parentTouched.set(false);
        this.roleError.set(null);
        this.settingsError.set(null);
        if (sheet !== null) void this.session.track(this.fetch(sheet));
      });
    });
  }

  protected inputValue(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected setGradeTerms(grade: string, value: string): void {
    this.gradeTermsInput.update((m) => ({ ...m, [grade]: value }));
    this.settingsError.set(null);
  }

  protected setFrom(key: string, value: string): void {
    this.fromInputs.update((m) => ({ ...m, [key]: value }));
    this.settingsError.set(null);
  }

  protected setPerm(action: string, value: string): void {
    this.permInputs.update((m) => ({ ...m, [action]: value }));
    this.settingsError.set(null);
  }

  protected touchPerm(action: string): void {
    this.permInputs.update((m) => ({ ...m, [action]: m[action] ?? '' }));
    this.settingsError.set(null);
  }

  protected setGradeGrace(grade: string, value: string): void {
    this.gradeGraceInput.update((m) => ({ ...m, [grade]: value }));
    this.settingsError.set(null);
  }

  protected touchGradeGrace(grade: string): void {
    this.gradeGraceInput.update((m) => ({ ...m, [grade]: m[grade] ?? '' }));
    this.settingsError.set(null);
  }

  protected setGradeProof(grade: string, value: string): void {
    this.gradeProofInput.update((m) => ({ ...m, [grade]: value }));
    this.settingsError.set(null);
  }

  protected setGradeLimit(grade: string, value: string): void {
    this.gradeLimitInput.update((m) => ({ ...m, [grade]: value }));
    this.settingsError.set(null);
  }

  protected touchGradeLimit(grade: string): void {
    this.gradeLimitInput.update((m) => ({ ...m, [grade]: m[grade] ?? '' }));
    this.settingsError.set(null);
  }

  protected touchGradeProof(grade: string): void {
    this.gradeProofInput.update((m) => ({ ...m, [grade]: m[grade] ?? '' }));
    this.settingsError.set(null);
  }

  protected touchGradeTerms(grade: string): void {
    this.gradeTermsInput.update((m) => ({ ...m, [grade]: m[grade] ?? '' }));
    this.settingsError.set(null);
  }

  /** Re-read and show the policy versions, oldest first, each with how many claims are on it. */
  protected async showPolicy(): Promise<void> {
    const sheet = this.session.sheet();
    const n = ++this.policyFetches;
    this.policyLines.set(null);
    if (!sheet) return;
    try {
      const lines = await firstValueFrom(this.http.get<PolicyVersionLine[]>(`${this.url(sheet)}/policy-versions`));
      if (n === this.policyFetches) this.policyLines.set(lines);
    } catch {
      if (n === this.policyFetches) this.policyLines.set([]);
    }
  }

  private url(sheet: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}`;
  }

  private async fetch(sheet: string): Promise<void> {
    const n = ++this.fetches;
    try {
      const s = await firstValueFrom(this.http.get<SettingsResponse>(`${this.url(sheet)}/settings`));
      if (n === this.fetches && this.session.sheet() === sheet) this.apply(s);
    } catch {
      // stays as it is; the next load re-reads it
    }
  }

  private apply(s: SettingsResponse): void {
    this.roles.set(s.roles);
    this.session.dated.set(s.dated ?? {});
    this.session.policyVersions.set(s.policyVersions ?? []);
    this.session.policyDateSet.set(s.policyDate);
    this.numberingFrom.set(s.periodNumberingFrom);
    this.entryDate.set(s.entryDate ?? null);
    this.perms.set(s.perms ?? {});
    this.graceDays.set(s.graceDays ?? null);
    this.escalateAfter.set(s.escalateAfter ?? null);
    this.session.reviewSla.set(s.reviewSla ?? null);
    this.session.pendingSla.set(s.pendingSla ?? null);
    this.maxOpen.set(s.maxOpen ?? null);
    this.session.scoreMid.set(s.scoreMid ?? null);
    this.session.scoreHigh.set(s.scoreHigh ?? null);
    this.scoreLog.set(s.scoreLog ?? false);
    this.defaultGrade.set(s.defaultGrade ?? null);
    this.proofKinds.set(s.proofKinds ?? '');
    this.session.pot.set(s.pot ?? null);
    this.alertThreshold.set(s.alertThreshold ?? null);
    this.session.fiscalStartMonth.set(s.fiscalStartMonth ?? 1);
    this.session.parent.set(s.parent ?? null);
  }

  protected async saveRole(e: Event): Promise<void> {
    e.preventDefault();
    if (this.roleBusy()) return;
    this.roleError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.roleError.set('Load a sheet first.');
      return;
    }
    const user = this.roleUser().trim();
    const role = this.roleName().trim();
    if (user === '' || /\s/.test(user)) {
      this.roleError.set('Enter a user name (no spaces).');
      return;
    }
    if (role !== 'clerk' && role !== 'steward' && role !== 'viewer' && role !== 'restricted') {
      this.roleError.set('Choose a role: clerk, steward, viewer or restricted.');
      return;
    }
    this.roleBusy.set(true);
    try {
      const r = await firstValueFrom(
        this.http.post<RoleAssignment>(`${this.url(sheet)}/roles`, { by, user, role }),
      );
      if (this.session.sheet() === sheet) {
        this.roles.update((list) =>
          [...list.filter((x) => x.user !== r.user), r].sort((a, b) => a.user.localeCompare(b.user)),
        );
      }
      this.roleUser.set('');
      this.roleName.set('');
    } catch (err) {
      this.roleError.set(errorText(err, 'The role could not be set.'));
    } finally {
      this.roleBusy.set(false);
    }
  }

  protected async saveSetting(e: Event): Promise<void> {
    e.preventDefault();
    if (this.settingsBusy()) return;
    this.settingsError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.settingsError.set('Load a sheet first.');
      return;
    }
    // Save the settings typed since the last save; with none typed, the clerk limit as it stands.
    const changes: { key: string; value: string }[] = [];
    const floor = this.floorInput().trim();
    const terms = this.termsInput().trim();
    const latePct = this.lateInput().trim();
    const policyDate = this.policyInput().trim();
    const numberingFrom = this.numberingInput().trim();
    const cap = this.capInput().trim();
    if (
      this.limitTouched() ||
      (!this.floorTouched() && !this.termsTouched() && !this.lateTouched() && !this.policyTouched() && !this.numberingTouched() && !this.entryTouched() && !this.capTouched() && !this.roundingTouched() && !this.proofTouched() && !this.noteTouched() && !this.reviewTouched() && !this.graceTouched() && !this.escalateTouched() && !this.reviewSlaTouched() && !this.pendingSlaTouched() && !this.maxOpenTouched() && !this.scoreMidTouched() && !this.scoreHighTouched() && !this.scoreLogTouched() && !this.defaultGradeTouched() && !this.proofKindsTouched() && !this.potTouched() && !this.alertTouched() && !this.fiscalTouched() && !this.parentTouched() &&
        Object.keys(this.gradeTermsInput()).length === 0 && Object.keys(this.gradeGraceInput()).length === 0 && Object.keys(this.gradeProofInput()).length === 0 && Object.keys(this.gradeLimitInput()).length === 0 && Object.keys(this.permInputs()).length === 0)
    ) {
      const value = this.limitInput().trim();
      if (value !== '' && !AMOUNT.test(value)) {
        this.settingsError.set('Enter the clerk limit as an amount with at most two decimals, or leave it blank.');
        return;
      }
      changes.push({ key: 'clerk-limit', value });
    }
    for (const g of GRADES) {
      const raw = this.gradeLimitInput()[g];
      if (raw === undefined) continue;
      const value = raw.trim();
      if (value !== '' && !AMOUNT.test(value)) {
        this.settingsError.set('Enter the clerk limit as an amount with at most two decimals, or leave it blank.');
        return;
      }
      changes.push({ key: `clerk-limit-${g}`, value });
    }
    if (this.floorTouched()) {
      if (!AMOUNT.test(floor)) {
        this.settingsError.set('Enter the floor as an amount with at most two decimals.');
        return;
      }
      changes.push({ key: 'floor', value: floor });
    }
    if (this.termsTouched()) {
      if (!/^\d{1,4}$/.test(terms)) {
        this.settingsError.set('Enter the terms as a whole number of days.');
        return;
      }
      changes.push({ key: 'terms', value: terms });
    }
    for (const g of GRADES) {
      const raw = this.gradeTermsInput()[g];
      if (raw === undefined) continue;
      const value = raw.trim();
      if (value !== '' && !/^\d{1,4}$/.test(value)) {
        this.settingsError.set("Enter the grade's terms as a whole number of days, or leave them blank.");
        return;
      }
      changes.push({ key: `terms-${g}`, value });
    }
    for (const g of GRADES) {
      const raw = this.gradeGraceInput()[g];
      if (raw === undefined) continue;
      const value = raw.trim();
      if (value !== '' && !/^\d{1,4}$/.test(value)) {
        this.settingsError.set("Enter the grade's grace days as a whole number of days, or leave them blank.");
        return;
      }
      changes.push({ key: `grace-${g}`, value });
    }
    if (this.lateTouched()) {
      if (!AMOUNT.test(latePct)) {
        this.settingsError.set('Enter the late percent with at most two decimals.');
        return;
      }
      changes.push({ key: 'late-pct', value: latePct });
    }
    if (this.policyTouched()) {
      if (policyDate !== '' && !validDate(policyDate)) {
        this.settingsError.set('Enter the policy date as yyyy-mm-dd, or leave it blank.');
        return;
      }
      changes.push({ key: 'policy-date', value: policyDate });
    }
    if (this.numberingTouched()) {
      if (numberingFrom !== '' && !validDate(numberingFrom)) {
        this.settingsError.set('Enter the period numbering from-date as yyyy-mm-dd, or leave it blank.');
        return;
      }
      changes.push({ key: 'period-numbering-from', value: numberingFrom });
    }
    if (this.entryTouched()) {
      const entryDate = this.entryInput().trim();
      if (entryDate !== '' && !validDate(entryDate)) {
        this.settingsError.set('Enter the entry date as yyyy-mm-dd, or leave it blank.');
        return;
      }
      changes.push({ key: 'entry-date', value: entryDate });
    }
    if (this.capTouched()) {
      if (cap !== '' && !AMOUNT.test(cap)) {
        this.settingsError.set('Enter the cap as an amount with at most two decimals, or leave it blank.');
        return;
      }
      changes.push({ key: 'cap', value: cap });
    }
    if (this.proofTouched()) {
      const proof = this.proofInput().trim();
      if (proof !== '' && !AMOUNT.test(proof)) {
        this.settingsError.set('Enter the proof threshold as an amount with at most two decimals, or leave it blank.');
        return;
      }
      changes.push({ key: 'proof-threshold', value: proof });
    }
    for (const g of GRADES) {
      const raw = this.gradeProofInput()[g];
      if (raw === undefined) continue;
      const value = raw.trim();
      if (value !== '' && !AMOUNT.test(value)) {
        this.settingsError.set('Enter the proof threshold as an amount with at most two decimals, or leave it blank.');
        return;
      }
      changes.push({ key: `proof-threshold-${g}`, value });
    }
    if (this.roundingTouched()) {
      const rounding = this.roundingInput().trim();
      if (rounding !== '' && rounding !== 'half-up' && rounding !== 'half-even') {
        this.settingsError.set('Enter the rounding mode as half-up or half-even, or leave it blank.');
        return;
      }
      changes.push({ key: 'rounding', value: rounding });
    }
    if (this.noteTouched()) {
      const note = this.noteInput().trim();
      if (note !== '' && !AMOUNT.test(note)) {
        this.settingsError.set('Enter the note threshold as an amount with at most two decimals, or leave it blank.');
        return;
      }
      changes.push({ key: 'note-threshold', value: note });
    }
    if (this.reviewTouched()) {
      const review = this.reviewInput().trim();
      if (review !== '' && !AMOUNT.test(review)) {
        this.settingsError.set('Enter the review threshold as an amount with at most two decimals, or leave it blank.');
        return;
      }
      changes.push({ key: 'review-threshold', value: review });
    }
    if (this.potTouched()) {
      const pot = this.potInput().trim();
      if (pot !== '' && !AMOUNT.test(pot)) {
        this.settingsError.set('Enter the pot as an amount with at most two decimals, or leave it blank.');
        return;
      }
      changes.push({ key: 'pot', value: pot });
    }
    if (this.alertTouched()) {
      const alert = this.alertInput().trim();
      if (alert !== '' && !AMOUNT.test(alert)) {
        this.settingsError.set('Enter the alert threshold as an amount with at most two decimals, or leave it blank.');
        return;
      }
      changes.push({ key: 'alert-threshold', value: alert });
    }
    if (this.fiscalTouched()) {
      const month = this.fiscalInput().trim();
      if (!/^\d{1,2}$/.test(month) || Number(month) < 1 || Number(month) > 12) {
        this.settingsError.set('Enter the fiscal year start month as a whole number from 1 to 12.');
        return;
      }
      changes.push({ key: 'fiscal-start-month', value: month });
    }
    if (this.parentTouched()) {
      const parent = this.parentInput().trim();
      if (parent !== '' && parent === sheet) {
        this.settingsError.set('A sheet cannot be its own parent.');
        return;
      }
      changes.push({ key: 'parent', value: parent });
    }
    if (this.graceTouched()) {
      const grace = this.graceInput().trim();
      if (grace !== '' && !/^\d{1,4}$/.test(grace)) {
        this.settingsError.set('Enter the grace days as a whole number of days, or leave them blank.');
        return;
      }
      changes.push({ key: 'grace-days', value: grace });
    }
    if (this.escalateTouched()) {
      const gap = this.escalateInput().trim();
      if (gap !== '' && !/^\d{1,4}$/.test(gap)) {
        this.settingsError.set('Enter the escalation gap as a whole number of days, or leave it blank.');
        return;
      }
      changes.push({ key: 'escalate-after', value: gap });
    }
    if (this.reviewSlaTouched()) {
      const sla = this.reviewSlaInput().trim();
      if (sla !== '' && !/^\d{1,4}$/.test(sla)) {
        this.settingsError.set('Enter the review SLA as a whole number of days, or leave it blank.');
        return;
      }
      changes.push({ key: 'review-sla', value: sla });
    }
    if (this.pendingSlaTouched()) {
      const sla = this.pendingSlaInput().trim();
      if (sla !== '' && !/^\d{1,4}$/.test(sla)) {
        this.settingsError.set('Enter the pending SLA as a whole number of days, or leave it blank.');
        return;
      }
      changes.push({ key: 'pending-sla', value: sla });
    }
    if (this.maxOpenTouched()) {
      const max = this.maxOpenInput().trim();
      if (max !== '' && !/^\d{1,4}$/.test(max)) {
        this.settingsError.set('Enter the maximum of open claims as a whole number, or leave it blank.');
        return;
      }
      changes.push({ key: 'max-open', value: max });
    }
    if (this.scoreMidTouched()) {
      const mid = this.scoreMidInput().trim();
      if (mid !== '' && !/^-?\d{1,9}$/.test(mid)) {
        this.settingsError.set('Enter the score mid threshold as a whole number, or leave it blank.');
        return;
      }
      changes.push({ key: 'score-mid', value: mid });
    }
    if (this.scoreHighTouched()) {
      const high = this.scoreHighInput().trim();
      if (high !== '' && !/^-?\d{1,9}$/.test(high)) {
        this.settingsError.set('Enter the score high threshold as a whole number, or leave it blank.');
        return;
      }
      changes.push({ key: 'score-high', value: high });
    }
    if (this.scoreLogTouched()) {
      const log = this.scoreLogInput().trim();
      if (log !== '' && log !== 'on') {
        this.settingsError.set('Enter the score log as on, or leave it blank.');
        return;
      }
      changes.push({ key: 'score-log', value: log });
    }
    if (this.defaultGradeTouched()) {
      const grade = this.defaultGradeInput().trim();
      if (grade !== '' && !this.session.grades().includes(grade)) {
        this.settingsError.set(`Choose the default grade: one of ${this.session.grades().join(', ')}, or leave it blank for A.`);
        return;
      }
      changes.push({ key: 'default-grade', value: grade });
    }
    if (this.proofKindsTouched()) {
      const kinds = this.proofKindsInput().trim();
      if (kinds !== '' && !kinds.split(',').every((k) => k.trim() === 'receipt' || k.trim() === 'photo')) {
        this.settingsError.set('Enter the proof kinds as a comma separated list of receipt and photo, or leave it blank.');
        return;
      }
      changes.push({ key: 'proof-kinds', value: kinds });
    }
    for (const a of PERM_ACTIONS) {
      const raw = this.permInputs()[a];
      if (raw === undefined) continue;
      const value = raw.trim();
      if (value !== '' && !value.split(',').every((r) => r.trim() === 'clerk' || r.trim() === 'steward')) {
        this.settingsError.set(`Enter the roles allowed to ${a} as a comma separated list of clerk and steward, or leave it blank.`);
        return;
      }
      changes.push({ key: `perm-${a}`, value });
    }
    for (const { key } of changes) {
      const from = (this.fromInputs()[key] ?? '').trim();
      if (DATED.has(key) && from !== '' && !validDate(from)) {
        this.settingsError.set("Enter the from-date as yyyy-mm-dd, or leave it blank for the sheet's today.");
        return;
      }
    }
    this.settingsBusy.set(true);
    try {
      for (const { key, value } of changes) {
        const from = DATED.has(key) ? (this.fromInputs()[key] ?? '').trim() : '';
        const s = await firstValueFrom(
          this.http.post<SettingsResponse>(`${this.url(sheet)}/settings`, { by, key, value, from }),
        );
        this.fromInputs.update((m) => {
          const { [key]: _, ...rest } = m;
          return rest;
        });
        if (this.session.sheet() === sheet) this.apply(s);
        if (key === 'clerk-limit') {
          this.limitInput.set('');
          this.limitTouched.set(false);
        } else if (key === 'floor') {
          this.floorInput.set('');
          this.floorTouched.set(false);
        } else if (key === 'policy-date') {
          this.policyInput.set('');
          this.policyTouched.set(false);
        } else if (key === 'period-numbering-from') {
          this.numberingInput.set('');
          this.numberingTouched.set(false);
        } else if (key === 'entry-date') {
          this.entryInput.set('');
          this.entryTouched.set(false);
        } else if (key === 'cap') {
          this.capInput.set('');
          this.capTouched.set(false);
        } else if (key === 'rounding') {
          this.roundingInput.set('');
          this.roundingTouched.set(false);
        } else if (key === 'proof-threshold') {
          this.proofInput.set('');
          this.proofTouched.set(false);
        } else if (key === 'note-threshold') {
          this.noteInput.set('');
          this.noteTouched.set(false);
        } else if (key === 'review-threshold') {
          this.reviewInput.set('');
          this.reviewTouched.set(false);
        } else if (key === 'pot') {
          this.potInput.set('');
          this.potTouched.set(false);
        } else if (key === 'alert-threshold') {
          this.alertInput.set('');
          this.alertTouched.set(false);
        } else if (key === 'fiscal-start-month') {
          this.fiscalInput.set('');
          this.fiscalTouched.set(false);
        } else if (key === 'parent') {
          this.parentInput.set('');
          this.parentTouched.set(false);
        } else if (key === 'grace-days') {
          this.graceInput.set('');
          this.graceTouched.set(false);
        } else if (key === 'escalate-after') {
          this.escalateInput.set('');
          this.escalateTouched.set(false);
        } else if (key === 'review-sla') {
          this.reviewSlaInput.set('');
          this.reviewSlaTouched.set(false);
        } else if (key === 'pending-sla') {
          this.pendingSlaInput.set('');
          this.pendingSlaTouched.set(false);
        } else if (key === 'max-open') {
          this.maxOpenInput.set('');
          this.maxOpenTouched.set(false);
        } else if (key === 'score-mid') {
          this.scoreMidInput.set('');
          this.scoreMidTouched.set(false);
        } else if (key === 'score-high') {
          this.scoreHighInput.set('');
          this.scoreHighTouched.set(false);
        } else if (key === 'score-log') {
          this.scoreLogInput.set('');
          this.scoreLogTouched.set(false);
        } else if (key === 'default-grade') {
          this.defaultGradeInput.set('');
          this.defaultGradeTouched.set(false);
        } else if (key === 'proof-kinds') {
          this.proofKindsInput.set('');
          this.proofKindsTouched.set(false);
        } else if (key === 'late-pct') {
          this.lateInput.set('');
          this.lateTouched.set(false);
        } else if (key.startsWith('perm-')) {
          const a = key.slice('perm-'.length);
          this.permInputs.update((m) => {
            const { [a]: _, ...rest } = m;
            return rest;
          });
        } else if (key.startsWith('clerk-limit-')) {
          const g = key.slice('clerk-limit-'.length);
          this.gradeLimitInput.update((m) => {
            const { [g]: _, ...rest } = m;
            return rest;
          });
        } else if (key.startsWith('proof-threshold-')) {
          const g = key.slice('proof-threshold-'.length);
          this.gradeProofInput.update((m) => {
            const { [g]: _, ...rest } = m;
            return rest;
          });
        } else if (key.startsWith('grace-')) {
          const g = key.slice('grace-'.length);
          this.gradeGraceInput.update((m) => {
            const { [g]: _, ...rest } = m;
            return rest;
          });
        } else if (key.startsWith('terms-')) {
          const g = key.slice('terms-'.length);
          this.gradeTermsInput.update((m) => {
            const { [g]: _, ...rest } = m;
            return rest;
          });
        } else {
          this.termsInput.set('');
          this.termsTouched.set(false);
        }
      }
    } catch (err) {
      this.settingsError.set(errorText(err, 'The settings could not be saved.'));
    } finally {
      this.settingsBusy.set(false);
    }
  }
}
