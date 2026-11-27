import { Component, effect, inject, input, linkedSignal, signal, untracked } from '@angular/core';
import { FigurePipe } from '../../core/figure.pipe';
import { Role, Session } from '../../core/session';


/** The actions of the permission matrix; each lists the roles that may take it (blank = the standing rule). */
const PERM_ACTIONS = ['open', 'settle', 'void', 'reassign', 'close', 'reopen', 'today'] as const;

/** The standing rule for an action whose matrix entry is blank. */
const STANDING: Record<string, string> = {
  open: 'clerk and steward',
  settle: 'clerk and steward',
  void: 'clerk and steward',
  close: 'clerk and steward',
  reassign: 'steward',
  reopen: 'steward',
  today: 'anyone but a viewer',
};

// The sheet's settings: the role of each user name (clerk by default, or steward), the clerk limit and the
// floor and the terms (days from a claim's date to its due-by, set for the sheet and optionally per grade) and the late percent and the period numbering from-date and the cap and the proof threshold and the note threshold and the grace days and the entry date (not dated; the default date of a new claim), and each grade's grace days (dated; days past a claim's due-by before it is overdue). The fields start at the values in force; saving changes only the settings whose field was entered (focused), edited or
// differs from the value in force. The clerk limit, floor, terms (the sheet's and each grade's), late percent and
// cap are dated: each has a from-date field (blank = the sheet's today) and shows the value in force on the
// sheet's today. The permission matrix (the roles, comma separated, that may open, settle, void, reassign, close,
// reopen or change the today; blank = the standing rule) is not dated and shows each entry as set.
@Component({
  imports: [FigurePipe],
  selector: 'app-settings',
  template: `
    <section aria-labelledby="settings-heading">
      <h2 id="settings-heading">Settings</h2>

      <form aria-label="Set role" (submit)="saveRole($event)">
        <label for="role-form-user">User name</label>
        <input
          id="role-form-user"
          data-testid="role-form-user"
          [value]="roleUser()"
          (input)="roleUser.set(value($event)); roleError.set(null)"
        />
        <label for="role-form-role">Role (clerk, steward, viewer or restricted)</label>
        <input
          id="role-form-role"
          data-testid="role-form-role"
          list="role-options"
          [value]="roleName()"
          (input)="roleName.set(value($event)); roleError.set(null)"
        />
        <datalist id="role-options">
          <option value="clerk"></option>
          <option value="steward"></option>
          <option value="viewer"></option>
          <option value="restricted"></option>
        </datalist>
        <button type="submit" data-testid="role-form-submit" [disabled]="savingRole()">Set role</button>
        @if (roleError(); as err) {
          <p role="alert" data-testid="role-form-error">{{ err | figure }}</p>
        }
      </form>

      <table>
        <caption>Roles (any other name is a clerk)</caption>
        <thead>
          <tr>
            <th scope="col">User</th>
            <th scope="col">Role</th>
          </tr>
        </thead>
        <tbody>
          @for (r of roles(); track r.user) {
            <tr [attr.data-testid]="'role-row-' + r.user">
              <th scope="row" data-testid="role-user">{{ r.user | figure }}</th>
              <td data-testid="role-value">{{ r.role | figure }}</td>
            </tr>
          } @empty {
            <tr><td colspan="2">No roles set.</td></tr>
          }
        </tbody>
      </table>

      <form aria-label="Sheet settings" (submit)="saveSettings($event)">
        <label for="setting-clerk-limit">Clerk limit (blank = no limit)</label>
        <input
          id="setting-clerk-limit"
          data-testid="setting-clerk-limit"
          inputmode="decimal"
          [value]="limit()"
          (input)="limit.set(value($event)); limitEdited.set(true); settingsError.set(null)"
          (focus)="limitEdited.set(true)"
        />
        <label for="setting-clerk-limit-from">Clerk limit from (yyyy-mm-dd; blank = the sheet's today)</label>
        <input
          id="setting-clerk-limit-from"
          data-testid="setting-clerk-limit-from"
          [value]="fromText()['clerk-limit'] ?? ''"
          (input)="setFrom('clerk-limit', value($event))"
        />
        <label for="setting-floor">Floor (a claim's live due is at least it)</label>
        <input
          id="setting-floor"
          data-testid="setting-floor"
          inputmode="decimal"
          [value]="floorText()"
          (input)="floorText.set(value($event)); floorEdited.set(true); settingsError.set(null)"
          (focus)="floorEdited.set(true)"
        />
        <label for="setting-floor-from">Floor from (yyyy-mm-dd; blank = the sheet's today)</label>
        <input
          id="setting-floor-from"
          data-testid="setting-floor-from"
          [value]="fromText()['floor'] ?? ''"
          (input)="setFrom('floor', value($event))"
        />
        <label for="setting-terms">Terms (business days from a claim's date to its due-by)</label>
        <input
          id="setting-terms"
          data-testid="setting-terms"
          inputmode="numeric"
          [value]="termsText()"
          (input)="termsText.set(value($event)); termsEdited.set(true); settingsError.set(null)"
          (focus)="termsEdited.set(true)"
        />
        <label for="setting-terms-from">Terms from (yyyy-mm-dd; blank = the sheet's today)</label>
        <input
          id="setting-terms-from"
          data-testid="setting-terms-from"
          [value]="fromText()['terms'] ?? ''"
          (input)="setFrom('terms', value($event))"
        />
        @for (g of grades(); track g) {
          <label [for]="'setting-terms-' + g">Terms for grade {{ g }} (days; blank = the sheet's terms)</label>
          <input
            [id]="'setting-terms-' + g"
            [attr.data-testid]="'setting-terms-' + g"
            inputmode="numeric"
            [value]="gradeTermsText()[g]"
            (input)="setGradeTermsText(g, value($event)); settingsError.set(null)"
            (focus)="markGradeTermsEdited(g)"
          />
          <label [for]="'setting-terms-' + g + '-from'">Terms for grade {{ g }} from (yyyy-mm-dd; blank = the sheet's today)</label>
          <input
            [id]="'setting-terms-' + g + '-from'"
            [attr.data-testid]="'setting-terms-' + g + '-from'"
            [value]="fromText()['terms-' + g] ?? ''"
            (input)="setFrom('terms-' + g, value($event))"
          />
        }
        @for (g of grades(); track g) {
          <label [for]="'setting-grace-' + g">Grace for grade {{ g }} (days past the due-by before a claim is overdue; blank = none)</label>
          <input
            [id]="'setting-grace-' + g"
            [attr.data-testid]="'setting-grace-' + g"
            inputmode="numeric"
            [value]="gradeGraceText()[g]"
            (input)="setGradeGraceText(g, value($event)); settingsError.set(null)"
            (focus)="markGradeGraceEdited(g)"
          />
          <label [for]="'setting-grace-' + g + '-from'">Grace for grade {{ g }} from (yyyy-mm-dd; blank = the sheet's today)</label>
          <input
            [id]="'setting-grace-' + g + '-from'"
            [attr.data-testid]="'setting-grace-' + g + '-from'"
            [value]="fromText()['grace-' + g] ?? ''"
            (input)="setFrom('grace-' + g, value($event))"
          />
        }
        <label for="setting-late-pct">Late percent (an overdue claim's due gains it per full 30 days)</label>
        <input
          id="setting-late-pct"
          data-testid="setting-late-pct"
          inputmode="decimal"
          [value]="latePctText()"
          (input)="latePctText.set(value($event)); latePctEdited.set(true); settingsError.set(null)"
          (focus)="latePctEdited.set(true)"
        />
        <label for="setting-late-pct-from">Late percent from (yyyy-mm-dd; blank = the sheet's today)</label>
        <input
          id="setting-late-pct-from"
          data-testid="setting-late-pct-from"
          [value]="fromText()['late-pct'] ?? ''"
          (input)="setFrom('late-pct', value($event))"
        />
        <label for="setting-policy-date">Policy date (yyyy-mm-dd; blank = the sheet's today)</label>
        <input
          id="setting-policy-date"
          data-testid="setting-policy-date"
          [value]="policyDateText()"
          (input)="policyDateText.set(value($event)); policyDateEdited.set(true); settingsError.set(null)"
          (focus)="policyDateEdited.set(true)"
        />
        <label for="setting-period-numbering-from">Period numbering from (yyyy-mm-dd; blank = off)</label>
        <input
          id="setting-period-numbering-from"
          data-testid="setting-period-numbering-from"
          [value]="numberingText()"
          (input)="numberingText.set(value($event)); numberingEdited.set(true); settingsError.set(null)"
          (focus)="numberingEdited.set(true)"
        />
        <label for="setting-cap">Cap (a person's due-total is at most it; blank = no cap)</label>
        <input
          id="setting-cap"
          data-testid="setting-cap"
          inputmode="decimal"
          [value]="capText()"
          (input)="capText.set(value($event)); capEdited.set(true); settingsError.set(null)"
          (focus)="capEdited.set(true)"
        />
        <label for="setting-cap-from">Cap from (yyyy-mm-dd; blank = the sheet's today)</label>
        <input
          id="setting-cap-from"
          data-testid="setting-cap-from"
          [value]="fromText()['cap'] ?? ''"
          (input)="setFrom('cap', value($event))"
        />
        @for (g of grades(); track g) {
          <label [for]="'setting-clerk-limit-' + g">Clerk limit for grade {{ g }} (blank = none, the grade uses the sheet's)</label>
          <input
            [id]="'setting-clerk-limit-' + g"
            [attr.data-testid]="'setting-clerk-limit-' + g"
            inputmode="decimal"
            [value]="gradeLimitText()[g]"
            (input)="setGradeLimitText(g, value($event)); settingsError.set(null)"
            (focus)="markGradeLimitEdited(g)"
          />
          <label [for]="'setting-clerk-limit-' + g + '-from'">Clerk limit for grade {{ g }} from (yyyy-mm-dd; blank = the sheet's today)</label>
          <input
            [id]="'setting-clerk-limit-' + g + '-from'"
            [attr.data-testid]="'setting-clerk-limit-' + g + '-from'"
            [value]="fromText()['clerk-limit-' + g] ?? ''"
            (input)="setFrom('clerk-limit-' + g, value($event))"
          />
        }
        <label for="setting-proof-threshold">Proof threshold (a claim due above it needs a proof to be settled; blank = none)</label>
        <input
          id="setting-proof-threshold"
          data-testid="setting-proof-threshold"
          inputmode="decimal"
          [value]="proofText()"
          (input)="proofText.set(value($event)); proofEdited.set(true); settingsError.set(null)"
          (focus)="proofEdited.set(true)"
        />
        <label for="setting-proof-threshold-from">Proof threshold from (yyyy-mm-dd; blank = the sheet's today)</label>
        <input
          id="setting-proof-threshold-from"
          data-testid="setting-proof-threshold-from"
          [value]="fromText()['proof-threshold'] ?? ''"
          (input)="setFrom('proof-threshold', value($event))"
        />
        @for (g of grades(); track g) {
          <label [for]="'setting-proof-threshold-' + g">Proof threshold for grade {{ g }} (blank = none, the grade uses the sheet's)</label>
          <input
            [id]="'setting-proof-threshold-' + g"
            [attr.data-testid]="'setting-proof-threshold-' + g"
            inputmode="decimal"
            [value]="gradeProofText()[g]"
            (input)="setGradeProofText(g, value($event)); settingsError.set(null)"
            (focus)="markGradeProofEdited(g)"
          />
          <label [for]="'setting-proof-threshold-' + g + '-from'">Proof threshold for grade {{ g }} from (yyyy-mm-dd; blank = the sheet's today)</label>
          <input
            [id]="'setting-proof-threshold-' + g + '-from'"
            [attr.data-testid]="'setting-proof-threshold-' + g + '-from'"
            [value]="fromText()['proof-threshold-' + g] ?? ''"
            (input)="setFrom('proof-threshold-' + g, value($event))"
          />
        }
        <label for="setting-rounding">Rounding mode (half-up or half-even; blank = none, the policy date decides)</label>
        <input
          id="setting-rounding"
          data-testid="setting-rounding"
          [value]="roundingText()"
          (input)="roundingText.set(value($event)); roundingEdited.set(true); settingsError.set(null)"
          (focus)="roundingEdited.set(true)"
        />
        <label for="setting-rounding-from">Rounding mode from (yyyy-mm-dd; blank = the sheet's today)</label>
        <input
          id="setting-rounding-from"
          data-testid="setting-rounding-from"
          [value]="fromText()['rounding'] ?? ''"
          (input)="setFrom('rounding', value($event))"
        />
        <label for="setting-note-threshold">Note threshold (a claim due above it needs a note to be opened; blank = none)</label>
        <input
          id="setting-note-threshold"
          data-testid="setting-note-threshold"
          inputmode="decimal"
          [value]="noteText()"
          (input)="noteText.set(value($event)); noteEdited.set(true); settingsError.set(null)"
          (focus)="noteEdited.set(true)"
        />
        <label for="setting-note-threshold-from">Note threshold from (yyyy-mm-dd; blank = the sheet's today)</label>
        <input
          id="setting-note-threshold-from"
          data-testid="setting-note-threshold-from"
          [value]="fromText()['note-threshold'] ?? ''"
          (input)="setFrom('note-threshold', value($event))"
        />
        <label for="setting-review-threshold">Review threshold (a claim due above it goes to review when opened; blank = none)</label>
        <input
          id="setting-review-threshold"
          data-testid="setting-review-threshold"
          inputmode="decimal"
          [value]="reviewText()"
          (input)="reviewText.set(value($event)); reviewEdited.set(true); settingsError.set(null)"
          (focus)="reviewEdited.set(true)"
        />
        <label for="setting-review-threshold-from">Review threshold from (yyyy-mm-dd; blank = the sheet's today)</label>
        <input
          id="setting-review-threshold-from"
          data-testid="setting-review-threshold-from"
          [value]="fromText()['review-threshold'] ?? ''"
          (input)="setFrom('review-threshold', value($event))"
        />
        <label for="setting-grace-days">Grace days (open periods this many days past their to-date close when today changes; blank = off)</label>
        <input
          id="setting-grace-days"
          data-testid="setting-grace-days"
          inputmode="numeric"
          [value]="graceText()"
          (input)="graceText.set(value($event)); graceEdited.set(true); settingsError.set(null)"
          (focus)="graceEdited.set(true)"
        />
        <label for="setting-escalate-after">Escalation gap (days; reminding a claim at least this many days after its previous reminder escalates it, once; blank = off)</label>
        <input
          id="setting-escalate-after"
          data-testid="setting-escalate-after"
          inputmode="numeric"
          [value]="escalateText()"
          (input)="escalateText.set(value($event)); escalateEdited.set(true); settingsError.set(null)"
          (focus)="escalateEdited.set(true)"
        />
        <label for="setting-score-mid">Mid score threshold (whole number; a score at or above it is MID; blank = no bands)</label>
        <input
          id="setting-score-mid"
          data-testid="setting-score-mid"
          inputmode="numeric"
          [value]="scoreMidText()"
          (input)="scoreMidText.set(value($event)); scoreMidEdited.set(true); settingsError.set(null)"
          (focus)="scoreMidEdited.set(true)"
        />
        <label for="setting-score-high">High score threshold (whole number; a score at or above it is HIGH; blank = no bands)</label>
        <input
          id="setting-score-high"
          data-testid="setting-score-high"
          inputmode="numeric"
          [value]="scoreHighText()"
          (input)="scoreHighText.set(value($event)); scoreHighEdited.set(true); settingsError.set(null)"
          (focus)="scoreHighEdited.set(true)"
        />
        <label for="setting-score-log">Score log (on or blank; while on, changing the today logs each person's score)</label>
        <input
          id="setting-score-log"
          data-testid="setting-score-log"
          [value]="scoreLogText()"
          (input)="scoreLogText.set(value($event)); scoreLogEdited.set(true); settingsError.set(null)"
          (focus)="scoreLogEdited.set(true)"
        />
        <label for="setting-review-sla">Review SLA (days; a claim in review longer than this after its review day is late; blank = none)</label>
        <input
          id="setting-review-sla"
          data-testid="setting-review-sla"
          inputmode="numeric"
          [value]="slaText()"
          (input)="slaText.set(value($event)); slaEdited.set(true); settingsError.set(null)"
          (focus)="slaEdited.set(true)"
        />
        <label for="setting-pending-sla">Pending SLA (days; a claim pending longer than this after the day it went to pending is late; blank = none)</label>
        <input
          id="setting-pending-sla"
          data-testid="setting-pending-sla"
          inputmode="numeric"
          [value]="pendingSlaText()"
          (input)="pendingSlaText.set(value($event)); pendingSlaEdited.set(true); settingsError.set(null)"
          (focus)="pendingSlaEdited.set(true)"
        />
        <label for="setting-max-open">Max open claims (per person; opening a claim is refused while they already have this many open or pending; blank = none)</label>
        <input
          id="setting-max-open"
          data-testid="setting-max-open"
          inputmode="numeric"
          [value]="maxOpenText()"
          (input)="maxOpenText.set(value($event)); maxOpenEdited.set(true); settingsError.set(null)"
          (focus)="maxOpenEdited.set(true)"
        />
        <label for="setting-entry-date">Entry date (yyyy-mm-dd; the default date of a new claim; blank = off, the sheet's today)</label>
        <input
          id="setting-entry-date"
          data-testid="setting-entry-date"
          [value]="entryText()"
          (input)="entryText.set(value($event)); entryEdited.set(true); settingsError.set(null)"
          (focus)="entryEdited.set(true)"
        />
        <label for="setting-pot">Pot (the pot of each pool that is a member of none; blank = none)</label>
        <input
          id="setting-pot"
          data-testid="setting-pot"
          inputmode="decimal"
          [value]="potText()"
          (input)="potText.set(value($event)); potEdited.set(true); settingsError.set(null)"
          (focus)="potEdited.set(true)"
        />
        <label for="setting-alert-threshold">Alert threshold (a person's due-total above it is alerted; blank = off)</label>
        <input
          id="setting-alert-threshold"
          data-testid="setting-alert-threshold"
          inputmode="decimal"
          [value]="alertText()"
          (input)="alertText.set(value($event)); alertEdited.set(true); settingsError.set(null)"
          (focus)="alertEdited.set(true)"
        />
        <label for="setting-fiscal-start-month">Fiscal year start month (1 to 12)</label>
        <input
          id="setting-fiscal-start-month"
          data-testid="setting-fiscal-start-month"
          inputmode="numeric"
          [value]="fiscalText()"
          (input)="fiscalText.set(value($event)); fiscalEdited.set(true); settingsError.set(null)"
          (focus)="fiscalEdited.set(true)"
        />
        <label for="setting-proof-kinds">Proof kinds (comma separated: receipt, photo; a claim above the proof threshold needs a proof of each; blank = none)</label>
        <input
          id="setting-proof-kinds"
          data-testid="setting-proof-kinds"
          [value]="proofKindsText()"
          (input)="proofKindsText.set(value($event)); proofKindsEdited.set(true); settingsError.set(null)"
          (focus)="proofKindsEdited.set(true)"
        />
        <label for="setting-default-grade">Default grade (A, B or C; a quick-added person and an imported line with no grade get it; blank = A)</label>
        <input
          id="setting-default-grade"
          data-testid="setting-default-grade"
          [value]="defaultGradeText()"
          (input)="defaultGradeText.set(value($event)); defaultGradeEdited.set(true); settingsError.set(null)"
          (focus)="defaultGradeEdited.set(true)"
        />
        <label for="setting-parent">Parent sheet (its rates stand in for a grade with no rate here; blank = none)</label>
        <input
          id="setting-parent"
          data-testid="setting-parent"
          [value]="parentText()"
          (input)="parentText.set(value($event)); parentEdited.set(true); settingsError.set(null)"
          (focus)="parentEdited.set(true)"
        />
        @for (a of permActions; track a) {
          <label [for]="'setting-perm-' + a">Roles that may {{ a === 'today' ? "change the sheet's today" : a }} (comma separated; blank = {{ standing[a] }})</label>
          <input
            [id]="'setting-perm-' + a"
            [attr.data-testid]="'setting-perm-' + a"
            [value]="permText()[a] ?? ''"
            (input)="setPermText(a, value($event))"
            (focus)="markPermEdited(a)"
          />
        }
        <button type="submit" data-testid="settings-save" [disabled]="savingSettings()">Save settings</button>
        @if (settingsError(); as err) {
          <p role="alert" data-testid="settings-error">{{ err | figure }}</p>
        }
      </form>
      <p>
        Policy version:
        <span data-testid="policy-version">{{ policyVersion() }}</span>
      </p>
      <p>
        Clerk limit in force:
        <span data-testid="setting-clerk-limit-current">{{ (clerkLimit() ?? '') | figure }}</span>
        @if (clerkLimit() === null) {
          <span>(no limit)</span>
        }
      </p>
      @for (g of grades(); track g) {
        <p>
          Clerk limit in force for grade {{ g }}:
          <span [attr.data-testid]="'setting-clerk-limit-' + g + '-current'">{{ (gradeClerkLimit()[g] ?? '') | figure }}</span>
          @if (gradeClerkLimit()[g] === undefined) {
            <span>(the sheet's)</span>
          }
        </p>
      }
      <p>
        Floor in force:
        <span data-testid="setting-floor-current">{{ floor() | figure }}</span>
      </p>
      <p>
        Terms in force:
        <span data-testid="setting-terms-current">{{ terms() | figure }}</span> days
      </p>
      @for (g of grades(); track g) {
        <p>
          Terms in force for grade {{ g }}:
          <span [attr.data-testid]="'setting-terms-' + g + '-current'">{{ (gradeTerms()[g] ?? terms()) | figure }}</span> days
          @if (gradeTerms()[g] === undefined) {
            <span>(the sheet's terms)</span>
          }
        </p>
      }
      @for (g of grades(); track g) {
        <p>
          Grace in force for grade {{ g }}:
          <span [attr.data-testid]="'setting-grace-' + g + '-current'">{{ (gradeGrace()[g] ?? '') | figure }}</span>
          @if (gradeGrace()[g] === undefined) {
            <span>(none)</span>
          } @else {
            days
          }
        </p>
      }
      <p>
        Late percent in force:
        <span data-testid="setting-late-pct-current">{{ latePct() | figure }}</span>%
      </p>
      <p>
        Policy date in force:
        <span data-testid="setting-policy-date-current">{{ (policyDate() ?? '') | figure }}</span>
        @if (policyDate() === null) {
          <span>(the sheet's today)</span>
        }
        — a claim dated before it rounds half up, one on or after it half to even.
      </p>
      <p>
        Period numbering from:
        <span data-testid="setting-period-numbering-from-current">{{ (periodNumberingFrom() ?? '') | figure }}</span>
        @if (periodNumberingFrom() === null) {
          <span>(off: claims take sheet-wide numbers, restarting each fiscal year)</span>
        }
      </p>
      <p>
        Cap in force:
        <span data-testid="setting-cap-current">{{ (cap() ?? '') | figure }}</span>
        @if (cap() === null) {
          <span>(no cap)</span>
        }
      </p>
      <p>
        Proof threshold in force:
        <span data-testid="setting-proof-threshold-current">{{ (proofThreshold() ?? '') | figure }}</span>
        @if (proofThreshold() === null) {
          <span>(none)</span>
        }
      </p>
      @for (g of grades(); track g) {
        <p>
          Proof threshold in force for grade {{ g }}:
          <span [attr.data-testid]="'setting-proof-threshold-' + g + '-current'">{{ (gradeProofThreshold()[g] ?? '') | figure }}</span>
          @if (gradeProofThreshold()[g] === undefined) {
            <span>(the sheet's)</span>
          }
        </p>
      }
      <p>
        Rounding mode in force:
        <span data-testid="setting-rounding-current">{{ (rounding() ?? '') | figure }}</span>
        @if (rounding() === null) {
          <span>(none: the policy date decides)</span>
        }
      </p>
      <p>
        Note threshold in force:
        <span data-testid="setting-note-threshold-current">{{ (noteThreshold() ?? '') | figure }}</span>
        @if (noteThreshold() === null) {
          <span>(none)</span>
        }
      </p>
      <p>
        Review threshold in force:
        <span data-testid="setting-review-threshold-current">{{ (reviewThreshold() ?? '') | figure }}</span>
        @if (reviewThreshold() === null) {
          <span>(none)</span>
        }
      </p>
      <p>
        Grace days:
        <span data-testid="setting-grace-days-current">{{ (graceDays() ?? '') | figure }}</span>
        @if (graceDays() === null) {
          <span>(off: periods close only by hand)</span>
        }
      </p>
      <p>
        Escalation gap:
        <span data-testid="setting-escalate-after-current">{{ (escalateAfter() ?? '') | figure }}</span>
        @if (escalateAfter() === null) {
          <span>(off: reminders never escalate)</span>
        }
      </p>
      <p>
        Score thresholds: mid
        <span data-testid="setting-score-mid-current">{{ scoreMid() ?? '' }}</span>,
        high
        <span data-testid="setting-score-high-current">{{ scoreHigh() ?? '' }}</span>
        @if (scoreMid() === null || scoreHigh() === null) {
          <span>(no bands while either is blank)</span>
        }
      </p>
      <p>
        Score log:
        <span data-testid="setting-score-log-current">{{ scoreLog() }}</span>
        @if (scoreLog() === '') {
          <span>(off)</span>
        }
      </p>
      <p>
        Review SLA:
        <span data-testid="setting-review-sla-current">{{ (reviewSla() ?? '') | figure }}</span>
        @if (reviewSla() === null) {
          <span>(none: a claim in review is never late)</span>
        }
      </p>
      <p>
        Pending SLA:
        <span data-testid="setting-pending-sla-current">{{ (pendingSla() ?? '') | figure }}</span>
        @if (pendingSla() === null) {
          <span>(none: a pending claim is never late)</span>
        }
      </p>
      <p>
        Max open claims:
        <span data-testid="setting-max-open-current">{{ (maxOpen() ?? '') | figure }}</span>
        @if (maxOpen() === null) {
          <span>(none)</span>
        }
      </p>
      <p>
        Entry date:
        <span data-testid="setting-entry-date-current">{{ (entryDate() ?? '') | figure }}</span>
        @if (entryDate() === null) {
          <span>(off: new claims default to the sheet's today)</span>
        }
      </p>
      <p>
        Pot:
        <span data-testid="setting-pot-current">{{ (pot() ?? '') | figure }}</span>
        @if (pot() === null) {
          <span>(none)</span>
        }
      </p>
      <p>
        Alert threshold:
        <span data-testid="setting-alert-threshold-current">{{ (alertThreshold() ?? '') | figure }}</span>
        @if (alertThreshold() === null) {
          <span>(off)</span>
        }
      </p>
      <p>
        Fiscal year start month:
        <span data-testid="setting-fiscal-start-month-current">{{ fiscalStartMonth() | figure }}</span>
      </p>
      <p>
        Proof kinds:
        <span data-testid="setting-proof-kinds-current">{{ proofKinds() | figure }}</span>
        @if (proofKinds() === '') {
          <span>(none)</span>
        }
      </p>
      <p>
        Default grade:
        <span data-testid="setting-default-grade-current">{{ defaultGrade() }}</span>
        @if (defaultGrade() === '') {
          <span>(A)</span>
        }
      </p>
      <p>
        Parent sheet:
        <span data-testid="setting-parent-current">{{ (parent() ?? '') | figure }}</span>
        @if (parent() === null) {
          <span>(none)</span>
        }
      </p>
      @for (a of permActions; track a) {
        <p>
          Roles that may {{ a === 'today' ? "change the sheet's today" : a }}:
          <span [attr.data-testid]="'setting-perm-' + a + '-current'">{{ (permissions()[a] ?? '') | figure }}</span>
          @if (!permissions()[a]) {
            <span>(standing rule: {{ standing[a] }})</span>
          }
        </p>
      }
    </section>
  `,
})
export class Settings {
  private readonly session = inject(Session);
  readonly sheetId = input.required<string>();
  readonly roles = input.required<Role[]>();
  readonly clerkLimit = input.required<string | null>();
  /** The sheet's current policy version: how many changes to its policy settings have been made (0 = none). */
  readonly policyVersion = input<number>(0);
  readonly floor = input.required<string>();
  readonly terms = input.required<number>();
  readonly gradeTerms = input.required<Record<string, number>>();
  readonly gradeGrace = input.required<Record<string, number>>();
  readonly gradeProofThreshold = input.required<Record<string, string>>();
  /** Each grade's own clerk limit in force on the sheet's today (a grade without is absent). */
  readonly gradeClerkLimit = input<Record<string, string>>({});
  readonly latePct = input.required<string>();
  readonly policyDate = input.required<string | null>();
  readonly rounding = input.required<string | null>();
  readonly periodNumberingFrom = input.required<string | null>();
  readonly cap = input.required<string | null>();
  readonly proofThreshold = input.required<string | null>();
  readonly noteThreshold = input.required<string | null>();
  readonly reviewThreshold = input<string | null>(null);
  readonly permissions = input.required<Record<string, string>>();
  readonly graceDays = input.required<number | null>();
  readonly escalateAfter = input<number | null>(null);
  readonly scoreMid = input<number | null>(null);
  readonly scoreHigh = input<number | null>(null);
  /** The score log switch ("on" or blank). */
  readonly scoreLog = input<string>('');
  /** The review SLA (whole days); null when none. */
  readonly reviewSla = input<number | null>(null);
  readonly maxOpen = input<number | null>(null);
  /** The pending SLA (whole days); null when none. */
  readonly pendingSla = input<number | null>(null);
  readonly entryDate = input.required<string | null>();
  readonly pot = input.required<string | null>();
  readonly alertThreshold = input.required<string | null>();
  readonly parent = input.required<string | null>();
  readonly fiscalStartMonth = input.required<number>();
  readonly proofKinds = input.required<string>();
  /** The default grade as set ('' = not set, A). */
  readonly defaultGrade = input<string>('');

