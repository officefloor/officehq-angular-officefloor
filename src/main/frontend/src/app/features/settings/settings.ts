import { RatesService } from '../../core/rates.service';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { SheetService } from '../../core/sheet.service';
import { Delegations } from './delegations';
import { Holidays } from './holidays';
import { VoidReasons } from './void-reasons';
import { GradesService } from '../../core/grades.service';
import { DATE_PATTERN, LIMIT_PATTERN, PERM_ACTIONS, PERM_DEFAULTS, PERM_PATTERN, SettingsService, TERMS_PATTERN, TERM_GRADES } from '../../core/settings.service';

function messageOf(e: unknown): string | null {
  return e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
}

// The loaded sheet's settings, each shown as the value in force on the sheet's today; a setting that carries a figure is saved from a from-date
// (the clerk limit, the floor, the terms, the late percent, the policy date, the period numbering from-date, the cap, the proof threshold, the note threshold and the grace days) and the roles assigned to user names on it.
// Re-reads both from the store whenever the sheet is (re)loaded.
@Component({
  selector: 'app-settings',
  imports: [Delegations, Holidays, VoidReasons],
  template: `
    <section aria-labelledby="settings-heading">
      <h2 id="settings-heading">Settings</h2>
      <form (submit)="save($event)" aria-label="Settings">
        <label for="setting-clerk-limit">Clerk limit (blank: no limit)</label>
        <input
          id="setting-clerk-limit"
          data-testid="setting-clerk-limit"
          inputmode="decimal"
          [value]="clerkLimit()"
          (input)="clerkLimit.set(value($event)); clerkLimitEdited = true; settingsError.set(null)"
          (keydown.delete)="clerkLimitEdited = true; settingsError.set(null)"
          (keydown.backspace)="clerkLimitEdited = true; settingsError.set(null)"
        />
        <label for="setting-clerk-limit-from">Clerk limit from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-clerk-limit-from"
          data-testid="setting-clerk-limit-from"
          placeholder="yyyy-mm-dd"
          [value]="fromOf('clerk-limit')"
          (input)="setFrom('clerk-limit', value($event)); clerkLimitEdited = true"
        />
        <label for="setting-floor">Floor (the least a claim's due can be)</label>
        <input
          id="setting-floor"
          data-testid="setting-floor"
          inputmode="decimal"
          [value]="floor()"
          (input)="floor.set(value($event)); floorEdited = true; settingsError.set(null)"
          (keydown.delete)="floorEdited = true; settingsError.set(null)"
          (keydown.backspace)="floorEdited = true; settingsError.set(null)"
        />
        <label for="setting-floor-from">Floor from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-floor-from"
          data-testid="setting-floor-from"
          placeholder="yyyy-mm-dd"
          [value]="fromOf('floor')"
          (input)="setFrom('floor', value($event)); floorEdited = true"
        />
        <label for="setting-terms">Terms (business days after its date a claim is due by)</label>
        <input
          id="setting-terms"
          data-testid="setting-terms"
          inputmode="numeric"
          [value]="terms()"
          (input)="terms.set(value($event)); termsEdited = true; settingsError.set(null)"
          (keydown.delete)="termsEdited = true; settingsError.set(null)"
          (keydown.backspace)="termsEdited = true; settingsError.set(null)"
        />
        <label for="setting-terms-from">Terms from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-terms-from"
          data-testid="setting-terms-from"
          placeholder="yyyy-mm-dd"
          [value]="fromOf('terms')"
          (input)="setFrom('terms', value($event)); termsEdited = true"
        />
        @for (g of grades; track g) {
          <label [for]="'setting-terms-' + g">Terms of grade {{ g }} (days; blank: the sheet's terms)</label>
          <input
            [id]="'setting-terms-' + g"
            [attr.data-testid]="'setting-terms-' + g"
            inputmode="numeric"
            [value]="gradeTerms()[g] ?? ''"
            (input)="setGradeTerms(g, value($event))"
            (keydown.delete)="gradeTermsEdited.add(g); settingsError.set(null)"
            (keydown.backspace)="gradeTermsEdited.add(g); settingsError.set(null)"
          />
          <label [for]="'setting-terms-' + g + '-from'">Terms of grade {{ g }} from (yyyy-mm-dd; blank: the sheet's today)</label>
          <input
            [id]="'setting-terms-' + g + '-from'"
            [attr.data-testid]="'setting-terms-' + g + '-from'"
            placeholder="yyyy-mm-dd"
            [value]="fromOf('terms-' + g)"
            (input)="setFrom('terms-' + g, value($event)); gradeTermsEdited.add(g)"
          />
        }
        @for (g of grades; track g) {
          <label [for]="'setting-grace-' + g">Grace days of grade {{ g }} (whole days after a claim's due-by before it is overdue; blank: none)</label>
          <input
            [id]="'setting-grace-' + g"
            [attr.data-testid]="'setting-grace-' + g"
            inputmode="numeric"
            [value]="gradeGrace()[g] ?? ''"
            (input)="setGradeGrace(g, value($event))"
            (keydown.delete)="gradeGraceEdited.add(g); settingsError.set(null)"
            (keydown.backspace)="gradeGraceEdited.add(g); settingsError.set(null)"
          />
          <label [for]="'setting-grace-' + g + '-from'">Grace days of grade {{ g }} from (yyyy-mm-dd; blank: the sheet's today)</label>
          <input
            [id]="'setting-grace-' + g + '-from'"
            [attr.data-testid]="'setting-grace-' + g + '-from'"
            placeholder="yyyy-mm-dd"
            [value]="fromOf('grace-' + g)"
            (input)="setFrom('grace-' + g, value($event)); gradeGraceEdited.add(g)"
          />
        }
        @for (g of grades; track g) {
          <label [for]="'setting-clerk-limit-' + g">Clerk limit of grade {{ g }} (in place of the sheet's for its people's claims; blank: none)</label>
          <input
            [id]="'setting-clerk-limit-' + g"
            [attr.data-testid]="'setting-clerk-limit-' + g"
            inputmode="decimal"
            [value]="gradeClerk()[g] ?? ''"
            (input)="setGradeClerk(g, value($event))"
            (keydown.delete)="gradeClerkEdited.add(g); settingsError.set(null)"
            (keydown.backspace)="gradeClerkEdited.add(g); settingsError.set(null)"
          />
          <label [for]="'setting-clerk-limit-' + g + '-from'">Clerk limit of grade {{ g }} from (yyyy-mm-dd; blank: the sheet's today)</label>
          <input
            [id]="'setting-clerk-limit-' + g + '-from'"
            [attr.data-testid]="'setting-clerk-limit-' + g + '-from'"
            placeholder="yyyy-mm-dd"
            [value]="fromOf('clerk-limit-' + g)"
            (input)="setFrom('clerk-limit-' + g, value($event)); gradeClerkEdited.add(g)"
          />
        }
        @for (g of grades; track g) {
          <label [for]="'setting-proof-threshold-' + g">Proof threshold of grade {{ g }} (in place of the sheet's for its claims; blank: none)</label>
          <input
            [id]="'setting-proof-threshold-' + g"
            [attr.data-testid]="'setting-proof-threshold-' + g"
            inputmode="decimal"
            [value]="gradeProof()[g] ?? ''"
            (input)="setGradeProof(g, value($event))"
            (keydown.delete)="gradeProofEdited.add(g); settingsError.set(null)"
            (keydown.backspace)="gradeProofEdited.add(g); settingsError.set(null)"
          />
          <label [for]="'setting-proof-threshold-' + g + '-from'">Proof threshold of grade {{ g }} from (yyyy-mm-dd; blank: the sheet's today)</label>
          <input
            [id]="'setting-proof-threshold-' + g + '-from'"
            [attr.data-testid]="'setting-proof-threshold-' + g + '-from'"
            placeholder="yyyy-mm-dd"
            [value]="fromOf('proof-threshold-' + g)"
            (input)="setFrom('proof-threshold-' + g, value($event)); gradeProofEdited.add(g)"
          />
        }
        <label for="setting-late-pct">Late percent (of an overdue claim's figure plus its earlier late charges, every full 30 days)</label>
        <input
          id="setting-late-pct"
          data-testid="setting-late-pct"
          inputmode="decimal"
          [value]="latePct()"
          (input)="latePct.set(value($event)); latePctEdited = true; settingsError.set(null)"
          (keydown.delete)="latePctEdited = true; settingsError.set(null)"
          (keydown.backspace)="latePctEdited = true; settingsError.set(null)"
        />
        <label for="setting-late-pct-from">Late percent from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-late-pct-from"
          data-testid="setting-late-pct-from"
          placeholder="yyyy-mm-dd"
          [value]="fromOf('late-pct')"
          (input)="setFrom('late-pct', value($event)); latePctEdited = true"
        />
        <label for="setting-policy-date">Policy date (yyyy-mm-dd; a claim dated before it rounds half up, on or after it half to even; blank: the sheet's today)</label>
        <input
          id="setting-policy-date"
          data-testid="setting-policy-date"
          placeholder="yyyy-mm-dd"
          [value]="policyDate()"
          (input)="policyDate.set(value($event)); policyDateEdited = true; settingsError.set(null)"
          (keydown.delete)="policyDateEdited = true; settingsError.set(null)"
          (keydown.backspace)="policyDateEdited = true; settingsError.set(null)"
        />
        <label for="setting-period-numbering-from">Period numbering from (yyyy-mm-dd; from the sheet's today on or after it, a claim opened is numbered within its period; blank: off)</label>
        <input
          id="setting-period-numbering-from"
          data-testid="setting-period-numbering-from"
          placeholder="yyyy-mm-dd"
          [value]="periodNumberingFrom()"
          (input)="periodNumberingFrom.set(value($event)); periodNumberingFromEdited = true; settingsError.set(null)"
          (keydown.delete)="periodNumberingFromEdited = true; settingsError.set(null)"
          (keydown.backspace)="periodNumberingFromEdited = true; settingsError.set(null)"
        />
        <label for="setting-entry-date">Entry date (yyyy-mm-dd; while set, a new claim without a date takes it in place of the sheet's today; blank: off)</label>
        <input
          id="setting-entry-date"
          data-testid="setting-entry-date"
          placeholder="yyyy-mm-dd"
          [value]="entryDate()"
          (input)="entryDate.set(value($event)); entryDateEdited = true; settingsError.set(null)"
          (keydown.delete)="entryDateEdited = true; settingsError.set(null)"
          (keydown.backspace)="entryDateEdited = true; settingsError.set(null)"
        />
        <label for="setting-grace-days">Grace days (whole days after a period's to-date before a change of today closes it; blank: off)</label>
        <input
          id="setting-grace-days"
          data-testid="setting-grace-days"
          inputmode="numeric"
          [value]="graceDays()"
          (input)="graceDays.set(value($event)); graceDaysEdited = true; settingsError.set(null)"
          (keydown.delete)="graceDaysEdited = true; settingsError.set(null)"
          (keydown.backspace)="graceDaysEdited = true; settingsError.set(null)"
        />
        <label for="setting-escalate-after">Escalate after (whole days since a claim's previous reminder before reminding it escalates it; blank: off)</label>
        <input
          id="setting-escalate-after"
          data-testid="setting-escalate-after"
          inputmode="numeric"
          [value]="escalateAfter()"
          (input)="escalateAfter.set(value($event)); escalateAfterEdited = true; settingsError.set(null)"
          (keydown.delete)="escalateAfterEdited = true; settingsError.set(null)"
          (keydown.backspace)="escalateAfterEdited = true; settingsError.set(null)"
        />
        <label for="setting-review-sla">Review SLA (whole days a REVIEW claim may wait from its review day before it is review-late; blank: none)</label>
        <input
          id="setting-review-sla"
          data-testid="setting-review-sla"
          inputmode="numeric"
          [value]="reviewSla()"
          (input)="reviewSla.set(value($event)); reviewSlaEdited = true; settingsError.set(null)"
          (keydown.delete)="reviewSlaEdited = true; settingsError.set(null)"
          (keydown.backspace)="reviewSlaEdited = true; settingsError.set(null)"
        />
        <label for="setting-pending-sla">Pending SLA (whole days a PENDING claim may wait from its pending day before it is pending-late; blank: none)</label>
        <input
          id="setting-pending-sla"
          data-testid="setting-pending-sla"
          inputmode="numeric"
          [value]="pendingSla()"
          (input)="pendingSla.set(value($event)); pendingSlaEdited = true; settingsError.set(null)"
          (keydown.delete)="pendingSlaEdited = true; settingsError.set(null)"
          (keydown.backspace)="pendingSlaEdited = true; settingsError.set(null)"
        />
        <label for="setting-max-open">Maximum open claims per person (whole number of OPEN or PENDING claims; blank: none)</label>
        <input
          id="setting-max-open"
          data-testid="setting-max-open"
          inputmode="numeric"
          [value]="maxOpen()"
          (input)="maxOpen.set(value($event)); maxOpenEdited = true; settingsError.set(null)"
          (keydown.delete)="maxOpenEdited = true; settingsError.set(null)"
          (keydown.backspace)="maxOpenEdited = true; settingsError.set(null)"
        />
        <label for="setting-score-mid">Mid score threshold (whole number: a score at or above it is MID; blank: none)</label>
        <input
          id="setting-score-mid"
          data-testid="setting-score-mid"
          inputmode="numeric"
          [value]="scoreMid()"
          (input)="scoreMid.set(value($event)); scoreMidEdited = true; settingsError.set(null)"
          (keydown.delete)="scoreMidEdited = true; settingsError.set(null)"
          (keydown.backspace)="scoreMidEdited = true; settingsError.set(null)"
        />
        <label for="setting-score-high">High score threshold (whole number: a score at or above it is HIGH; blank: none)</label>
        <input
          id="setting-score-high"
          data-testid="setting-score-high"
          inputmode="numeric"
          [value]="scoreHigh()"
          (input)="scoreHigh.set(value($event)); scoreHighEdited = true; settingsError.set(null)"
          (keydown.delete)="scoreHighEdited = true; settingsError.set(null)"
          (keydown.backspace)="scoreHighEdited = true; settingsError.set(null)"
        />
        <label for="setting-score-log">Score log (on: a change of today writes each person's score; blank: off)</label>
        <input
          id="setting-score-log"
          data-testid="setting-score-log"
          [value]="scoreLog()"
          (input)="scoreLog.set(value($event)); scoreLogEdited = true; settingsError.set(null)"
          (keydown.delete)="scoreLogEdited = true; settingsError.set(null)"
          (keydown.backspace)="scoreLogEdited = true; settingsError.set(null)"
        />
        <label for="setting-proof-kinds">Proof kinds (receipt or photo, comma separated: a claim above the proof threshold needs a proof of each; blank: none)</label>
        <input
          id="setting-proof-kinds"
          data-testid="setting-proof-kinds"
          [value]="proofKinds()"
          (input)="proofKinds.set(value($event)); proofKindsEdited = true; settingsError.set(null)"
          (keydown.delete)="proofKindsEdited = true; settingsError.set(null)"
          (keydown.backspace)="proofKindsEdited = true; settingsError.set(null)"
        />
        <label for="setting-default-grade">Default grade (A, B or C: the grade quick-add and an import line with a blank grade give a new person; blank: A)</label>
        <input
          id="setting-default-grade"
          data-testid="setting-default-grade"
          [value]="defaultGrade()"
          (input)="defaultGrade.set(value($event)); defaultGradeEdited = true; settingsError.set(null)"
          (keydown.delete)="defaultGradeEdited = true; settingsError.set(null)"
          (keydown.backspace)="defaultGradeEdited = true; settingsError.set(null)"
        />
        <label for="setting-pot">Pot (shared out among the members of each balanced pool that is in no other pool; blank: none)</label>
        <input
          id="setting-pot"
          data-testid="setting-pot"
          inputmode="decimal"
          [value]="pot()"
          (input)="pot.set(value($event)); potEdited = true; settingsError.set(null)"
          (keydown.delete)="potEdited = true; settingsError.set(null)"
          (keydown.backspace)="potEdited = true; settingsError.set(null)"
        />
        <label for="setting-alert-threshold">Alert threshold (a person whose due-total goes above it is alerted; blank: off)</label>
        <input
          id="setting-alert-threshold"
          data-testid="setting-alert-threshold"
          inputmode="decimal"
          [value]="alertThreshold()"
          (input)="alertThreshold.set(value($event)); alertThresholdEdited = true; settingsError.set(null)"
          (keydown.delete)="alertThresholdEdited = true; settingsError.set(null)"
          (keydown.backspace)="alertThresholdEdited = true; settingsError.set(null)"
        />
        <label for="setting-parent">Parent sheet (its rates apply on the dates this sheet has none; blank: none)</label>
        <input
          id="setting-parent"
          data-testid="setting-parent"
          [value]="parent()"
          (input)="parent.set(value($event)); parentEdited = true; settingsError.set(null)"
          (keydown.delete)="parentEdited = true; settingsError.set(null)"
          (keydown.backspace)="parentEdited = true; settingsError.set(null)"
        />
        <label for="setting-fiscal-start-month">Fiscal year start month (1 to 12)</label>
        <input
          id="setting-fiscal-start-month"
          data-testid="setting-fiscal-start-month"
          inputmode="numeric"
          [value]="fiscalStartMonth()"
          (input)="fiscalStartMonth.set(value($event)); fiscalStartMonthEdited = true; settingsError.set(null)"
          (keydown.delete)="fiscalStartMonthEdited = true; settingsError.set(null)"
          (keydown.backspace)="fiscalStartMonthEdited = true; settingsError.set(null)"
        />
        <label for="setting-cap">Cap (the most a person's due-total can be; blank: no cap)</label>
        <input
          id="setting-cap"
          data-testid="setting-cap"
          inputmode="decimal"
          [value]="cap()"
          (input)="cap.set(value($event)); capEdited = true; settingsError.set(null)"
          (keydown.delete)="capEdited = true; settingsError.set(null)"
          (keydown.backspace)="capEdited = true; settingsError.set(null)"
        />
        <label for="setting-cap-from">Cap from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-cap-from"
          data-testid="setting-cap-from"
          placeholder="yyyy-mm-dd"
          [value]="fromOf('cap')"
          (input)="setFrom('cap', value($event)); capEdited = true"
        />
        <label for="setting-proof-threshold">Proof threshold (a claim due above it needs a proof to be settled; blank: none)</label>
        <input
          id="setting-proof-threshold"
          data-testid="setting-proof-threshold"
          inputmode="decimal"
          [value]="proofThreshold()"
          (input)="proofThreshold.set(value($event)); proofThresholdEdited = true; settingsError.set(null)"
          (keydown.delete)="proofThresholdEdited = true; settingsError.set(null)"
          (keydown.backspace)="proofThresholdEdited = true; settingsError.set(null)"
        />
        <label for="setting-proof-threshold-from">Proof threshold from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-proof-threshold-from"
          data-testid="setting-proof-threshold-from"
          placeholder="yyyy-mm-dd"
          [value]="fromOf('proof-threshold')"
          (input)="setFrom('proof-threshold', value($event)); proofThresholdEdited = true"
        />
        <label for="setting-note-threshold">Note threshold (a claim due above it cannot be opened with an empty note; blank: none)</label>
        <input
          id="setting-note-threshold"
          data-testid="setting-note-threshold"
          inputmode="decimal"
          [value]="noteThreshold()"
          (input)="noteThreshold.set(value($event)); noteThresholdEdited = true; settingsError.set(null)"
          (keydown.delete)="noteThresholdEdited = true; settingsError.set(null)"
          (keydown.backspace)="noteThresholdEdited = true; settingsError.set(null)"
        />
        <label for="setting-note-threshold-from">Note threshold from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-note-threshold-from"
          data-testid="setting-note-threshold-from"
          placeholder="yyyy-mm-dd"
          [value]="fromOf('note-threshold')"
          (input)="setFrom('note-threshold', value($event)); noteThresholdEdited = true"
        />
        <label for="setting-review-threshold">Review threshold (a claim due above it goes to REVIEW when opened, until a steward reviews it; blank: none)</label>
        <input
          id="setting-review-threshold"
          data-testid="setting-review-threshold"
          inputmode="decimal"
          [value]="reviewThreshold()"
          (input)="reviewThreshold.set(value($event)); reviewThresholdEdited = true; settingsError.set(null)"
          (keydown.delete)="reviewThresholdEdited = true; settingsError.set(null)"
          (keydown.backspace)="reviewThresholdEdited = true; settingsError.set(null)"
        />
        <label for="setting-review-threshold-from">Review threshold from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-review-threshold-from"
          data-testid="setting-review-threshold-from"
          placeholder="yyyy-mm-dd"
          [value]="fromOf('review-threshold')"
          (input)="setFrom('review-threshold', value($event)); reviewThresholdEdited = true"
        />
        <label for="setting-rounding">Rounding mode (half-up or half-even; a claim dated while one is in force rounds by it; blank: none, the policy date decides)</label>
        <input
          id="setting-rounding"
          data-testid="setting-rounding"
          list="rounding-options"
          [value]="rounding()"
          (input)="rounding.set(value($event)); roundingEdited = true; settingsError.set(null)"
          (keydown.delete)="roundingEdited = true; settingsError.set(null)"
          (keydown.backspace)="roundingEdited = true; settingsError.set(null)"
        />
        <datalist id="rounding-options">
          <option value="half-up"></option>
          <option value="half-even"></option>
        </datalist>
        <label for="setting-rounding-from">Rounding mode from (yyyy-mm-dd; blank: the sheet's today)</label>
        <input
          id="setting-rounding-from"
          data-testid="setting-rounding-from"
          placeholder="yyyy-mm-dd"
          [value]="fromOf('rounding')"
          (input)="setFrom('rounding', value($event)); roundingEdited = true"
        />
        <fieldset>
          <legend>Permissions (roles that may take each action, comma separated: clerk, steward; blank: the standing rule)</legend>
          @for (a of permActions; track a) {
            <label [for]="'setting-perm-' + a">Who may {{ a }} (blank: {{ permDefaults[a] }})</label>
            <input
              [id]="'setting-perm-' + a"
              [attr.data-testid]="'setting-perm-' + a"
              list="perm-options"
              [value]="perms()[a] ?? ''"
              (input)="setPerm(a, value($event))"
              (keydown.delete)="permsEdited.add(a); settingsError.set(null)"
              (keydown.backspace)="permsEdited.add(a); settingsError.set(null)"
            />
          }
          <datalist id="perm-options">
            <option value="clerk"></option>
            <option value="steward"></option>
            <option value="clerk,steward"></option>
          </datalist>
        </fieldset>
        <button type="submit" data-testid="settings-save">Save settings</button>
      </form>
      @if (settingsError(); as err) {
        <p role="alert" data-testid="settings-error">{{ err }}</p>
      }
      <p>
        Clerk limit in force:
        <strong data-testid="setting-clerk-limit-current">{{ service.settings()?.clerkLimit ?? '' }}</strong>
      </p>
      @for (g of grades; track g) {
        <p>
          Clerk limit of grade {{ g }} in force (blank: none):
          <strong [attr.data-testid]="'setting-clerk-limit-' + g + '-current'">{{ service.settings()?.gradeClerk?.[g] ?? '' }}</strong>
        </p>
      }
      <p>
        Floor in force:
        <strong data-testid="setting-floor-current">{{ service.settings()?.floor ?? '' }}</strong>
      </p>
      <p>
        Terms in force:
        <strong data-testid="setting-terms-current">{{ service.settings()?.terms ?? '' }}</strong>
      </p>
      @for (g of grades; track g) {
        <p>
          Terms of grade {{ g }} (blank: the sheet's terms):
          <strong [attr.data-testid]="'setting-terms-' + g + '-current'">{{ service.settings()?.gradeTerms?.[g] ?? '' }}</strong>
        </p>
      }
      @for (g of grades; track g) {
        <p>
          Grace days of grade {{ g }} (blank: none):
          <strong [attr.data-testid]="'setting-grace-' + g + '-current'">{{ service.settings()?.gradeGrace?.[g] ?? '' }}</strong>
        </p>
      }
      <p>
        Late percent in force:
        <strong data-testid="setting-late-pct-current">{{ service.settings()?.latePct ?? '' }}</strong>
      </p>

      <p>
        Policy date set (blank: the sheet's today):
        <strong data-testid="setting-policy-date-current">{{ service.settings()?.policyDate ?? '' }}</strong>
      </p>
      <p>
        Period numbering from (blank: off):
        <strong data-testid="setting-period-numbering-from-current">{{ service.settings()?.periodNumberingFrom ?? '' }}</strong>
      </p>
      <p>
        Entry date (blank: off):
        <strong data-testid="setting-entry-date-current">{{ service.settings()?.entryDate ?? '' }}</strong>
      </p>
      <p>
        Grace days (blank: off):
        <strong data-testid="setting-grace-days-current">{{ service.settings()?.graceDays ?? '' }}</strong>
      </p>
      <p>
        Escalate after (blank: off):
        <strong data-testid="setting-escalate-after-current">{{ service.settings()?.escalateAfter ?? '' }}</strong>
      </p>
      <p>
        Review SLA (blank: none):
        <strong data-testid="setting-review-sla-current">{{ service.settings()?.reviewSla ?? '' }}</strong>
      </p>
      <p>
        Pending SLA (blank: none):
        <strong data-testid="setting-pending-sla-current">{{ service.settings()?.pendingSla ?? '' }}</strong>
      </p>
      <p>
        Maximum open claims per person (blank: none):
        <strong data-testid="setting-max-open-current">{{ service.settings()?.maxOpen ?? '' }}</strong>
      </p>
      <p>
        Mid score threshold (blank: none):
        <strong data-testid="setting-score-mid-current">{{ service.settings()?.scoreMid ?? '' }}</strong>
      </p>
      <p>
        High score threshold (blank: none):
        <strong data-testid="setting-score-high-current">{{ service.settings()?.scoreHigh ?? '' }}</strong>
      </p>
      <p>
        Score log (blank: off):
        <strong data-testid="setting-score-log-current">{{ service.settings()?.scoreLog ?? '' }}</strong>
      </p>
      <p>
        Proof kinds (blank: none):
        <strong data-testid="setting-proof-kinds-current">{{ service.settings()?.proofKinds ?? '' }}</strong>
      </p>
      <p>
        Default grade (blank: A):
        <strong data-testid="setting-default-grade-current">{{ service.settings()?.defaultGrade ?? '' }}</strong>
      </p>
      <p>
        Pot (blank: none):
        <strong data-testid="setting-pot-current">{{ service.settings()?.pot ?? '' }}</strong>
      </p>
      <p>
        Alert threshold (blank: off):
        <strong data-testid="setting-alert-threshold-current">{{ service.settings()?.alertThreshold ?? '' }}</strong>
      </p>
      <p>
        Parent sheet (blank: none):
        <strong data-testid="setting-parent-current">{{ service.settings()?.parent ?? '' }}</strong>
      </p>
      <p>
        Fiscal year start month:
        <strong data-testid="setting-fiscal-start-month-current">{{ service.settings()?.fiscalStartMonth ?? '' }}</strong>
      </p>
      <p>
        Cap in force (blank: no cap):
        <strong data-testid="setting-cap-current">{{ service.settings()?.cap ?? '' }}</strong>
      </p>
      <p>
        Proof threshold in force (blank: none):
        <strong data-testid="setting-proof-threshold-current">{{ service.settings()?.proofThreshold ?? '' }}</strong>
      </p>
      @for (g of grades; track g) {
        <p>
          Proof threshold of grade {{ g }} in force (blank: none):
          <strong [attr.data-testid]="'setting-proof-threshold-' + g + '-current'">{{ service.settings()?.gradeProof?.[g] ?? '' }}</strong>
        </p>
      }
      <p>
        Note threshold in force (blank: none):
        <strong data-testid="setting-note-threshold-current">{{ service.settings()?.noteThreshold ?? '' }}</strong>
      </p>
      <p>
        Review threshold in force (blank: none):
        <strong data-testid="setting-review-threshold-current">{{ service.settings()?.reviewThreshold ?? '' }}</strong>
      </p>
      <p>
        Rounding mode in force (blank: none, the policy date decides):
        <strong data-testid="setting-rounding-current">{{ service.settings()?.rounding ?? '' }}</strong>
      </p>
      @for (a of permActions; track a) {
        <p>
          Who may {{ a }} (blank: {{ permDefaults[a] }}):
          <strong [attr.data-testid]="'setting-perm-' + a + '-current'">{{ service.settings()?.perms?.[a] ?? '' }}</strong>
        </p>
      }

      <h3 id="roles-heading">Roles</h3>
      <form (submit)="assign($event)" aria-labelledby="roles-heading">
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
          [value]="role()"
          (input)="role.set(value($event)); roleError.set(null)"
        />
        <datalist id="role-options">
          <option value="clerk"></option>
          <option value="steward"></option>
          <option value="viewer"></option>
        </datalist>
        <button type="submit" data-testid="role-form-submit">Set role</button>
      </form>
      @if (roleError(); as err) {
        <p role="alert" data-testid="role-form-error">{{ err }}</p>
      }
      @if (listError(); as err) {
        <p role="alert" data-testid="settings-load-error">{{ err }}</p>
      }
      <table data-testid="roles-list">
        <caption>Assigned roles (anyone else is a clerk)</caption>
        <thead>
          <tr>
            <th scope="col">User</th>
            <th scope="col">Role</th>
          </tr>
        </thead>
        <tbody>
          @for (r of service.roles(); track r.name) {
            <tr [attr.data-testid]="'role-row-' + r.name">
              <td data-testid="role-user">{{ r.name }}</td>
              <td data-testid="role-value">{{ r.role }}</td>
            </tr>
          }
        </tbody>
      </table>
      <app-delegations />
      <app-holidays />
      <app-void-reasons />
    </section>
  `,
})
export class Settings {
  private readonly session = inject(Session);
  private readonly sheets = inject(SheetService);
  protected readonly service = inject(SettingsService);
  private readonly rates = inject(RatesService);
  /** The sheet's grades, in order (any of them may be the default grade). */
  private readonly sheetGrades = inject(GradesService).codes;

