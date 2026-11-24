import { Component, computed, effect, inject, isSignal, signal, untracked, WritableSignal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { SettingsChange, SheetStore } from '../../core/sheet-store';
import { downloadCsv } from '../../core/csv';

const LIMIT = /^\d{1,10}(\.\d{1,2})?$/;
const DAYS = /^\d{1,5}$/;
const PCT = /^\d{1,5}(\.\d{1,2})?$/;
const DATE = /^\d{4}-\d{2}-\d{2}$/;
const ROLES = ['clerk', 'steward'];
const PROOF_KINDS = ['receipt', 'photo'];
/** The roles a user name can be assigned: a viewer sees everything and changes nothing; a restricted
 *  user sees on the people list only their own person and their crews' people. */
const ASSIGNABLE_ROLES = ['clerk', 'steward', 'viewer', 'restricted'];
const GRADES = ['A', 'B', 'C'] as const;
type GradeKey = (typeof GRADES)[number];
/** The settings that carry a figure: each is saved from a from-date (blank: the sheet's today). */
const DATED = ['clerk-limit', 'floor', 'terms', 'terms-A', 'terms-B', 'terms-C', 'late-pct', 'cap', 'proof-threshold', 'note-threshold', 'review-threshold', 'grace-A', 'grace-B', 'grace-C', 'proof-threshold-A', 'proof-threshold-B', 'proof-threshold-C', 'rounding', 'clerk-limit-A', 'clerk-limit-B', 'clerk-limit-C'] as const;
type DatedKey = (typeof DATED)[number];
/** The request field carrying each dated setting's from-date. */
const FROM_FIELD: Record<DatedKey, keyof SettingsChange> = {
  'clerk-limit': 'clerkLimitFrom',
  floor: 'floorFrom',
  terms: 'termsFrom',
  'terms-A': 'termsAFrom',
  'terms-B': 'termsBFrom',
  'terms-C': 'termsCFrom',
  'late-pct': 'latePctFrom',
  cap: 'capFrom',
  'proof-threshold': 'proofThresholdFrom',
  'note-threshold': 'noteThresholdFrom',
  'review-threshold': 'reviewThresholdFrom',
  'grace-A': 'graceAFrom',
  'grace-B': 'graceBFrom',
  'grace-C': 'graceCFrom',
  'proof-threshold-A': 'proofThresholdAFrom',
  'proof-threshold-B': 'proofThresholdBFrom',
  'proof-threshold-C': 'proofThresholdCFrom',
  rounding: 'roundingFrom',
  'clerk-limit-A': 'clerkLimitAFrom',
  'clerk-limit-B': 'clerkLimitBFrom',
  'clerk-limit-C': 'clerkLimitCFrom',
};
/** The actions of the permission matrix, the request field carrying each, and its standing rule. */
const PERM_ACTIONS = ['open', 'settle', 'void', 'reassign', 'close', 'reopen', 'today'] as const;
type PermAction = (typeof PERM_ACTIONS)[number];
const PERM_FIELD: Record<PermAction, keyof SettingsChange> = {
  open: 'permOpen',
  settle: 'permSettle',
  void: 'permVoid',
  reassign: 'permReassign',
  close: 'permClose',
  reopen: 'permReopen',
  today: 'permToday',
};
const PERM_DEFAULT: Record<PermAction, string> = {
  open: 'clerk and steward',
  settle: 'clerk and steward',
  void: 'clerk and steward',
  reassign: 'steward',
  close: 'clerk and steward',
  reopen: 'steward',
  today: 'anyone but a viewer',
};
/** What each action of the permission matrix does, as its label reads. */
const PERM_VERB: Record<PermAction, string> = {
  open: 'open',
  settle: 'settle',
  void: 'void',
  reassign: 'reassign',
  close: 'close',
  reopen: 'reopen',
  today: "change the sheet's today",
};
const NO_PERMS: Record<PermAction, string> = { open: '', settle: '', void: '', reassign: '', close: '', reopen: '', today: '' };

const NO_FROM: Record<DatedKey, string> = {
  'clerk-limit': '', floor: '', terms: '', 'terms-A': '', 'terms-B': '', 'terms-C': '', 'late-pct': '', cap: '', 'proof-threshold': '', 'note-threshold': '', 'review-threshold': '',
  'grace-A': '', 'grace-B': '', 'grace-C': '',
  'proof-threshold-A': '', 'proof-threshold-B': '', 'proof-threshold-C': '',
  rounding: '',
  'clerk-limit-A': '', 'clerk-limit-B': '', 'clerk-limit-C': '',
};

/** The reason a 400 gave, or `fallback`. */
function reasonOf(err: unknown, fallback: string): string {
  const reason =
    err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' ? err.error : '';
  return reason || fallback;
}

// The sheet's settings: the clerk limit (a clerk settles only a claim whose due is at or below it),
// the floor (a claim's live due is at least it), the terms (a claim's due-by is fixed when it is
// created: its date plus the terms of its person's grade then, a grade's own or else the sheet's),
// the late percent (an overdue claim's due gains, per full 30 days overdue, the percent in force on that boundary date of its figure)
// the policy date (a claim dated before it rounds half up, on or after it half to even; blank: the
// sheet's today) and the roles assigned to user names (clerk, the default for any name, or steward).
// The clerk limit, floor, terms (the sheet's and each grade's), late percent and cap are dated: each
// is saved from a from-date (blank: the sheet's today), and the panel shows the value in force on the
// sheet's today.
@Component({
  selector: 'app-settings',
  template: `
    <section aria-label="Settings">
      <h2>Settings</h2>
      <p>
        Clerk limit:
        <strong data-testid="setting-clerk-limit-current">{{ clerkLimit() }}</strong>
        @if (clerkLimit() === '') {
          <span>(no limit)</span>
        }
      </p>
      @for (g of grades; track g) {
        <p>
          Clerk limit for grade {{ g }} (in place of the sheet's for a claim of that grade):
          <strong [attr.data-testid]="'setting-clerk-limit-' + g + '-current'">{{ gradeClerkLimit()[g] }}</strong>
          @if (gradeClerkLimit()[g] === '') {
            <span>(none: the sheet's)</span>
          }
        </p>
      }
      <p>
        Floor (least live due):
        <strong data-testid="setting-floor-current">{{ floor() }}</strong>
      </p>
      <p>
        Terms (days to pay):
        <strong data-testid="setting-terms-current">{{ terms() }}</strong>
      </p>
      @for (g of grades; track g) {
        <p>
          Terms for grade {{ g }}:
          <strong [attr.data-testid]="'setting-terms-' + g + '-current'">{{ gradeTerms()[g] }}</strong>
          @if (gradeTerms()[g] === '') {
            <span>(the sheet's terms)</span>
          }
        </p>
      }
      <p>
        Late percent (per full 30 days overdue):
        <strong data-testid="setting-late-pct-current">{{ latePct() }}</strong>
      </p>
      <p>
        Policy date (before it: half up; on or after: half to even):
        <strong data-testid="setting-policy-date-current">{{ policyDate() }}</strong>
        @if (policyDate() === '') {
          <span>(the sheet's today)</span>
        }
      </p>
      <p>
        Period numbering from (claims opened on or after it are numbered within their period):
        <strong data-testid="setting-period-numbering-from-current">{{ periodNumberingFrom() }}</strong>
        @if (periodNumberingFrom() === '') {
          <span>(off)</span>
        }
      </p>
      <p>
        Entry date (the default date of a new claim):
        <strong data-testid="setting-entry-date-current">{{ entryDate() }}</strong>
        @if (entryDate() === '') {
          <span>(off: the sheet's today)</span>
        }
      </p>
      <p>
        Cap (most a person's due-total may be):
        <strong data-testid="setting-cap-current">{{ cap() }}</strong>
        @if (cap() === '') {
          <span>(no cap)</span>
        }
      </p>
      <p>
        Proof threshold (a claim due above it needs a proof to be settled or approved):
        <strong data-testid="setting-proof-threshold-current">{{ proofThreshold() }}</strong>
        @if (proofThreshold() === '') {
          <span>(none)</span>
        }
      </p>
      @for (g of grades; track g) {
        <p>
          Proof threshold for grade {{ g }} (in place of the sheet's for a claim of that grade):
          <strong [attr.data-testid]="'setting-proof-threshold-' + g + '-current'">{{ gradeProof()[g] }}</strong>
          @if (gradeProof()[g] === '') {
            <span>(none: the sheet's)</span>
          }
        </p>
      }
      <p>
        Note threshold (a claim due above it needs a note to be opened):
        <strong data-testid="setting-note-threshold-current">{{ noteThreshold() }}</strong>
        @if (noteThreshold() === '') {
          <span>(none)</span>
        }
      </p>
      <p>
        Review threshold (a claim due above it goes to review when opened):
        <strong data-testid="setting-review-threshold-current">{{ reviewThreshold() }}</strong>
        @if (reviewThreshold() === '') {
          <span>(none)</span>
        }
      </p>
      <p>
        Grace days (an open period whose to-date plus them is before a new today is closed):
        <strong data-testid="setting-grace-days-current">{{ graceDays() }}</strong>
        @if (graceDays() === '') {
          <span>(off)</span>
        }
      </p>
      <p>
        Pot (split among a balanced pool's members by share):
        <strong data-testid="setting-pot-current">{{ pot() }}</strong>
        @if (pot() === '') {
          <span>(none)</span>
        }
      </p>
      <p>
        Rounding mode (half-up or half-even; none: by the policy date):
        <strong data-testid="setting-rounding-current">{{ rounding() }}</strong>
        @if (rounding() === '') {
          <span>(none)</span>
        }
      </p>
      <p>
        Alert threshold:
        <strong data-testid="setting-alert-threshold-current">{{ alertThreshold() }}</strong>
        @if (alertThreshold() === '') {
          <span>(off)</span>
        }
      </p>
      <p>
        Escalate after (days):
        <strong data-testid="setting-escalate-after-current">{{ escalateAfter() }}</strong>
        @if (escalateAfter() === '') {
          <span>(off)</span>
        }
      </p>
      <p>
        Proof kinds:
        <strong data-testid="setting-proof-kinds-current">{{ proofKinds() }}</strong>
        @if (proofKinds() === '') {
          <span>(none)</span>
        }
      </p>
      <p>
        Default grade of a new person:
        <strong data-testid="setting-default-grade-current">{{ defaultGrade() }}</strong>
        @if (defaultGrade() === '') {
          <span>(A)</span>
        }
      </p>
      <p>
        Review SLA (days):
        <strong data-testid="setting-review-sla-current">{{ reviewSla() }}</strong>
        @if (reviewSla() === '') {
          <span>(none)</span>
        }
      </p>
      <p>
        Policy version:
        <strong data-testid="policy-version">{{ policyVersion() }}</strong>
        <button type="button" data-testid="policy-show" (click)="policyShown.set(true)">Show policy versions</button>
        <button type="button" data-testid="export-policy" (click)="exportPolicy()">Export policy versions (CSV)</button>
      </p>
      @if (policyShown()) {
        <ul aria-label="Policy versions">
          @for (line of policyLines(); track $index) {
            <li data-testid="policy-line">{{ line }}</li>
          } @empty {
            <li>(no policy versions)</li>
          }
        </ul>
      }
      <p>
        Pending SLA (days):
        <strong data-testid="setting-pending-sla-current">{{ pendingSla() }}</strong>
        @if (pendingSla() === '') {
          <span>(none)</span>
        }
      </p>
      <p>
        Maximum open claims per person:
        <strong data-testid="setting-max-open-current">{{ maxOpen() }}</strong>
        @if (maxOpen() === '') {
          <span>(none)</span>
        }
      </p>
      <p>
        Score thresholds: mid
        <strong data-testid="setting-score-mid-current">{{ scoreMid() }}</strong>
        @if (scoreMid() === '') {
          <span>(blank)</span>
        }
        , high
        <strong data-testid="setting-score-high-current">{{ scoreHigh() }}</strong>
        @if (scoreHigh() === '') {
          <span>(blank)</span>
        }
      </p>
      <p>
        Score log:
        <strong data-testid="setting-score-log-current">{{ scoreLog() }}</strong>
        @if (scoreLog() === '') {
          <span>(off)</span>
        }
      </p>
      <p>
        Fiscal year start month (1 to 12):
        <strong data-testid="setting-fiscal-start-month-current">{{ fiscalStartMonth() }}</strong>
      </p>
      <p>
        Parent sheet (its rates stand in where this sheet has none):
        <strong data-testid="setting-parent-current">{{ parent() }}</strong>
        @if (parent() === '') {
          <span>(none)</span>
        }
      </p>
      @for (g of grades; track g) {
        <p>
          Grace days for grade {{ g }} (a claim is overdue only once its due-by plus them has passed):
          <strong [attr.data-testid]="'setting-grace-' + g + '-current'">{{ gradeGrace()[g] }}</strong>
          @if (gradeGrace()[g] === '') {
            <span>(none)</span>
          }
        </p>
      }
      <table>
        <caption>Permissions (roles that may take each action; blank: the standing rule)</caption>
        <thead>
          <tr><th scope="col">Action</th><th scope="col">Roles</th></tr>
        </thead>
        <tbody>
          @for (a of permActions; track a) {
            <tr>
              <th scope="row">{{ a }}</th>
              <td>
                <strong [attr.data-testid]="'setting-perm-' + a + '-current'">{{ perms()[a] }}</strong>
                @if (perms()[a] === '') {
                  <span>({{ permDefault[a] }})</span>
                }
              </td>
            </tr>
          }
        </tbody>
      </table>
      <form (submit)="saveSettings($event)" aria-label="Save settings">
        <label for="setting-clerk-limit">Clerk limit (blank: no limit)</label>
        <input
          id="setting-clerk-limit"
          data-testid="setting-clerk-limit"
          inputmode="decimal"
          [value]="limit()"
          (input)="onLimit($event)"
        />
        <label for="setting-clerk-limit-from">Clerk limit from, yyyy-MM-dd (blank: the sheet's today)</label>
        <input
          id="setting-clerk-limit-from"
          data-testid="setting-clerk-limit-from"
          [value]="fromField()['clerk-limit']"
          (input)="onFrom('clerk-limit', $event)"
        />
        <label for="setting-floor">Floor (blank: 1.00)</label>
        <input
          id="setting-floor"
          data-testid="setting-floor"
          inputmode="decimal"
          [value]="floorField()"
          (input)="onFloor($event)"
        />
        <label for="setting-floor-from">Floor from, yyyy-MM-dd (blank: the sheet's today)</label>
        <input
          id="setting-floor-from"
          data-testid="setting-floor-from"
          [value]="fromField()['floor']"
          (input)="onFrom('floor', $event)"
        />
        <label for="setting-terms">Terms in days (blank: 14)</label>
        <input
          id="setting-terms"
          data-testid="setting-terms"
          inputmode="numeric"
          [value]="termsField()"
          (input)="onTerms($event)"
        />
        <label for="setting-terms-from">Terms from, yyyy-MM-dd (blank: the sheet's today)</label>
        <input
          id="setting-terms-from"
          data-testid="setting-terms-from"
          [value]="fromField()['terms']"
          (input)="onFrom('terms', $event)"
        />
        @for (g of grades; track g) {
          <label [for]="'setting-terms-' + g">Terms for grade {{ g }} in days (blank: the sheet's terms)</label>
          <input
            [id]="'setting-terms-' + g"
            [attr.data-testid]="'setting-terms-' + g"
            inputmode="numeric"
            [value]="gradeTermsField()[g]"
            (input)="onGradeTerms(g, $event)"
          />
          <label [for]="'setting-terms-' + g + '-from'">Terms for grade {{ g }} from, yyyy-MM-dd (blank: the sheet's today)</label>
          <input
            [id]="'setting-terms-' + g + '-from'"
            [attr.data-testid]="'setting-terms-' + g + '-from'"
            [value]="fromField()[gradeKey(g)]"
            (input)="onFrom(gradeKey(g), $event)"
          />
        }
        @for (g of grades; track g) {
          <label [for]="'setting-grace-' + g">Grace days for grade {{ g }} (blank: none)</label>
          <input
            [id]="'setting-grace-' + g"
            [attr.data-testid]="'setting-grace-' + g"
            inputmode="numeric"
            [value]="gradeGraceField()[g]"
            (input)="onGradeGrace(g, $event)"
            (focus)="gradeGraceTouched.add(g)"
          />
          <label [for]="'setting-grace-' + g + '-from'">Grace days for grade {{ g }} from, yyyy-MM-dd (blank: the sheet's today)</label>
          <input
            [id]="'setting-grace-' + g + '-from'"
            [attr.data-testid]="'setting-grace-' + g + '-from'"
            [value]="fromField()[graceKey(g)]"
            (input)="onFrom(graceKey(g), $event)"
          />
        }
        @for (g of grades; track g) {
          <label [for]="'setting-clerk-limit-' + g">Clerk limit for grade {{ g }} (blank: none, the sheet's)</label>
          <input
            [id]="'setting-clerk-limit-' + g"
            [attr.data-testid]="'setting-clerk-limit-' + g"
            inputmode="decimal"
            [value]="gradeClerkLimitField()[g]"
            (input)="onGradeClerkLimit(g, $event)"
            (focus)="gradeClerkLimitTouched.add(g)"
          />
          <label [for]="'setting-clerk-limit-' + g + '-from'">Clerk limit for grade {{ g }} from, yyyy-MM-dd (blank: the sheet's today)</label>
          <input
            [id]="'setting-clerk-limit-' + g + '-from'"
            [attr.data-testid]="'setting-clerk-limit-' + g + '-from'"
            [value]="fromField()[clerkLimitKey(g)]"
            (input)="onFrom(clerkLimitKey(g), $event)"
          />
        }
        @for (g of grades; track g) {
          <label [for]="'setting-proof-threshold-' + g">Proof threshold for grade {{ g }} (blank: none, the sheet's)</label>
          <input
            [id]="'setting-proof-threshold-' + g"
            [attr.data-testid]="'setting-proof-threshold-' + g"
            inputmode="decimal"
            [value]="gradeProofField()[g]"
            (input)="onGradeProof(g, $event)"
            (focus)="gradeProofTouched.add(g)"
          />
          <label [for]="'setting-proof-threshold-' + g + '-from'">Proof threshold for grade {{ g }} from, yyyy-MM-dd (blank: the sheet's today)</label>
          <input
            [id]="'setting-proof-threshold-' + g + '-from'"
            [attr.data-testid]="'setting-proof-threshold-' + g + '-from'"
            [value]="fromField()[proofKey(g)]"
            (input)="onFrom(proofKey(g), $event)"
          />
        }
        <label for="setting-late-pct">Late percent (blank: 0.00)</label>
        <input
          id="setting-late-pct"
          data-testid="setting-late-pct"
          inputmode="decimal"
          [value]="latePctField()"
          (input)="onLatePct($event)"
        />
        <label for="setting-late-pct-from">Late percent from, yyyy-MM-dd (blank: the sheet's today)</label>
        <input
          id="setting-late-pct-from"
          data-testid="setting-late-pct-from"
          [value]="fromField()['late-pct']"
          (input)="onFrom('late-pct', $event)"
        />
        <label for="setting-policy-date">Policy date, yyyy-MM-dd (blank: the sheet's today)</label>
        <input
          id="setting-policy-date"
          data-testid="setting-policy-date"
          [value]="policyDateField()"
          (input)="onPolicyDate($event)"
          (focus)="policyDateTouched = true"
        />
        <label for="setting-period-numbering-from">Period numbering from, yyyy-MM-dd (blank: off)</label>
        <input
          id="setting-period-numbering-from"
          data-testid="setting-period-numbering-from"
          [value]="periodNumberingFromField()"
          (input)="onPeriodNumberingFrom($event)"
          (focus)="periodNumberingFromTouched = true"
        />
        <label for="setting-entry-date">Entry date, yyyy-MM-dd (blank: off)</label>
        <input
          id="setting-entry-date"
          data-testid="setting-entry-date"
          [value]="entryDateField()"
          (input)="onEntryDate($event)"
          (focus)="entryDateTouched = true"
        />
        <label for="setting-cap">Cap (blank: no cap)</label>
        <input
          id="setting-cap"
          data-testid="setting-cap"
          inputmode="decimal"
          [value]="capField()"
          (input)="onCap($event)"
          (focus)="capTouched = true"
        />
        <label for="setting-cap-from">Cap from, yyyy-MM-dd (blank: the sheet's today)</label>
        <input
          id="setting-cap-from"
          data-testid="setting-cap-from"
          [value]="fromField()['cap']"
          (input)="onFrom('cap', $event)"
        />
        <label for="setting-proof-threshold">Proof threshold (blank: none)</label>
        <input
          id="setting-proof-threshold"
          data-testid="setting-proof-threshold"
          inputmode="decimal"
          [value]="proofThresholdField()"
          (input)="onProofThreshold($event)"
          (focus)="proofThresholdTouched = true"
        />
        <label for="setting-proof-threshold-from">Proof threshold from, yyyy-MM-dd (blank: the sheet's today)</label>
        <input
          id="setting-proof-threshold-from"
          data-testid="setting-proof-threshold-from"
          [value]="fromField()['proof-threshold']"
          (input)="onFrom('proof-threshold', $event)"
        />
        <label for="setting-note-threshold">Note threshold (blank: none)</label>
        <input
          id="setting-note-threshold"
          data-testid="setting-note-threshold"
          inputmode="decimal"
          [value]="noteThresholdField()"
          (input)="onNoteThreshold($event)"
          (focus)="noteThresholdTouched = true"
        />
        <label for="setting-note-threshold-from">Note threshold from, yyyy-MM-dd (blank: the sheet's today)</label>
        <input
          id="setting-note-threshold-from"
          data-testid="setting-note-threshold-from"
          [value]="fromField()['note-threshold']"
          (input)="onFrom('note-threshold', $event)"
        />
        <label for="setting-review-threshold">Review threshold (blank: none)</label>
        <input
          id="setting-review-threshold"
          data-testid="setting-review-threshold"
          inputmode="decimal"
          [value]="reviewThresholdField()"
          (input)="onReviewThreshold($event)"
          (focus)="reviewThresholdTouched = true"
        />
        <label for="setting-review-threshold-from">Review threshold from, yyyy-MM-dd (blank: the sheet's today)</label>
        <input
          id="setting-review-threshold-from"
          data-testid="setting-review-threshold-from"
          [value]="fromField()['review-threshold']"
          (input)="onFrom('review-threshold', $event)"
        />
        <label for="setting-rounding">Rounding mode, half-up or half-even (blank: none)</label>
        <input
          id="setting-rounding"
          data-testid="setting-rounding"
          [value]="roundingField()"
          (input)="onRounding($event)"
          (focus)="roundingTouched = true"
        />
        <label for="setting-rounding-from">Rounding mode from, yyyy-MM-dd (blank: the sheet's today)</label>
        <input
          id="setting-rounding-from"
          data-testid="setting-rounding-from"
          [value]="fromField()['rounding']"
          (input)="onFrom('rounding', $event)"
        />
        <label for="setting-grace-days">Grace days (blank: off)</label>
        <input
          id="setting-grace-days"
          data-testid="setting-grace-days"
          inputmode="numeric"
          [value]="graceDaysField()"
          (input)="onGraceDays($event)"
          (focus)="graceDaysTouched = true"
        />
        <label for="setting-pot">Pot (blank: none)</label>
        <input
          id="setting-pot"
          data-testid="setting-pot"
          inputmode="decimal"
          [value]="potField()"
          (input)="onPot($event)"
          (focus)="potTouched = true"
        />
        <label for="setting-alert-threshold">Alert threshold (blank: off)</label>
        <input
          id="setting-alert-threshold"
          data-testid="setting-alert-threshold"
          inputmode="decimal"
          [value]="alertThresholdField()"
          (input)="onAlertThreshold($event)"
          (focus)="alertThresholdTouched = true"
        />
        <label for="setting-escalate-after">Escalate after, days since the previous reminder (blank: off)</label>
        <input
          id="setting-escalate-after"
          data-testid="setting-escalate-after"
          inputmode="numeric"
          [value]="escalateAfterField()"
          (input)="onEscalateAfter($event)"
          (focus)="escalateAfterTouched = true"
        />
        <label for="setting-proof-kinds">Proof kinds a claim above the proof threshold needs, comma separated: receipt, photo (blank: none)</label>
        <input
          id="setting-proof-kinds"
          data-testid="setting-proof-kinds"
          [value]="proofKindsField()"
          (input)="onProofKinds($event)"
          (focus)="proofKindsTouched = true"
        />
        <label for="setting-review-sla">Review SLA, days a claim may stay in review (blank: none)</label>
        <input
          id="setting-review-sla"
          data-testid="setting-review-sla"
          inputmode="numeric"
          [value]="reviewSlaField()"
          (input)="onReviewSla($event)"
          (focus)="reviewSlaTouched = true"
        />
        <label for="setting-pending-sla">Pending SLA, days a claim may stay pending (blank: none)</label>
        <input
          id="setting-pending-sla"
          data-testid="setting-pending-sla"
          inputmode="numeric"
          [value]="pendingSlaField()"
          (input)="onPendingSla($event)"
          (focus)="pendingSlaTouched = true"
        />
        <label for="setting-max-open">Maximum open or pending claims per person, a whole number (blank: none)</label>
        <input
          id="setting-max-open"
          data-testid="setting-max-open"
          inputmode="numeric"
          [value]="maxOpenField()"
          (input)="onMaxOpen($event)"
          (focus)="maxOpenTouched = true"
        />
        <label for="setting-score-mid">Mid score threshold, a whole number (blank: none)</label>
        <input
          id="setting-score-mid"
          data-testid="setting-score-mid"
          inputmode="numeric"
          [value]="scoreMidField()"
          (input)="onScoreMid($event)"
          (focus)="scoreMidTouched = true"
        />
        <label for="setting-score-high">High score threshold, a whole number (blank: none)</label>
        <input
          id="setting-score-high"
          data-testid="setting-score-high"
          inputmode="numeric"
          [value]="scoreHighField()"
          (input)="onScoreHigh($event)"
          (focus)="scoreHighTouched = true"
        />
        <label for="setting-score-log">Score log: on (blank: off)</label>
        <input
          id="setting-score-log"
          data-testid="setting-score-log"
          [value]="scoreLogField()"
          (input)="onScoreLog($event)"
          (focus)="scoreLogTouched = true"
        />
        <label for="setting-default-grade">Default grade of a new person: one of the sheet's grades (blank: A)</label>
        <input
          id="setting-default-grade"
          data-testid="setting-default-grade"
          [value]="defaultGradeField()"
          (input)="onDefaultGrade($event)"
          (focus)="defaultGradeTouched = true"
        />
        <label for="setting-fiscal-start-month">Fiscal year start month (1 to 12)</label>
        <input
          id="setting-fiscal-start-month"
          data-testid="setting-fiscal-start-month"
          inputmode="numeric"
          [value]="fiscalStartMonthField()"
          (input)="onFiscalStartMonth($event)"
          (focus)="fiscalStartMonthTouched = true"
        />
        <label for="setting-parent">Parent sheet id (blank: none)</label>
        <input
          id="setting-parent"
          data-testid="setting-parent"
          [value]="parentField()"
          (input)="onParent($event)"
          (focus)="parentTouched = true"
        />
        @for (a of permActions; track a) {
          <label [for]="'setting-perm-' + a">Roles that may {{ permVerb[a] }}, comma separated (blank: {{ permDefault[a] }})</label>
          <input
            [id]="'setting-perm-' + a"
            [attr.data-testid]="'setting-perm-' + a"
            [value]="permField()[a]"
            (input)="onPerm(a, $event)"
            (focus)="permTouched.add(a)"
          />
        }
        <button type="submit" data-testid="settings-save">Save settings</button>
        @if (settingsError()) {
          <p role="alert" data-testid="settings-error">{{ settingsError() }}</p>
        }
      </form>
      <table>
        <caption>Roles (any other name is a clerk)</caption>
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
      <form (submit)="saveRole($event)" aria-label="Assign role">
        <label for="role-form-user">User</label>
        <input id="role-form-user" data-testid="role-form-user" [value]="user()" (input)="onUser($event)" />
        <label for="role-form-role">Role (clerk, steward, viewer or restricted)</label>
        <input
          id="role-form-role"
          data-testid="role-form-role"
          list="role-form-roles"
          [value]="role()"
          (input)="onRole($event)"
        />
        <datalist id="role-form-roles">
          @for (r of roleNames; track r) {
            <option [value]="r"></option>
          }
        </datalist>
        <button type="submit" data-testid="role-form-submit">Assign role</button>
        @if (roleError()) {
          <p role="alert" data-testid="role-form-error">{{ roleError() }}</p>
        }
      </form>
    </section>
  `,
})
export class Settings {
  private readonly sheets = inject(SheetStore);
  protected readonly roleNames = ASSIGNABLE_ROLES;
  protected readonly clerkLimit = computed(() => this.sheets.current()?.clerkLimit ?? '');
  protected readonly roles = computed(() => this.sheets.current()?.roles ?? []);
  protected readonly floor = computed(() => this.sheets.current()?.floor ?? '');
  protected readonly terms = computed(() => String(this.sheets.current()?.terms ?? ''));
  protected readonly termsField = signal('');
  protected readonly grades = GRADES;
  protected readonly gradeTerms = computed(() => {
    const own = this.sheets.current()?.gradeTerms ?? {};
    return { A: own['A'] ?? '', B: own['B'] ?? '', C: own['C'] ?? '' } as Record<GradeKey, string>;
  });
  protected readonly gradeTermsField = signal<Record<GradeKey, string>>({ A: '', B: '', C: '' });
  /** The grades whose own terms were typed into since the last save. */
  private gradeTermsTouched = new Set<GradeKey>();
  protected readonly gradeGrace = computed(() => {
    const own = this.sheets.current()?.gradeGrace ?? {};
    return { A: own['A'] ?? '', B: own['B'] ?? '', C: own['C'] ?? '' } as Record<GradeKey, string>;
  });
  protected readonly gradeGraceField = signal<Record<GradeKey, string>>({ A: '', B: '', C: '' });
  /** The grades whose grace days were typed into (or focused) since the last save. */
  protected gradeGraceTouched = new Set<GradeKey>();
  protected readonly gradeProof = computed(() => {
    const own = this.sheets.current()?.gradeProof ?? {};
    return { A: own['A'] ?? '', B: own['B'] ?? '', C: own['C'] ?? '' } as Record<GradeKey, string>;
  });
  protected readonly gradeProofField = signal<Record<GradeKey, string>>({ A: '', B: '', C: '' });
  /** The grades whose own proof threshold was typed into (or focused) since the last save. */
  protected gradeProofTouched = new Set<GradeKey>();
  protected readonly gradeClerkLimit = computed(() => {
    const own = this.sheets.current()?.gradeClerkLimit ?? {};
    return { A: own['A'] ?? '', B: own['B'] ?? '', C: own['C'] ?? '' } as Record<GradeKey, string>;
  });
  protected readonly gradeClerkLimitField = signal<Record<GradeKey, string>>({ A: '', B: '', C: '' });
  /** The grades whose own clerk limit was typed into (or focused) since the last save. */
  protected gradeClerkLimitTouched = new Set<GradeKey>();
  protected readonly latePct = computed(() => this.sheets.current()?.latePct ?? '');
  protected readonly latePctField = signal('');
  private latePctTouched = false;
  protected readonly policyDate = computed(() => this.sheets.current()?.policyDate ?? '');
  protected readonly policyDateField = signal('');
  /** Typed into, or focused (clearing an already blank field types nothing yet means blank). */
  protected policyDateTouched = false;
  protected readonly periodNumberingFrom = computed(() => this.sheets.current()?.periodNumberingFrom ?? '');
  protected readonly periodNumberingFromField = signal('');
  protected periodNumberingFromTouched = false;
  protected readonly entryDate = computed(() => this.sheets.current()?.entryDate ?? '');
  protected readonly entryDateField = signal('');
  protected entryDateTouched = false;
  private termsTouched = false;
  protected readonly cap = computed(() => this.sheets.current()?.cap ?? '');
  protected readonly capField = signal('');
  protected capTouched = false;
  protected readonly proofThreshold = computed(() => this.sheets.current()?.proofThreshold ?? '');
  protected readonly proofThresholdField = signal('');
  protected proofThresholdTouched = false;
  protected readonly noteThreshold = computed(() => this.sheets.current()?.noteThreshold ?? '');
  protected readonly noteThresholdField = signal('');
  protected noteThresholdTouched = false;
  protected readonly reviewThreshold = computed(() => this.sheets.current()?.reviewThreshold ?? '');
  protected readonly reviewThresholdField = signal('');
  protected reviewThresholdTouched = false;
  protected readonly rounding = computed(() => this.sheets.current()?.rounding ?? '');
  protected readonly roundingField = signal('');
  protected roundingTouched = false;
  protected readonly graceDays = computed(() => this.sheets.current()?.graceDays ?? '');
  protected readonly graceDaysField = signal('');
  protected graceDaysTouched = false;
  protected readonly pot = computed(() => this.sheets.current()?.pot ?? '');
  protected readonly potField = signal('');
  protected potTouched = false;
  protected readonly alertThreshold = computed(() => this.sheets.current()?.alertThreshold ?? '');
  protected readonly alertThresholdField = signal('');
  protected alertThresholdTouched = false;
  protected readonly escalateAfter = computed(() => this.sheets.current()?.escalateAfter ?? '');
  protected readonly escalateAfterField = signal('');
  protected escalateAfterTouched = false;
  protected readonly proofKinds = computed(() => this.sheets.current()?.proofKinds ?? '');
  protected readonly proofKindsField = signal('');
  protected proofKindsTouched = false;
  protected readonly defaultGrade = computed(() => this.sheets.current()?.defaultGrade ?? '');
  protected readonly defaultGradeField = signal('');
  protected defaultGradeTouched = false;
  protected readonly reviewSla = computed(() => this.sheets.current()?.reviewSla ?? '');
  protected readonly reviewSlaField = signal('');
  protected readonly policyVersion = computed(() => this.sheets.current()?.policyVersion ?? '0');
  protected readonly policyLines = computed(() => this.sheets.current()?.policyLines ?? []);
  protected readonly policyShown = signal(false);

  /** Downloads the policy versions, oldest first, as a CSV file: each with its claims' count and the
   *  due of those that count, added up. */
  protected exportPolicy(): void {
    const rows = this.sheets.current()?.policyRows ?? [];
    downloadCsv([['version', 'from', 'key', 'value', 'claims', 'due-total'], ...rows],
      'policy-' + (this.sheetId() || 'sheet') + '.csv');
  }
  protected readonly pendingSla = computed(() => this.sheets.current()?.pendingSla ?? '');
  protected readonly pendingSlaField = signal('');
  protected pendingSlaTouched = false;
  protected reviewSlaTouched = false;
  protected readonly maxOpen = computed(() => this.sheets.current()?.maxOpen ?? '');
  protected readonly maxOpenField = signal('');
  protected maxOpenTouched = false;
  protected readonly scoreMid = computed(() => this.sheets.current()?.scoreMid ?? '');
  protected readonly scoreMidField = signal('');
  protected scoreMidTouched = false;
  protected readonly scoreHigh = computed(() => this.sheets.current()?.scoreHigh ?? '');
  protected readonly scoreHighField = signal('');
  protected scoreHighTouched = false;
  protected readonly scoreLog = computed(() => this.sheets.current()?.scoreLog ?? '');
  protected readonly scoreLogField = signal('');
  protected scoreLogTouched = false;
  protected readonly fiscalStartMonth = computed(() => this.sheets.current()?.fiscalStartMonth ?? '1');
  protected readonly fiscalStartMonthField = signal('');
  protected fiscalStartMonthTouched = false;
  protected readonly parent = computed(() => this.sheets.current()?.parent ?? '');
  protected readonly parentField = signal('');
  protected parentTouched = false;
  protected readonly permActions = PERM_ACTIONS;
  protected readonly permDefault = PERM_DEFAULT;
  protected readonly permVerb = PERM_VERB;
  protected readonly perms = computed(() => {
    const own = this.sheets.current()?.perms ?? {};
    const shown = { ...NO_PERMS };
    for (const a of PERM_ACTIONS) shown[a] = own[a] ?? '';
    return shown;
  });
  protected readonly permField = signal<Record<PermAction, string>>({ ...NO_PERMS });
  /** The permission entries typed into or focused since the last save: only those are saved. */
  protected permTouched = new Set<PermAction>();
  protected readonly limit = signal('');
  protected readonly floorField = signal('');
  /** Which settings were typed into since the last save: only those are saved. */
  private limitTouched = false;
  private floorTouched = false;
  /** Each dated setting's from-date field. */
  protected readonly fromField = signal<Record<DatedKey, string>>({ ...NO_FROM });
  protected readonly settingsError = signal('');
  protected readonly user = signal('');
  protected readonly role = signal('');
  protected readonly roleError = signal('');
  private readonly sheetId = computed(() => this.sheets.current()?.id ?? '');
  /** A submit is waiting for its answer: another submit meanwhile is ignored. */
  private busy = false;
  /** A settings save asked for while another was waiting: made once that one is answered. */
  private resubmit = false;

  constructor() {
    // A different sheet empties the forms; the limit field starts at the sheet's limit.
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.limit.set(this.clerkLimit());
        this.floorField.set(this.floor());
        this.termsField.set(this.terms());
        this.gradeTermsField.set(this.gradeTerms());
        this.gradeTermsTouched = new Set();
        this.gradeGraceField.set(this.gradeGrace());
        this.gradeGraceTouched = new Set();
        this.gradeProofField.set(this.gradeProof());
        this.gradeProofTouched = new Set();
        this.gradeClerkLimitField.set(this.gradeClerkLimit());
        this.gradeClerkLimitTouched = new Set();
        this.latePctField.set(this.latePct());
        this.latePctTouched = false;
        this.policyDateField.set(this.policyDate());
        this.policyDateTouched = false;
        this.periodNumberingFromField.set(this.periodNumberingFrom());
        this.periodNumberingFromTouched = false;
        this.entryDateField.set(this.entryDate());
        this.entryDateTouched = false;
        this.limitTouched = false;
        this.floorTouched = false;
        this.termsTouched = false;
        this.capField.set(this.cap());
        this.capTouched = false;
        this.proofThresholdField.set(this.proofThreshold());
        this.proofThresholdTouched = false;
        this.noteThresholdField.set(this.noteThreshold());
        this.noteThresholdTouched = false;
        this.reviewThresholdField.set(this.reviewThreshold());
        this.reviewThresholdTouched = false;
        this.roundingField.set(this.rounding());
        this.roundingTouched = false;
        this.graceDaysField.set(this.graceDays());
        this.graceDaysTouched = false;
        this.potField.set(this.pot());
        this.potTouched = false;
        this.alertThresholdField.set(this.alertThreshold());
        this.alertThresholdTouched = false;
        this.escalateAfterField.set(this.escalateAfter());
        this.escalateAfterTouched = false;
        this.reviewSlaField.set(this.reviewSla());
        this.reviewSlaTouched = false;
        this.pendingSlaField.set(this.pendingSla());
        this.pendingSlaTouched = false;
        this.maxOpenField.set(this.maxOpen());
        this.maxOpenTouched = false;
        this.scoreMidField.set(this.scoreMid());
        this.scoreMidTouched = false;
        this.scoreHighField.set(this.scoreHigh());
        this.scoreHighTouched = false;
        this.scoreLogField.set(this.scoreLog());
        this.scoreLogTouched = false;
        this.proofKindsField.set(this.proofKinds());
        this.proofKindsTouched = false;
        this.defaultGradeField.set(this.defaultGrade());
        this.defaultGradeTouched = false;
        this.fiscalStartMonthField.set(this.fiscalStartMonth());
        this.fiscalStartMonthTouched = false;
        this.parentField.set(this.parent());
        this.parentTouched = false;
        this.fromField.set({ ...NO_FROM });
        this.permField.set(this.perms());
        this.permTouched = new Set();
        this.settingsError.set('');
        this.user.set('');
        this.role.set('');
        this.roleError.set('');
      });
    });
  }

  protected onLimit(e: Event): void {
    this.limit.set((e.target as HTMLInputElement).value);
    this.limitTouched = true;
    this.settingsError.set('');
  }

  protected onFloor(e: Event): void {
    this.floorField.set((e.target as HTMLInputElement).value);
    this.floorTouched = true;
    this.settingsError.set('');
  }

  protected onTerms(e: Event): void {
    this.termsField.set((e.target as HTMLInputElement).value);
    this.termsTouched = true;
    this.settingsError.set('');
  }

  protected onGradeTerms(grade: GradeKey, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.gradeTermsField.update((f) => ({ ...f, [grade]: value }));
    this.gradeTermsTouched.add(grade);
    this.settingsError.set('');
  }

  protected onGradeGrace(grade: GradeKey, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.gradeGraceField.update((f) => ({ ...f, [grade]: value }));
    this.gradeGraceTouched.add(grade);
    this.settingsError.set('');
  }

  protected onGradeProof(grade: GradeKey, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.gradeProofField.update((f) => ({ ...f, [grade]: value }));
    this.gradeProofTouched.add(grade);
    this.settingsError.set('');
  }

  protected onGradeClerkLimit(grade: GradeKey, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.gradeClerkLimitField.update((f) => ({ ...f, [grade]: value }));
    this.gradeClerkLimitTouched.add(grade);
    this.settingsError.set('');
  }

  protected onLatePct(e: Event): void {
    this.latePctField.set((e.target as HTMLInputElement).value);
    this.latePctTouched = true;
    this.settingsError.set('');
  }

  protected onPolicyDate(e: Event): void {
    this.policyDateField.set((e.target as HTMLInputElement).value);
    this.policyDateTouched = true;
    this.settingsError.set('');
  }

  protected onPeriodNumberingFrom(e: Event): void {
    this.periodNumberingFromField.set((e.target as HTMLInputElement).value);
    this.periodNumberingFromTouched = true;
    this.settingsError.set('');
  }

  protected onEntryDate(e: Event): void {
    this.entryDateField.set((e.target as HTMLInputElement).value);
    this.entryDateTouched = true;
    this.settingsError.set('');
  }

  protected onCap(e: Event): void {
    this.capField.set((e.target as HTMLInputElement).value);
    this.capTouched = true;
    this.settingsError.set('');
  }

  protected onProofThreshold(e: Event): void {
    this.proofThresholdField.set((e.target as HTMLInputElement).value);
    this.proofThresholdTouched = true;
    this.settingsError.set('');
  }

  protected onNoteThreshold(e: Event): void {
    this.noteThresholdField.set((e.target as HTMLInputElement).value);
    this.noteThresholdTouched = true;
    this.settingsError.set('');
  }

  protected onReviewThreshold(e: Event): void {
    this.reviewThresholdField.set((e.target as HTMLInputElement).value);
    this.reviewThresholdTouched = true;
    this.settingsError.set('');
  }

  protected onRounding(e: Event): void {
    this.roundingField.set((e.target as HTMLInputElement).value);
    this.roundingTouched = true;
    this.settingsError.set('');
  }

  protected onGraceDays(e: Event): void {
    this.graceDaysField.set((e.target as HTMLInputElement).value);
    this.graceDaysTouched = true;
    this.settingsError.set('');
  }

  protected onDefaultGrade(e: Event): void {
    this.defaultGradeField.set((e.target as HTMLInputElement).value);
    this.defaultGradeTouched = true;
    this.settingsError.set('');
  }

  protected onProofKinds(e: Event): void {
    this.proofKindsField.set((e.target as HTMLInputElement).value);
    this.proofKindsTouched = true;
    this.settingsError.set('');
  }

  protected onScoreMid(e: Event): void {
    this.scoreMidField.set((e.target as HTMLInputElement).value);
    this.scoreMidTouched = true;
    this.settingsError.set('');
  }

  protected onScoreLog(e: Event): void {
    this.scoreLogField.set((e.target as HTMLInputElement).value);
    this.scoreLogTouched = true;
    this.settingsError.set('');
  }

  protected onScoreHigh(e: Event): void {
    this.scoreHighField.set((e.target as HTMLInputElement).value);
    this.scoreHighTouched = true;
    this.settingsError.set('');
  }

  protected onMaxOpen(e: Event): void {
    this.maxOpenField.set((e.target as HTMLInputElement).value);
    this.maxOpenTouched = true;
  }

  protected onPendingSla(e: Event): void {
    this.pendingSlaField.set((e.target as HTMLInputElement).value);
    this.pendingSlaTouched = true;
  }

  protected onReviewSla(e: Event): void {
    this.reviewSlaField.set((e.target as HTMLInputElement).value);
    this.reviewSlaTouched = true;
  }

  protected onEscalateAfter(e: Event): void {
    this.escalateAfterField.set((e.target as HTMLInputElement).value);
    this.escalateAfterTouched = true;
    this.settingsError.set('');
  }

  protected onAlertThreshold(e: Event): void {
    this.alertThresholdField.set((e.target as HTMLInputElement).value);
    this.alertThresholdTouched = true;
    this.settingsError.set('');
  }

  protected onPot(e: Event): void {
    this.potField.set((e.target as HTMLInputElement).value);
    this.potTouched = true;
    this.settingsError.set('');
  }

  protected onFiscalStartMonth(e: Event): void {
    this.fiscalStartMonthField.set((e.target as HTMLInputElement).value);
    this.fiscalStartMonthTouched = true;
    this.settingsError.set('');
  }

  protected onParent(e: Event): void {
    this.parentField.set((e.target as HTMLInputElement).value);
    this.parentTouched = true;
    this.settingsError.set('');
  }

  protected onPerm(action: PermAction, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.permField.update((f) => ({ ...f, [action]: value }));
    this.permTouched.add(action);
    this.settingsError.set('');
  }

  protected onFrom(key: DatedKey, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.fromField.update((f) => ({ ...f, [key]: value }));
    this.settingsError.set('');
  }

  protected gradeKey(g: GradeKey): DatedKey {
    return `terms-${g}`;
  }

  protected graceKey(g: GradeKey): DatedKey {
    return `grace-${g}`;
  }

  protected clerkLimitKey(g: GradeKey): DatedKey {
    return `clerk-limit-${g}`;
  }

  protected proofKey(g: GradeKey): DatedKey {
    return `proof-threshold-${g}`;
  }

  protected onUser(e: Event): void {
    this.user.set((e.target as HTMLInputElement).value);
    this.roleError.set('');
  }

  protected onRole(e: Event): void {
    this.role.set((e.target as HTMLInputElement).value);
    this.roleError.set('');
  }

  protected async saveSettings(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy) {
      // A save is waiting for its answer: this one is made once that answer is in.
      this.resubmit = true;
      return;
    }
    await this.once(async () => {
      this.settingsError.set('');
      const limit = this.limit().trim();
      if (this.limitTouched && limit !== '' && !LIMIT.test(limit)) {
        this.settingsError.set('The clerk limit must be a number of 0.00 or more, with up to two decimals, or blank.');
        return;
      }
      const floor = this.floorField().trim();
      if (this.floorTouched && floor !== '' && !LIMIT.test(floor)) {
        this.settingsError.set('The floor must be a number of 0.00 or more, with up to two decimals (blank: 1.00).');
        return;
      }
      const terms = this.termsField().trim();
      if (this.termsTouched && terms !== '' && !DAYS.test(terms)) {
        this.settingsError.set('The terms must be a whole number of days, 0 or more (blank: 14).');
        return;
      }
      for (const g of this.gradeTermsTouched) {
        const days = this.gradeTermsField()[g].trim();
        if (days !== '' && !DAYS.test(days)) {
          this.settingsError.set(`The terms for grade ${g} must be a whole number of days, 0 or more (blank: the sheet's terms).`);
          return;
        }
      }
      for (const g of this.gradeGraceTouched) {
        const days = this.gradeGraceField()[g].trim();
        if (days !== '' && !DAYS.test(days)) {
          this.settingsError.set(`The grace days for grade ${g} must be a whole number of days, 0 or more, or blank for none.`);
          return;
        }
      }
      for (const g of this.gradeProofTouched) {
        const value = this.gradeProofField()[g].trim();
        if (value !== '' && !LIMIT.test(value)) {
          this.settingsError.set(`The proof threshold for grade ${g} must be a number of 0.00 or more, with up to two decimals, or blank for none.`);
          return;
        }
      }
      for (const g of this.gradeClerkLimitTouched) {
        const value = this.gradeClerkLimitField()[g].trim();
        if (value !== '' && !LIMIT.test(value)) {
          this.settingsError.set(`The clerk limit for grade ${g} must be a number of 0.00 or more, with up to two decimals, or blank for none.`);
          return;
        }
      }
      const latePct = this.latePctField().trim();
      if (this.latePctTouched && latePct !== '' && !PCT.test(latePct)) {
        this.settingsError.set('The late percent must be a number of 0.00 or more, with up to two decimals (blank: 0.00).');
        return;
      }
      const policyDate = this.policyDateField().trim();
      if (this.policyDateTouched && policyDate !== '' && !DATE.test(policyDate)) {
        this.settingsError.set("The policy date must be a date (yyyy-MM-dd), or blank for the sheet's today.");
        return;
      }
      const periodNumberingFrom = this.periodNumberingFromField().trim();
      if (this.periodNumberingFromTouched && periodNumberingFrom !== '' && !DATE.test(periodNumberingFrom)) {
        this.settingsError.set('Period numbering from must be a date (yyyy-MM-dd), or blank for off.');
        return;
      }
      const entryDate = this.entryDateField().trim();
      if (this.entryDateTouched && entryDate !== '' && !DATE.test(entryDate)) {
        this.settingsError.set('The entry date must be a date (yyyy-MM-dd), or blank for off.');
        return;
      }
      const cap = this.capField().trim();
      if (this.capTouched && cap !== '' && !LIMIT.test(cap)) {
        this.settingsError.set('The cap must be a number of 0.00 or more, with up to two decimals, or blank.');
        return;
      }
      const proofThreshold = this.proofThresholdField().trim();
      if (this.proofThresholdTouched && proofThreshold !== '' && !LIMIT.test(proofThreshold)) {
        this.settingsError.set('The proof threshold must be a number of 0.00 or more, with up to two decimals, or blank.');
        return;
      }
      const noteThreshold = this.noteThresholdField().trim();
      if (this.noteThresholdTouched && noteThreshold !== '' && !LIMIT.test(noteThreshold)) {
        this.settingsError.set('The note threshold must be a number of 0.00 or more, with up to two decimals, or blank.');
        return;
      }
      const reviewThreshold = this.reviewThresholdField().trim();
      if (this.reviewThresholdTouched && reviewThreshold !== '' && !LIMIT.test(reviewThreshold)) {
        this.settingsError.set('The review threshold must be a number of 0.00 or more, with up to two decimals, or blank for none.');
        return;
      }
      const rounding = this.roundingField().trim();
      if (this.roundingTouched && rounding !== '' && rounding !== 'half-up' && rounding !== 'half-even') {
        this.settingsError.set('The rounding mode must be half-up or half-even, or blank for none.');
        return;
      }
      const graceDays = this.graceDaysField().trim();
      if (this.graceDaysTouched && graceDays !== '' && !DAYS.test(graceDays)) {
        this.settingsError.set('The grace days must be a whole number of days, 0 or more, or blank for off.');
        return;
      }
      const alertThreshold = this.alertThresholdField().trim();
      if (this.alertThresholdTouched && alertThreshold !== '' && !LIMIT.test(alertThreshold)) {
        this.settingsError.set('The alert threshold must be a number of 0.00 or more, with up to two decimals, or blank for off.');
        return;
      }
      const escalateAfter = this.escalateAfterField().trim();
      if (this.escalateAfterTouched && escalateAfter !== '' && !DAYS.test(escalateAfter)) {
        this.settingsError.set('The escalation gap must be a whole number of days, 0 or more, or blank for off.');
        return;
      }
      const reviewSla = this.reviewSlaField().trim();
      if (this.reviewSlaTouched && reviewSla !== '' && !DAYS.test(reviewSla)) {
        this.settingsError.set('The review SLA must be a whole number of days, 0 or more, or blank for none.');
        return;
      }
      const pendingSla = this.pendingSlaField().trim();
      if (this.pendingSlaTouched && pendingSla !== '' && !DAYS.test(pendingSla)) {
        this.settingsError.set('The pending SLA must be a whole number of days, 0 or more, or blank for none.');
        return;
      }
      const maxOpen = this.maxOpenField().trim();
      if (this.maxOpenTouched && maxOpen !== '' && !DAYS.test(maxOpen)) {
        this.settingsError.set('The maximum of open claims must be a whole number, 0 or more, or blank for none.');
        return;
      }
      const scoreMid = this.scoreMidField().trim();
      if (this.scoreMidTouched && scoreMid !== '' && !/^-?\d{1,9}$/.test(scoreMid)) {
        this.settingsError.set('The mid score threshold must be a whole number, or blank for none.');
        return;
      }
      const scoreHigh = this.scoreHighField().trim();
      if (this.scoreHighTouched && scoreHigh !== '' && !/^-?\d{1,9}$/.test(scoreHigh)) {
        this.settingsError.set('The high score threshold must be a whole number, or blank for none.');
        return;
      }
      const scoreLog = this.scoreLogField().trim().toLowerCase();
      if (this.scoreLogTouched && scoreLog !== '' && scoreLog !== 'on') {
        this.settingsError.set('The score log must be on, or blank for off.');
        return;
      }
      const proofKinds = this.proofKindsField().trim();
      if (
        this.proofKindsTouched &&
        proofKinds !== '' &&
        !proofKinds.split(',').every((k) => PROOF_KINDS.includes(k.trim().toLowerCase()))
      ) {
        this.settingsError.set('The proof kinds must be receipt or photo, comma separated, or blank for none.');
        return;
      }
      const defaultGrade = this.defaultGradeField().trim();
      if (this.defaultGradeTouched && defaultGrade !== '' && !(this.sheets.current()?.grades ?? ['A', 'B', 'C']).includes(defaultGrade)) {
        this.settingsError.set("The default grade must be one of the sheet's grades, or blank for A.");
        return;
      }
      const pot = this.potField().trim();
      if (this.potTouched && pot !== '' && !LIMIT.test(pot)) {
        this.settingsError.set('The pot must be a number of 0.00 or more, with up to two decimals, or blank for none.');
        return;
      }
      const fiscalStartMonth = this.fiscalStartMonthField().trim();
      if (
        this.fiscalStartMonthTouched &&
        !(/^\d{1,2}$/.test(fiscalStartMonth) && +fiscalStartMonth >= 1 && +fiscalStartMonth <= 12)
      ) {
        this.settingsError.set('The fiscal year start month must be a whole month, 1 to 12.');
        return;
      }
      for (const a of this.permTouched) {
        const roles = this.permField()[a].trim();
        if (roles !== '' && !roles.split(',').every((r) => ROLES.includes(r.trim().toLowerCase()))) {
          this.settingsError.set(`The roles that may ${a} must be clerk or steward, comma separated, or blank for the standing rule.`);
          return;
        }
      }
      // Save the settings typed into; with none, the clerk limit as shown.
      const settings: SettingsChange = {};
      if (
        this.limitTouched ||
        (!this.floorTouched && !this.termsTouched && !this.latePctTouched && !this.policyDateTouched &&
          !this.periodNumberingFromTouched && this.gradeTermsTouched.size === 0 && !this.capTouched &&
          !this.proofThresholdTouched && !this.noteThresholdTouched && !this.reviewThresholdTouched && !this.roundingTouched && this.permTouched.size === 0 &&
          !this.graceDaysTouched && !this.entryDateTouched && this.gradeGraceTouched.size === 0 &&
          this.gradeProofTouched.size === 0 && !this.potTouched && !this.alertThresholdTouched && !this.escalateAfterTouched && !this.reviewSlaTouched && !this.pendingSlaTouched && !this.maxOpenTouched && !this.scoreMidTouched && !this.scoreHighTouched && !this.scoreLogTouched && !this.proofKindsTouched && !this.defaultGradeTouched && !this.parentTouched &&
          !this.fiscalStartMonthTouched && this.gradeClerkLimitTouched.size === 0)
      ) {
        settings.clerkLimit = limit;
      }
      if (this.floorTouched) settings.floor = floor;
      if (this.capTouched) settings.cap = cap;
      if (this.proofThresholdTouched) settings.proofThreshold = proofThreshold;
      if (this.noteThresholdTouched) settings.noteThreshold = noteThreshold;
      if (this.reviewThresholdTouched) settings.reviewThreshold = reviewThreshold;
      if (this.roundingTouched) settings.rounding = rounding;
      if (this.termsTouched) settings.terms = terms;
      if (this.latePctTouched) settings.latePct = latePct;
      if (this.policyDateTouched) settings.policyDate = policyDate;
      if (this.periodNumberingFromTouched) settings.periodNumberingFrom = periodNumberingFrom;
      if (this.graceDaysTouched) settings.graceDays = graceDays;
      if (this.potTouched) settings.pot = pot;
      if (this.alertThresholdTouched) settings.alertThreshold = alertThreshold;
      if (this.escalateAfterTouched) settings.escalateAfter = escalateAfter;
      if (this.reviewSlaTouched) settings.reviewSla = reviewSla;
      if (this.pendingSlaTouched) settings.pendingSla = pendingSla;
      if (this.maxOpenTouched) settings.maxOpen = maxOpen;
      if (this.scoreMidTouched) settings.scoreMid = scoreMid;
      if (this.scoreHighTouched) settings.scoreHigh = scoreHigh;
      if (this.scoreLogTouched) settings.scoreLog = scoreLog;
      if (this.proofKindsTouched) settings.proofKinds = proofKinds;
      if (this.defaultGradeTouched) settings.defaultGrade = defaultGrade;
      if (this.parentTouched) settings.parent = this.parentField().trim();
      if (this.fiscalStartMonthTouched) settings.fiscalStartMonth = fiscalStartMonth;
      if (this.entryDateTouched) settings.entryDate = entryDate;
      for (const g of this.gradeTermsTouched) {
        settings[`terms${g}`] = this.gradeTermsField()[g].trim();
      }
      for (const g of this.gradeGraceTouched) {
        settings[`grace${g}`] = this.gradeGraceField()[g].trim();
      }
      for (const g of this.gradeProofTouched) {
        settings[`proofThreshold${g}`] = this.gradeProofField()[g].trim();
      }
      for (const g of this.gradeClerkLimitTouched) {
        settings[`clerkLimit${g}`] = this.gradeClerkLimitField()[g].trim();
      }
      for (const a of this.permTouched) {
        settings[PERM_FIELD[a]] = this.permField()[a].trim();
      }
      // Each dated setting saved carries its from-date, when one is given.
      const saved: Record<DatedKey, boolean> = {
        'clerk-limit': settings.clerkLimit !== undefined,
        floor: settings.floor !== undefined,
        terms: settings.terms !== undefined,
        'terms-A': settings.termsA !== undefined,
        'terms-B': settings.termsB !== undefined,
        'terms-C': settings.termsC !== undefined,
        'late-pct': settings.latePct !== undefined,
        cap: settings.cap !== undefined,
        'proof-threshold': settings.proofThreshold !== undefined,
        'note-threshold': settings.noteThreshold !== undefined,
        'review-threshold': settings.reviewThreshold !== undefined,
        'grace-A': settings.graceA !== undefined,
        'grace-B': settings.graceB !== undefined,
        'grace-C': settings.graceC !== undefined,
        'proof-threshold-A': settings.proofThresholdA !== undefined,
        'proof-threshold-B': settings.proofThresholdB !== undefined,
        'proof-threshold-C': settings.proofThresholdC !== undefined,
        rounding: settings.rounding !== undefined,
        'clerk-limit-A': settings.clerkLimitA !== undefined,
        'clerk-limit-B': settings.clerkLimitB !== undefined,
        'clerk-limit-C': settings.clerkLimitC !== undefined,
      };
      for (const key of DATED) {
        const from = this.fromField()[key].trim();
        if (!saved[key] || from === '') continue;
        if (!DATE.test(from)) {
          this.settingsError.set(`The from-date of the ${key} must be a date (yyyy-MM-dd), or blank for the sheet's today.`);
          return;
        }
        settings[FROM_FIELD[key]] = from;
      }
      try {
        const sent = this.editState();
        await this.sheets.saveSettings(settings);
        const typedMeanwhile = this.editState();
        this.limitTouched = false;
        this.floorTouched = false;
        this.termsTouched = false;
        this.capTouched = false;
        this.capField.set(this.cap());
        this.proofThresholdTouched = false;
        this.proofThresholdField.set(this.proofThreshold());
        this.noteThresholdTouched = false;
        this.noteThresholdField.set(this.noteThreshold());
        this.reviewThresholdTouched = false;
        this.reviewThresholdField.set(this.reviewThreshold());
        this.roundingTouched = false;
        this.roundingField.set(this.rounding());
        this.latePctTouched = false;
        this.policyDateTouched = false;
        this.periodNumberingFromTouched = false;
        this.periodNumberingFromField.set(this.periodNumberingFrom());
        this.entryDateTouched = false;
        this.entryDateField.set(this.entryDate());
        this.latePctField.set(this.latePct());
        this.policyDateField.set(this.policyDate());
        this.limit.set(this.clerkLimit());
        this.floorField.set(this.floor());
        this.termsField.set(this.terms());
        this.gradeTermsTouched = new Set();
        this.gradeTermsField.set(this.gradeTerms());
        this.gradeGraceTouched = new Set();
        this.gradeGraceField.set(this.gradeGrace());
        this.gradeProofTouched = new Set();
        this.gradeProofField.set(this.gradeProof());
        this.gradeClerkLimitTouched = new Set();
        this.gradeClerkLimitField.set(this.gradeClerkLimit());
        this.fromField.set({ ...NO_FROM });
        this.permTouched = new Set();
        this.permField.set(this.perms());
        this.graceDaysTouched = false;
        this.graceDaysField.set(this.graceDays());
        this.potTouched = false;
        this.potField.set(this.pot());
        this.alertThresholdTouched = false;
        this.alertThresholdField.set(this.alertThreshold());
        this.escalateAfterTouched = false;
        this.escalateAfterField.set(this.escalateAfter());
        this.reviewSlaTouched = false;
        this.reviewSlaField.set(this.reviewSla());
        this.pendingSlaTouched = false;
        this.pendingSlaField.set(this.pendingSla());
        this.maxOpenTouched = false;
        this.maxOpenField.set(this.maxOpen());
        this.scoreMidTouched = false;
        this.scoreMidField.set(this.scoreMid());
        this.scoreHighTouched = false;
        this.scoreHighField.set(this.scoreHigh());
        this.scoreLogTouched = false;
        this.scoreLogField.set(this.scoreLog());
        this.proofKindsTouched = false;
        this.proofKindsField.set(this.proofKinds());
        this.defaultGradeTouched = false;
        this.defaultGradeField.set(this.defaultGrade());
        this.fiscalStartMonthTouched = false;
        this.fiscalStartMonthField.set(this.fiscalStartMonth());
        this.parentTouched = false;
        this.parentField.set(this.parent());
        this.keepEdits(sent, typedMeanwhile);
      } catch (err) {
        this.settingsError.set(reasonOf(err, 'The settings could not be saved.'));
      }
    });
    if (this.resubmit) {
      this.resubmit = false;
      await this.saveSettings(e);
    }
  }

  /** The form's fields and which of them were typed into, as they stand now. */
  private editState(): Map<string, unknown> {
    const state = new Map<string, unknown>();
    for (const [key, value] of Object.entries(this as Record<string, unknown>)) {
      if (key.endsWith('Touched')) {
        state.set(key, value instanceof Set ? new Set(value) : value);
      } else if ((key.endsWith('Field') || key === 'limit') && isSignal(value)) {
        state.set(key, JSON.stringify(value()));
      }
    }
    return state;
  }

  /** Put back what was typed while a save was waiting for its answer, which the save cleared. */
  private keepEdits(sent: Map<string, unknown>, meanwhile: Map<string, unknown>): void {
    const self = this as Record<string, unknown>;
    for (const [key, now] of meanwhile) {
      const before = sent.get(key);
      if (now instanceof Set && before instanceof Set) {
        const current = self[key] as Set<unknown>;
        for (const item of now) if (!before.has(item)) current.add(item);
      } else if (typeof now === 'boolean') {
        if (now && !before) self[key] = true;
      } else if (now !== before) {
        (self[key] as WritableSignal<unknown>).set(JSON.parse(now as string));
      }
    }
  }

  protected async saveRole(e: Event): Promise<void> {
    e.preventDefault();
    await this.once(async () => {
      this.roleError.set('');
      const user = this.user().trim();
      const role = this.role().trim().toLowerCase();
      if (user === '') {
        this.roleError.set('Give the user name a role is for.');
        return;
      }
      if (!ASSIGNABLE_ROLES.includes(role)) {
        this.roleError.set('The role must be clerk, steward, viewer or restricted.');
        return;
      }
      try {
        await this.sheets.setRole(user, role);
        this.user.set('');
        this.role.set('');
      } catch (err) {
        this.roleError.set(reasonOf(err, 'The role could not be assigned.'));
      }
    });
  }

  private async once(work: () => Promise<void>): Promise<void> {
    if (this.busy) return;
    this.busy = true;
    try {
      await work();
    } finally {
      this.busy = false;
    }
  }
}