  protected readonly roleUser = signal('');
  protected readonly roleName = signal('');
  protected readonly roleError = signal<string | null>(null);
  protected readonly savingRole = signal(false);
  protected readonly limit = linkedSignal(() => this.clerkLimit() ?? '');
  protected readonly limitEdited = signal(false);
  protected readonly floorText = linkedSignal(() => this.floor());
  protected readonly floorEdited = signal(false);
  protected readonly termsText = linkedSignal(() => String(this.terms()));
  protected readonly termsEdited = signal(false);
  /** The sheet's grades; each may have its own terms. */
  protected readonly grades = this.session.grades;
  protected readonly gradeTermsText = linkedSignal<Record<string, string>>(() => {
    const own = this.gradeTerms();
    return Object.fromEntries(this.session.grades().map((g) => [g, own[g] === undefined ? '' : String(own[g])]));
  });
  protected readonly gradeTermsEdited = signal<ReadonlySet<string>>(new Set());
  protected readonly gradeGraceText = linkedSignal<Record<string, string>>(() => this.gradeGraceTexts());
  protected readonly gradeGraceEdited = signal<ReadonlySet<string>>(new Set());
  protected readonly gradeProofText = linkedSignal<Record<string, string>>(() => this.gradeProofTexts());
  protected readonly gradeProofEdited = signal<ReadonlySet<string>>(new Set());
  protected readonly gradeLimitText = linkedSignal<Record<string, string>>(() => this.gradeLimitTexts());
  protected readonly gradeLimitEdited = signal<ReadonlySet<string>>(new Set());
  protected readonly latePctText = linkedSignal(() => this.latePct());
  protected readonly latePctEdited = signal(false);
  protected readonly policyDateText = linkedSignal(() => this.policyDate() ?? '');
  protected readonly policyDateEdited = signal(false);
  protected readonly roundingText = linkedSignal(() => this.rounding() ?? '');
  protected readonly roundingEdited = signal(false);
  protected readonly numberingText = linkedSignal(() => this.periodNumberingFrom() ?? '');
  protected readonly numberingEdited = signal(false);
  protected readonly capText = linkedSignal(() => this.cap() ?? '');
  protected readonly capEdited = signal(false);
  protected readonly proofText = linkedSignal(() => this.proofThreshold() ?? '');
  protected readonly proofEdited = signal(false);
  protected readonly noteText = linkedSignal(() => this.noteThreshold() ?? '');
  protected readonly noteEdited = signal(false);
  protected readonly reviewText = linkedSignal(() => this.reviewThreshold() ?? '');
  protected readonly reviewEdited = signal(false);
  protected readonly graceText = linkedSignal(() => (this.graceDays() === null ? '' : String(this.graceDays())));
  protected readonly graceEdited = signal(false);
  protected readonly escalateText = linkedSignal(() =>
    this.escalateAfter() === null ? '' : String(this.escalateAfter()),
  );
  protected readonly escalateEdited = signal(false);
  protected readonly scoreMidText = linkedSignal(() => (this.scoreMid() === null ? '' : String(this.scoreMid())));
  protected readonly scoreMidEdited = signal(false);
  protected readonly scoreHighText = linkedSignal(() => (this.scoreHigh() === null ? '' : String(this.scoreHigh())));
  protected readonly scoreHighEdited = signal(false);
  protected readonly scoreLogText = linkedSignal(() => this.scoreLog());
  protected readonly scoreLogEdited = signal(false);
  protected readonly slaText = linkedSignal(() => (this.reviewSla() === null ? '' : String(this.reviewSla())));
  protected readonly slaEdited = signal(false);
  protected readonly pendingSlaText = linkedSignal(() => (this.pendingSla() === null ? '' : String(this.pendingSla())));
  protected readonly pendingSlaEdited = signal(false);
  protected readonly maxOpenText = linkedSignal(() => (this.maxOpen() === null ? '' : String(this.maxOpen())));
  protected readonly maxOpenEdited = signal(false);
  protected readonly entryText = linkedSignal(() => this.entryDate() ?? '');
  protected readonly entryEdited = signal(false);
  protected readonly potText = linkedSignal(() => this.pot() ?? '');
  protected readonly potEdited = signal(false);
  protected readonly alertText = linkedSignal(() => this.alertThreshold() ?? '');
  protected readonly alertEdited = signal(false);
  protected readonly parentText = linkedSignal(() => this.parent() ?? '');
  protected readonly parentEdited = signal(false);
  protected readonly fiscalText = linkedSignal(() => String(this.fiscalStartMonth()));
  protected readonly fiscalEdited = signal(false);
  protected readonly proofKindsText = linkedSignal(() => this.proofKinds());
  protected readonly proofKindsEdited = signal(false);
  protected readonly defaultGradeText = linkedSignal(() => this.defaultGrade());
  protected readonly defaultGradeEdited = signal(false);
  protected readonly permActions = PERM_ACTIONS;
  protected readonly standing = STANDING;
  protected readonly permText = linkedSignal<Record<string, string>>(() => this.permissionTexts());
  protected readonly permEdited = signal<ReadonlySet<string>>(new Set());
  /** The from-date typed for each dated setting, by setting key. */
  protected readonly fromText = signal<Record<string, string>>({});
  protected readonly settingsError = signal<string | null>(null);
  protected readonly savingSettings = signal(false);

