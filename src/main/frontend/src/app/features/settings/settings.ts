import { Component, inject, linkedSignal, signal } from '@angular/core';
import { Session } from '../../core/session';
import { PoolsStore } from '../pools/pools-store';
import { RatesStore } from '../rates/rates-store';
import { DATE, DAYS, WHOLE, DEFAULT_PERMS, GRADES, LIMIT, PERM_ACTIONS, PERM_ROLES, ROLES, ROUNDING_MODES, SettingsChange, SettingsStore } from './settings-store';
import { FigurePipe } from '../../core/figure';

// The sheet's settings: the clerk limit (a clerk settles only claims whose due is at or below it),
// the floor, the terms (days from a claim's date to its due-by), each grade's own terms
// and the role each user name has (clerk unless set to steward or viewer).
@Component({
  selector: 'app-settings',
  imports: [FigurePipe],
  template: `
    <section aria-labelledby="settings-heading">
      <h2 id="settings-heading">Settings</h2>
      <p>Policy version (rounding, floor, cap, terms, late percent, clerk limit): <strong data-testid="policy-version">{{ store.policyVersion() }}</strong></p>
      <form (submit)="save($event)" class="inline" aria-label="Sheet settings">
        <label for="setting-clerk-limit">Clerk limit (blank for none)</label>
        <input
          id="setting-clerk-limit"
          data-testid="setting-clerk-limit"
          inputmode="decimal"
          size="10"
          [value]="limit()"
          (input)="limit.set($any($event.target).value); limitTouched.set(true); settingsError.set(null)"
        />
        <label for="setting-clerk-limit-from">Clerk limit from (blank for today)</label>
        <input
          id="setting-clerk-limit-from"
          data-testid="setting-clerk-limit-from"
          placeholder="yyyy-mm-dd"
          size="12"
          [value]="froms()['clerk-limit'] ?? ''"
          (input)="setFrom('clerk-limit', $any($event.target).value); limitTouched.set(true)"
        />
        <span>In force: <strong data-testid="setting-clerk-limit-current">{{ (store.clerkLimit() ?? '') | figure: figLocale() }}</strong></span>
        @for (g of grades; track g) {
          <label [for]="'setting-clerk-limit-' + g">Clerk limit for grade {{ g }} (blank for the sheet's)</label>
          <input
            [id]="'setting-clerk-limit-' + g"
            [attr.data-testid]="'setting-clerk-limit-' + g"
            inputmode="decimal"
            size="10"
            [value]="gradeClerkLimit()[g] ?? ''"
            (input)="setGradeClerkLimit(g, $any($event.target).value)"
            (focus)="touchGradeClerkLimit(g)"
          />
          <label [for]="'setting-clerk-limit-' + g + '-from'">Clerk limit for grade {{ g }} from (blank for today)</label>
          <input
            [id]="'setting-clerk-limit-' + g + '-from'"
            [attr.data-testid]="'setting-clerk-limit-' + g + '-from'"
            placeholder="yyyy-mm-dd"
            size="12"
            [value]="froms()['clerk-limit-' + g] ?? ''"
            (input)="setFrom('clerk-limit-' + g, $any($event.target).value); touchGradeClerkLimit(g)"
          />
          <span>In force: <strong [attr.data-testid]="'setting-clerk-limit-' + g + '-current'">{{ (store.gradeClerkLimit()[g] ?? '') | figure: figLocale() }}</strong></span>
        }
        <label for="setting-floor">Floor (least live due; blank for 1.00)</label>
        <input
          id="setting-floor"
          data-testid="setting-floor"
          inputmode="decimal"
          size="10"
          [value]="floor()"
          (input)="floor.set($any($event.target).value); floorTouched.set(true); settingsError.set(null)"
        />
        <label for="setting-floor-from">Floor from (blank for today)</label>
        <input
          id="setting-floor-from"
          data-testid="setting-floor-from"
          placeholder="yyyy-mm-dd"
          size="12"
          [value]="froms()['floor'] ?? ''"
          (input)="setFrom('floor', $any($event.target).value); floorTouched.set(true)"
        />
        <span>In force: <strong data-testid="setting-floor-current">{{ (store.floor()) | figure: figLocale() }}</strong></span>
        <label for="setting-terms">Terms in business days (blank for 14)</label>
        <input
          id="setting-terms"
          data-testid="setting-terms"
          inputmode="numeric"
          size="6"
          [value]="terms()"
          (input)="terms.set($any($event.target).value); termsTouched.set(true); settingsError.set(null)"
        />
        <label for="setting-terms-from">Terms from (blank for today)</label>
        <input
          id="setting-terms-from"
          data-testid="setting-terms-from"
          placeholder="yyyy-mm-dd"
          size="12"
          [value]="froms()['terms'] ?? ''"
          (input)="setFrom('terms', $any($event.target).value); termsTouched.set(true)"
        />
        <span>In force: <strong data-testid="setting-terms-current">{{ (store.terms()) | figure: figLocale() }}</strong></span>
        @for (g of grades; track g) {
          <label [for]="'setting-terms-' + g">Terms for grade {{ g }} in business days (blank for the sheet's terms)</label>
          <input
            [id]="'setting-terms-' + g"
            [attr.data-testid]="'setting-terms-' + g"
            inputmode="numeric"
            size="6"
            [value]="gradeTerms()[g] ?? ''"
            (input)="setGradeTerms(g, $any($event.target).value)"
          />
          <label [for]="'setting-terms-' + g + '-from'">Terms for grade {{ g }} from (blank for today)</label>
          <input
            [id]="'setting-terms-' + g + '-from'"
            [attr.data-testid]="'setting-terms-' + g + '-from'"
            placeholder="yyyy-mm-dd"
            size="12"
            [value]="froms()['terms-' + g] ?? ''"
            (input)="setFrom('terms-' + g, $any($event.target).value); touchGradeTerms(g)"
          />
          <span>In force: <strong [attr.data-testid]="'setting-terms-' + g + '-current'">{{ (store.gradeTerms()[g] ?? '') | figure: figLocale() }}</strong></span>
        }
        <label for="setting-late-pct">Late percent per 30 days overdue (blank for 0.00)</label>
        <input
          id="setting-late-pct"
          data-testid="setting-late-pct"
          inputmode="decimal"
          size="8"
          [value]="latePct()"
          (input)="latePct.set($any($event.target).value); lateTouched.set(true); settingsError.set(null)"
        />
        <label for="setting-late-pct-from">Late percent from (blank for today)</label>
        <input
          id="setting-late-pct-from"
          data-testid="setting-late-pct-from"
          placeholder="yyyy-mm-dd"
          size="12"
          [value]="froms()['late-pct'] ?? ''"
          (input)="setFrom('late-pct', $any($event.target).value); lateTouched.set(true)"
        />
        <span>In force: <strong data-testid="setting-late-pct-current">{{ (store.latePct()) | figure: figLocale() }}</strong></span>
        <label for="setting-policy-date">Rounding policy date (blank for today)</label>
        <input
          id="setting-policy-date"
          data-testid="setting-policy-date"
          placeholder="yyyy-mm-dd"
          size="12"
          [value]="policyDate()"
          (input)="policyDate.set($any($event.target).value); policyTouched.set(true); settingsError.set(null)"
          (focus)="policyTouched.set(true)"
        />
        <span>In force: <strong data-testid="setting-policy-date-current">{{ (store.policyDate()) | figure: figLocale() }}</strong></span>
        <label for="setting-entry-date">Entry date: the default date of a new claim (blank for off, the sheet's today)</label>
        <input
          id="setting-entry-date"
          data-testid="setting-entry-date"
          placeholder="yyyy-mm-dd"
          size="12"
          [value]="entryDate()"
          (input)="entryDate.set($any($event.target).value); entryTouched.set(true); settingsError.set(null)"
          (focus)="entryTouched.set(true)"
        />
        <span>In force: <strong data-testid="setting-entry-date-current">{{ (store.entryDate()) | figure: figLocale() }}</strong></span>
        <label for="setting-pot">Pot: shared out among a balanced pool's members (blank for none)</label>
        <input
          id="setting-pot"
          data-testid="setting-pot"
          inputmode="decimal"
          size="10"
          [value]="pot()"
          (input)="pot.set($any($event.target).value); potTouched.set(true); settingsError.set(null)"
          (focus)="potTouched.set(true)"
        />
        <span>In force: <strong data-testid="setting-pot-current">{{ (store.pot()) | figure: figLocale() }}</strong></span>
        <label for="setting-alert-threshold">Alert threshold: a person whose due-total rises above it is alerted (blank for off)</label>
        <input
          id="setting-alert-threshold"
          data-testid="setting-alert-threshold"
          inputmode="decimal"
          size="10"
          [value]="alertThreshold()"
          (input)="alertThreshold.set($any($event.target).value); alertTouched.set(true); settingsError.set(null)"
          (focus)="alertTouched.set(true)"
        />
        <span>In force: <strong data-testid="setting-alert-threshold-current">{{ (store.alertThreshold()) | figure: figLocale() }}</strong></span>
        <label for="setting-parent">Parent sheet: its rates apply to a grade with none in force here (blank for none)</label>
        <input
          id="setting-parent"
          data-testid="setting-parent"
          size="16"
          [value]="parent()"
          (input)="parent.set($any($event.target).value); parentTouched.set(true); settingsError.set(null)"
          (focus)="parentTouched.set(true)"
        />
        <span>In force: <strong data-testid="setting-parent-current">{{ (store.parent()) | figure: figLocale() }}</strong></span>
        <label for="setting-fiscal-start-month">Fiscal year start month (1 to 12, blank for 1)</label>
        <input
          id="setting-fiscal-start-month"
          data-testid="setting-fiscal-start-month"
          inputmode="numeric"
          size="4"
          [value]="fiscalStartMonth()"
          (input)="fiscalStartMonth.set($any($event.target).value); fiscalTouched.set(true); settingsError.set(null)"
          (focus)="fiscalTouched.set(true)"
        />
        <span>In force: <strong data-testid="setting-fiscal-start-month-current">{{ (store.fiscalStartMonth()) | figure: figLocale() }}</strong></span>
        <label for="setting-period-numbering-from">Number claims per period from (blank for off)</label>
        <input
          id="setting-period-numbering-from"
          data-testid="setting-period-numbering-from"
          placeholder="yyyy-mm-dd"
          size="12"
          [value]="numberingFrom()"
          (input)="numberingFrom.set($any($event.target).value); numberingTouched.set(true); settingsError.set(null)"
          (focus)="numberingTouched.set(true)"
        />
        <span>In force: <strong data-testid="setting-period-numbering-from-current">{{ (store.periodNumberingFrom()) | figure: figLocale() }}</strong></span>
        <label for="setting-grace-days">Grace days before a period closes itself (blank for off)</label>
        <input
          id="setting-grace-days"
          data-testid="setting-grace-days"
          inputmode="numeric"
          size="6"
          [value]="graceDays()"
          (input)="graceDays.set($any($event.target).value); graceTouched.set(true); settingsError.set(null)"
          (focus)="graceTouched.set(true)"
        />
        <span>In force: <strong data-testid="setting-grace-days-current">{{ (store.graceDays()) | figure: figLocale() }}</strong></span>
        <label for="setting-escalate-after">Days between reminders after which a reminder escalates its claim (blank for off)</label>
        <input
          id="setting-escalate-after"
          data-testid="setting-escalate-after"
          inputmode="numeric"
          size="6"
          [value]="escalateAfter()"
          (input)="escalateAfter.set($any($event.target).value); escalateTouched.set(true); settingsError.set(null)"
          (focus)="escalateTouched.set(true)"
        />
        <span>In force: <strong data-testid="setting-escalate-after-current">{{ (store.escalateAfter()) | figure: figLocale() }}</strong></span>
        <label for="setting-score-mid">Mid score threshold: a score at or above it is MID (blank for no bands)</label>
        <input
          id="setting-score-mid"
          data-testid="setting-score-mid"
          inputmode="numeric"
          size="6"
          [value]="scoreMid()"
          (input)="scoreMid.set($any($event.target).value); scoreMidTouched.set(true); settingsError.set(null)"
          (focus)="scoreMidTouched.set(true)"
        />
        <span>In force: <strong data-testid="setting-score-mid-current">{{ store.scoreMid() }}</strong></span>
        <label for="setting-score-high">High score threshold: a score at or above it is HIGH (blank for no bands)</label>
        <input
          id="setting-score-high"
          data-testid="setting-score-high"
          inputmode="numeric"
          size="6"
          [value]="scoreHigh()"
          (input)="scoreHigh.set($any($event.target).value); scoreHighTouched.set(true); settingsError.set(null)"
          (focus)="scoreHighTouched.set(true)"
        />
        <span>In force: <strong data-testid="setting-score-high-current">{{ store.scoreHigh() }}</strong></span>
        <label for="setting-score-log">Score log: on to log each person's score when today changes (blank for off)</label>
        <input
          id="setting-score-log"
          data-testid="setting-score-log"
          size="4"
          [value]="scoreLog()"
          (input)="scoreLog.set($any($event.target).value); scoreLogTouched.set(true); settingsError.set(null)"
          (focus)="scoreLogTouched.set(true)"
        />
        <span>In force: <strong data-testid="setting-score-log-current">{{ store.scoreLog() }}</strong></span>
        <label for="setting-max-open">Maximum open claims: the most open or pending claims a person may have (blank for none)</label>
        <input
          id="setting-max-open"
          data-testid="setting-max-open"
          inputmode="numeric"
          size="6"
          [value]="maxOpen()"
          (input)="maxOpen.set($any($event.target).value); maxOpenTouched.set(true); settingsError.set(null)"
          (focus)="maxOpenTouched.set(true)"
        />
        <span>In force: <strong data-testid="setting-max-open-current">{{ store.maxOpen() }}</strong></span>
        <label for="setting-review-sla">Review SLA: days a claim may stay in review before it is late (blank for none)</label>
        <input
          id="setting-review-sla"
          data-testid="setting-review-sla"
          inputmode="numeric"
          size="6"
          [value]="reviewSla()"
          (input)="reviewSla.set($any($event.target).value); reviewSlaTouched.set(true); settingsError.set(null)"
          (focus)="reviewSlaTouched.set(true)"
        />
        <span>In force: <strong data-testid="setting-review-sla-current">{{ (store.reviewSla()) | figure: figLocale() }}</strong></span>
        <label for="setting-pending-sla">Pending SLA: days a claim may stay pending before it is late (blank for none)</label>
        <input
          id="setting-pending-sla"
          data-testid="setting-pending-sla"
          inputmode="numeric"
          size="6"
          [value]="pendingSla()"
          (input)="pendingSla.set($any($event.target).value); pendingSlaTouched.set(true); settingsError.set(null)"
          (focus)="pendingSlaTouched.set(true)"
        />
        <span>In force: <strong data-testid="setting-pending-sla-current">{{ (store.pendingSla()) | figure: figLocale() }}</strong></span>
        <label for="setting-proof-kinds">Proof kinds a claim above the proof threshold needs one of each of: comma separated, of receipt and photo (blank for none)</label>
        <input
          id="setting-proof-kinds"
          data-testid="setting-proof-kinds"
          size="16"
          [value]="proofKinds()"
          (input)="proofKinds.set($any($event.target).value); proofKindsTouched.set(true); settingsError.set(null)"
          (focus)="proofKindsTouched.set(true)"
        />
        <span>In force: <strong data-testid="setting-proof-kinds-current">{{ store.proofKinds() }}</strong></span>
        <label for="setting-default-grade">Default grade of a quick-added person or a blank import grade: A, B or C (blank for A)</label>
        <input
          id="setting-default-grade"
          data-testid="setting-default-grade"
          size="4"
          [value]="defaultGrade()"
          (input)="defaultGrade.set($any($event.target).value); defaultGradeTouched.set(true); settingsError.set(null)"
          (focus)="defaultGradeTouched.set(true)"
        />
        <span>In force: <strong data-testid="setting-default-grade-current">{{ store.defaultGrade() }}</strong></span>
        @for (g of grades; track g) {
          <label [for]="'setting-grace-' + g">Grace days for grade {{ g }} after a claim's due-by (blank for none)</label>
          <input
            [id]="'setting-grace-' + g"
            [attr.data-testid]="'setting-grace-' + g"
            inputmode="numeric"
            size="6"
            [value]="gradeGrace()[g] ?? ''"
            (input)="setGradeGrace(g, $any($event.target).value)"
          />
          <label [for]="'setting-grace-' + g + '-from'">Grace days for grade {{ g }} from (blank for today)</label>
          <input
            [id]="'setting-grace-' + g + '-from'"
            [attr.data-testid]="'setting-grace-' + g + '-from'"
            placeholder="yyyy-mm-dd"
            size="12"
            [value]="froms()['grace-' + g] ?? ''"
            (input)="setFrom('grace-' + g, $any($event.target).value); touchGradeGrace(g)"
          />
          <span>In force: <strong [attr.data-testid]="'setting-grace-' + g + '-current'">{{ (store.gradeGrace()[g] ?? '') | figure: figLocale() }}</strong></span>
        }
        <label for="setting-cap">Cap on a person's due-total (blank for none)</label>
        <input
          id="setting-cap"
          data-testid="setting-cap"
          inputmode="decimal"
          size="10"
          [value]="cap()"
          (input)="cap.set($any($event.target).value); capTouched.set(true); settingsError.set(null)"
          (focus)="capTouched.set(true)"
        />
        <label for="setting-cap-from">Cap from (blank for today)</label>
        <input
          id="setting-cap-from"
          data-testid="setting-cap-from"
          placeholder="yyyy-mm-dd"
          size="12"
          [value]="froms()['cap'] ?? ''"
          (input)="setFrom('cap', $any($event.target).value); capTouched.set(true)"
        />
        <span>In force: <strong data-testid="setting-cap-current">{{ (store.cap() ?? '') | figure: figLocale() }}</strong></span>
        <label for="setting-proof-threshold">Proof threshold: a claim due above it needs a proof (blank for none)</label>
        <input
          id="setting-proof-threshold"
          data-testid="setting-proof-threshold"
          inputmode="decimal"
          size="10"
          [value]="proofThreshold()"
          (input)="proofThreshold.set($any($event.target).value); proofTouched.set(true); settingsError.set(null)"
          (focus)="proofTouched.set(true)"
        />
        <label for="setting-proof-threshold-from">Proof threshold from (blank for today)</label>
        <input
          id="setting-proof-threshold-from"
          data-testid="setting-proof-threshold-from"
          placeholder="yyyy-mm-dd"
          size="12"
          [value]="froms()['proof-threshold'] ?? ''"
          (input)="setFrom('proof-threshold', $any($event.target).value); proofTouched.set(true)"
        />
        <span>In force: <strong data-testid="setting-proof-threshold-current">{{ (store.proofThreshold() ?? '') | figure: figLocale() }}</strong></span>
        @for (g of grades; track g) {
          <label [for]="'setting-proof-threshold-' + g">Proof threshold for grade {{ g }} (blank for the sheet's)</label>
          <input
            [id]="'setting-proof-threshold-' + g"
            [attr.data-testid]="'setting-proof-threshold-' + g"
            inputmode="decimal"
            size="10"
            [value]="gradeProof()[g] ?? ''"
            (input)="setGradeProof(g, $any($event.target).value)"
            (focus)="touchGradeProof(g)"
          />
          <label [for]="'setting-proof-threshold-' + g + '-from'">Proof threshold for grade {{ g }} from (blank for today)</label>
          <input
            [id]="'setting-proof-threshold-' + g + '-from'"
            [attr.data-testid]="'setting-proof-threshold-' + g + '-from'"
            placeholder="yyyy-mm-dd"
            size="12"
            [value]="froms()['proof-threshold-' + g] ?? ''"
            (input)="setFrom('proof-threshold-' + g, $any($event.target).value); touchGradeProof(g)"
          />
          <span>In force: <strong [attr.data-testid]="'setting-proof-threshold-' + g + '-current'">{{ (store.gradeProof()[g] ?? '') | figure: figLocale() }}</strong></span>
        }
        <label for="setting-note-threshold">Note threshold: a claim due above it needs a note to be opened (blank for none)</label>
        <input
          id="setting-note-threshold"
          data-testid="setting-note-threshold"
          inputmode="decimal"
          size="10"
          [value]="noteThreshold()"
          (input)="noteThreshold.set($any($event.target).value); noteTouched.set(true); settingsError.set(null)"
          (focus)="noteTouched.set(true)"
        />
        <label for="setting-note-threshold-from">Note threshold from (blank for today)</label>
        <input
          id="setting-note-threshold-from"
          data-testid="setting-note-threshold-from"
          placeholder="yyyy-mm-dd"
          size="12"
          [value]="froms()['note-threshold'] ?? ''"
          (input)="setFrom('note-threshold', $any($event.target).value); noteTouched.set(true)"
        />
        <span>In force: <strong data-testid="setting-note-threshold-current">{{ (store.noteThreshold() ?? '') | figure: figLocale() }}</strong></span>
        <label for="setting-review-threshold">Review threshold: a claim due above it goes to review when opened (blank for none)</label>
        <input
          id="setting-review-threshold"
          data-testid="setting-review-threshold"
          inputmode="decimal"
          size="10"
          [value]="reviewThreshold()"
          (input)="reviewThreshold.set($any($event.target).value); reviewTouched.set(true); settingsError.set(null)"
          (focus)="reviewTouched.set(true)"
        />
        <label for="setting-review-threshold-from">Review threshold from (blank for today)</label>
        <input
          id="setting-review-threshold-from"
          data-testid="setting-review-threshold-from"
          placeholder="yyyy-mm-dd"
          size="12"
          [value]="froms()['review-threshold'] ?? ''"
          (input)="setFrom('review-threshold', $any($event.target).value); reviewTouched.set(true)"
        />
        <span>In force: <strong data-testid="setting-review-threshold-current">{{ (store.reviewThreshold() ?? '') | figure: figLocale() }}</strong></span>
        <label for="setting-rounding">Rounding mode: half-up or half-even (blank for none: the policy date decides)</label>
        <input
          id="setting-rounding"
          data-testid="setting-rounding"
          size="10"
          [value]="rounding()"
          (input)="rounding.set($any($event.target).value); roundingTouched.set(true); settingsError.set(null)"
          (focus)="roundingTouched.set(true)"
        />
        <label for="setting-rounding-from">Rounding mode from (blank for today)</label>
        <input
          id="setting-rounding-from"
          data-testid="setting-rounding-from"
          placeholder="yyyy-mm-dd"
          size="12"
          [value]="froms()['rounding'] ?? ''"
          (input)="setFrom('rounding', $any($event.target).value); roundingTouched.set(true)"
        />
        <span>In force: <strong data-testid="setting-rounding-current">{{ (store.rounding()) | figure: figLocale() }}</strong></span>
        <fieldset class="inline">
          <legend>Who may do each action (comma separated roles; blank for the standing rule)</legend>
          @for (a of permActions; track a) {
            <label [for]="'setting-perm-' + a">Roles that may {{ a === 'today' ? "change the sheet's today" : a }} (blank for {{ defaultPerms[a] }})</label>
            <input
              [id]="'setting-perm-' + a"
              [attr.data-testid]="'setting-perm-' + a"
              size="16"
              [value]="permValue(a)"
              (input)="setPerm(a, $any($event.target).value)"
              (focus)="touchPerm(a)"
            />
            <span>In force: <strong [attr.data-testid]="'setting-perm-' + a + '-current'">{{ (store.perms()['perm-' + a] ?? '') | figure: figLocale() }}</strong></span>
          }
        </fieldset>
        <button type="submit" data-testid="settings-save" [disabled]="busy()">Save settings</button>
      </form>
      @if (settingsError(); as err) {
        <p role="alert" class="error" data-testid="settings-error">{{ err }}</p>
      }
      <form (submit)="setRole($event)" class="inline" aria-label="Set role">
        <label for="role-form-user">User name</label>
        <input
          id="role-form-user"
          data-testid="role-form-user"
          [value]="roleUser()"
          (input)="roleUser.set($any($event.target).value); roleError.set(null)"
        />
        <label for="role-form-role">Role (clerk, steward or viewer)</label>
        <input
          id="role-form-role"
          data-testid="role-form-role"
          list="role-options"
          [value]="role()"
          (input)="role.set($any($event.target).value); roleError.set(null)"
        />
        <datalist id="role-options">
          @for (r of roles; track r) {
            <option [value]="r"></option>
          }
        </datalist>
        <button type="submit" data-testid="role-form-submit" [disabled]="busy()">Set role</button>
      </form>
      @if (roleError(); as err) {
        <p role="alert" class="error" data-testid="role-form-error">{{ err }}</p>
      }
      <table aria-label="Roles">
        <thead>
          <tr><th scope="col">User</th><th scope="col">Role</th></tr>
        </thead>
        <tbody>
          @for (r of store.roles(); track r.user) {
            <tr [attr.data-testid]="'role-row-' + r.user">
              <th scope="row" data-testid="role-user">{{ r.user }}</th>
              <td data-testid="role-value">{{ r.role }}</td>
            </tr>
          }
        </tbody>
      </table>
      <form (submit)="delegate($event)" class="inline" aria-label="Delegate the steward role">
        <label for="delegate-user">Delegate steward to</label>
        <input
          id="delegate-user"
          data-testid="delegate-user"
          [value]="delegateUser()"
          (input)="delegateUser.set($any($event.target).value); delegateError.set(null)"
        />
        <label for="delegate-from">From (blank for today)</label>
        <input
          id="delegate-from"
          data-testid="delegate-from"
          placeholder="yyyy-mm-dd"
          size="12"
          [value]="delegateFrom()"
          (input)="delegateFrom.set($any($event.target).value); delegateError.set(null)"
        />
        <label for="delegate-to">To</label>
        <input
          id="delegate-to"
          data-testid="delegate-to"
          placeholder="yyyy-mm-dd"
          size="12"
          [value]="delegateTo()"
          (input)="delegateTo.set($any($event.target).value); delegateError.set(null)"
        />
        <button type="submit" data-testid="delegate-submit" [disabled]="busy()">Delegate</button>
      </form>
      @if (delegateError(); as err) {
        <p role="alert" class="error" data-testid="delegate-error">{{ err }}</p>
      }
      <ul aria-label="Delegations">
        @for (d of store.delegations(); track d.id) {
          <li data-testid="delegate-line">{{ d.user }} acts as steward for {{ d.by }} from {{ d.from }} to {{ d.to }}</li>
        }
      </ul>
    </section>
  `,
  styles: `
    .inline { display: flex; gap: 0.5rem; align-items: center; flex-wrap: wrap; }
    .error { color: #b00020; }
    table { border-collapse: collapse; margin-top: 0.5rem; }
    th, td { text-align: left; padding: 0.15rem 0.75rem; border-bottom: 1px solid #ccc; }
  `,
})
export class Settings {
  /** The signed-in user\'s locale: how figures are shown. */
  protected readonly figLocale = inject(Session).locale;
  protected readonly store = inject(SettingsStore);
  private readonly pools = inject(PoolsStore);
  private readonly rates = inject(RatesStore);
  private readonly session = inject(Session);
  protected readonly roles = ROLES;
  protected readonly limit = signal('');
  protected readonly floor = signal('');
  /** Whether each setting's field was changed since the last save: a save changes only those. */
  protected readonly limitTouched = signal(false);
  protected readonly floorTouched = signal(false);
  protected readonly terms = signal('');
  protected readonly termsTouched = signal(false);
  protected readonly grades = GRADES;
  /** Each grade's own terms as typed, by grade; only the grades typed in since the last save are saved. */
  protected readonly gradeTerms = signal<Record<string, string>>({});
  /** Each grade's grace days as typed, by grade; only the grades typed in since the last save are saved. */
  protected readonly gradeGrace = signal<Record<string, string>>({});
  /** Each grade's proof threshold as typed, by grade; only the grades worked in since the last save are saved. */
  protected readonly gradeProof = signal<Record<string, string>>({});
  /** Each grade's clerk limit as typed, by grade; only the grades worked in since the last save are saved. */
  protected readonly gradeClerkLimit = signal<Record<string, string>>({});
  protected readonly latePct = signal('');
  protected readonly lateTouched = signal(false);
  /**
   * Shows the policy date in force until edited, so clearing it is a change. Working in the field
   * (focusing it) marks it for the save, so clearing a field that is already blank still saves it.
   */
  protected readonly policyDate = linkedSignal(() => this.store.policyDate());
  protected readonly policyTouched = signal(false);
  /** Shows the entry date in force until edited; focusing the field marks it for the save, as the policy date. */
  protected readonly entryDate = linkedSignal(() => this.store.entryDate());
  protected readonly entryTouched = signal(false);
  /** Shows the pot in force until edited; focusing the field marks it for the save, so clearing it is a change. */
  protected readonly pot = linkedSignal(() => this.store.pot());
  protected readonly potTouched = signal(false);
  /** Shows the alert threshold in force until edited; focusing the field marks it for the save. */
  protected readonly alertThreshold = linkedSignal(() => this.store.alertThreshold());
  protected readonly alertTouched = signal(false);
  /** Shows the parent sheet as set until edited; focusing the field marks it for the save, so clearing it is a change. */
  protected readonly parent = linkedSignal(() => this.store.parent());
  protected readonly parentTouched = signal(false);
  /** Shows the fiscal start month in force until edited; focusing the field marks it for the save. */
  protected readonly fiscalStartMonth = linkedSignal(() => String(this.store.fiscalStartMonth()));
  protected readonly fiscalTouched = signal(false);
  /** Shows the period numbering date in force until edited, so clearing it is a change. */
  protected readonly numberingFrom = linkedSignal(() => this.store.periodNumberingFrom());
  protected readonly numberingTouched = signal(false);
  /** Shows the grace days in force until edited, so clearing them is a change. */
  protected readonly graceDays = linkedSignal(() => this.store.graceDays());
  protected readonly graceTouched = signal(false);
  protected readonly escalateAfter = linkedSignal(() => this.store.escalateAfter());
  protected readonly escalateTouched = signal(false);
  protected readonly scoreMid = linkedSignal(() => this.store.scoreMid());
  protected readonly scoreMidTouched = signal(false);
  protected readonly scoreHigh = linkedSignal(() => this.store.scoreHigh());
  protected readonly scoreHighTouched = signal(false);
  protected readonly scoreLog = linkedSignal(() => this.store.scoreLog());
  protected readonly scoreLogTouched = signal(false);
  protected readonly maxOpen = linkedSignal(() => this.store.maxOpen());
  protected readonly maxOpenTouched = signal(false);
  protected readonly reviewSla = linkedSignal(() => this.store.reviewSla());
  protected readonly reviewSlaTouched = signal(false);
  protected readonly pendingSla = linkedSignal(() => this.store.pendingSla());
  protected readonly pendingSlaTouched = signal(false);
  protected readonly proofKinds = linkedSignal(() => this.store.proofKinds());
  protected readonly proofKindsTouched = signal(false);
  /** Shows the default grade in force until edited; focusing the field marks it for the save. */
  protected readonly defaultGrade = linkedSignal(() => this.store.defaultGrade());
  protected readonly defaultGradeTouched = signal(false);
  /** Shows the cap in force until edited, so clearing it is a change. */
  protected readonly cap = linkedSignal(() => this.store.cap() ?? '');
  protected readonly capTouched = signal(false);
  /** Shows the proof threshold in force until edited, so clearing it is a change. */
  protected readonly proofThreshold = linkedSignal(() => this.store.proofThreshold() ?? '');
  protected readonly proofTouched = signal(false);
  /** Shows the note threshold in force until edited, so clearing it is a change. */
  protected readonly noteThreshold = linkedSignal(() => this.store.noteThreshold() ?? '');
  protected readonly noteTouched = signal(false);
  protected readonly reviewThreshold = linkedSignal(() => this.store.reviewThreshold() ?? '');
  protected readonly reviewTouched = signal(false);
  /** Shows the rounding mode in force until edited, so clearing it is a change. */
  protected readonly rounding = linkedSignal(() => this.store.rounding());
  protected readonly roundingTouched = signal(false);
  protected readonly permActions = PERM_ACTIONS;
  protected readonly defaultPerms = DEFAULT_PERMS;
  /** Each action's roles as typed since the last save, by action; the actions worked in are saved. */
  protected readonly perms = signal<Record<string, string>>({});
  /** The from-date typed for each dated key, by key; blank for the sheet's today. */
  protected readonly froms = signal<Record<string, string>>({});
  protected readonly roleUser = signal('');
  protected readonly role = signal('');
  protected readonly settingsError = signal<string | null>(null);
  protected readonly roleError = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly delegateUser = signal('');
  protected readonly delegateFrom = signal('');
  protected readonly delegateTo = signal('');
  protected readonly delegateError = signal<string | null>(null);

