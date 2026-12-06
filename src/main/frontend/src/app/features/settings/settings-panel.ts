import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { Rates } from '../../core/rates';
import { Session } from '../../core/session';
import { Grades } from '../../core/grades';
import {
  CAP_PATTERN,
  POT_PATTERN,
  ALERT_THRESHOLD_PATTERN,
  FISCAL_START_MONTH_PATTERN,
  FLOOR_PATTERN,
  ROUNDING_PATTERN,
  GRACE_DAYS_PATTERN,
  SCORE_THRESHOLD_PATTERN,
  PROOF_KINDS,
  LATE_PCT_PATTERN,
  LIMIT_PATTERN,
  DEFAULT_PERMISSIONS,
  PERMISSION_ACTIONS,
  PERMISSION_PATTERN,
  POLICY_DATE_PATTERN,
  PROOF_THRESHOLD_PATTERN,
  NOTE_THRESHOLD_PATTERN,
  REVIEW_THRESHOLD_PATTERN,
  ROLES,
  Settings,
  TERMS_PATTERN,
} from '../../core/settings';

// The sheet's settings: the clerk limit (a clerk settles only claims whose due is at or below it)
// and the role assigned to each user name (clerk by default, steward, or viewer — who sees everything and changes nothing).
@Component({
  selector: 'app-settings-panel',
  template: `
    <section aria-labelledby="settings-heading">
      <h2 id="settings-heading">Settings</h2>
      <p>
        Clerk limit:
        <span data-testid="setting-clerk-limit-current">{{ settings.current().clerkLimit }}</span>
        @if (!settings.current().clerkLimit) {
          <span>(no limit)</span>
        }
      </p>
      @for (g of grades(); track g) {
        <p>
          Clerk limit for grade {{ g }}:
          <span [attr.data-testid]="'setting-clerk-limit-' + g + '-current'">{{ settings.clerkLimitFor(g) }}</span>
          @if (!settings.clerkLimitFor(g)) {
            <span>(the sheet's)</span>
          }
        </p>
      }
      <p>
        Floor:
        <span data-testid="setting-floor-current">{{ settings.current().floor }}</span>
      </p>
      <p>
        Terms (days):
        <span data-testid="setting-terms-current">{{ settings.current().terms }}</span>
      </p>
      @for (g of grades(); track g) {
        <p>
          Terms for grade {{ g }} (days):
          <span [attr.data-testid]="'setting-terms-' + g + '-current'">{{ settings.termsFor(g) }}</span>
          @if (!settings.current().gradeTerms?.[g]) {
            <span>(the sheet's terms)</span>
          }
        </p>
      }
      @for (g of grades(); track g) {
        <p>
          Grace for grade {{ g }} (days):
          <span [attr.data-testid]="'setting-grace-' + g + '-current'">{{ settings.graceFor(g) }}</span>
          @if (!settings.graceFor(g)) {
            <span>(none)</span>
          }
        </p>
      }
      <p>
        Late percent:
        <span data-testid="setting-late-pct-current">{{ settings.current().latePct }}</span>
      </p>
      <p>
        Policy date:
        <span data-testid="setting-policy-date-current">{{ settings.current().policyDate }}</span>
        @if (!settings.current().policyDate) {
          <span>(the sheet's today)</span>
        }
      </p>
      <p>
        Period numbering from:
        <span data-testid="setting-period-numbering-from-current">{{ settings.current().periodNumberingFrom }}</span>
        @if (!settings.current().periodNumberingFrom) {
          <span>(off)</span>
        }
      </p>
      <p>
        Entry date:
        <span data-testid="setting-entry-date-current">{{ settings.current().entryDate ?? '' }}</span>
        @if (!settings.current().entryDate) {
          <span>(off: a new claim takes the sheet's today)</span>
        }
      </p>
      <p>
        Grace days:
        <span data-testid="setting-grace-days-current">{{ settings.current().graceDays ?? '' }}</span>
        @if (!settings.current().graceDays) {
          <span>(off)</span>
        }
      </p>
      <p>
        Escalation gap (days):
        <span data-testid="setting-escalate-after-current">{{ settings.current().escalateAfter ?? '' }}</span>
        @if (!settings.current().escalateAfter) {
          <span>(off)</span>
        }
      </p>
      <p>
        Review SLA (days):
        <span data-testid="setting-review-sla-current">{{ settings.current().reviewSla ?? '' }}</span>
        @if (!settings.current().reviewSla) {
          <span>(none)</span>
        }
      </p>
      <p>
        Pending SLA (days):
        <span data-testid="setting-pending-sla-current">{{ settings.current().pendingSla ?? '' }}</span>
        @if (!settings.current().pendingSla) {
          <span>(none)</span>
        }
      </p>
      <p>
        Max open claims per person:
        <span data-testid="setting-max-open-current">{{ settings.current().maxOpen ?? '' }}</span>
        @if (!settings.current().maxOpen) {
          <span>(none)</span>
        }
      </p>
      <p>
        Score mid:
        <span data-testid="setting-score-mid-current">{{ settings.current().scoreMid ?? '' }}</span>
        — high:
        <span data-testid="setting-score-high-current">{{ settings.current().scoreHigh ?? '' }}</span>
        — log:
        <span data-testid="setting-score-log-current">{{ settings.current().scoreLog ?? '' }}</span>
      </p>
      <p>
        Proof kinds:
        <span data-testid="setting-proof-kinds-current">{{ settings.current().proofKinds ?? '' }}</span>
        @if (!settings.current().proofKinds) {
          <span>(none)</span>
        }
      </p>
      <p>
        Parent sheet:
        <span data-testid="setting-parent-current">{{ settings.current().parent ?? '' }}</span>
        @if (!settings.current().parent) {
          <span>(none)</span>
        }
      </p>
      <p>
        Fiscal year starts in month:
        <span data-testid="setting-fiscal-start-month-current">{{ settings.current().fiscalStartMonth || '1' }}</span>
      </p>
      <p>
        Alert threshold:
        <span data-testid="setting-alert-threshold-current">{{ settings.current().alertThreshold ?? '' }}</span>
        @if (!settings.current().alertThreshold) {
          <span>(off)</span>
        }
      </p>
      <p>
        Default grade:
        <span data-testid="setting-default-grade-current">{{ settings.current().defaultGrade ?? '' }}</span>
        @if (!settings.current().defaultGrade) {
          <span>(A)</span>
        }
      </p>
      <p>
        Pot:
        <span data-testid="setting-pot-current">{{ settings.current().pot ?? '' }}</span>
        @if (!settings.current().pot) {
          <span>(none)</span>
        }
      </p>
      <p>
        Rounding mode:
        <span data-testid="setting-rounding-current">{{ settings.current().rounding ?? '' }}</span>
        @if (!settings.current().rounding) {
          <span>(none: by the policy date)</span>
        }
      </p>
      <p>
        Cap:
        <span data-testid="setting-cap-current">{{ settings.current().cap }}</span>
        @if (!settings.current().cap) {
          <span>(none)</span>
        }
      </p>
      <p>
        Proof threshold:
        <span data-testid="setting-proof-threshold-current">{{ settings.current().proofThreshold ?? '' }}</span>
        @if (!settings.current().proofThreshold) {
          <span>(none)</span>
        }
      </p>
      @for (g of grades(); track g) {
        <p>
          Proof threshold for grade {{ g }}:
          <span [attr.data-testid]="'setting-proof-threshold-' + g + '-current'">{{ settings.proofThresholdFor(g) }}</span>
          @if (!settings.proofThresholdFor(g)) {
            <span>(the sheet's)</span>
          }
        </p>
      }
      <p>
        Note threshold:
        <span data-testid="setting-note-threshold-current">{{ settings.current().noteThreshold ?? '' }}</span>
        @if (!settings.current().noteThreshold) {
          <span>(none)</span>
        }
      </p>
      <p>
        Review threshold:
        <span data-testid="setting-review-threshold-current">{{ settings.current().reviewThreshold ?? '' }}</span>
        @if (!settings.current().reviewThreshold) {
          <span>(none)</span>
        }
      </p>
      <h3>Permissions</h3>
      <ul>
        @for (a of actions; track a) {
          <li>
            {{ a }}:
            <span [attr.data-testid]="'setting-perm-' + a + '-current'">{{ settings.current().permissions?.[a] ?? '' }}</span>
            @if (!settings.current().permissions?.[a]) {
              <span>(standing rule: {{ defaultPermissions[a] }})</span>
            }
          </li>
        }
      </ul>
      <form (submit)="saveSettings($event)">
        <label for="setting-clerk-limit">Clerk limit (blank: no limit)</label>
        <input
          id="setting-clerk-limit"
          inputmode="decimal"
          data-testid="setting-clerk-limit"
          [value]="limit()"
          (input)="limit.set(value($event)); limitTouched.set(true); settingsError.set('')"
        />
        <label for="setting-clerk-limit-from">Clerk limit from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-clerk-limit-from"
          type="date"
          data-testid="setting-clerk-limit-from"
          [value]="limitFrom()"
          (input)="limitFrom.set(value($event)); limitTouched.set(true); settingsError.set('')"
        />
        @for (g of grades(); track g) {
          <label [for]="'setting-clerk-limit-' + g"
            >Clerk limit for grade {{ g }} (in force on the sheet's today for a claim of the grade; blank: none, the
            sheet's applies)</label
          >
          <input
            [id]="'setting-clerk-limit-' + g"
            inputmode="decimal"
            [attr.data-testid]="'setting-clerk-limit-' + g"
            [value]="gradeClerkLimit()[g] ?? ''"
            (input)="setGradeClerkLimit(g, value($event))"
            (focus)="touchGradeClerkLimit(g)"
          />
          <label [for]="'setting-clerk-limit-' + g + '-from'"
            >Clerk limit for grade {{ g }} from (yyyy-mm-dd; blank: the sheet's today)</label
          >
          <input
            [id]="'setting-clerk-limit-' + g + '-from'"
            type="date"
            [attr.data-testid]="'setting-clerk-limit-' + g + '-from'"
            [value]="gradeClerkLimitFrom()[g] ?? ''"
            (input)="setGradeClerkLimitFrom(g, value($event))"
          />
        }
        <label for="setting-floor">Floor (a claim's live due is at least it; blank: 1.00)</label>
        <input
          id="setting-floor"
          inputmode="decimal"
          data-testid="setting-floor"
          [value]="floor()"
          (input)="floor.set(value($event)); floorTouched.set(true); settingsError.set('')"
        />
        <label for="setting-floor-from">Floor from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-floor-from"
          type="date"
          data-testid="setting-floor-from"
          [value]="floorFrom()"
          (input)="floorFrom.set(value($event)); floorTouched.set(true); settingsError.set('')"
        />
        <label for="setting-terms">Terms in business days (a claim is due that many business days after its date, skipping weekends and holidays; blank: 14)</label>
        <input
          id="setting-terms"
          inputmode="numeric"
          data-testid="setting-terms"
          [value]="terms()"
          (input)="terms.set(value($event)); termsTouched.set(true); settingsError.set('')"
        />
        <label for="setting-terms-from">Terms from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-terms-from"
          type="date"
          data-testid="setting-terms-from"
          [value]="termsFrom()"
          (input)="termsFrom.set(value($event)); termsTouched.set(true); settingsError.set('')"
        />
        @for (g of grades(); track g) {
          <label [for]="'setting-terms-' + g"
            >Terms in days for grade {{ g }} (a new claim of the grade is due by its date plus them; blank: the
            sheet's terms)</label
          >
          <input
            [id]="'setting-terms-' + g"
            inputmode="numeric"
            [attr.data-testid]="'setting-terms-' + g"
            [value]="gradeTerms()[g] ?? ''"
            (input)="setGradeTerms(g, value($event))"
          />
          <label [for]="'setting-terms-' + g + '-from'">Terms for grade {{ g }} from (yyyy-mm-dd; blank: the sheet's today)</label>
          <input
            [id]="'setting-terms-' + g + '-from'"
            type="date"
            [attr.data-testid]="'setting-terms-' + g + '-from'"
            [value]="gradeTermsFrom()[g] ?? ''"
            (input)="setGradeTermsFrom(g, value($event))"
          />
        }
        @for (g of grades(); track g) {
          <label [for]="'setting-grace-' + g"
            >Grace days for grade {{ g }} (a claim of the grade is overdue, and its late charge counts, from its
            due-by plus them; blank: none)</label
          >
          <input
            [id]="'setting-grace-' + g"
            inputmode="numeric"
            [attr.data-testid]="'setting-grace-' + g"
            [value]="gradeGrace()[g] ?? ''"
            (input)="setGradeGrace(g, value($event))"
            (focus)="touchGradeGrace(g)"
          />
          <label [for]="'setting-grace-' + g + '-from'">Grace for grade {{ g }} from (yyyy-mm-dd; blank: the sheet's today)</label>
          <input
            [id]="'setting-grace-' + g + '-from'"
            type="date"
            [attr.data-testid]="'setting-grace-' + g + '-from'"
            [value]="gradeGraceFrom()[g] ?? ''"
            (input)="setGradeGraceFrom(g, value($event))"
          />
        }
        <label for="setting-late-pct">Late percent (an overdue claim gains the one in force on each 30-day boundary of its figure; blank: 0.00)</label>
        <input
          id="setting-late-pct"
          inputmode="decimal"
          data-testid="setting-late-pct"
          [value]="latePct()"
          (input)="latePct.set(value($event)); latePctTouched.set(true); settingsError.set('')"
        />
        <label for="setting-late-pct-from">Late percent from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-late-pct-from"
          type="date"
          data-testid="setting-late-pct-from"
          [value]="latePctFrom()"
          (input)="latePctFrom.set(value($event)); latePctTouched.set(true); settingsError.set('')"
        />
        <label for="setting-policy-date"
          >Policy date (a claim dated before it rounds half up, on or after it half to even; blank: the sheet's
          today)</label
        >
        <input
          id="setting-policy-date"
          type="date"
          data-testid="setting-policy-date"
          [value]="policyDate()"
          (input)="policyDate.set(value($event)); policyDateTouched.set(true); settingsError.set('')"
        />
        <label for="setting-period-numbering-from"
          >Period numbering from (from this date, a claim opened is numbered within its period; blank: off)</label
        >
        <input
          id="setting-period-numbering-from"
          type="date"
          data-testid="setting-period-numbering-from"
          [value]="periodNumberingFrom()"
          (input)="periodNumberingFrom.set(value($event)); periodNumberingFromTouched.set(true); settingsError.set('')"
        />
        <label for="setting-entry-date"
          >Entry date (while set, the date a new claim takes when its date is left blank; blank: off)</label
        >
        <input
          id="setting-entry-date"
          type="date"
          data-testid="setting-entry-date"
          [value]="entryDate()"
          (input)="entryDate.set(value($event)); entryDateTouched.set(true); settingsError.set('')"
        />
        <label for="setting-grace-days"
          >Grace days (when today changes, an open period whose to-date plus them is before it is closed; blank: off)</label
        >
        <input
          id="setting-grace-days"
          inputmode="numeric"
          data-testid="setting-grace-days"
          [value]="graceDays()"
          (input)="graceDays.set(value($event)); graceDaysTouched.set(true); settingsError.set('')"
          (focus)="graceDaysTouched.set(true)"
        />
        <label for="setting-escalate-after"
          >Escalation gap (reminding a claim at least this many days after its previous reminder escalates it; blank: off)</label
        >
        <input
          id="setting-escalate-after"
          inputmode="numeric"
          data-testid="setting-escalate-after"
          [value]="escalateAfter()"
          (input)="escalateAfter.set(value($event)); escalateAfterTouched.set(true); settingsError.set('')"
          (focus)="escalateAfterTouched.set(true)"
        />
        <label for="setting-review-sla"
          >Review SLA (a REVIEW claim is late once the day it went to review plus this many days is before the sheet's today; blank: none)</label
        >
        <input
          id="setting-review-sla"
          inputmode="numeric"
          data-testid="setting-review-sla"
          [value]="reviewSla()"
          (input)="reviewSla.set(value($event)); reviewSlaTouched.set(true); settingsError.set('')"
          (focus)="reviewSlaTouched.set(true)"
        />
        <label for="setting-pending-sla"
          >Pending SLA (a PENDING claim is late once the day it went to pending plus this many days is before the sheet's today; blank: none)</label
        >
        <input
          id="setting-pending-sla"
          inputmode="numeric"
          data-testid="setting-pending-sla"
          [value]="pendingSla()"
          (input)="pendingSla.set(value($event)); pendingSlaTouched.set(true); settingsError.set('')"
          (focus)="pendingSlaTouched.set(true)"
        />
        <label for="setting-max-open"
          >Max open claims per person (opening one more OPEN or PENDING claim is refused; whole number; blank: none)</label
        >
        <input
          id="setting-max-open"
          inputmode="numeric"
          data-testid="setting-max-open"
          [value]="maxOpen()"
          (input)="maxOpen.set(value($event)); maxOpenTouched.set(true); settingsError.set('')"
          (focus)="maxOpenTouched.set(true)"
        />
        <label for="setting-score-mid"
          >Score mid threshold (a person scoring at least this is MID; whole number; blank: no bands)</label
        >
        <input
          id="setting-score-mid"
          inputmode="numeric"
          data-testid="setting-score-mid"
          [value]="scoreMid()"
          (input)="scoreMid.set(value($event)); scoreMidTouched.set(true); settingsError.set('')"
          (focus)="scoreMidTouched.set(true)"
        />
        <label for="setting-score-high"
          >Score high threshold (a person scoring at least this is HIGH; whole number; blank: no bands)</label
        >
        <input
          id="setting-score-high"
          inputmode="numeric"
          data-testid="setting-score-high"
          [value]="scoreHigh()"
          (input)="scoreHigh.set(value($event)); scoreHighTouched.set(true); settingsError.set('')"
          (focus)="scoreHighTouched.set(true)"
        />
        <label for="setting-score-log"
          >Score log (on: changing the sheet's today records everyone's score on the day being left; blank: off)</label
        >
        <input
          id="setting-score-log"
          data-testid="setting-score-log"
          [value]="scoreLog()"
          (input)="scoreLog.set(value($event)); scoreLogTouched.set(true); settingsError.set('')"
          (focus)="scoreLogTouched.set(true)"
        />
        <label for="setting-proof-kinds"
          >Proof kinds (comma separated: receipt, photo; a claim above the proof threshold needs a proof of each; blank: none)</label
        >
        <input
          id="setting-proof-kinds"
          data-testid="setting-proof-kinds"
          [value]="proofKinds()"
          (input)="proofKinds.set(value($event)); proofKindsTouched.set(true); settingsError.set('')"
          (focus)="proofKindsTouched.set(true)"
        />
        <label for="setting-parent">Parent sheet (a grade with no rate of its own takes the parent's; blank: none)</label>
        <input
          id="setting-parent"
          data-testid="setting-parent"
          [value]="parent()"
          (input)="parent.set(value($event)); parentTouched.set(true); settingsError.set('')"
          (focus)="parentTouched.set(true)"
        />
        <label for="setting-fiscal-start-month">Fiscal year start month (1 to 12)</label>
        <input
          id="setting-fiscal-start-month"
          inputmode="numeric"
          data-testid="setting-fiscal-start-month"
          [value]="fiscalStartMonth()"
          (input)="fiscalStartMonth.set(value($event)); fiscalStartMonthTouched.set(true); settingsError.set('')"
          (focus)="fiscalStartMonthTouched.set(true)"
        />
        <label for="setting-alert-threshold">Alert threshold (a due-total crossing above it is alerted; blank: off)</label>
        <input
          id="setting-alert-threshold"
          inputmode="decimal"
          data-testid="setting-alert-threshold"
          [value]="alertThreshold()"
          (input)="alertThreshold.set(value($event)); alertThresholdTouched.set(true); settingsError.set('')"
          (focus)="alertThresholdTouched.set(true)"
        />
        <label for="setting-default-grade">Default grade (A, B or C: the grade a quick-added person or an import line with a blank grade takes; blank: A)</label>
        <input
          id="setting-default-grade"
          data-testid="setting-default-grade"
          [value]="defaultGrade()"
          (input)="defaultGrade.set(value($event)); defaultGradeTouched.set(true); settingsError.set('')"
          (focus)="defaultGradeTouched.set(true)"
        />
        <label for="setting-pot">Pot (each member of a balanced pool cuts their share of it; blank: none)</label>
        <input
          id="setting-pot"
          inputmode="decimal"
          data-testid="setting-pot"
          [value]="pot()"
          (input)="pot.set(value($event)); potTouched.set(true); settingsError.set('')"
          (focus)="potTouched.set(true)"
        />
        <label for="setting-rounding">Rounding mode (half-up or half-even; blank: none, by the policy date)</label>
        <input
          id="setting-rounding"
          data-testid="setting-rounding"
          [value]="rounding()"
          (input)="rounding.set(value($event)); roundingTouched.set(true); settingsError.set('')"
          (focus)="roundingTouched.set(true)"
        />
        <label for="setting-rounding-from">Rounding mode from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-rounding-from"
          type="date"
          data-testid="setting-rounding-from"
          [value]="roundingFrom()"
          (input)="roundingFrom.set(value($event)); roundingTouched.set(true); settingsError.set('')"
        />
        <label for="setting-cap">Cap (a person's due-total is at most it; blank: none)</label>
        <input
          id="setting-cap"
          inputmode="decimal"
          data-testid="setting-cap"
          [value]="cap()"
          (input)="cap.set(value($event)); capTouched.set(true); settingsError.set('')"
          (focus)="capTouched.set(true)"
        />
        <label for="setting-cap-from">Cap from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-cap-from"
          type="date"
          data-testid="setting-cap-from"
          [value]="capFrom()"
          (input)="capFrom.set(value($event)); capTouched.set(true); settingsError.set('')"
        />
        <label for="setting-proof-threshold"
          >Proof threshold (a claim whose due is above it needs a proof to be settled or approved; blank: none)</label
        >
        <input
          id="setting-proof-threshold"
          inputmode="decimal"
          data-testid="setting-proof-threshold"
          [value]="proofThreshold()"
          (input)="proofThreshold.set(value($event)); proofThresholdTouched.set(true); settingsError.set('')"
          (focus)="proofThresholdTouched.set(true)"
        />
        <label for="setting-proof-threshold-from">Proof threshold from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-proof-threshold-from"
          type="date"
          data-testid="setting-proof-threshold-from"
          [value]="proofThresholdFrom()"
          (input)="proofThresholdFrom.set(value($event)); proofThresholdTouched.set(true); settingsError.set('')"
        />
        @for (g of grades(); track g) {
          <label [for]="'setting-proof-threshold-' + g"
            >Proof threshold for grade {{ g }} (in force for a claim of the grade on its date; blank: none, the
            sheet's applies)</label
          >
          <input
            [id]="'setting-proof-threshold-' + g"
            inputmode="decimal"
            [attr.data-testid]="'setting-proof-threshold-' + g"
            [value]="gradeProofThreshold()[g] ?? ''"
            (input)="setGradeProofThreshold(g, value($event))"
            (focus)="touchGradeProofThreshold(g)"
          />
          <label [for]="'setting-proof-threshold-' + g + '-from'"
            >Proof threshold for grade {{ g }} from (yyyy-mm-dd; blank: the sheet's today)</label
          >
          <input
            [id]="'setting-proof-threshold-' + g + '-from'"
            type="date"
            [attr.data-testid]="'setting-proof-threshold-' + g + '-from'"
            [value]="gradeProofThresholdFrom()[g] ?? ''"
            (input)="setGradeProofThresholdFrom(g, value($event))"
          />
        }
        <label for="setting-note-threshold"
          >Note threshold (a claim whose due is above it cannot be opened with an empty note; blank: none)</label
        >
        <input
          id="setting-note-threshold"
          inputmode="decimal"
          data-testid="setting-note-threshold"
          [value]="noteThreshold()"
          (input)="noteThreshold.set(value($event)); noteThresholdTouched.set(true); settingsError.set('')"
          (focus)="noteThresholdTouched.set(true)"
        />
        <label for="setting-note-threshold-from">Note threshold from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-note-threshold-from"
          type="date"
          data-testid="setting-note-threshold-from"
          [value]="noteThresholdFrom()"
          (input)="noteThresholdFrom.set(value($event)); noteThresholdTouched.set(true); settingsError.set('')"
        />
        <label for="setting-review-threshold"
          >Review threshold (a claim whose due is above it goes to REVIEW when opened, for a steward to review; blank: none)</label
        >
        <input
          id="setting-review-threshold"
          inputmode="decimal"
          data-testid="setting-review-threshold"
          [value]="reviewThreshold()"
          (input)="reviewThreshold.set(value($event)); reviewThresholdTouched.set(true); settingsError.set('')"
          (focus)="reviewThresholdTouched.set(true)"
        />
        <label for="setting-review-threshold-from">Review threshold from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-review-threshold-from"
          type="date"
          data-testid="setting-review-threshold-from"
          [value]="reviewThresholdFrom()"
          (input)="reviewThresholdFrom.set(value($event)); reviewThresholdTouched.set(true); settingsError.set('')"
        />
        @for (a of actions; track a) {
          <label [for]="'setting-perm-' + a">Roles that may {{ a }} (comma separated: clerk, steward; blank: the standing rule)</label>
          <input
            [id]="'setting-perm-' + a"
            [attr.data-testid]="'setting-perm-' + a"
            [value]="permFor(a)"
            (input)="setPerm(a, value($event))"
            (focus)="touchPerm(a)"
          />
        }
        <button type="submit" data-testid="settings-save">Save settings</button>
      </form>
      @if (settingsError()) {
        <p role="alert" data-testid="settings-error">{{ settingsError() }}</p>
      }

      <h3>Roles</h3>
      <form (submit)="saveRole($event)">
        <label for="role-user">User name</label>
        <input
          id="role-user"
          data-testid="role-form-user"
          [value]="roleUser()"
          (input)="roleUser.set(value($event)); roleError.set('')"
        />
        <label for="role-role">Role (clerk, steward, viewer or restricted)</label>
        <input
          id="role-role"
          list="role-options"
          data-testid="role-form-role"
          [value]="role()"
          (input)="role.set(value($event)); roleError.set('')"
        />
        <datalist id="role-options">
          @for (r of roles; track r) {
            <option [value]="r"></option>
          }
        </datalist>
        <button type="submit" data-testid="role-form-submit">Set role</button>
      </form>
      @if (roleError()) {
        <p role="alert" data-testid="role-form-error">{{ roleError() }}</p>
      }
      <ul data-testid="role-list">
        @for (r of settings.current().roles; track r.user) {
          <li [attr.data-testid]="'role-row-' + r.user">
            <span data-testid="role-user">{{ r.user }}</span>:
            <span data-testid="role-value">{{ r.role }}</span>
          </li>
        }
      </ul>

      <h3>Delegate the steward role</h3>
      <form (submit)="saveDelegation($event)">
        <label for="delegate-user">User name</label>
        <input
          id="delegate-user"
          data-testid="delegate-user"
          [value]="delegateUser()"
          (input)="delegateUser.set(value($event)); delegateError.set('')"
        />
        <label for="delegate-from">From (blank: today)</label>
        <input
          id="delegate-from"
          type="date"
          data-testid="delegate-from"
          [value]="delegateFrom()"
          (input)="delegateFrom.set(value($event)); delegateError.set('')"
        />
        <label for="delegate-to">To (blank: today)</label>
        <input
          id="delegate-to"
          type="date"
          data-testid="delegate-to"
          [value]="delegateTo()"
          (input)="delegateTo.set(value($event)); delegateError.set('')"
        />
        <button type="submit" data-testid="delegate-submit">Delegate</button>
      </form>
      @if (delegateError()) {
        <p role="alert" data-testid="delegate-error">{{ delegateError() }}</p>
      }
      <ul data-testid="delegate-list">
        @for (d of settings.current().delegations ?? []; track $index) {
          <li data-testid="delegate-line">
            {{ d.user }} acts as steward from {{ d.from }} to {{ d.to }} for {{ d.by }}
          </li>
        }
      </ul>
    </section>
  `,
})
export class SettingsPanel {
  protected readonly settings = inject(Settings);
  private readonly session = inject(Session);
  private readonly rates = inject(Rates);
  protected readonly roles = ROLES;
  protected readonly limit = signal('');
  protected readonly floor = signal('');
  /** Which settings were typed into since the last save: only those are saved. */
  protected readonly limitTouched = signal(false);
  protected readonly floorTouched = signal(false);
  protected readonly terms = signal('');
  protected readonly termsTouched = signal(false);
  protected readonly grades = inject(Grades).codes;
  /** The grade terms typed since the last save, by grade: only those are saved. */
  protected readonly gradeTerms = signal<Record<string, string>>({});
  /** The grace days typed (or focused) for each grade since the last save, by grade: only those are saved. */
  protected readonly gradeGrace = signal<Record<string, string>>({});
  /** The from-date typed for each grade's grace days, by grade. */
  protected readonly gradeGraceFrom = signal<Record<string, string>>({});
  /** The proof thresholds typed (or focused) for each grade since the last save, by grade: only those are saved. */
  protected readonly gradeProofThreshold = signal<Record<string, string>>({});
  /** The from-date typed for each grade's proof threshold, by grade. */
  protected readonly gradeProofThresholdFrom = signal<Record<string, string>>({});
  /** The clerk limits typed (or focused) for each grade since the last save, by grade: only those are saved. */
  protected readonly gradeClerkLimit = signal<Record<string, string>>({});
  /** The from-date typed for each grade's clerk limit, by grade. */
  protected readonly gradeClerkLimitFrom = signal<Record<string, string>>({});
  protected readonly latePct = signal('');
  protected readonly latePctTouched = signal(false);
  protected readonly policyDate = signal('');
  protected readonly policyDateTouched = signal(false);
  protected readonly periodNumberingFrom = signal('');
  protected readonly periodNumberingFromTouched = signal(false);
  protected readonly entryDate = signal('');
  protected readonly entryDateTouched = signal(false);
  protected readonly graceDays = signal('');
  /** The grace days were typed into, or focused (clearing already blank ones still saves them). */
  protected readonly graceDaysTouched = signal(false);
  protected readonly escalateAfter = signal('');
  /** The escalation gap was typed into, or focused (clearing an already blank one still saves it). */
  protected readonly escalateAfterTouched = signal(false);
  protected readonly reviewSla = signal('');
  /** The review SLA was typed into, or focused (clearing an already blank one still saves it). */
  protected readonly reviewSlaTouched = signal(false);
  protected readonly pendingSla = signal('');
  /** The pending SLA was typed into, or focused (clearing an already blank one still saves it). */
  protected readonly pendingSlaTouched = signal(false);
  protected readonly maxOpen = signal('');
  /** The maximum of open claims was typed into, or focused (clearing an already blank one still saves it). */
  protected readonly maxOpenTouched = signal(false);
  protected readonly scoreMid = signal('');
  /** The mid score threshold was typed into, or focused (clearing an already blank one still saves it). */
  protected readonly scoreMidTouched = signal(false);
  protected readonly scoreHigh = signal('');
  /** The high score threshold was typed into, or focused (clearing an already blank one still saves it). */
  protected readonly scoreHighTouched = signal(false);
  protected readonly scoreLog = signal('');
  /** The score log switch was typed into, or focused (clearing an already blank one still saves it). */
  protected readonly scoreLogTouched = signal(false);
  protected readonly proofKinds = signal('');
  /** The proof kinds were typed into, or focused (clearing already blank ones still saves them). */
  protected readonly proofKindsTouched = signal(false);
  protected readonly parent = signal('');
  /** The parent sheet was typed into, or focused (clearing an already blank one still saves it). */
  protected readonly parentTouched = signal(false);
  protected readonly fiscalStartMonth = signal('');
  /** The fiscal year start month was typed into, or focused. */
  protected readonly fiscalStartMonthTouched = signal(false);
  protected readonly alertThreshold = signal('');
  /** The alert threshold was typed into, or focused (clearing an already blank one still saves it). */
  protected readonly alertThresholdTouched = signal(false);
  protected readonly defaultGrade = signal('');
  /** The default grade was typed into, or focused (clearing an already blank one still saves it). */
  protected readonly defaultGradeTouched = signal(false);
  protected readonly pot = signal('');
  /** The pot was typed into, or focused (clearing an already blank pot still saves it). */
  protected readonly potTouched = signal(false);
  protected readonly rounding = signal('');
  /** The rounding mode was typed into, or focused (clearing an already blank one still saves it). */
  protected readonly roundingTouched = signal(false);
  protected readonly roundingFrom = signal('');
  protected readonly cap = signal('');
  /** The cap was typed into, or focused (clearing an already blank cap still saves it). */
  protected readonly capTouched = signal(false);
  protected readonly proofThreshold = signal('');
  /** The proof threshold was typed into, or focused (clearing an already blank one still saves it). */
  protected readonly proofThresholdTouched = signal(false);
  protected readonly proofThresholdFrom = signal('');
  protected readonly noteThreshold = signal('');
  /** The note threshold was typed into, or focused (clearing an already blank one still saves it). */
  protected readonly noteThresholdTouched = signal(false);
  protected readonly noteThresholdFrom = signal('');
  protected readonly reviewThreshold = signal('');
  /** The review threshold was typed into, or focused (clearing an already blank one still saves it). */
  protected readonly reviewThresholdTouched = signal(false);
  protected readonly reviewThresholdFrom = signal('');
  /** The from-date typed for each dated setting (blank: the sheet's today); typing one saves its setting. */
  protected readonly limitFrom = signal('');
  protected readonly floorFrom = signal('');
  protected readonly termsFrom = signal('');
  protected readonly latePctFrom = signal('');
  protected readonly capFrom = signal('');
  /** The from-date typed for each grade's terms, by grade. */
  protected readonly gradeTermsFrom = signal<Record<string, string>>({});
  protected readonly settingsError = signal('');
  protected readonly actions = PERMISSION_ACTIONS;
  protected readonly defaultPermissions = DEFAULT_PERMISSIONS;
  /** The permission entries typed into (or focused) since the last save, by action: only those are saved. */
  protected readonly perms = signal<Record<string, string>>({});
  protected readonly roleUser = signal('');
  protected readonly role = signal('');
  protected readonly roleError = signal('');
  protected readonly delegateUser = signal('');
  protected readonly delegateFrom = signal('');
  protected readonly delegateTo = signal('');
  protected readonly delegateError = signal('');
  /** A submit is waiting for its answer; another submit meanwhile is ignored. */
  protected readonly busy = signal(false);