  protected readonly clerkLimit = signal('');
  protected readonly floor = signal('');
  protected readonly terms = signal('');
  protected readonly latePct = signal('');
  protected readonly grades = TERM_GRADES;
  /** Each grade's own terms as typed, by grade. */
  protected readonly gradeTerms = signal<Record<string, string>>({});
  /** The grades whose own terms were edited since the last save. */
  protected gradeTermsEdited = new Set<string>();
  /** Each grade's grace days as typed, by grade. */
  protected readonly gradeGrace = signal<Record<string, string>>({});
  /** The grades whose grace days were edited since the last save. */
  protected gradeGraceEdited = new Set<string>();
  /** Each grade's proof threshold as typed, by grade. */
  protected readonly gradeProof = signal<Record<string, string>>({});
  /** The grades whose proof threshold was edited since the last save. */
  protected gradeProofEdited = new Set<string>();
  protected readonly gradeClerk = signal<Record<string, string>>({});
  protected gradeClerkEdited = new Set<string>();
  protected readonly permActions = PERM_ACTIONS;
  protected readonly permDefaults = PERM_DEFAULTS;
  /** Each action's permitted roles as typed, by action. */
  protected readonly perms = signal<Record<string, string>>({});
  /** The actions whose permitted roles were edited since the last save. */
  protected permsEdited = new Set<string>();
  protected readonly policyDate = signal('');
  protected readonly periodNumberingFrom = signal('');
  protected readonly entryDate = signal('');
  protected readonly cap = signal('');
  protected readonly graceDays = signal('');
  protected readonly escalateAfter = signal('');
  protected readonly reviewSla = signal('');
  protected readonly pendingSla = signal('');
  protected readonly maxOpen = signal('');
  protected readonly scoreMid = signal('');
  protected readonly scoreHigh = signal('');
  protected readonly scoreLog = signal('');
  protected readonly proofKinds = signal('');
  protected readonly defaultGrade = signal('');
  protected readonly pot = signal('');
  protected readonly alertThreshold = signal('');
  protected readonly parent = signal('');
  protected readonly fiscalStartMonth = signal('');
  protected readonly proofThreshold = signal('');
  protected readonly noteThreshold = signal('');
  protected readonly reviewThreshold = signal('');
  protected readonly rounding = signal('');
  /** The from-date typed for each dated setting, by key ('' or absent: the sheet's today). */
  protected readonly from = signal<Record<string, string>>({});
  /**
   * Whether each setting's field was edited since the last save: a save sends only those. Clearing a
   * field (Delete or Backspace) counts as editing it even when it was already blank.
   */
  protected clerkLimitEdited = false;
  protected floorEdited = false;
  protected termsEdited = false;
  protected latePctEdited = false;
  protected policyDateEdited = false;
  protected periodNumberingFromEdited = false;
  protected entryDateEdited = false;
  protected capEdited = false;
  protected graceDaysEdited = false;
  protected escalateAfterEdited = false;
  protected reviewSlaEdited = false;
  protected pendingSlaEdited = false;
  protected maxOpenEdited = false;
  protected scoreMidEdited = false;
  protected scoreHighEdited = false;
  protected scoreLogEdited = false;
  protected proofKindsEdited = false;
  protected defaultGradeEdited = false;
  protected potEdited = false;
  protected alertThresholdEdited = false;
  protected parentEdited = false;
  protected fiscalStartMonthEdited = false;
  protected proofThresholdEdited = false;
  protected noteThresholdEdited = false;
  protected reviewThresholdEdited = false;
  protected roundingEdited = false;
  protected readonly roleUser = signal('');
  protected readonly role = signal('');
  protected readonly settingsError = signal<string | null>(null);
  protected readonly roleError = signal<string | null>(null);
  protected readonly listError = signal<string | null>(null);
  private saving = false;
  private assigning = false;