  protected async save(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy()) return;
    this.settingsError.set(null);
    const limit = this.limit().trim();
    const floor = this.floor().trim();
    const change: SettingsChange = {};
    if (this.limitTouched()) {
      if (limit && !LIMIT.test(limit)) {
        this.settingsError.set('Enter a clerk limit of 0.00 or more, with at most two decimals.');
        return;
      }
      change.clerkLimit = limit || null;
    }
    if (this.floorTouched()) {
      if (floor && !LIMIT.test(floor)) {
        this.settingsError.set('Enter a floor of 0.00 or more, with at most two decimals.');
        return;
      }
      change.floor = floor || null;
    }
    if (this.termsTouched()) {
      const terms = this.terms().trim();
      if (terms && !DAYS.test(terms)) {
        this.settingsError.set('Enter terms of 0 or more whole days.');
        return;
      }
      change.terms = terms || null;
    }
    const gradeTerms = this.gradeTerms();
    if (Object.keys(gradeTerms).length > 0) {
      change.gradeTerms = {};
      for (const [grade, value] of Object.entries(gradeTerms)) {
        const days = value.trim();
        if (days && !DAYS.test(days)) {
          this.settingsError.set(`Enter terms for grade ${grade} of 0 or more whole days, or leave them blank for the sheet's terms.`);
          return;
        }
        change.gradeTerms[grade] = days || null;
      }
    }
    const gradeGrace = this.gradeGrace();
    if (Object.keys(gradeGrace).length > 0) {
      change.gradeGrace = {};
      for (const [grade, value] of Object.entries(gradeGrace)) {
        const days = value.trim();
        if (days && !DAYS.test(days)) {
          this.settingsError.set(`Enter grace days for grade ${grade} of 0 or more whole days, or leave them blank for none.`);
          return;
        }
        change.gradeGrace[grade] = days || null;
      }
    }
    const gradeProof = this.gradeProof();
    if (Object.keys(gradeProof).length > 0) {
      change.gradeProof = {};
      for (const [grade, value] of Object.entries(gradeProof)) {
        const amount = value.trim();
        if (amount && !LIMIT.test(amount)) {
          this.settingsError.set(`Enter a proof threshold for grade ${grade} of 0.00 or more, with at most two decimals, or leave it blank for none.`);
          return;
        }
        change.gradeProof[grade] = amount || null;
      }
    }
    const gradeClerkLimit = this.gradeClerkLimit();
    if (Object.keys(gradeClerkLimit).length > 0) {
      change.gradeClerkLimit = {};
      for (const [grade, value] of Object.entries(gradeClerkLimit)) {
        const amount = value.trim();
        if (amount && !LIMIT.test(amount)) {
          this.settingsError.set(`Enter a clerk limit for grade ${grade} of 0.00 or more, with at most two decimals, or leave it blank for none.`);
          return;
        }
        change.gradeClerkLimit[grade] = amount || null;
      }
    }
    if (this.lateTouched()) {
      const late = this.latePct().trim();
      if (late && !LIMIT.test(late)) {
        this.settingsError.set('Enter a late percent of 0.00 or more, with at most two decimals.');
        return;
      }
      change.latePct = late || null;
    }
    if (this.policyTouched()) {
      const policy = this.policyDate().trim();
      if (policy && !DATE.test(policy)) {
        this.settingsError.set("Enter a policy date as yyyy-mm-dd, or leave it blank for the sheet's today.");
        return;
      }
      change.policyDate = policy || null;
    }
    if (this.entryTouched()) {
      const entry = this.entryDate().trim();
      if (entry && !DATE.test(entry)) {
        this.settingsError.set('Enter an entry date as yyyy-mm-dd, or leave it blank for off.');
        return;
      }
      change.entryDate = entry || null;
    }
    if (this.potTouched()) {
      const pot = this.pot().trim();
      if (pot && !LIMIT.test(pot)) {
        this.settingsError.set('Enter a pot of 0.00 or more, with at most two decimals, or leave it blank for none.');
        return;
      }
      change.pot = pot || null;
    }
    if (this.alertTouched()) {
      const alert = this.alertThreshold().trim();
      if (alert && !LIMIT.test(alert)) {
        this.settingsError.set('Enter an alert threshold of 0.00 or more, with at most two decimals, or leave it blank for off.');
        return;
      }
      change.alertThreshold = alert || null;
    }
    if (this.parentTouched()) {
      change.parent = this.parent().trim() || null;
    }
    if (this.fiscalTouched()) {
      const month = this.fiscalStartMonth().trim();
      if (month && !(/^\d{1,2}$/.test(month) && Number(month) >= 1 && Number(month) <= 12)) {
        this.settingsError.set('Enter a fiscal start month of 1 to 12, or leave it blank for 1.');
        return;
      }
      change.fiscalStartMonth = month || null;
    }
    if (this.numberingTouched()) {
      const from = this.numberingFrom().trim();
      if (from && !DATE.test(from)) {
        this.settingsError.set('Enter a period numbering date as yyyy-mm-dd, or leave it blank for off.');
        return;
      }
      change.periodNumberingFrom = from || null;
    }
    if (this.graceTouched()) {
      const grace = this.graceDays().trim();
      if (grace && !DAYS.test(grace)) {
        this.settingsError.set('Enter grace days of 0 or more whole days, or leave them blank for off.');
        return;
      }
      change.graceDays = grace || null;
    }
    if (this.escalateTouched()) {
      const gap = this.escalateAfter().trim();
      if (gap && !DAYS.test(gap)) {
        this.settingsError.set('Enter an escalation gap of 0 or more whole days, or leave it blank for off.');
        return;
      }
      change.escalateAfter = gap || null;
    }
    if (this.scoreMidTouched()) {
      const mid = this.scoreMid().trim();
      if (mid && !WHOLE.test(mid)) {
        this.settingsError.set('Enter a mid score threshold as a whole number, or leave it blank for no bands.');
        return;
      }
      change.scoreMid = mid || null;
    }
    if (this.scoreHighTouched()) {
      const high = this.scoreHigh().trim();
      if (high && !WHOLE.test(high)) {
        this.settingsError.set('Enter a high score threshold as a whole number, or leave it blank for no bands.');
        return;
      }
      change.scoreHigh = high || null;
    }
    if (this.scoreLogTouched()) {
      const log = this.scoreLog().trim();
      if (log && log !== 'on') {
        this.settingsError.set('Enter the score log as on, or leave it blank for off.');
        return;
      }
      change.scoreLog = log || null;
    }
    if (this.maxOpenTouched()) {
      const max = this.maxOpen().trim();
      if (max && !DAYS.test(max)) {
        this.settingsError.set('Enter a maximum of open claims as a whole number, or leave it blank for none.');
        return;
      }
      change.maxOpen = max || null;
    }
    if (this.reviewSlaTouched()) {
      const sla = this.reviewSla().trim();
      if (sla && !DAYS.test(sla)) {
        this.settingsError.set('Enter a review SLA of 0 or more whole days, or leave it blank for none.');
        return;
      }
      change.reviewSla = sla || null;
    }
    if (this.pendingSlaTouched()) {
      const sla = this.pendingSla().trim();
      if (sla && !DAYS.test(sla)) {
        this.settingsError.set('Enter a pending SLA of 0 or more whole days, or leave it blank for none.');
        return;
      }
      change.pendingSla = sla || null;
    }
    if (this.proofKindsTouched()) {
      const text = this.proofKinds().trim();
      const kinds: string[] = [];
      for (const part of text ? text.split(',') : []) {
        const kind = part.trim().toLowerCase();
        if (kind !== 'receipt' && kind !== 'photo') {
          this.settingsError.set('Enter the proof kinds as a comma separated list of receipt and photo, or leave it blank for none.');
          return;
        }
        if (!kinds.includes(kind)) kinds.push(kind);
      }
      change.proofKinds = kinds.join(',') || null;
    }
    if (this.defaultGradeTouched()) {
      const grade = this.defaultGrade().trim();
      if (grade && !(GRADES as readonly string[]).includes(grade)) {
        this.settingsError.set('Choose a default grade of A, B or C, or leave it blank for A.');
        return;
      }
      change.defaultGrade = grade || null;
    }
    if (this.capTouched()) {
      const cap = this.cap().trim();
      if (cap && !LIMIT.test(cap)) {
        this.settingsError.set('Enter a cap of 0.00 or more, with at most two decimals, or leave it blank for none.');
        return;
      }
      change.cap = cap || null;
    }
    if (this.proofTouched()) {
      const proof = this.proofThreshold().trim();
      if (proof && !LIMIT.test(proof)) {
        this.settingsError.set('Enter a proof threshold of 0.00 or more, with at most two decimals, or leave it blank for none.');
        return;
      }
      change.proofThreshold = proof || null;
    }
    if (this.noteTouched()) {
      const note = this.noteThreshold().trim();
      if (note && !LIMIT.test(note)) {
        this.settingsError.set('Enter a note threshold of 0.00 or more, with at most two decimals, or leave it blank for none.');
        return;
      }
      change.noteThreshold = note || null;
    }
    if (this.reviewTouched()) {
      const review = this.reviewThreshold().trim();
      if (review && !LIMIT.test(review)) {
        this.settingsError.set('Enter a review threshold of 0.00 or more, with at most two decimals, or leave it blank for none.');
        return;
      }
      change.reviewThreshold = review || null;
    }
    if (this.roundingTouched()) {
      const rounding = this.rounding().trim();
      if (rounding && !(ROUNDING_MODES as readonly string[]).includes(rounding)) {
        this.settingsError.set('Enter a rounding mode of half-up or half-even, or leave it blank for none.');
        return;
      }
      change.rounding = rounding || null;
    }
    const perms = this.perms();
    if (Object.keys(perms).length > 0) {
      change.perms = {};
      for (const [action, value] of Object.entries(perms)) {
        const roles = value.trim();
        if (roles && !PERM_ROLES.test(roles)) {
          this.settingsError.set(`Enter the roles that may ${action} as a comma separated list of clerk and steward, or leave it blank for the standing rule.`);
          return;
        }
        change.perms[`perm-${action}`] = roles;
      }
    }
    const froms: Record<string, string> = {};
    for (const [key, value] of Object.entries(this.froms())) {
      const from = value.trim();
      if (!from) continue;
      if (!DATE.test(from)) {
        this.settingsError.set(`Enter the from-date of ${key} as yyyy-mm-dd, or leave it blank for the sheet's today.`);
        return;
      }
      froms[key] = from;
    }
    change.froms = froms;
    if (!this.roundingTouched() && !this.reviewTouched() && !this.noteTouched() && !this.proofTouched() && !this.capTouched() && !this.limitTouched() && !this.floorTouched() && !this.termsTouched() && !change.gradeTerms && !change.gradeGrace && !change.gradeProof && !change.gradeClerkLimit && !this.lateTouched() && !this.policyTouched() && !this.entryTouched() && !this.potTouched() && !this.alertTouched() && !this.parentTouched() && !this.fiscalTouched() && !this.numberingTouched() && !this.graceTouched() && !this.escalateTouched() && !this.scoreMidTouched() && !this.scoreHighTouched() && !this.scoreLogTouched() && !this.reviewSlaTouched() && !this.pendingSlaTouched() && !this.maxOpenTouched() && !this.proofKindsTouched() && !this.defaultGradeTouched() && !change.perms) change.clerkLimit = limit || null;
    this.busy.set(true);
    try {
      await this.store.save(change);
      if (this.potTouched()) {
        const sheetId = this.session.sheetId();
        if (sheetId) void this.pools.load(sheetId).catch(() => undefined);
      }
      this.limitTouched.set(false);
      this.floorTouched.set(false);
      this.termsTouched.set(false);
      this.gradeTerms.set({});
      this.gradeGrace.set({});
      this.gradeProof.set({});
      this.gradeClerkLimit.set({});
      this.lateTouched.set(false);
      this.policyTouched.set(false);
      this.entryTouched.set(false);
      if (this.parentTouched()) {
        const sheetId = this.session.sheetId();
        if (sheetId) await this.rates.loadInherited(sheetId).catch(() => undefined);
      }
      this.potTouched.set(false);
      this.alertTouched.set(false);
      this.parentTouched.set(false);
      this.fiscalTouched.set(false);
      this.numberingTouched.set(false);
      this.graceTouched.set(false);
      this.escalateTouched.set(false);
      this.scoreMidTouched.set(false);
      this.scoreHighTouched.set(false);
      this.scoreLogTouched.set(false);
      this.reviewSlaTouched.set(false);
      this.pendingSlaTouched.set(false);
      this.maxOpenTouched.set(false);
      this.proofKindsTouched.set(false);
      this.defaultGradeTouched.set(false);
      this.capTouched.set(false);
      this.proofTouched.set(false);
      this.noteTouched.set(false);
      this.reviewTouched.set(false);
      this.roundingTouched.set(false);
      this.froms.set({});
      this.perms.set({});
    } catch (e) {
      this.settingsError.set(e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.busy.set(false);
    }
  }