  protected setGradeTerms(grade: string, v: string): void {
    this.gradeTerms.update((t) => ({ ...t, [grade]: v }));
    this.settingsError.set('');
  }

  protected setGradeGrace(grade: string, v: string): void {
    this.gradeGrace.update((t) => ({ ...t, [grade]: v }));
    this.settingsError.set('');
  }

  /** Focusing a grade's grace marks it to be saved (clearing already blank ones still saves them). */
  protected touchGradeGrace(grade: string): void {
    this.gradeGrace.update((t) => (grade in t ? t : { ...t, [grade]: '' }));
  }

  protected setGradeGraceFrom(grade: string, v: string): void {
    this.gradeGraceFrom.update((t) => ({ ...t, [grade]: v }));
    this.settingsError.set('');
  }

  protected setGradeProofThreshold(grade: string, v: string): void {
    this.gradeProofThreshold.update((t) => ({ ...t, [grade]: v }));
    this.settingsError.set('');
  }

  /** Focusing a grade's proof threshold marks it to be saved (clearing an already blank one still saves it). */
  protected touchGradeProofThreshold(grade: string): void {
    this.gradeProofThreshold.update((t) => (grade in t ? t : { ...t, [grade]: '' }));
  }

  protected setGradeClerkLimit(grade: string, v: string): void {
    this.gradeClerkLimit.update((t) => ({ ...t, [grade]: v }));
    this.settingsError.set('');
  }