  constructor() {
    effect(() => {
      const sheet = this.sheets.current();
      this.settingsError.set(null);
      this.roleError.set(null);
      this.listError.set(null);
      if (sheet) {
        this.service
          .reload(sheet.id)
          .then(() => {
            this.clerkLimit.set(this.service.settings()?.clerkLimit ?? '');
            this.floor.set(this.service.settings()?.floor ?? '');
            this.terms.set(this.service.settings()?.terms ?? '');
            this.gradeTerms.set({ ...(this.service.settings()?.gradeTerms ?? {}) });
            this.gradeTermsEdited = new Set();
            this.gradeGrace.set({ ...(this.service.settings()?.gradeGrace ?? {}) });
            this.gradeGraceEdited = new Set();
            this.gradeProof.set({ ...(this.service.settings()?.gradeProof ?? {}) });
            this.gradeProofEdited = new Set();
            this.gradeClerk.set({ ...(this.service.settings()?.gradeClerk ?? {}) });
            this.gradeClerkEdited = new Set();
            this.perms.set({ ...(this.service.settings()?.perms ?? {}) });
            this.permsEdited = new Set();
            this.latePct.set(this.service.settings()?.latePct ?? '');
            this.policyDate.set(this.service.settings()?.policyDate ?? '');
            this.clerkLimitEdited = false;
            this.floorEdited = false;
            this.termsEdited = false;
            this.latePctEdited = false;
            this.periodNumberingFrom.set(this.service.settings()?.periodNumberingFrom ?? '');
            this.policyDateEdited = false;
            this.periodNumberingFromEdited = false;
            this.entryDate.set(this.service.settings()?.entryDate ?? '');
            this.entryDateEdited = false;
            this.cap.set(this.service.settings()?.cap ?? '');
            this.capEdited = false;
            this.graceDays.set(this.service.settings()?.graceDays ?? '');
            this.graceDaysEdited = false;
            this.escalateAfter.set(this.service.settings()?.escalateAfter ?? '');
            this.escalateAfterEdited = false;
            this.reviewSla.set(this.service.settings()?.reviewSla ?? '');
            this.reviewSlaEdited = false;
            this.pendingSla.set(this.service.settings()?.pendingSla ?? '');
            this.pendingSlaEdited = false;
            this.maxOpen.set(this.service.settings()?.maxOpen ?? '');
            this.maxOpenEdited = false;
            this.scoreMid.set(this.service.settings()?.scoreMid ?? '');
            this.scoreMidEdited = false;
            this.scoreHigh.set(this.service.settings()?.scoreHigh ?? '');
            this.scoreHighEdited = false;
            this.scoreLog.set(this.service.settings()?.scoreLog ?? '');
            this.scoreLogEdited = false;
            this.proofKinds.set(this.service.settings()?.proofKinds ?? '');
            this.proofKindsEdited = false;
            this.defaultGrade.set(this.service.settings()?.defaultGrade ?? '');
            this.defaultGradeEdited = false;
            this.pot.set(this.service.settings()?.pot ?? '');
            this.potEdited = false;
            this.alertThreshold.set(this.service.settings()?.alertThreshold ?? '');
            this.alertThresholdEdited = false;
            this.parent.set(this.service.settings()?.parent ?? '');
            this.parentEdited = false;
            this.fiscalStartMonth.set(this.service.settings()?.fiscalStartMonth ?? '');
            this.fiscalStartMonthEdited = false;
            this.proofThreshold.set(this.service.settings()?.proofThreshold ?? '');
            this.proofThresholdEdited = false;
            this.noteThreshold.set(this.service.settings()?.noteThreshold ?? '');
            this.noteThresholdEdited = false;
            this.reviewThreshold.set(this.service.settings()?.reviewThreshold ?? '');
            this.reviewThresholdEdited = false;
            this.rounding.set(this.service.settings()?.rounding ?? '');
            this.roundingEdited = false;
            this.from.set({});
          })
          .catch(() => this.listError.set('The settings could not be loaded.'));
      }
    });
  }