  protected setFrom(key: string, value: string): void {
    this.froms.update((all) => ({ ...all, [key]: value }));
    this.settingsError.set(null);
  }

  /** The roles shown for an action: as typed since the last save, else as set. */
  protected permValue(action: string): string {
    return this.perms()[action] ?? this.store.perms()[`perm-${action}`] ?? '';
  }

  /** Marks an action's roles for the save, keeping what the field shows, so clearing a blank field still saves it. */
  protected touchPerm(action: string): void {
    this.perms.update((all) => ({ ...all, [action]: all[action] ?? this.permValue(action) }));
  }

  protected setPerm(action: string, value: string): void {
    this.perms.update((all) => ({ ...all, [action]: value }));
    this.settingsError.set(null);
  }

  /** Marks a grade's terms for the save, keeping what was typed for them. */
  protected touchGradeTerms(grade: string): void {
    this.gradeTerms.update((all) => ({ ...all, [grade]: all[grade] ?? '' }));
  }

  protected setGradeTerms(grade: string, value: string): void {
    this.gradeTerms.update((all) => ({ ...all, [grade]: value }));
    this.settingsError.set(null);
  }

  /** Marks a grade's grace days for the save, keeping what was typed for them. */
  protected touchGradeGrace(grade: string): void {
    this.gradeGrace.update((all) => ({ ...all, [grade]: all[grade] ?? '' }));
  }