  /** Focusing a grade's clerk limit marks it to be saved (clearing an already blank one still saves it). */
  protected touchGradeClerkLimit(grade: string): void {
    this.gradeClerkLimit.update((t) => (grade in t ? t : { ...t, [grade]: '' }));
  }

  protected setGradeClerkLimitFrom(grade: string, v: string): void {
    this.gradeClerkLimitFrom.update((t) => ({ ...t, [grade]: v }));
    this.settingsError.set('');
  }

  protected setGradeProofThresholdFrom(grade: string, v: string): void {
    this.gradeProofThresholdFrom.update((t) => ({ ...t, [grade]: v }));
    this.settingsError.set('');
  }

  protected setGradeTermsFrom(grade: string, v: string): void {
    this.gradeTermsFrom.update((t) => ({ ...t, [grade]: v }));
    this.settingsError.set('');
  }

  /** The roles typed for an action since the last save. */
  protected permFor(action: string): string {
    return this.perms()[action] ?? '';
  }

  protected setPerm(action: string, v: string): void {
    this.perms.update((t) => ({ ...t, [action]: v }));
    this.settingsError.set('');
  }

  /** Focusing an entry saves it (clearing an already blank one still saves it). */
  protected touchPerm(action: string): void {
    if (!(action in this.perms())) this.perms.update((t) => ({ ...t, [action]: '' }));
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async saveSettings(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.settingsError.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const limit = this.limit().trim();
    const floor = this.floor().trim();
    const terms = this.terms().trim();
    const latePct = this.latePct().trim();
    const policyDate = this.policyDate().trim();
    // With none typed into, the clerk limit is saved as it stands (as before the floor existed).
    const saveFloor = this.floorTouched();
    const saveTerms = this.termsTouched();
    const gradeTerms = Object.entries(this.gradeTerms()).map(([g, v]) => [g, v.trim()] as const);
    const gradeGrace = Object.entries(this.gradeGrace()).map(([g, v]) => [g, v.trim()] as const);
    const gradeProof = Object.entries(this.gradeProofThreshold()).map(([g, v]) => [g, v.trim()] as const);
    const gradeClerk = Object.entries(this.gradeClerkLimit()).map(([g, v]) => [g, v.trim()] as const);
    const saveLatePct = this.latePctTouched();
    const savePolicyDate = this.policyDateTouched();
    const periodNumberingFrom = this.periodNumberingFrom().trim();
    const savePeriodNumberingFrom = this.periodNumberingFromTouched();
    const entryDate = this.entryDate().trim();
    const saveEntryDate = this.entryDateTouched();
    const graceDays = this.graceDays().trim();
    const saveGraceDays = this.graceDaysTouched();
    const escalateAfter = this.escalateAfter().trim();
    const saveEscalateAfter = this.escalateAfterTouched();
    const reviewSla = this.reviewSla().trim();
    const saveReviewSla = this.reviewSlaTouched();
    const pendingSla = this.pendingSla().trim();
    const savePendingSla = this.pendingSlaTouched();
    const maxOpen = this.maxOpen().trim();
    const saveMaxOpen = this.maxOpenTouched();
    const scoreMid = this.scoreMid().trim();
    const saveScoreMid = this.scoreMidTouched();
    const scoreHigh = this.scoreHigh().trim();
    const saveScoreHigh = this.scoreHighTouched();
    const scoreLog = this.scoreLog().trim();
    const saveScoreLog = this.scoreLogTouched();
    const proofKinds = this.proofKinds().trim();
    const saveProofKinds = this.proofKindsTouched();
    const parent = this.parent().trim();
    const saveParent = this.parentTouched();
    const defaultGrade = this.defaultGrade().trim();
    const saveDefaultGrade = this.defaultGradeTouched();
    const pot = this.pot().trim();
    const savePot = this.potTouched();
    const alertThreshold = this.alertThreshold().trim();
    const saveAlertThreshold = this.alertThresholdTouched();
    const fiscalStartMonth = this.fiscalStartMonth().trim();
    const saveFiscalStartMonth = this.fiscalStartMonthTouched();
    const rounding = this.rounding().trim();
    const saveRounding = this.roundingTouched();
    const cap = this.cap().trim();
    const saveCap = this.capTouched();
    const proofThreshold = this.proofThreshold().trim();
    const saveProofThreshold = this.proofThresholdTouched();
    const noteThreshold = this.noteThreshold().trim();
    const saveNoteThreshold = this.noteThresholdTouched();
    const reviewThreshold = this.reviewThreshold().trim();
    const saveReviewThreshold = this.reviewThresholdTouched();
    const perms = Object.entries(this.perms()).map(([a, v]) => [a, v.trim()] as const);
    const saveLimit =
      this.limitTouched() ||
      (perms.length === 0 &&
      (!saveFloor &&
        !saveTerms &&
        gradeTerms.length === 0 &&
        gradeGrace.length === 0 &&
        gradeProof.length === 0 &&
        gradeClerk.length === 0 &&
        !saveLatePct &&
        !savePolicyDate &&
        !savePeriodNumberingFrom &&
        !saveEntryDate &&
        !saveGraceDays &&
        !saveEscalateAfter &&
        !saveReviewSla &&
        !savePendingSla &&
        !saveMaxOpen &&
        !saveScoreMid &&
        !saveScoreHigh &&
        !saveScoreLog &&
        !saveProofKinds &&
        !saveParent &&
        !savePot &&
        !saveDefaultGrade &&
        !saveAlertThreshold &&
        !saveFiscalStartMonth &&
        !saveCap &&
        !saveRounding &&
        !saveProofThreshold &&
        !saveNoteThreshold &&
        !saveReviewThreshold));
    const froms = {
      limit: this.limitFrom().trim(),
      floor: this.floorFrom().trim(),
      terms: this.termsFrom().trim(),
      latePct: this.latePctFrom().trim(),
      cap: this.capFrom().trim(),
      rounding: this.roundingFrom().trim(),
      proofThreshold: this.proofThresholdFrom().trim(),
      noteThreshold: this.noteThresholdFrom().trim(),
      reviewThreshold: this.reviewThresholdFrom().trim(),
    };
    const gradeFroms = this.gradeTermsFrom();
    const graceFroms = this.gradeGraceFrom();
    const proofFroms = this.gradeProofThresholdFrom();
    const clerkFroms = this.gradeClerkLimitFrom();
    const fromsSaved = [
      saveLimit ? froms.limit : '',
      saveFloor ? froms.floor : '',
      saveTerms ? froms.terms : '',
      saveLatePct ? froms.latePct : '',
      saveCap ? froms.cap : '',
      saveRounding ? froms.rounding : '',
      saveProofThreshold ? froms.proofThreshold : '',
      saveNoteThreshold ? froms.noteThreshold : '',
      saveReviewThreshold ? froms.reviewThreshold : '',
      ...gradeTerms.map(([g]) => (gradeFroms[g] ?? '').trim()),
      ...gradeGrace.map(([g]) => (graceFroms[g] ?? '').trim()),
      ...gradeProof.map(([g]) => (proofFroms[g] ?? '').trim()),
      ...gradeClerk.map(([g]) => (clerkFroms[g] ?? '').trim()),
    ];
    if (fromsSaved.some((f) => !POLICY_DATE_PATTERN.test(f) || (f !== '' && Number.isNaN(Date.parse(f))))) {
      this.settingsError.set('The from-date must be a date (yyyy-mm-dd), or blank.');
      return;
    }
    if (saveLimit && !LIMIT_PATTERN.test(limit)) {
      this.settingsError.set('The clerk limit must be an amount of 0.00 or more, with up to two decimals, or blank.');
      return;
    }
    if (gradeClerk.some(([, v]) => !LIMIT_PATTERN.test(v))) {
      this.settingsError.set('The clerk limit must be an amount of 0.00 or more, with up to two decimals, or blank.');
      return;
    }
    if (saveFloor && !FLOOR_PATTERN.test(floor)) {
      this.settingsError.set('The floor must be an amount of 0.00 or more, with up to two decimals.');
      return;
    }
    if (saveTerms && !TERMS_PATTERN.test(terms)) {
      this.settingsError.set('The terms must be a whole number of days, 0 or more.');
      return;
    }
    if (gradeTerms.some(([, v]) => !TERMS_PATTERN.test(v))) {
      this.settingsError.set('The terms must be a whole number of days, 0 or more.');
      return;
    }
    if (gradeGrace.some(([, v]) => !GRACE_DAYS_PATTERN.test(v))) {
      this.settingsError.set('The grace days must be a whole number of days, 0 or more, or blank.');
      return;
    }
    if (saveLatePct && !LATE_PCT_PATTERN.test(latePct)) {
      this.settingsError.set('The late percent must be a percent of 0.00 or more, with up to two decimals.');
      return;
    }
    if (savePolicyDate && !POLICY_DATE_PATTERN.test(policyDate)) {
      this.settingsError.set('The policy date must be a date (yyyy-mm-dd), or blank.');
      return;
    }
    if (savePeriodNumberingFrom && !POLICY_DATE_PATTERN.test(periodNumberingFrom)) {
      this.settingsError.set('The period numbering from-date must be a date (yyyy-mm-dd), or blank.');
      return;
    }
    if (saveEntryDate && !POLICY_DATE_PATTERN.test(entryDate)) {
      this.settingsError.set('The entry date must be a date (yyyy-mm-dd), or blank.');
      return;
    }
    if (saveGraceDays && !GRACE_DAYS_PATTERN.test(graceDays)) {
      this.settingsError.set('The grace days must be a whole number of days, 0 or more, or blank.');
      return;
    }
    if (saveEscalateAfter && !GRACE_DAYS_PATTERN.test(escalateAfter)) {
      this.settingsError.set('The escalation gap must be a whole number of days, 0 or more, or blank.');
      return;
    }
    if (saveReviewSla && !GRACE_DAYS_PATTERN.test(reviewSla)) {
      this.settingsError.set('The review SLA must be a whole number of days, 0 or more, or blank.');
      return;
    }
    if (savePendingSla && !GRACE_DAYS_PATTERN.test(pendingSla)) {
      this.settingsError.set('The pending SLA must be a whole number of days, 0 or more, or blank.');
      return;
    }
    if (saveMaxOpen && !GRACE_DAYS_PATTERN.test(maxOpen)) {
      this.settingsError.set('The maximum of open claims must be a whole number, 0 or more, or blank.');
      return;
    }
    if (saveScoreMid && !SCORE_THRESHOLD_PATTERN.test(scoreMid)) {
      this.settingsError.set('The mid score threshold must be a whole number, or blank.');
      return;
    }
    if (saveScoreHigh && !SCORE_THRESHOLD_PATTERN.test(scoreHigh)) {
      this.settingsError.set('The high score threshold must be a whole number, or blank.');
      return;
    }
    if (saveScoreLog && scoreLog !== '' && scoreLog !== 'on') {
      this.settingsError.set('The score log must be on, or blank.');
      return;
    }
    if (saveProofKinds && proofKinds !== '' && !proofKinds.split(',').every((k) => PROOF_KINDS.includes(k.trim().toLowerCase()))) {
      this.settingsError.set('The proof kinds must be a comma separated list of receipt and photo, or blank.');
      return;
    }
    if (saveFiscalStartMonth && !FISCAL_START_MONTH_PATTERN.test(fiscalStartMonth)) {
      this.settingsError.set('The fiscal year start month must be a month from 1 to 12.');
      return;
    }
    if (saveDefaultGrade && defaultGrade !== '' && !this.grades().includes(defaultGrade)) {
      this.settingsError.set('The default grade must be A, B or C, or blank.');
      return;
    }
    if (savePot && !POT_PATTERN.test(pot)) {
      this.settingsError.set('The pot must be an amount of 0.00 or more, with up to two decimals, or blank.');
      return;
    }
    if (saveAlertThreshold && !ALERT_THRESHOLD_PATTERN.test(alertThreshold)) {
      this.settingsError.set('The alert threshold must be an amount of 0.00 or more, with up to two decimals, or blank.');
      return;
    }
    if (saveRounding && !ROUNDING_PATTERN.test(rounding)) {
      this.settingsError.set('The rounding mode must be half-up or half-even, or blank.');
      return;
    }
    if (saveCap && !CAP_PATTERN.test(cap)) {
      this.settingsError.set('The cap must be an amount of 0.00 or more, with up to two decimals, or blank.');
      return;
    }
    if (saveProofThreshold && !PROOF_THRESHOLD_PATTERN.test(proofThreshold)) {
      this.settingsError.set('The proof threshold must be an amount of 0.00 or more, with up to two decimals, or blank.');
      return;
    }
    if (gradeProof.some(([, v]) => !PROOF_THRESHOLD_PATTERN.test(v))) {
      this.settingsError.set('The proof threshold must be an amount of 0.00 or more, with up to two decimals, or blank.');
      return;
    }
    if (saveNoteThreshold && !NOTE_THRESHOLD_PATTERN.test(noteThreshold)) {
      this.settingsError.set('The note threshold must be an amount of 0.00 or more, with up to two decimals, or blank.');
      return;
    }
    if (saveReviewThreshold && !REVIEW_THRESHOLD_PATTERN.test(reviewThreshold)) {
      this.settingsError.set('The review threshold must be an amount of 0.00 or more, with up to two decimals, or blank.');
      return;
    }
    if (perms.some(([, v]) => !PERMISSION_PATTERN.test(v))) {
      this.settingsError.set('The roles must be a comma separated list of clerk and steward, or blank.');
      return;
    }
    this.busy.set(true);
    try {
      const user = this.session.user() ?? '';
      if (saveLimit) {
        await this.settings.setClerkLimit(sheet.id, user, limit, froms.limit);
        this.limitFrom.set('');
        this.limitTouched.set(false);
      }
      for (const [g, v] of gradeClerk) {
        await this.settings.setGradeClerkLimit(sheet.id, user, g, v, (clerkFroms[g] ?? '').trim());
        this.gradeClerkLimitFrom.update((t) => {
          const { [g]: _, ...rest } = t;
          return rest;
        });
        this.gradeClerkLimit.update((t) => {
          const { [g]: _, ...rest } = t;
          return rest;
        });
      }
      if (saveFloor) {
        await this.settings.setFloor(sheet.id, user, floor, froms.floor);
        this.floorFrom.set('');
        this.floorTouched.set(false);
      }
      if (saveTerms) {
        await this.settings.setTerms(sheet.id, user, terms, froms.terms);
        this.termsFrom.set('');
        this.termsTouched.set(false);
      }
      for (const [g, v] of gradeTerms) {
        await this.settings.setGradeTerms(sheet.id, user, g, v, (gradeFroms[g] ?? '').trim());
        this.gradeTermsFrom.update((t) => {
          const { [g]: _, ...rest } = t;
          return rest;
        });
        this.gradeTerms.update((t) => {
          const { [g]: _, ...rest } = t;
          return rest;
        });
      }
      for (const [g, v] of gradeGrace) {
        await this.settings.setGradeGrace(sheet.id, user, g, v, (graceFroms[g] ?? '').trim());
        this.gradeGraceFrom.update((t) => {
          const { [g]: _, ...rest } = t;
          return rest;
        });
        this.gradeGrace.update((t) => {
          const { [g]: _, ...rest } = t;
          return rest;
        });
      }
      if (saveLatePct) {
        await this.settings.setLatePct(sheet.id, user, latePct, froms.latePct);
        this.latePctFrom.set('');
        this.latePctTouched.set(false);
      }
      if (savePolicyDate) {
        await this.settings.setPolicyDate(sheet.id, user, policyDate);
        this.policyDateTouched.set(false);
      }
      if (savePeriodNumberingFrom) {
        await this.settings.setPeriodNumberingFrom(sheet.id, user, periodNumberingFrom);
        this.periodNumberingFromTouched.set(false);
      }
      if (saveEntryDate) {
        await this.settings.setEntryDate(sheet.id, user, entryDate);
        this.entryDateTouched.set(false);
      }
      if (saveGraceDays) {
        await this.settings.setGraceDays(sheet.id, user, graceDays);
        this.graceDays.set('');
        this.graceDaysTouched.set(false);
      }
      if (saveEscalateAfter) {
        await this.settings.setEscalateAfter(sheet.id, user, escalateAfter);
        this.escalateAfter.set('');
        this.escalateAfterTouched.set(false);
      }
      if (saveReviewSla) {
        await this.settings.setReviewSla(sheet.id, user, reviewSla);
        this.reviewSla.set('');
        this.reviewSlaTouched.set(false);
      }
      if (savePendingSla) {
        await this.settings.setPendingSla(sheet.id, user, pendingSla);
        this.pendingSla.set('');
        this.pendingSlaTouched.set(false);
      }
      if (saveMaxOpen) {
        await this.settings.setMaxOpen(sheet.id, user, maxOpen);
        this.maxOpen.set('');
        this.maxOpenTouched.set(false);
      }
      if (saveScoreMid) {
        await this.settings.setScoreMid(sheet.id, user, scoreMid);
        this.scoreMid.set('');
        this.scoreMidTouched.set(false);
      }
      if (saveScoreHigh) {
        await this.settings.setScoreHigh(sheet.id, user, scoreHigh);
        this.scoreHigh.set('');
        this.scoreHighTouched.set(false);
      }
      if (saveScoreLog) {
        await this.settings.setScoreLog(sheet.id, user, scoreLog);
        this.scoreLog.set('');
        this.scoreLogTouched.set(false);
      }
      if (saveProofKinds) {
        await this.settings.setProofKinds(sheet.id, user, proofKinds);
        this.proofKinds.set('');
        this.proofKindsTouched.set(false);
      }
      if (saveParent) {
        await this.settings.setParent(sheet.id, user, parent);
        this.rates.inherited.set(await this.rates.fetchInherited(sheet.id, user));
        this.parent.set('');
        this.parentTouched.set(false);
      }
      if (saveFiscalStartMonth) {
        await this.settings.setFiscalStartMonth(sheet.id, user, fiscalStartMonth);
        this.fiscalStartMonth.set('');
        this.fiscalStartMonthTouched.set(false);
      }
      if (saveDefaultGrade) {
        await this.settings.setDefaultGrade(sheet.id, user, defaultGrade);
        this.defaultGrade.set('');
        this.defaultGradeTouched.set(false);
      }
      if (savePot) {
        await this.settings.setPot(sheet.id, user, pot);
        this.pot.set('');
        this.potTouched.set(false);
      }
      if (saveAlertThreshold) {
        await this.settings.setAlertThreshold(sheet.id, user, alertThreshold);
        this.alertThreshold.set('');
        this.alertThresholdTouched.set(false);
      }
      if (saveRounding) {
        await this.settings.setRounding(sheet.id, user, rounding, froms.rounding);
        this.rounding.set('');
        this.roundingFrom.set('');
        this.roundingTouched.set(false);
      }
      if (saveCap) {
        await this.settings.setCap(sheet.id, user, cap, froms.cap);
        this.capFrom.set('');
        this.capTouched.set(false);
      }
      if (saveProofThreshold) {
        await this.settings.setProofThreshold(sheet.id, user, proofThreshold, froms.proofThreshold);
        this.proofThresholdFrom.set('');
        this.proofThresholdTouched.set(false);
      }
      for (const [g, v] of gradeProof) {
        await this.settings.setGradeProofThreshold(sheet.id, user, g, v, (proofFroms[g] ?? '').trim());
        this.gradeProofThresholdFrom.update((t) => {
          const { [g]: _, ...rest } = t;
          return rest;
        });
        this.gradeProofThreshold.update((t) => {
          const { [g]: _, ...rest } = t;
          return rest;
        });
      }
      if (saveNoteThreshold) {
        await this.settings.setNoteThreshold(sheet.id, user, noteThreshold, froms.noteThreshold);
        this.noteThresholdFrom.set('');
        this.noteThresholdTouched.set(false);
      }
      if (saveReviewThreshold) {
        await this.settings.setReviewThreshold(sheet.id, user, reviewThreshold, froms.reviewThreshold);
        this.reviewThresholdFrom.set('');
        this.reviewThresholdTouched.set(false);
      }
      for (const [a, v] of perms) {
        await this.settings.setPermission(sheet.id, user, a, v);
        this.perms.update((t) => {
          const { [a]: _, ...rest } = t;
          return rest;
        });
      }
    } catch (err) {
      this.settingsError.set(reason(err) || 'The settings could not be saved.');
    } finally {
      this.busy.set(false);
    }
  }

  protected async saveRole(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.roleError.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const user = this.roleUser().trim();
    const role = this.role().trim();
    if (!user) {
      this.roleError.set('The user name must not be blank.');
      return;
    }
    if (!(ROLES as readonly string[]).includes(role)) {
      this.roleError.set('The role must be clerk, steward, viewer or restricted.');
      return;
    }
    this.busy.set(true);
    try {
      await this.settings.setRole(sheet.id, this.session.user() ?? '', user, role);
      this.roleUser.set('');
      this.role.set('');
    } catch (err) {
      this.roleError.set(reason(err) || 'The role could not be set.');
    } finally {
      this.busy.set(false);
    }
  }

  protected async saveDelegation(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.delegateError.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const user = this.delegateUser().trim();
    if (!user) {
      this.delegateError.set('The user name must not be blank.');
      return;
    }
    this.busy.set(true);
    try {
      await this.settings.delegate(
        sheet.id,
        this.session.user() ?? '',
        user,
        this.delegateFrom().trim(),
        this.delegateTo().trim(),
      );
      this.delegateUser.set('');
      this.delegateFrom.set('');
      this.delegateTo.set('');
    } catch (err) {
      this.delegateError.set(reason(err) || 'The steward role could not be delegated.');
    } finally {
      this.busy.set(false);
    }
  }
}

function reason(err: unknown): string {
  return err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
}