  protected fromOf(key: string): string {
    return this.from()[key] ?? '';
  }

  protected setFrom(key: string, date: string): void {
    this.from.update((m) => ({ ...m, [key]: date }));
    this.settingsError.set(null);
  }

  protected setGradeTerms(grade: string, days: string): void {
    this.gradeTerms.update((m) => ({ ...m, [grade]: days }));
    this.gradeTermsEdited.add(grade);
    this.settingsError.set(null);
  }

  protected setGradeGrace(grade: string, days: string): void {
    this.gradeGrace.update((m) => ({ ...m, [grade]: days }));
    this.gradeGraceEdited.add(grade);
    this.settingsError.set(null);
  }

  protected setGradeProof(grade: string, amount: string): void {
    this.gradeProof.update((m) => ({ ...m, [grade]: amount }));
    this.gradeProofEdited.add(grade);
    this.settingsError.set(null);
  }

  protected setGradeClerk(grade: string, amount: string): void {
    this.gradeClerk.update((m) => ({ ...m, [grade]: amount }));
    this.gradeClerkEdited.add(grade);
    this.settingsError.set(null);
  }

  protected setPerm(action: string, roles: string): void {
    this.perms.update((m) => ({ ...m, [action]: roles }));
    this.permsEdited.add(action);
    this.settingsError.set(null);
  }