  protected setGradeGrace(grade: string, value: string): void {
    this.gradeGrace.update((all) => ({ ...all, [grade]: value }));
    this.settingsError.set(null);
  }

  /** Marks a grade's proof threshold for the save, keeping what was typed for it. */
  protected touchGradeProof(grade: string): void {
    this.gradeProof.update((all) => ({ ...all, [grade]: all[grade] ?? '' }));
  }

  protected setGradeProof(grade: string, value: string): void {
    this.gradeProof.update((all) => ({ ...all, [grade]: value }));
    this.settingsError.set(null);
  }

  /** Marks a grade's clerk limit for the save, keeping what was typed for it. */
  protected touchGradeClerkLimit(grade: string): void {
    this.gradeClerkLimit.update((all) => ({ ...all, [grade]: all[grade] ?? '' }));
  }

  protected setGradeClerkLimit(grade: string, value: string): void {
    this.gradeClerkLimit.update((all) => ({ ...all, [grade]: value }));
    this.settingsError.set(null);
  }

  protected async setRole(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy()) return;
    this.roleError.set(null);
    const user = this.roleUser().trim();
    const role = this.role().trim().toLowerCase();
    if (!user || /\s/.test(user)) {
      this.roleError.set('Enter a user name without spaces.');
      return;
    }
    if (!(ROLES as readonly string[]).includes(role)) {
      this.roleError.set('Choose a role of clerk, steward, viewer or restricted.');
      return;
    }
    this.busy.set(true);
    try {
      await this.store.setRole(user, role);
      this.roleUser.set('');
      this.role.set('');
    } catch (e) {
      this.roleError.set(e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.busy.set(false);
    }
  }

  protected async delegate(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy()) return;
    this.delegateError.set(null);
    const user = this.delegateUser().trim();
    const from = this.delegateFrom().trim();
    const to = this.delegateTo().trim();
    if (!user || /\s/.test(user)) {
      this.delegateError.set('Enter a user name without spaces.');
      return;
    }
    if ((from && !DATE.test(from)) || !DATE.test(to)) {
      this.delegateError.set('Enter the dates as yyyy-mm-dd.');
      return;
    }
    this.busy.set(true);
    try {
      await this.store.delegate(user, from, to);
      this.delegateUser.set('');
      this.delegateFrom.set('');
      this.delegateTo.set('');
    } catch (e) {
      this.delegateError.set(e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.busy.set(false);
    }
  }
}