  constructor() {
    // a different sheet clears the forms
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.roleUser.set('');
        this.roleName.set('');
        this.roleError.set(null);
        this.limitEdited.set(false);
        this.floorEdited.set(false);
        this.termsEdited.set(false);
        this.gradeTermsEdited.set(new Set());
        this.gradeGraceEdited.set(new Set());
        this.gradeProofEdited.set(new Set());
        this.gradeLimitEdited.set(new Set());
        this.latePctEdited.set(false);
        this.policyDateEdited.set(false);
        this.roundingEdited.set(false);
        this.numberingEdited.set(false);
        this.capEdited.set(false);
        this.proofEdited.set(false);
        this.noteEdited.set(false);
        this.reviewEdited.set(false);
        this.graceEdited.set(false);
        this.escalateEdited.set(false);
        this.scoreMidEdited.set(false);
        this.scoreHighEdited.set(false);
        this.scoreLogEdited.set(false);
        this.slaEdited.set(false);
        this.pendingSlaEdited.set(false);
        this.maxOpenEdited.set(false);
        this.entryEdited.set(false);
        this.potEdited.set(false);
        this.alertEdited.set(false);
        this.parentEdited.set(false);
        this.fiscalEdited.set(false);
        this.proofKindsEdited.set(false);
        this.defaultGradeEdited.set(false);
        this.permEdited.set(new Set());
        this.fromText.set({});
        this.settingsError.set(null);
      });
    });
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected setFrom(key: string, text: string): void {
    this.fromText.update((f) => ({ ...f, [key]: text }));
    this.settingsError.set(null);
  }

  private permissionTexts(): Record<string, string> {
    const own = this.permissions() ?? {};
    return Object.fromEntries(PERM_ACTIONS.map((a) => [a, own[a] ?? '']));
  }

  protected setPermText(action: string, text: string): void {
    this.permText.update((t) => ({ ...t, [action]: text }));
    this.markPermEdited(action);
    this.settingsError.set(null);
  }

  protected markPermEdited(action: string): void {
    this.permEdited.update((s) => new Set([...s, action]));
  }

  /** The matrix entries to save: those whose field was entered, edited or differs from the entry in force. */
  private changedPermissions(): Record<string, string> | undefined {
    const own = this.permissions() ?? {};
    const text = this.permText();
    const changed: Record<string, string> = {};
    for (const a of PERM_ACTIONS) {
      if (this.permEdited().has(a) || (text[a] ?? '').trim() !== (own[a] ?? '')) changed[a] = text[a] ?? '';
    }
    return Object.keys(changed).length ? changed : undefined;
  }

  protected setGradeTermsText(grade: string, text: string): void {
    this.gradeTermsText.update((t) => ({ ...t, [grade]: text }));
    this.markGradeTermsEdited(grade);
  }

  protected markGradeTermsEdited(grade: string): void {
    this.gradeTermsEdited.update((s) => new Set([...s, grade]));
  }

  /** The grade terms to save: those whose field was entered, edited or differs from the grade's own terms. */
  private changedGradeTerms(): Record<string, string> | undefined {
    const own = this.gradeTerms();
    const text = this.gradeTermsText();
    const changed: Record<string, string> = {};
    for (const g of this.session.grades()) {
      const current = own[g] === undefined ? '' : String(own[g]);
      if (this.gradeTermsEdited().has(g) || (text[g] ?? '').trim() !== current) changed[g] = text[g] ?? '';
    }
    return Object.keys(changed).length ? changed : undefined;
  }

  private gradeGraceTexts(): Record<string, string> {
    const own = this.gradeGrace() ?? {};
    return Object.fromEntries(this.session.grades().map((g) => [g, own[g] === undefined ? '' : String(own[g])]));
  }

  protected setGradeGraceText(grade: string, text: string): void {
    this.gradeGraceText.update((t) => ({ ...t, [grade]: text }));
    this.markGradeGraceEdited(grade);
  }

  protected markGradeGraceEdited(grade: string): void {
    this.gradeGraceEdited.update((s) => new Set([...s, grade]));
  }

  /** The grade grace days to save: those whose field was entered, edited or differs from the grace in force. */
  private changedGradeGrace(): Record<string, string> | undefined {
    const own = this.gradeGrace() ?? {};
    const text = this.gradeGraceText();
    const changed: Record<string, string> = {};
    for (const g of this.session.grades()) {
      const current = own[g] === undefined ? '' : String(own[g]);
      if (this.gradeGraceEdited().has(g) || (text[g] ?? '').trim() !== current) changed[g] = text[g] ?? '';
    }
    return Object.keys(changed).length ? changed : undefined;
  }

  private gradeLimitTexts(): Record<string, string> {
    const own = this.gradeClerkLimit() ?? {};
    return Object.fromEntries(this.session.grades().map((g) => [g, own[g] ?? '']));
  }

  protected setGradeLimitText(grade: string, text: string): void {
    this.gradeLimitText.update((t) => ({ ...t, [grade]: text }));
    this.markGradeLimitEdited(grade);
  }

  protected markGradeLimitEdited(grade: string): void {
    this.gradeLimitEdited.update((s) => new Set([...s, grade]));
  }

  /** The grade clerk limits to save: those whose field was entered, edited or differs from the one in force. */
  private changedGradeLimit(): Record<string, string> | undefined {
    const own = this.gradeClerkLimit() ?? {};
    const text = this.gradeLimitText();
    const changed: Record<string, string> = {};
    for (const g of this.session.grades()) {
      if (this.gradeLimitEdited().has(g) || (text[g] ?? '').trim() !== (own[g] ?? '')) changed[g] = text[g] ?? '';
    }
    return Object.keys(changed).length ? changed : undefined;
  }

  private gradeProofTexts(): Record<string, string> {
    const own = this.gradeProofThreshold() ?? {};
    return Object.fromEntries(this.session.grades().map((g) => [g, own[g] ?? '']));
  }

  protected setGradeProofText(grade: string, text: string): void {
    this.gradeProofText.update((t) => ({ ...t, [grade]: text }));
    this.markGradeProofEdited(grade);
  }

  protected markGradeProofEdited(grade: string): void {
    this.gradeProofEdited.update((s) => new Set([...s, grade]));
  }

  /** The grade proof thresholds to save: those whose field was entered, edited or differs from the one in force. */
  private changedGradeProof(): Record<string, string> | undefined {
    const own = this.gradeProofThreshold() ?? {};
    const text = this.gradeProofText();
    const changed: Record<string, string> = {};
    for (const g of this.session.grades()) {
      if (this.gradeProofEdited().has(g) || (text[g] ?? '').trim() !== (own[g] ?? '')) changed[g] = text[g] ?? '';
    }
    return Object.keys(changed).length ? changed : undefined;
  }

  protected async saveRole(e: Event): Promise<void> {
    e.preventDefault();
    if (this.savingRole()) return;
    this.roleError.set(null);
    this.savingRole.set(true);
    try {
      this.roleError.set(await this.session.setRole(this.roleUser(), this.roleName()));
    } finally {
      this.savingRole.set(false);
    }
  }

  protected async saveSettings(e: Event): Promise<void> {
    e.preventDefault();
    if (this.savingSettings()) return;
    this.settingsError.set(null);
    this.savingSettings.set(true);
    try {
      const error = await this.session.saveSettings({
        clerkLimit:
          this.limitEdited() || this.limit().trim() !== (this.clerkLimit() ?? '') ? this.limit() : undefined,
        floor: this.floorEdited() || this.floorText().trim() !== this.floor() ? this.floorText() : undefined,
        terms:
          this.termsEdited() || this.termsText().trim() !== String(this.terms()) ? this.termsText() : undefined,
        gradeTerms: this.changedGradeTerms(),
        gradeGrace: this.changedGradeGrace(),
        gradeProofThreshold: this.changedGradeProof(),
        gradeClerkLimit: this.changedGradeLimit(),
        latePct:
          this.latePctEdited() || this.latePctText().trim() !== this.latePct() ? this.latePctText() : undefined,
        policyDate:
          this.policyDateEdited() || this.policyDateText().trim() !== (this.policyDate() ?? '')
            ? this.policyDateText()
            : undefined,
        rounding:
          this.roundingEdited() || this.roundingText().trim() !== (this.rounding() ?? '')
            ? this.roundingText()
            : undefined,
        periodNumberingFrom:
          this.numberingEdited() || this.numberingText().trim() !== (this.periodNumberingFrom() ?? '')
            ? this.numberingText()
            : undefined,
        cap: this.capEdited() || this.capText().trim() !== (this.cap() ?? '') ? this.capText() : undefined,
        proofThreshold:
          this.proofEdited() || this.proofText().trim() !== (this.proofThreshold() ?? '')
            ? this.proofText()
            : undefined,
        noteThreshold:
          this.noteEdited() || this.noteText().trim() !== (this.noteThreshold() ?? '')
            ? this.noteText()
            : undefined,
        reviewThreshold:
          this.reviewEdited() || this.reviewText().trim() !== (this.reviewThreshold() ?? '')
            ? this.reviewText()
            : undefined,
        graceDays:
          this.graceEdited() || this.graceText().trim() !== (this.graceDays() === null ? '' : String(this.graceDays()))
            ? this.graceText()
            : undefined,
        escalateAfter:
          this.escalateEdited() ||
          this.escalateText().trim() !== (this.escalateAfter() === null ? '' : String(this.escalateAfter()))
            ? this.escalateText()
            : undefined,
        scoreMid:
          this.scoreMidEdited() ||
          this.scoreMidText().trim() !== (this.scoreMid() === null ? '' : String(this.scoreMid()))
            ? this.scoreMidText()
            : undefined,
        scoreHigh:
          this.scoreHighEdited() ||
          this.scoreHighText().trim() !== (this.scoreHigh() === null ? '' : String(this.scoreHigh()))
            ? this.scoreHighText()
            : undefined,
        scoreLog:
          this.scoreLogEdited() || this.scoreLogText().trim() !== this.scoreLog() ? this.scoreLogText() : undefined,
        reviewSla:
          this.slaEdited() || this.slaText().trim() !== (this.reviewSla() === null ? '' : String(this.reviewSla()))
            ? this.slaText()
            : undefined,
        pendingSla:
          this.pendingSlaEdited() ||
          this.pendingSlaText().trim() !== (this.pendingSla() === null ? '' : String(this.pendingSla()))
            ? this.pendingSlaText()
            : undefined,
        maxOpen:
          this.maxOpenEdited() || this.maxOpenText().trim() !== (this.maxOpen() === null ? '' : String(this.maxOpen()))
            ? this.maxOpenText()
            : undefined,
        entryDate:
          this.entryEdited() || this.entryText().trim() !== (this.entryDate() ?? '') ? this.entryText() : undefined,
        pot: this.potEdited() || this.potText().trim() !== (this.pot() ?? '') ? this.potText() : undefined,
        alertThreshold:
          this.alertEdited() || this.alertText().trim() !== (this.alertThreshold() ?? '')
            ? this.alertText()
            : undefined,
        parent:
          this.parentEdited() || this.parentText().trim() !== (this.parent() ?? '') ? this.parentText() : undefined,
        fiscalStartMonth:
          this.fiscalEdited() || this.fiscalText().trim() !== String(this.fiscalStartMonth())
            ? this.fiscalText()
            : undefined,
        proofKinds:
          this.proofKindsEdited() || this.proofKindsText().trim() !== this.proofKinds()
            ? this.proofKindsText()
            : undefined,
        defaultGrade:
          this.defaultGradeEdited() || this.defaultGradeText().trim() !== this.defaultGrade()
            ? this.defaultGradeText()
            : undefined,
        permissions: this.changedPermissions(),
        from: this.fromText(),
      });
      this.settingsError.set(error);
      if (error === null) {
        this.limitEdited.set(false);
        this.floorEdited.set(false);
        this.termsEdited.set(false);
        this.gradeTermsEdited.set(new Set());
        this.gradeGraceEdited.set(new Set());
        this.gradeProofEdited.set(new Set());
        this.gradeLimitEdited.set(new Set());
        this.latePctEdited.set(false);
        this.policyDateEdited.set(false);
        this.roundingEdited.set(false);
        this.numberingEdited.set(false);
        this.capEdited.set(false);
        this.proofEdited.set(false);
        this.noteEdited.set(false);
        this.reviewEdited.set(false);
        this.graceEdited.set(false);
        this.escalateEdited.set(false);
        this.scoreMidEdited.set(false);
        this.scoreHighEdited.set(false);
        this.scoreLogEdited.set(false);
        this.slaEdited.set(false);
        this.pendingSlaEdited.set(false);
        this.maxOpenEdited.set(false);
        this.entryEdited.set(false);
        this.potEdited.set(false);
        this.alertEdited.set(false);
        this.parentEdited.set(false);
        this.fiscalEdited.set(false);
        this.proofKindsEdited.set(false);
        this.defaultGradeEdited.set(false);
        this.permEdited.set(new Set());
        // the fields go back to the values in force (a value saved from another date may not be in force today)
        this.limit.set(this.clerkLimit() ?? '');
        this.floorText.set(this.floor());
        this.termsText.set(String(this.terms()));
        const own = this.gradeTerms();
        this.gradeTermsText.set(
          Object.fromEntries(this.session.grades().map((g) => [g, own[g] === undefined ? '' : String(own[g])])),
        );
        this.gradeGraceText.set(this.gradeGraceTexts());
        this.gradeProofText.set(this.gradeProofTexts());
        this.gradeLimitText.set(this.gradeLimitTexts());
        this.latePctText.set(this.latePct());
        this.policyDateText.set(this.policyDate() ?? '');
        this.roundingText.set(this.rounding() ?? '');
        this.numberingText.set(this.periodNumberingFrom() ?? '');
        this.capText.set(this.cap() ?? '');
        this.proofText.set(this.proofThreshold() ?? '');
        this.noteText.set(this.noteThreshold() ?? '');
        this.reviewText.set(this.reviewThreshold() ?? '');
        this.graceText.set(this.graceDays() === null ? '' : String(this.graceDays()));
        this.escalateText.set(this.escalateAfter() === null ? '' : String(this.escalateAfter()));
        this.scoreMidText.set(this.scoreMid() === null ? '' : String(this.scoreMid()));
        this.scoreHighText.set(this.scoreHigh() === null ? '' : String(this.scoreHigh()));
        this.scoreLogText.set(this.scoreLog());
        this.slaText.set(this.reviewSla() === null ? '' : String(this.reviewSla()));
        this.pendingSlaText.set(this.pendingSla() === null ? '' : String(this.pendingSla()));
        this.maxOpenText.set(this.maxOpen() === null ? '' : String(this.maxOpen()));
        this.entryText.set(this.entryDate() ?? '');
        this.potText.set(this.pot() ?? '');
        this.alertText.set(this.alertThreshold() ?? '');
        this.parentText.set(this.parent() ?? '');
        this.fiscalText.set(String(this.fiscalStartMonth()));
        this.proofKindsText.set(this.proofKinds());
        this.defaultGradeText.set(this.defaultGrade());
        this.permText.set(this.permissionTexts());
        this.fromText.set({});
      }
    } finally {
      this.savingSettings.set(false);
    }
  }
}