  protected value(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected async save(event: Event): Promise<void> {
    event.preventDefault();
    if (this.saving) return;
    this.settingsError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.settingsError.set('Load a sheet first.');
      return;
    }
    const limit = this.clerkLimit().trim();
    if (limit && !LIMIT_PATTERN.test(limit)) {
      this.settingsError.set('The clerk limit must be a number, 0.00 or more, with at most two decimals.');
      return;
    }
    // Only the settings edited are saved; with none edited, all are saved as they stand.
    const all = !this.clerkLimitEdited && !this.floorEdited && !this.termsEdited && !this.latePctEdited && !this.policyDateEdited
      && !this.periodNumberingFromEdited && !this.entryDateEdited && !this.capEdited && !this.graceDaysEdited && !this.escalateAfterEdited && !this.reviewSlaEdited && !this.pendingSlaEdited && !this.maxOpenEdited && !this.scoreMidEdited && !this.scoreHighEdited && !this.scoreLogEdited && !this.proofKindsEdited && !this.defaultGradeEdited && !this.potEdited && !this.alertThresholdEdited && !this.parentEdited && !this.fiscalStartMonthEdited && !this.proofThresholdEdited && !this.noteThresholdEdited && !this.reviewThresholdEdited && !this.roundingEdited && this.gradeTermsEdited.size === 0
      && this.gradeGraceEdited.size === 0
      && this.gradeProofEdited.size === 0
      && this.gradeClerkEdited.size === 0
      && this.permsEdited.size === 0;
    const floor = this.floor().trim();
    const terms = this.terms().trim();
    const latePct = this.latePct().trim();
    const policyDate = this.policyDate().trim();
    const periodNumberingFrom = this.periodNumberingFrom().trim();
    const entryDate = this.entryDate().trim();
    const cap = this.cap().trim();
    const graceDays = this.graceDays().trim();
    const escalateAfter = this.escalateAfter().trim();
    const reviewSla = this.reviewSla().trim();
    const pendingSla = this.pendingSla().trim();
    const maxOpen = this.maxOpen().trim();
    const scoreMid = this.scoreMid().trim();
    const scoreHigh = this.scoreHigh().trim();
    const scoreLog = this.scoreLog().trim().toLowerCase();
    const pot = this.pot().trim();
    const alertThreshold = this.alertThreshold().trim();
    const proofThreshold = this.proofThreshold().trim();
    const noteThreshold = this.noteThreshold().trim();
    const reviewThreshold = this.reviewThreshold().trim();
    // A grade's own terms are saved only when edited (blank: the grade uses the sheet's terms again).
    const gradeTerms: Record<string, string> = {};
    for (const g of this.gradeTermsEdited) gradeTerms[g] = (this.gradeTerms()[g] ?? '').trim();
    for (const [g, days] of Object.entries(gradeTerms)) {
      if (days && (!TERMS_PATTERN.test(days) || Number(days) > 3650)) {
        this.settingsError.set(`The terms of grade ${g} must be a whole number of days, 0 to 3650, or blank for the sheet's terms.`);
        return;
      }
    }
    // A grade's grace days are saved only when edited (blank: none).
    const gradeGrace: Record<string, string> = {};
    for (const g of this.gradeGraceEdited) gradeGrace[g] = (this.gradeGrace()[g] ?? '').trim();
    for (const [g, days] of Object.entries(gradeGrace)) {
      if (days && (!TERMS_PATTERN.test(days) || Number(days) > 3650)) {
        this.settingsError.set(`The grace days of grade ${g} must be a whole number of days, 0 to 3650, or blank for none.`);
        return;
      }
    }
    // A grade's proof threshold is saved only when edited (blank: none, the sheet's threshold applies).
    const gradeProof: Record<string, string> = {};
    for (const g of this.gradeProofEdited) gradeProof[g] = (this.gradeProof()[g] ?? '').trim();
    for (const [g, amount] of Object.entries(gradeProof)) {
      if (amount && !LIMIT_PATTERN.test(amount)) {
        this.settingsError.set(`The proof threshold of grade ${g} must be a number, 0.00 or more, with at most two decimals, or blank for none.`);
        return;
      }
    }
    // A grade's clerk limit is saved only when edited (blank: none, the sheet's limit applies).
    const gradeClerk: Record<string, string> = {};
    for (const g of this.gradeClerkEdited) gradeClerk[g] = (this.gradeClerk()[g] ?? '').trim();
    for (const [g, amount] of Object.entries(gradeClerk)) {
      if (amount && !LIMIT_PATTERN.test(amount)) {
        this.settingsError.set(`The clerk limit of grade ${g} must be a number, 0.00 or more, with at most two decimals, or blank for none.`);
        return;
      }
    }
    // An action's permitted roles are saved only when edited (blank: the standing rule again).
    const perms: Record<string, string> = {};
    for (const a of this.permsEdited) perms[a] = (this.perms()[a] ?? '').trim();
    for (const [a, roles] of Object.entries(perms)) {
      if (!PERM_PATTERN.test(roles)) {
        this.settingsError.set(`The roles that may ${a} must be clerk or steward, comma separated, or blank for the standing rule.`);
        return;
      }
    }
    const changes = {
      perms: Object.keys(perms).length ? perms : undefined,
      gradeTerms: Object.keys(gradeTerms).length ? gradeTerms : undefined,
      gradeGrace: Object.keys(gradeGrace).length ? gradeGrace : undefined,
      gradeProof: Object.keys(gradeProof).length ? gradeProof : undefined,
      gradeClerk: Object.keys(gradeClerk).length ? gradeClerk : undefined,
      clerkLimit: all || this.clerkLimitEdited ? limit : undefined,
      floor: all || this.floorEdited ? floor : undefined,
      terms: all || this.termsEdited ? terms : undefined,
      latePct: all || this.latePctEdited ? latePct : undefined,
      policyDate: all || this.policyDateEdited ? policyDate : undefined,
      periodNumberingFrom: all || this.periodNumberingFromEdited ? periodNumberingFrom : undefined,
      entryDate: all || this.entryDateEdited ? entryDate : undefined,
      cap: all || this.capEdited ? cap : undefined,
      graceDays: all || this.graceDaysEdited ? graceDays : undefined,
      pot: all || this.potEdited ? pot : undefined,
      alertThreshold: this.alertThresholdEdited ? alertThreshold : undefined,
      parent: this.parentEdited ? this.parent().trim() : undefined,
      fiscalStartMonth: this.fiscalStartMonthEdited ? this.fiscalStartMonth().trim() : undefined,
      proofThreshold: all || this.proofThresholdEdited ? proofThreshold : undefined,
      noteThreshold: all || this.noteThresholdEdited ? noteThreshold : undefined,
      rounding: this.roundingEdited ? this.rounding().trim() : undefined,
      reviewThreshold: this.reviewThresholdEdited ? reviewThreshold : undefined,
      escalateAfter: this.escalateAfterEdited ? escalateAfter : undefined,
      reviewSla: this.reviewSlaEdited ? reviewSla : undefined,
      pendingSla: this.pendingSlaEdited ? pendingSla : undefined,
      maxOpen: this.maxOpenEdited ? maxOpen : undefined,
      scoreMid: this.scoreMidEdited ? scoreMid : undefined,
      scoreHigh: this.scoreHighEdited ? scoreHigh : undefined,
      scoreLog: this.scoreLogEdited ? scoreLog : undefined,
      proofKinds: this.proofKindsEdited ? this.proofKinds().trim() : undefined,
      defaultGrade: this.defaultGradeEdited ? this.defaultGrade().trim().toUpperCase() : undefined,
    };
    if (changes.defaultGrade && !this.sheetGrades().includes(changes.defaultGrade)) {
      this.settingsError.set(`The default grade must be one of ${this.sheetGrades().join(', ')}, or blank for A.`);
      return;
    }
    if (changes.proofKinds && !changes.proofKinds.split(',').map((k) => k.trim().toLowerCase())
      .every((k) => k === '' || k === 'receipt' || k === 'photo')) {
      this.settingsError.set('The proof kinds must be receipt or photo, comma separated, or blank for none.');
      return;
    }
    if (changes.rounding && changes.rounding !== 'half-up' && changes.rounding !== 'half-even') {
      this.settingsError.set('The rounding mode must be half-up or half-even, or blank for none.');
      return;
    }
    if (changes.cap && !LIMIT_PATTERN.test(cap)) {
      this.settingsError.set('The cap must be a number, 0.00 or more, with at most two decimals, or blank for no cap.');
      return;
    }
    if (changes.proofThreshold && !LIMIT_PATTERN.test(proofThreshold)) {
      this.settingsError.set('The proof threshold must be a number, 0.00 or more, with at most two decimals, or blank for none.');
      return;
    }
    if (changes.noteThreshold && !LIMIT_PATTERN.test(noteThreshold)) {
      this.settingsError.set('The note threshold must be a number, 0.00 or more, with at most two decimals, or blank for none.');
      return;
    }
    if (changes.reviewThreshold && !LIMIT_PATTERN.test(reviewThreshold)) {
      this.settingsError.set('The review threshold must be a number, 0.00 or more, with at most two decimals, or blank for none.');
      return;
    }
    if (changes.fiscalStartMonth !== undefined
      && (!/^\d{1,2}$/.test(changes.fiscalStartMonth) || Number(changes.fiscalStartMonth) < 1 || Number(changes.fiscalStartMonth) > 12)) {
      this.settingsError.set('The fiscal year start month must be a whole number from 1 to 12.');
      return;
    }
    if (changes.pot && !LIMIT_PATTERN.test(pot)) {
      this.settingsError.set('The pot must be a number, 0.00 or more, with at most two decimals, or blank for none.');
      return;
    }
    if (changes.alertThreshold && !LIMIT_PATTERN.test(alertThreshold)) {
      this.settingsError.set('The alert threshold must be a number, 0.00 or more, with at most two decimals, or blank for off.');
      return;
    }
    if (changes.graceDays && (!TERMS_PATTERN.test(graceDays) || Number(graceDays) > 3650)) {
      this.settingsError.set('The grace days must be a whole number of days, 0 to 3650, or blank for off.');
      return;
    }
    if (changes.escalateAfter && (!TERMS_PATTERN.test(escalateAfter) || Number(escalateAfter) > 3650)) {
      this.settingsError.set('Escalate after must be a whole number of days, 0 to 3650, or blank for off.');
      return;
    }
    if (changes.reviewSla && (!TERMS_PATTERN.test(reviewSla) || Number(reviewSla) > 3650)) {
      this.settingsError.set('The review SLA must be a whole number of days, 0 to 3650, or blank for none.');
      return;
    }
    if (changes.pendingSla && (!TERMS_PATTERN.test(pendingSla) || Number(pendingSla) > 3650)) {
      this.settingsError.set('The pending SLA must be a whole number of days, 0 to 3650, or blank for none.');
      return;
    }
    if (changes.maxOpen && !TERMS_PATTERN.test(maxOpen)) {
      this.settingsError.set('The maximum open claims must be a whole number, 0 to 9999, or blank for none.');
      return;
    }
    if (changes.scoreMid && !/^-?\d{1,9}$/.test(scoreMid)) {
      this.settingsError.set('The mid score threshold must be a whole number, or blank for none.');
      return;
    }
    if (changes.scoreLog && scoreLog !== 'on') {
      this.settingsError.set('The score log must be on, or blank for off.');
      return;
    }
    if (changes.scoreHigh && !/^-?\d{1,9}$/.test(scoreHigh)) {
      this.settingsError.set('The high score threshold must be a whole number, or blank for none.');
      return;
    }
    if (changes.floor !== undefined && !LIMIT_PATTERN.test(floor)) {
      this.settingsError.set('The floor must be a number, 0.00 or more, with at most two decimals.');
      return;
    }
    if (changes.terms !== undefined && (!TERMS_PATTERN.test(terms) || Number(terms) > 3650)) {
      this.settingsError.set('The terms must be a whole number of days, 0 to 3650.');
      return;
    }
    if (changes.latePct !== undefined && !LIMIT_PATTERN.test(latePct)) {
      this.settingsError.set('The late percent must be a number, 0.00 or more, with at most two decimals.');
      return;
    }
    if (changes.policyDate && !DATE_PATTERN.test(policyDate)) {
      this.settingsError.set("The policy date must be a date (yyyy-mm-dd), or blank for the sheet's today.");
      return;
    }
    if (changes.periodNumberingFrom && !DATE_PATTERN.test(periodNumberingFrom)) {
      this.settingsError.set('The period numbering from-date must be a date (yyyy-mm-dd), or blank for off.');
      return;
    }
    if (changes.entryDate && !DATE_PATTERN.test(entryDate)) {
      this.settingsError.set('The entry date must be a date (yyyy-mm-dd), or blank for off.');
      return;
    }
    // Each dated setting saved takes its from-date (blank: the sheet's today).
    const from: Record<string, string> = {};
    const dated: [string, string | undefined][] = [
      ['clerk-limit', changes.clerkLimit], ['floor', changes.floor], ['terms', changes.terms],
      ['late-pct', changes.latePct], ['cap', changes.cap], ['proof-threshold', changes.proofThreshold],
      ['note-threshold', changes.noteThreshold], ['rounding', changes.rounding],
      ['review-threshold', changes.reviewThreshold],
      ...Object.keys(gradeTerms).map((g): [string, string] => ['terms-' + g, gradeTerms[g]]),
      ...Object.keys(gradeGrace).map((g): [string, string] => ['grace-' + g, gradeGrace[g]]),
      ...Object.keys(gradeProof).map((g): [string, string] => ['proof-threshold-' + g, gradeProof[g]]),
      ...Object.keys(gradeClerk).map((g): [string, string] => ['clerk-limit-' + g, gradeClerk[g]]),
    ];
    for (const [key, saving] of dated) {
      const date = (this.from()[key] ?? '').trim();
      if (saving === undefined || !date) continue;
      if (!DATE_PATTERN.test(date)) {
        this.settingsError.set("A from-date must be a date (yyyy-mm-dd), or blank for the sheet's today.");
        return;
      }
      from[key] = date;
    }
    this.saving = true;
    try {
      const saved = await this.service.save(sheet.id, user, { ...changes, from });
      this.clerkLimit.set(saved.clerkLimit);
      this.floor.set(saved.floor);
      this.terms.set(saved.terms);
      this.gradeTerms.set({ ...(saved.gradeTerms ?? {}) });
      this.gradeTermsEdited = new Set();
      this.gradeGrace.set({ ...(saved.gradeGrace ?? {}) });
      this.gradeGraceEdited = new Set();
      this.gradeProof.set({ ...(saved.gradeProof ?? {}) });
      this.gradeProofEdited = new Set();
      this.gradeClerk.set({ ...(saved.gradeClerk ?? {}) });
      this.gradeClerkEdited = new Set();
      this.perms.set({ ...(saved.perms ?? {}) });
      this.permsEdited = new Set();
      this.latePct.set(saved.latePct);
      this.policyDate.set(saved.policyDate);
      this.clerkLimitEdited = false;
      this.floorEdited = false;
      this.termsEdited = false;
      this.latePctEdited = false;
      this.periodNumberingFrom.set(saved.periodNumberingFrom);
      this.entryDate.set(saved.entryDate);
      this.entryDateEdited = false;
      this.policyDateEdited = false;
      this.periodNumberingFromEdited = false;
      this.cap.set(saved.cap);
      this.capEdited = false;
      this.graceDays.set(saved.graceDays);
      this.graceDaysEdited = false;
      this.escalateAfter.set(saved.escalateAfter);
      this.escalateAfterEdited = false;
      this.reviewSla.set(saved.reviewSla);
      this.reviewSlaEdited = false;
      this.pendingSla.set(saved.pendingSla ?? '');
      this.pendingSlaEdited = false;
      this.maxOpen.set(saved.maxOpen ?? '');
      this.maxOpenEdited = false;
      this.scoreMid.set(saved.scoreMid ?? '');
      this.scoreMidEdited = false;
      this.scoreHigh.set(saved.scoreHigh ?? '');
      this.scoreHighEdited = false;
      this.scoreLog.set(saved.scoreLog ?? '');
      this.scoreLogEdited = false;
      this.proofKinds.set(saved.proofKinds ?? '');
      this.proofKindsEdited = false;
      this.defaultGrade.set(saved.defaultGrade ?? '');
      this.defaultGradeEdited = false;
      this.pot.set(saved.pot);
      this.potEdited = false;
      this.alertThreshold.set(saved.alertThreshold);
      this.alertThresholdEdited = false;
      this.parent.set(saved.parent);
      this.parentEdited = false;
      this.fiscalStartMonth.set(saved.fiscalStartMonth);
      this.fiscalStartMonthEdited = false;
      if (changes.parent !== undefined) {
        this.rates.reload(sheet.id).catch(() => this.settingsError.set('The rates could not be loaded.'));
      }
      this.proofThreshold.set(saved.proofThreshold);
      this.proofThresholdEdited = false;
      this.noteThreshold.set(saved.noteThreshold);
      this.noteThresholdEdited = false;
      this.reviewThreshold.set(saved.reviewThreshold);
      this.reviewThresholdEdited = false;
      this.rounding.set(saved.rounding);
      this.roundingEdited = false;
      this.from.set({});
    } catch (e) {
      this.settingsError.set(messageOf(e) ?? 'The settings could not be saved.');
    } finally {
      this.saving = false;
    }
  }

  protected async assign(event: Event): Promise<void> {
    event.preventDefault();
    if (this.assigning) return;
    this.roleError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.roleError.set('Load a sheet first.');
      return;
    }
    const name = this.roleUser().trim();
    if (!name) {
      this.roleError.set('Type a user name.');
      return;
    }
    const role = this.role().trim().toLowerCase();
    if (role !== 'clerk' && role !== 'steward' && role !== 'viewer' && role !== 'restricted') {
      this.roleError.set('The role must be clerk, steward, viewer or restricted.');
      return;
    }
    this.assigning = true;
    try {
      await this.service.setRole(sheet.id, user, name, role);
      this.roleUser.set('');
      this.role.set('');
    } catch (e) {
      this.roleError.set(messageOf(e) ?? 'The role could not be set.');
    } finally {
      this.assigning = false;
    }
  }
}
