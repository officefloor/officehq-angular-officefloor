import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, input, output, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { VoidReasons } from '../../core/void-reasons';
import { ClaimTemplates } from '../../core/claim-templates';
import { Period, periodOf } from '../periods/periods';
import { GradeFrom, Rate, gradeAt, rateAt } from '../rates/rates';

export interface Claim {
  id: number;
  personId: number;
  /** Two decimals, e.g. "13.50". */
  amount: string;
  /** yyyy-mm-dd. */
  date: string;
  note: string;
  /** DRAFT, OPEN, PENDING (a clerk settled it above the clerk limit; awaiting a steward), SETTLED, VOID or
   *  DELETED (a deleted draft, counted nowhere; restorable on the sheet's today it was deleted). */
  status: ClaimStatus;
  /** Given when settled or approved (kept when voided); null until then. */
  /** Sheet-wide (1, 2, ...) or within its period (<period>-<n>, X-<n> in no period); null for a draft. */
  number: string | null;
  /** The due fixed when it was settled (two decimals); null while live (not settled, or settled with no rate). */
  settledDue: string | null;
  /** Who opened it; null until opened. */
  openedBy: string | null;
  /** Whether its person's last statement bound its figure. */
  stated: boolean;
  /** The due the last statement bound it to, late charge included (two decimals); null when it was n/a then or it is not bound. */
  statedDue: string | null;
  /** For a correction (a negative amount): the number of the SETTLED claim it corrects; null otherwise. */
  corrects: string | null;
  /** yyyy-mm-dd: fixed when the claim was created (the terms-th business day after its date, skipping weekends and the sheet's holidays). */
  dueBy?: string | null;
  /** Its status log, oldest first: one line per status it has had ("<STATUS> by <user> on <date> due=<due>"). */
  log?: string[];
  /** yyyy-mm-dd: the date it was deferred until; null when never deferred. */
  deferredUntil?: string | null;
  /** How many proofs it carries; a claim whose due is above the proof threshold needs one to be settled or approved. */
  proofs?: number;
  /** How many of its proofs are photos; the rest are receipts. */
  proofsPhoto?: number;
  /** For a claim split off another: the number of the claim it was split from; null otherwise. */
  splitFrom?: string | null;
  /** Who holds its editor lock (the edit button takes it; a save, a cancel or a new today releases it); null: no one. */
  lockedBy?: string | null;
  /** Added while the period containing its due-by was soft-closed. */
  lateEntry?: boolean;
  /** yyyy-mm-dd: the last sheet's today a reminder was written for it; null when never reminded. */
  reminded?: string | null;
  /** Its external reference (surrounding spaces removed; unique on the sheet without regard to case); null: none. */
  ref?: string | null;
  /** Its tags: trimmed, lower-cased, no repeats, sorted; empty: none. */
  tags?: string[];
  /** Every tag it has ever carried, sorted. */
  tagsUsed?: string[];
  /** The void reason it was voided with; null: none. */
  voidReason?: string | null;
  /** Its comments, in the order written ("<user> on <date>: <text>"). */
  comments?: string[];
  /** The number of the settle batch that settled it; null when it was not settled by one. */
  batch?: number | null;
  /** Its lines, in the order added ("<label> <qty> x <unit>"); with lines, its amount is their total. */
  lines?: string[];
  /** Whether a steward waived its late charge: a waived claim bears none from then on. */
  waived?: boolean;
  /** Whether it is held (a held claim still counts in every total). */
  held?: boolean;
  /** The people it is shared with, in the order shared: each holds their share (percent, two decimals) of its due. */
  shares?: ClaimShare[];
  /** The user a steward assigned its review to; null when no one. */
  reviewAssigned?: string | null;
}

/** A share of a claim: the person holding it, and their share (percent, two decimals). */
export interface ClaimShare {
  personId: number;
  name: string;
  share: string;
}

/** A claim's holders as the screen shows them: "<name> <share>", comma and space separated. */
export function sharesText(c: Claim): string {
  return (c.shares ?? []).map((s) => `${s.name} ${s.share}`).join(', ');
}

/** A share holder's part of a claim's due (cents): the due times their share divided by 100, rounded half to even. */
export function shareCents(due: number, share: string): number {
  return dueCents(due, share) ?? 0;
}

/**
 * A share holder's part of an unsettled claim (cents): its amount times their share divided by 100, times
 * the rate of the holder's own grade in force on the claim's date divided by 100, rounded like the claim
 * (half to even, or with `halfUp` half away from zero); 0 when their grade has no rate. Whole-number math.
 */
export function holderCents(amount: string, share: string, pct: string | null, halfUp = false): number {
  if (pct === null) return 0;
  const n = BigInt(cents(amount)) * BigInt(cents(share)) * BigInt(cents(pct));
  const neg = n < 0n;
  const a = neg ? -n : n;
  const unit = 100000000n;
  const q = a / unit;
  const r = a - q * unit;
  const half = unit / 2n;
  const rounded = r > half || (r === half && (halfUp || q % 2n === 1n)) ? q + 1n : q;
  return Number(neg ? -rounded : rounded);
}

/**
 * The claim's own person's part of its due (cents): its due less the parts of its share holders — a
 * settled claim's parts frozen as its settled due times the share, else each holder's part at the rate of
 * their own grade (`holderPct`: a holder's rate on the claim's date, null when none).
 */
export function ownCents(c: Claim, due: number, holderPct: (personId: number) => string | null, halfUp = false): number {
  return (c.shares ?? []).reduce(
    (own, s) =>
      own - (c.settledDue !== null ? shareCents(cents(c.settledDue), s.share) : holderCents(c.amount, s.share, holderPct(s.personId), halfUp)),
    due,
  );
}

export type ClaimStatus = 'DRAFT' | 'OPEN' | 'PENDING' | 'SETTLED' | 'VOID' | 'DELETED' | 'REVIEW';

/**
 * Whether a claim counts toward claimed, due-total and the totals: only OPEN, PENDING and SETTLED do,
 * and never one deferred on the sheet's today.
 */
export function counts(c: Claim, today: string | null = null): boolean {
  return (isOpen(c) || c.status === 'SETTLED') && !isDeferred(c, today);
}

/**
 * Whether a claim is deferred on the sheet's today: deferred until after it and not bound by a statement
 * (the deferral takes effect only once the binding ends); OPEN, or SETTLED while a statement held it off.
 */
export function isDeferred(c: Claim, today: string | null): boolean {
  return (c.status === 'OPEN' || c.status === 'SETTLED') && !c.stated
    && c.deferredUntil != null && today !== null && today < c.deferredUntil;
}

/** Whether a claim is open: OPEN, or PENDING a steward's approval (handled like OPEN). */
export function isOpen(c: Claim): boolean {
  return c.status === 'OPEN' || c.status === 'PENDING';
}

/** Whether the last statement binds a claim's figure: stated (PENDING included, like any claim that counts). */
export function isBound(c: Claim): boolean {
  return c.stated;
}

type StatusAction = 'open' | 'settle' | 'void' | 'approve' | 'reject' | 'resettle' | 'delete' | 'restore' | 'review';

/** An amount ("13.5", "2.50", "-0.30") in whole cents, so sums never drift. */
export function cents(amount: string): number {
  const raw = amount.trim();
  const negative = raw.startsWith('-');
  const [whole, frac = ''] = (negative ? raw.slice(1) : raw).split('.');
  const c = Number(whole || '0') * 100 + Number((frac + '00').slice(0, 2));
  return negative ? -c : c;
}

/** Cents shown with two decimals ("-0.30" when negative). */
export function money(c: number): string {
  const a = Math.abs(c);
  return `${c < 0 ? '-' : ''}${Math.floor(a / 100)}.${String(a % 100).padStart(2, '0')}`;
}

/**
 * What is due on an amount of `c` cents at a percent rate ("12.50"), rounded to two decimals half to
 * even (or, with `halfUp`, half away from zero); "n/a" when there is no rate. Whole-number math
 * (cents × basis points), so it never drifts.
 */
export function dueCents(c: number, pct: string | null, halfUp = false): number | null {
  if (pct === null) return null;
  const n = c * cents(pct);
  const sign = n < 0 ? -1 : 1;
  const a = Math.abs(n);
  const q = Math.floor(a / 10000);
  const r = a - q * 10000;
  const rounded = r > 5000 || (r === 5000 && (halfUp || q % 2 === 1)) ? q + 1 : q;
  return sign * rounded;
}

/**
 * What a claim's late charge depends on: the late percent ("10.00"), the terms (days), the sheet's
 * today, and the policy date in force (a claim dated before it rounds half up, on or after it half to even).
 */
export interface Late {
  /** The late percent in force on a date (each 30-day boundary is charged at the one in force on it). */
  pct: (date: string) => string;
  terms: number;
  today: string | null;
  policy: string | null;
  /** The rounding mode ('half-up' or 'half-even') in force on a date; null when none (the policy date decides). */
  rounding?: (date: string) => string | null;
  /** The grace days of a grade in force on a date (grace-<grade>); 0 when none. */
  grace: (grade: string | null, date: string) => number;
}

/** A claim's grace days: those in force on its date for its person's grade in force on that date; 0 when none. */
export function graceOf(c: Claim, late: Late, grade: string | null): number {
  return grade === null ? 0 : late.grace(grade, c.date);
}

/** The date a claim rounds by: a correction's is the date of the claim it corrects (found in `all`), else its own. */
export function roundDate(c: Claim, all: readonly Claim[]): string {
  if (c.corrects != null) {
    const corrected = all.find((x) => x.number === c.corrects && x.personId === c.personId);
    if (corrected !== undefined) return corrected.date;
  }
  return c.date;
}

/**
 * Whether a claim's live figures round half up: by the rounding mode in force on its round date when one
 * is, else when its round date is before the policy date.
 */
export function roundsHalfUp(c: Claim, all: readonly Claim[], policy: string | null, rounding?: (date: string) => string | null): boolean {
  const date = roundDate(c, all);
  const mode = rounding ? rounding(date) : null;
  if (mode === 'half-up') return true;
  if (mode === 'half-even') return false;
  return policy !== null && date < policy;
}

/**
 * A claim's due in cents: fixed once settled (the late charge frozen in); else the due its person's last
 * statement bound (late charge included); otherwise its amount at the rate in force on its date, held to at
 * least the floor in force on its date, plus, while it is overdue, its late charge on that floored figure; null when no
 * figure. A correction has no floor and no late charge. Live figures round by the policy date (`all` holds
 * the claim a correction corrects).
 */
export function claimDueCents(c: Claim, pct: string | null, floor: (date: string) => string, late: Late, all: readonly Claim[], grade: string | null = null): number | null {
  if (c.settledDue !== null) return cents(c.settledDue);
  // Bound by a statement: its due as shown then, late charge and floor included.
  if (isBound(c)) return c.statedDue === null ? null : cents(c.statedDue);
  const halfUp = roundsHalfUp(c, all, late.policy, late.rounding);
  const figure = dueCents(cents(c.amount), pct, halfUp);
  if (figure === null) return null;
  // The floor first (none for a correction), then the late charge worked out on that floored figure.
  const floored = c.corrects != null ? figure : Math.max(figure, cents(floor(c.date)));
  return floored + lateCents(c, floored, late, halfUp, grade);
}

/** Whole days from one yyyy-mm-dd date to another (calendar arithmetic, no clock). */
export function daysBetween(from: string, to: string): number {
  const utc = (d: string) => {
    const [y, m, day] = d.split('-').map(Number);
    return Date.UTC(y, m - 1, day);
  };
  return Math.round((utc(to) - utc(from)) / 86400000);
}

/**
 * A claim's late charge in cents on its figure: for every full 30 days it is overdue (past its due-by on
 * the sheet's today), the late percent in force on that boundary date (the due-by plus 30, 60, 90 ... days)
 * of it plus the charges of the boundaries before it (compounding), rounded half to even (or half up),
 * the charges added up; 0 when it is not overdue (or its late charge was waived).
 */
export function lateCents(c: Claim, figure: number, late: Late, halfUp = false, grade: string | null = null): number {
  const grace = graceOf(c, late, grade);
  if (c.corrects != null || c.waived === true || !isOverdue(c, late.terms, late.today, grace) || late.today === null) return 0;
  // The 30-day boundaries are counted from the due-by plus the grace.
  const by = addDays(dueBy(c, late.terms), grace);
  const periods = Math.floor(daysBetween(by, late.today) / 30);
  let total = 0;
  for (let k = 1; k <= periods; k++) {
    const pct = late.pct(addDays(by, 30 * k));
    if (Number(pct) === 0) continue;
    // Compounds: each boundary is charged on the figure plus the charges of the boundaries before it.
    total += dueCents(figure + total, pct, halfUp) ?? 0;
  }
  return total;
}

/** Whether a claim keeps a figure whatever the rates: a settled or stated one. */
export function hasFixedFigure(c: Claim): boolean {
  return c.settledDue !== null || (isBound(c) && c.statedDue !== null);
}

/** A yyyy-mm-dd date plus a number of days, as yyyy-mm-dd (calendar arithmetic, no clock). */
export function addDays(date: string, days: number): string {
  const [y, m, d] = date.split('-').map(Number);
  const t = new Date(Date.UTC(y, m - 1, d + days));
  const pad = (n: number, w = 2) => String(n).padStart(w, '0');
  return `${pad(t.getUTCFullYear(), 4)}-${pad(t.getUTCMonth() + 1)}-${pad(t.getUTCDate())}`;
}

/** A claim's due-by: fixed when it was created; for a claim without one, its date plus the sheet's terms (days). */
export function dueBy(c: Claim, terms: number): string {
  return c.dueBy ?? addDays(c.date, terms);
}

/** Whether a claim is overdue: OPEN (or PENDING) and its due-by plus its grace days is before the sheet's today. */
export function isOverdue(c: Claim, terms: number, today: string | null, grace = 0): boolean {
  return isOpen(c) && today !== null && !isDeferred(c, today) && addDays(dueBy(c, terms), grace) < today;
}

/** The day a claim last went to REVIEW (the sheet's today then, from its status log), or null when it never did. */
export function reviewDay(c: Claim): string | null {
  const log = c.log ?? [];
  for (let i = log.length - 1; i >= 0; i--) {
    const m = /^REVIEW by .* on (\d{4}-\d{2}-\d{2}) due=/.exec(log[i]);
    if (m) return m[1];
  }
  return null;
}

/** Whether a claim is review-late: in REVIEW, a review SLA is set, and its review day plus the SLA days is before the sheet's today. */
export function isReviewLate(c: Claim, sla: number | null, today: string | null): boolean {
  if (c.status !== 'REVIEW' || sla === null || today === null) return false;
  const day = reviewDay(c);
  return day !== null && addDays(day, sla) < today;
}

/** The day a claim last went to PENDING (the sheet's today then, from its status log), or null when it never did. */
export function pendingDay(c: Claim): string | null {
  const log = c.log ?? [];
  for (let i = log.length - 1; i >= 0; i--) {
    const m = /^PENDING by .* on (\d{4}-\d{2}-\d{2}) due=/.exec(log[i]);
    if (m) return m[1];
  }
  return null;
}

/** Whether a claim is pending-late: in PENDING, a pending SLA is set, and its pending day plus the SLA days is before the sheet's today. */
export function isPendingLate(c: Claim, sla: number | null, today: string | null): boolean {
  if (c.status !== 'PENDING' || sla === null || today === null) return false;
  const day = pendingDay(c);
  return day !== null && addDays(day, sla) < today;
}

/** Due cents shown with two decimals, or "n/a" when there is no rate. */
export function dueText(d: number | null): string {
  return d === null ? 'n/a' : money(d);
}

// One person's claims: a form to add (or edit) a claim, and the claims listed newest first.
@Component({
  selector: 'app-claims',
  template: `
    <form [attr.aria-label]="'Claim for ' + personName()" (submit)="submit($event)">
      <label [for]="'claim-amount-' + personId()">Amount</label>
      <input
        [id]="'claim-amount-' + personId()"
        data-testid="claim-form-amount"
        inputmode="decimal"
        [value]="amount()"
        (input)="amount.set(inputValue($event)); error.set(null)"
      />
      <label [for]="'claim-date-' + personId()">Date</label>
      <input
        [id]="'claim-date-' + personId()"
        type="date"
        data-testid="claim-form-date"
        [value]="date()"
        (input)="date.set(inputValue($event)); error.set(null)"
      />
      <label [for]="'claim-note-' + personId()">Note</label>
      <input
        [id]="'claim-note-' + personId()"
        data-testid="claim-form-note"
        [value]="note()"
        (input)="note.set(inputValue($event)); error.set(null)"
      />
      <label [for]="'claim-corrects-' + personId()">Corrects claim no.</label>
      <input
        [id]="'claim-corrects-' + personId()"
        data-testid="claim-form-corrects"
        inputmode="numeric"
        [value]="corrects()"
        (input)="corrects.set(inputValue($event)); error.set(null)"
      />
      <label [for]="'claim-ref-' + personId()">Reference</label>
      <input
        [id]="'claim-ref-' + personId()"
        data-testid="claim-form-ref"
        [value]="ref()"
        (input)="ref.set(inputValue($event)); error.set(null)"
      />
      <label [for]="'claim-tags-' + personId()">Tags (comma separated)</label>
      <input
        [id]="'claim-tags-' + personId()"
        data-testid="claim-form-tags"
        [value]="tags()"
        (input)="tags.set(inputValue($event)); error.set(null)"
      />
      <button type="submit" data-testid="claim-form-submit" [disabled]="busy()">
        {{ editingId() === null ? 'Add claim' : 'Save claim' }}
      </button>
      @if (error(); as err) {
        <p role="alert" data-testid="claim-form-error">{{ err }}</p>
      }
    </form>
    <div role="group" [attr.aria-label]="'Claim from a template for ' + personName()">
      <label [for]="'claim-template-' + personId()">Template</label>
      <select
        [id]="'claim-template-' + personId()"
        data-testid="claim-template-select"
        (change)="templateName.set(selectValue($event)); error.set(null)"
      >
        <option value="" [selected]="templateName() === ''">Choose a template</option>
        @for (t of claimTemplates.templates(); track t.name) {
          <option [value]="t.name" [selected]="templateName() === t.name">{{ t.name }}</option>
        }
      </select>
      <button type="button" data-testid="claim-template-add" [disabled]="busy()" (click)="addFromTemplate()">
        Add claim from template
      </button>
    </div>
    <ul [attr.aria-label]="'Claims of ' + personName()">
      @for (c of claims(); track c.id) {
        <li [attr.data-testid]="'claim-row-' + c.id">
          <input
            type="checkbox"
            data-testid="claim-select"
            [attr.aria-label]="'Select claim ' + c.id"
            [checked]="selected().has(c.id)"
            (change)="selectedChange.emit({ id: c.id, selected: checkedValue($event) })"
          />
          No. <span data-testid="claim-number">{{ c.number ?? '' }}</span> —
          <span data-testid="claim-amount">{{ c.amount }}</span>
          on <span data-testid="claim-date">{{ c.date }}</span>
          — policy <span data-testid="claim-policy">{{ session.policyOn()(c.date) }}</span>
          — due <span data-testid="claim-due">{{ due(c) }}</span>
          — due by <span data-testid="claim-due-by">{{ dueByOf(c) }}</span>
          — overdue <span data-testid="claim-overdue">{{ overdue(c) ? 'yes' : 'no' }}</span>
          — period <span data-testid="claim-period">{{ periodName(c) }}</span>
          — late entry <span data-testid="claim-late-entry">{{ c.lateEntry ? 'yes' : 'no' }}</span>
          <span data-testid="claim-note">{{ c.note }}</span>
          — ref <span data-testid="claim-ref">{{ c.ref ?? '' }}</span>
          — tags <span data-testid="claim-tags">{{ (c.tags ?? []).join(', ') }}</span>
          — corrects <span data-testid="claim-corrects">{{ c.corrects ?? '' }}</span>
          — <span data-testid="claim-status">{{ c.status }}</span>
          — review late <span data-testid="claim-review-late">{{ reviewLate(c) ? 'yes' : 'no' }}</span>
          — pending late <span data-testid="claim-pending-late">{{ pendingLate(c) ? 'yes' : 'no' }}</span>
          — batch <span data-testid="claim-batch">{{ c.batch ?? '' }}</span>
          — stated <span data-testid="claim-stated">{{ c.stated ? 'yes' : 'no' }}</span>
          — opened by <span data-testid="claim-opened-by">{{ c.openedBy ?? '' }}</span>
          — deferred <span data-testid="claim-deferred">{{ deferred(c) ? 'yes' : 'no' }}</span>
          until <span data-testid="claim-deferred-until">{{ c.deferredUntil ?? '' }}</span>
          — proofs <span data-testid="claim-proofs">{{ c.proofs ?? 0 }}</span>
          (receipts <span data-testid="claim-proofs-receipt">{{ (c.proofs ?? 0) - (c.proofsPhoto ?? 0) }}</span>,
          photos <span data-testid="claim-proofs-photo">{{ c.proofsPhoto ?? 0 }}</span>)
          — split from <span data-testid="claim-split-from">{{ c.splitFrom ?? '' }}</span>
          — reminded <span data-testid="claim-reminded">{{ c.reminded ?? '' }}</span>
          — waived <span data-testid="claim-waived">{{ c.waived ? 'yes' : 'no' }}</span>
          — held <span data-testid="claim-held">{{ c.held ? 'yes' : 'no' }}</span>
          <ol [attr.aria-label]="'Status log of claim ' + c.id" data-testid="claim-log">
            @for (line of c.log ?? []; track $index) {
              <li data-testid="claim-log-line">{{ line }}</li>
            }
          </ol>
          <button type="button" data-testid="claim-open" [attr.aria-label]="'Open claim ' + c.id"
            [disabled]="acting() === c.id" (click)="act(c, 'open')">Open</button>
          <label [for]="'claim-settle-date-' + c.id">Settle as of</label>
          <input
            [id]="'claim-settle-date-' + c.id"
            type="date"
            data-testid="claim-settle-date"
            [value]="settleDates()[c.id] ?? ''"
            (input)="setSettleDate(c.id, inputValue($event))"
          />
          <button type="button" data-testid="claim-settle" [attr.aria-label]="'Settle claim ' + c.id"
            [disabled]="acting() === c.id" (click)="act(c, 'settle')">Settle</button>
          @if (voidReasons.reasons().length > 0) {
            <label [for]="'claim-void-reason-' + c.id">Void reason</label>
            <select
              [id]="'claim-void-reason-' + c.id"
              data-testid="claim-void-reason"
              (change)="setVoidReason(c.id, selectValue($event))"
            >
              <option value="" [selected]="(chosenVoidReasons()[c.id] ?? '') === ''">Choose a reason</option>
              @for (r of voidReasons.reasons(); track r) {
                <option [value]="r" [selected]="chosenVoidReasons()[c.id] === r">{{ r }}</option>
              }
            </select>
          }
          <button type="button" data-testid="claim-void" [attr.aria-label]="'Void claim ' + c.id"
            [disabled]="acting() === c.id" (click)="act(c, 'void')">Void</button>
          <button type="button" data-testid="claim-approve" [attr.aria-label]="'Approve claim ' + c.id"
            [disabled]="acting() === c.id" (click)="act(c, 'approve')">Approve</button>
          <button type="button" data-testid="claim-review" [attr.aria-label]="'Review claim ' + c.id"
            [disabled]="acting() === c.id" (click)="act(c, 'review')">Review</button>
          <button type="button" data-testid="claim-resettle" [attr.aria-label]="'Re-settle claim ' + c.id"
            [disabled]="acting() === c.id" (click)="act(c, 'resettle')">Re-settle</button>
          <button type="button" data-testid="claim-delete" [attr.aria-label]="'Delete claim ' + c.id"
            [disabled]="acting() === c.id" (click)="act(c, 'delete')">Delete</button>
          <button type="button" data-testid="claim-restore" [attr.aria-label]="'Restore claim ' + c.id"
            [disabled]="acting() === c.id" (click)="act(c, 'restore')">Restore</button>
          <label [for]="'claim-reject-reason-' + c.id">Reject reason</label>
          <input
            [id]="'claim-reject-reason-' + c.id"
            data-testid="claim-reject-reason"
            [value]="rejectReasons()[c.id] ?? ''"
            (input)="setRejectReason(c.id, inputValue($event))"
          />
          <button type="button" data-testid="claim-reject" [attr.aria-label]="'Reject claim ' + c.id"
            [disabled]="acting() === c.id" (click)="act(c, 'reject')">Reject</button>
          <label [for]="'claim-defer-date-' + c.id">Defer until</label>
          <input
            [id]="'claim-defer-date-' + c.id"
            type="date"
            data-testid="claim-defer-date"
            [value]="deferDates()[c.id] ?? ''"
            (input)="setDeferDate(c.id, inputValue($event))"
          />
          <button type="button" data-testid="claim-defer" [attr.aria-label]="'Defer claim ' + c.id"
            [disabled]="acting() === c.id" (click)="defer(c)">Defer</button>
          <button type="button" data-testid="claim-remind" [attr.aria-label]="'Remind claim ' + c.id"
            [disabled]="acting() === c.id" (click)="remind(c)">Remind</button>
          <button type="button" data-testid="claim-waive" [attr.aria-label]="'Waive the late charge of claim ' + c.id"
            [disabled]="acting() === c.id" (click)="waive(c)">Waive late charge</button>
          <button type="button" data-testid="claim-hold" [attr.aria-label]="(c.held ? 'Release claim ' : 'Hold claim ') + c.id"
            [attr.aria-pressed]="c.held === true" [disabled]="acting() === c.id" (click)="toggleHold(c)">{{ c.held ? 'Release' : 'Hold' }}</button>
          <button type="button" data-testid="claim-timeline" [attr.aria-label]="'Show the timeline of claim ' + c.id"
            (click)="showTimeline(c)">Timeline</button>
          <ol [attr.aria-label]="'Timeline of claim ' + c.id" data-testid="claim-timeline-lines">
            @for (line of timelines()[c.id] ?? []; track $index) {
              <li data-testid="claim-timeline-line">{{ line }}</li>
            }
          </ol>
          <label [for]="'claim-date-new-' + c.id">Re-date to</label>
          <input
            [id]="'claim-date-new-' + c.id"
            type="date"
            data-testid="claim-date-new"
            [value]="redateDates()[c.id] ?? ''"
            (input)="setRedateDate(c.id, inputValue($event))"
          />
          <button type="button" data-testid="claim-redate" [attr.aria-label]="'Re-date claim ' + c.id"
            [disabled]="acting() === c.id" (click)="redate(c)">Re-date</button>
          <label [for]="'claim-due-by-new-' + c.id">Set due-by to</label>
          <input
            [id]="'claim-due-by-new-' + c.id"
            type="date"
            data-testid="claim-due-by-new"
            [value]="dueByDates()[c.id] ?? ''"
            (input)="setDueByDate(c.id, inputValue($event))"
          />
          <button type="button" data-testid="claim-set-due-by" [attr.aria-label]="'Set the due-by of claim ' + c.id"
            [disabled]="acting() === c.id" (click)="setDueBy(c)">Set due-by</button>
          <label [for]="'claim-split-amount-' + c.id">Split off</label>
          <input
            [id]="'claim-split-amount-' + c.id"
            inputmode="decimal"
            data-testid="claim-split-amount"
            [value]="splitAmounts()[c.id] ?? ''"
            (input)="setSplitAmount(c.id, inputValue($event))"
          />
          <button type="button" data-testid="claim-split" [attr.aria-label]="'Split claim ' + c.id"
            [disabled]="acting() === c.id" (click)="split(c)">Split</button>
          <label [for]="'claim-settle-part-amount-' + c.id">Settle part</label>
          <input
            [id]="'claim-settle-part-amount-' + c.id"
            inputmode="decimal"
            data-testid="claim-settle-part-amount"
            [value]="settlePartAmounts()[c.id] ?? ''"
            (input)="setSettlePartAmount(c.id, inputValue($event))"
          />
          <button type="button" data-testid="claim-settle-part" [attr.aria-label]="'Settle part of claim ' + c.id"
            [disabled]="acting() === c.id" (click)="settlePart(c)">Settle part</button>
          <label [for]="'claim-proof-kind-' + c.id">Proof kind</label>
          <select
            [id]="'claim-proof-kind-' + c.id"
            data-testid="claim-proof-kind"
            [value]="proofKind()[c.id] ?? ''"
            (change)="setProofKind(c.id, inputValue($event))"
          >
            <option value="">(receipt)</option>
            <option value="receipt">receipt</option>
            <option value="photo">photo</option>
          </select>
          <button type="button" data-testid="claim-proof" [attr.aria-label]="'Add a proof to claim ' + c.id"
            [disabled]="acting() === c.id" (click)="addProof(c)">Add proof</button>
          <button type="button" data-testid="claim-edit" [attr.aria-label]="'Edit claim ' + c.id"
            [disabled]="acting() === c.id" (click)="edit(c)">
            Edit
          </button>
          <label [for]="'claim-inline-amount-' + c.id">New amount</label>
          <input
            [id]="'claim-inline-amount-' + c.id"
            inputmode="decimal"
            data-testid="claim-inline-amount"
            [value]="inlineAmounts()[c.id] ?? ''"
            (input)="setInlineAmount(c.id, inputValue($event))"
          />
          <button type="button" data-testid="claim-inline-save" [attr.aria-label]="'Save the amount of claim ' + c.id"
            [disabled]="acting() === c.id" (click)="saveInline(c)">Save amount</button>
          <label [for]="'claim-reassign-to-' + c.id">Move to</label>
          <select
            [id]="'claim-reassign-to-' + c.id"
            data-testid="claim-reassign-to"
            (change)="setReassignTo(c.id, inputValue($event))"
          >
            <option value="" [selected]="!reassignTo()[c.id]">Choose a person</option>
            @for (o of others(); track o.id) {
              <option [value]="o.id" [selected]="reassignTo()[c.id] === '' + o.id">{{ o.name }}</option>
            }
          </select>
          <button type="button" data-testid="claim-reassign" [attr.aria-label]="'Move claim ' + c.id"
            [disabled]="acting() === c.id" (click)="reassign(c)">Move</button>
          <ol [attr.aria-label]="'Lines of claim ' + c.id" data-testid="claim-lines">
            @for (line of c.lines ?? []; track $index) {
              <li data-testid="claim-lines-line">{{ line }}</li>
            }
          </ol>
          <label [for]="'claim-line-label-' + c.id">Line label</label>
          <input
            [id]="'claim-line-label-' + c.id"
            data-testid="claim-line-label"
            [value]="lineDraft(c.id).label"
            (input)="setLineField(c.id, 'label', inputValue($event))"
          />
          <label [for]="'claim-line-qty-' + c.id">Quantity</label>
          <input
            [id]="'claim-line-qty-' + c.id"
            inputmode="numeric"
            data-testid="claim-line-qty"
            [value]="lineDraft(c.id).qty"
            (input)="setLineField(c.id, 'qty', inputValue($event))"
          />
          <label [for]="'claim-line-unit-' + c.id">Unit amount</label>
          <input
            [id]="'claim-line-unit-' + c.id"
            inputmode="decimal"
            data-testid="claim-line-unit"
            [value]="lineDraft(c.id).unit"
            (input)="setLineField(c.id, 'unit', inputValue($event))"
          />
          <button type="button" data-testid="claim-line-add" [attr.aria-label]="'Add a line to claim ' + c.id"
            [disabled]="acting() === c.id" (click)="addLine(c)">Add line</button>
          <p>Shared with: <span data-testid="claim-shares">{{ sharesText(c) }}</span></p>
          <label [for]="'claim-share-select-' + c.id">Share with</label>
          <select
            [id]="'claim-share-select-' + c.id"
            data-testid="claim-share-select"
            (change)="setShareField(c.id, 'personId', inputValue($event))"
          >
            <option value="" [selected]="!shareDraft(c.id).personId">Choose a person</option>
            @for (o of people(); track o.id) {
              <option [value]="o.id" [selected]="shareDraft(c.id).personId === '' + o.id">{{ o.name }}</option>
            }
          </select>
          <label [for]="'claim-share-pct-' + c.id">Share percent</label>
          <input
            [id]="'claim-share-pct-' + c.id"
            inputmode="decimal"
            data-testid="claim-share-pct"
            [value]="shareDraft(c.id).share"
            (input)="setShareField(c.id, 'share', inputValue($event))"
          />
          <button type="button" data-testid="claim-share-add" [attr.aria-label]="'Share claim ' + c.id"
            [disabled]="acting() === c.id" (click)="addShare(c)">Share</button>
          <p>Review assigned to: <span data-testid="claim-review-assigned">{{ c.reviewAssigned ?? '' }}</span></p>
          <label [for]="'claim-review-user-' + c.id">Assign review to</label>
          <input
            [id]="'claim-review-user-' + c.id"
            data-testid="claim-review-user"
            [value]="reviewUsers()[c.id] ?? ''"
            (input)="setReviewUser(c.id, inputValue($event))"
          />
          <button type="button" data-testid="claim-review-assign" [attr.aria-label]="'Assign the review of claim ' + c.id"
            [disabled]="acting() === c.id" (click)="assignReview(c)">Assign review</button>
          <ol [attr.aria-label]="'Comments on claim ' + c.id" data-testid="claim-comments">
            @for (line of c.comments ?? []; track $index) {
              <li data-testid="claim-comments-line">{{ line }}</li>
            }
          </ol>
          <label [for]="'claim-comment-text-' + c.id">Comment</label>
          <input
            [id]="'claim-comment-text-' + c.id"
            data-testid="claim-comment-text"
            [value]="commentTexts()[c.id] ?? ''"
            (input)="setCommentText(c.id, inputValue($event))"
          />
          <button type="button" data-testid="claim-comment-add" [attr.aria-label]="'Comment on claim ' + c.id"
            [disabled]="acting() === c.id" (click)="addComment(c)">Comment</button>
          @if (editingId() === c.id) {
            <button type="button" data-testid="claim-cancel" (click)="cancel()">Cancel</button>
          }
          @if (rowError()?.id === c.id) {
            <p role="alert" data-testid="claim-error">{{ rowError()?.message }}</p>
          }
        </li>
      }
    </ul>
  `,
})
export class Claims {
  private readonly http = inject(HttpClient);
  protected readonly session = inject(Session);
  protected readonly voidReasons = inject(VoidReasons);
  protected readonly claimTemplates = inject(ClaimTemplates);
  /** The template chosen to add a claim from ('' for none). */
  protected readonly templateName = signal('');
  readonly personId = input.required<number>();
  readonly personName = input.required<string>();
  /** This person's claims, newest first. */
  readonly claims = input.required<Claim[]>();
  /** This person's grades, each from its date; a claim uses the one in force on its date. */
  readonly grades = input.required<GradeFrom[]>();
  /** The sheet's rates; a claim uses its grade's rate in force on the claim's date. */
  readonly rates = input<Rate[]>([]);
  /** The sheet's periods; a claim belongs to the one whose dates contain its due-by. */
  readonly periods = input<Period[]>([]);
  /** The ids of the claims selected for a bulk action (across all people). */
  readonly selected = input<ReadonlySet<number>>(new Set());
  /** A claim's checkbox was ticked or cleared. */
  readonly selectedChange = output<{ id: number; selected: boolean }>();
  /** A claim was added or saved. */
  readonly saved = output<Claim>();
  /** The sheet's people; a claim can be moved to any of them but its own person. */
  readonly people = input<readonly { id: number; name: string }[]>([]);
  /** A claim was moved to another person. */
  readonly reassigned = output<Claim>();
  protected readonly others = computed(() => this.people().filter((p) => p.id !== this.personId()));
  /** The person chosen to move each claim to, by claim id (a person id, as text). */
  protected readonly reassignTo = signal<Record<number, string>>({});

  protected readonly amount = signal('');
  protected readonly date = signal('');
  protected readonly note = signal('');
  protected readonly corrects = signal('');
  protected readonly ref = signal('');
  protected readonly tags = signal('');
  protected readonly editingId = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  /** The refusal of the last status change, shown on its claim's row. */
  protected readonly rowError = signal<{ id: number; message: string } | null>(null);
  /** The reason typed for rejecting each pending claim, by claim id. */
  protected readonly rejectReasons = signal<Record<number, string>>({});
  /** The claim whose status change is under way. */
  protected readonly acting = signal<number | null>(null);
  /** The sheet's today when the open editor took its lock; a new today releases the lock and closes it. */
  private lockedToday: string | null = null;
  /** Whether the editor this user still holds a lock for has been reopened since the sheet was loaded. */
  private restored = false;

  constructor() {
    // After a (re-)load, reopen the editor of a claim whose lock this user still holds.
    effect(() => {
      const claims = this.claims();
      untracked(() => {
        if (this.restored || claims.length === 0) return;
        this.restored = true;
        const me = this.session.user();
        const mine = claims.find((c) => c.lockedBy != null && c.lockedBy === me);
        if (mine !== undefined && this.editingId() === null) this.openEditor(mine);
      });
    });
    // A new today releases every lock: the open editor closes.
    effect(() => {
      const today = this.session.changeToday();
      untracked(() => {
        if (this.editingId() !== null && today !== this.lockedToday) this.reset();
      });
    });
  }

  protected inputValue(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  /** The void reason chosen for each claim, by claim id. */
  protected readonly chosenVoidReasons = signal<Record<number, string>>({});

  protected selectValue(e: Event): string {
    return (e.target as HTMLSelectElement).value;
  }

  protected setVoidReason(id: number, reason: string): void {
    this.chosenVoidReasons.update((r) => ({ ...r, [id]: reason }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  protected setRejectReason(id: number, reason: string): void {
    this.rejectReasons.update((r) => ({ ...r, [id]: reason }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** The date typed to settle each claim as of (blank: the sheet's today), by claim id. */
  protected readonly settleDates = signal<Record<number, string>>({});

  protected setSettleDate(id: number, date: string): void {
    this.settleDates.update((r) => ({ ...r, [id]: date }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** The date typed to defer each claim until, by claim id. */
  protected readonly deferDates = signal<Record<number, string>>({});

  protected setDeferDate(id: number, date: string): void {
    this.deferDates.update((r) => ({ ...r, [id]: date }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /**
   * Whether the row shows the claim as deferred: it carries a deferral the sheet's today has not reached,
   * whatever its status since, unless a statement binds it (the deferral takes effect only once the
   * binding ends; see isDeferred for what it leaves out of the totals).
   */
  protected deferred(c: Claim): boolean {
    const today = this.session.today();
    return !c.stated && c.deferredUntil != null && today !== null && today < c.deferredUntil;
  }

  /** Defer an OPEN claim until the date typed; a deferral that is not allowed is refused on its row. */
  protected async defer(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    const until = (this.deferDates()[c.id] ?? '').trim();
    if (until === '') {
      this.rowError.set({ id: c.id, message: 'Enter the date to defer the claim until.' });
      return;
    }
    this.acting.set(c.id);
    try {
      const url = `/api/sheets/${encodeURIComponent(sheet)}/claims/${c.id}/defer`;
      const saved = await firstValueFrom(this.http.post<Claim>(url, { by, until }));
      this.deferDates.update((r) => ({ ...r, [c.id]: '' }));
      this.saved.emit(saved);
    } catch (err) {
      this.rowError.set({
        id: c.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The claim could not be deferred.',
      });
    } finally {
      this.acting.set(null);
    }
  }

  /** Remind an OPEN or PENDING claim (once per sheet's today); a reminder not allowed is refused on its row. */
  protected async remind(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    this.acting.set(c.id);
    try {
      const url = `/api/sheets/${encodeURIComponent(sheet)}/claims/${c.id}/remind`;
      const saved = await firstValueFrom(this.http.post<Claim>(url, { by }));
      this.saved.emit(saved);
    } catch (err) {
      this.rowError.set({
        id: c.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The claim could not be reminded.',
      });
    } finally {
      this.acting.set(null);
    }
  }

  /** A steward waives an OPEN or PENDING claim's late charge (once); a waiver not allowed is refused on its row. */
  protected async waive(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    this.acting.set(c.id);
    try {
      const url = `/api/sheets/${encodeURIComponent(sheet)}/claims/${c.id}/waive`;
      const saved = await firstValueFrom(this.http.post<Claim>(url, { by }));
      this.saved.emit(saved);
    } catch (err) {
      this.rowError.set({
        id: c.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The late charge could not be waived.',
      });
    } finally {
      this.acting.set(null);
    }
  }

  /** Hold an OPEN or PENDING claim, or release a held one; any other status is refused on its row. */
  protected async toggleHold(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    this.acting.set(c.id);
    try {
      const url = `/api/sheets/${encodeURIComponent(sheet)}/claims/${c.id}/hold`;
      const saved = await firstValueFrom(this.http.post<Claim>(url, { by }));
      this.saved.emit(saved);
    } catch (err) {
      this.rowError.set({
        id: c.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The claim could not be held or released.',
      });
    } finally {
      this.acting.set(null);
    }
  }

  /** Each claim's timeline as last shown: its audit lines, newest first, by claim id. */
  protected readonly timelines = signal<Record<number, string[]>>({});
  private timelineFetches = 0;

  /** Show a claim's timeline: the audit lines about it, newest first, as the file holds them. */
  protected async showTimeline(c: Claim): Promise<void> {
    if (this.rowError()?.id === c.id) this.rowError.set(null);
    this.timelines.update((t) => ({ ...t, [c.id]: [] }));
    const sheet = this.session.sheet();
    if (sheet === null) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    const n = ++this.timelineFetches;
    try {
      const url = `/api/sheets/${encodeURIComponent(sheet)}/claims/${c.id}/timeline`;
      const res = await firstValueFrom(this.http.get<{ lines: string[] }>(url));
      if (n === this.timelineFetches) this.timelines.update((t) => ({ ...t, [c.id]: res.lines ?? [] }));
    } catch (err) {
      this.rowError.set({
        id: c.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The timeline could not be read.',
      });
    }
  }

  /** The new date typed for each claim, by claim id. */
  protected readonly redateDates = signal<Record<number, string>>({});

  protected setRedateDate(id: number, date: string): void {
    this.redateDates.update((r) => ({ ...r, [id]: date }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** Re-date an OPEN or PENDING claim (a steward only); a re-dating that is not allowed is refused on its row. */
  protected async redate(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    const date = (this.redateDates()[c.id] ?? '').trim();
    if (date === '') {
      this.rowError.set({ id: c.id, message: "Enter the claim's new date." });
      return;
    }
    this.acting.set(c.id);
    try {
      const url = `/api/sheets/${encodeURIComponent(sheet)}/claims/${c.id}/redate`;
      const saved = await firstValueFrom(this.http.post<Claim>(url, { by, date }));
      this.redateDates.update((r) => ({ ...r, [c.id]: '' }));
      this.saved.emit(saved);
    } catch (err) {
      this.rowError.set({
        id: c.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The claim could not be re-dated.',
      });
    } finally {
      this.acting.set(null);
    }
  }

  /** The new due-by typed for each claim, by claim id. */
  protected readonly dueByDates = signal<Record<number, string>>({});

  protected setDueByDate(id: number, date: string): void {
    this.dueByDates.update((r) => ({ ...r, [id]: date }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** Set a DRAFT, OPEN or PENDING claim's due-by directly (a steward only); a refusal shows on its row. */
  protected async setDueBy(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    const dueBy = (this.dueByDates()[c.id] ?? '').trim();
    if (dueBy === '') {
      this.rowError.set({ id: c.id, message: "Enter the claim's new due-by." });
      return;
    }
    this.acting.set(c.id);
    try {
      const url = `/api/sheets/${encodeURIComponent(sheet)}/claims/${c.id}/due-by`;
      const saved = await firstValueFrom(this.http.post<Claim>(url, { by, dueBy }));
      this.dueByDates.update((r) => ({ ...r, [c.id]: '' }));
      this.saved.emit(saved);
    } catch (err) {
      this.rowError.set({
        id: c.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : "The claim's due-by could not be set.",
      });
    } finally {
      this.acting.set(null);
    }
  }

  /** The amount typed to split off each claim, by claim id. */
  protected readonly splitAmounts = signal<Record<number, string>>({});
  /** The proof kind chosen on each row since its last proof, by claim id (absent: none chosen, a receipt). */
  protected readonly proofKind = signal<Record<number, string>>({});

  protected setSplitAmount(id: number, amount: string): void {
    this.splitAmounts.update((r) => ({ ...r, [id]: amount }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** Split the amount typed off an OPEN claim into a new OPEN claim; a split that is not allowed is refused on its row. */
  protected async split(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    const amount = (this.splitAmounts()[c.id] ?? '').trim();
    if (!/^\d+(\.\d{1,2})?$/.test(amount)) {
      this.rowError.set({ id: c.id, message: 'Enter the amount to split off with at most two decimals.' });
      return;
    }
    this.acting.set(c.id);
    try {
      const url = `/api/sheets/${encodeURIComponent(sheet)}/claims/${c.id}/split`;
      const [original, created] = await firstValueFrom(this.http.post<[Claim, Claim]>(url, { by, amount }));
      this.splitAmounts.update((r) => ({ ...r, [c.id]: '' }));
      this.saved.emit(original);
      this.saved.emit(created);
    } catch (err) {
      this.rowError.set({
        id: c.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The claim could not be split.',
      });
    } finally {
      this.acting.set(null);
    }
  }

  /** The amount typed to part-settle each claim, by claim id. */
  protected readonly settlePartAmounts = signal<Record<number, string>>({});

  protected setSettlePartAmount(id: number, amount: string): void {
    this.settlePartAmounts.update((r) => ({ ...r, [id]: amount }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /**
   * Part-settle an OPEN claim: the amount typed is split off and the new claim settled at once; a split or
   * settle that is not allowed refuses the whole action on its row.
   */
  protected async settlePart(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    const amount = (this.settlePartAmounts()[c.id] ?? '').trim();
    if (!/^\d+(\.\d{1,2})?$/.test(amount)) {
      this.rowError.set({ id: c.id, message: 'Enter the amount to settle with at most two decimals.' });
      return;
    }
    this.acting.set(c.id);
    try {
      const url = `/api/sheets/${encodeURIComponent(sheet)}/claims/${c.id}/settle-part`;
      const [original, created] = await firstValueFrom(this.http.post<[Claim, Claim]>(url, { by, amount }));
      this.settlePartAmounts.update((r) => ({ ...r, [c.id]: '' }));
      this.saved.emit(original);
      this.saved.emit(created);
    } catch (err) {
      this.rowError.set({
        id: c.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The claim could not be part-settled.',
      });
    } finally {
      this.acting.set(null);
    }
  }

  /** The line typed for each claim, by claim id. */
  protected readonly lineDrafts = signal<Record<number, { label: string; qty: string; unit: string }>>({});

  protected lineDraft(id: number): { label: string; qty: string; unit: string } {
    return this.lineDrafts()[id] ?? { label: '', qty: '', unit: '' };
  }

  protected setLineField(id: number, field: 'label' | 'qty' | 'unit', value: string): void {
    this.lineDrafts.update((r) => ({ ...r, [id]: { ...this.lineDraft(id), [field]: value } }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** Add the line typed to a claim; a line that is not allowed is refused on its row (the server decides). */
  protected async addLine(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    const line = this.lineDraft(c.id);
    this.acting.set(c.id);
    try {
      const url = `/api/sheets/${encodeURIComponent(sheet)}/claims/${c.id}/line`;
      const saved = await firstValueFrom(
        this.http.post<Claim>(url, { by, label: line.label, qty: line.qty, unit: line.unit }),
      );
      this.lineDrafts.update((r) => ({ ...r, [c.id]: { label: '', qty: '', unit: '' } }));
      this.saved.emit(saved);
    } catch (err) {
      this.rowError.set({
        id: c.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The line could not be added.',
      });
    } finally {
      this.acting.set(null);
    }
  }

  protected readonly sharesText = sharesText;

  /** The share typed for each claim (the person chosen and the percent), by claim id. */
  protected readonly shareDrafts = signal<Record<number, { personId: string; share: string }>>({});

  protected shareDraft(id: number): { personId: string; share: string } {
    return this.shareDrafts()[id] ?? { personId: '', share: '' };
  }

  protected setShareField(id: number, field: 'personId' | 'share', value: string): void {
    this.shareDrafts.update((r) => ({ ...r, [id]: { ...this.shareDraft(id), [field]: value } }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** Share a claim with the person chosen; a share that is not allowed is refused on its row (the server decides). */
  protected async addShare(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    const draft = this.shareDraft(c.id);
    if (draft.personId === '') {
      this.rowError.set({ id: c.id, message: 'Choose a person to share with.' });
      return;
    }
    this.acting.set(c.id);
    try {
      const url = `/api/sheets/${encodeURIComponent(sheet)}/claims/${c.id}/share`;
      const saved = await firstValueFrom(
        this.http.post<Claim>(url, { by, personId: Number(draft.personId), share: draft.share }),
      );
      this.shareDrafts.update((r) => ({ ...r, [c.id]: { personId: '', share: '' } }));
      this.saved.emit(saved);
    } catch (err) {
      this.rowError.set({
        id: c.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The claim could not be shared.',
      });
    } finally {
      this.acting.set(null);
    }
  }

  /** The user typed to assign each claim's review to, by claim id. */
  protected readonly reviewUsers = signal<Record<number, string>>({});

  protected setReviewUser(id: number, text: string): void {
    this.reviewUsers.update((r) => ({ ...r, [id]: text }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** Assign a REVIEW claim's review to the user typed; one not allowed is refused on its row (the server decides). */
  protected async assignReview(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    this.acting.set(c.id);
    try {
      const url = `/api/sheets/${encodeURIComponent(sheet)}/claims/${c.id}/review-assign`;
      const saved = await firstValueFrom(
        this.http.post<Claim>(url, { by, user: this.reviewUsers()[c.id] ?? '' }),
      );
      this.reviewUsers.update((r) => ({ ...r, [c.id]: '' }));
      this.saved.emit(saved);
    } catch (err) {
      this.rowError.set({
        id: c.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The review could not be assigned.',
      });
    } finally {
      this.acting.set(null);
    }
  }

  /** The comment typed for each claim, by claim id. */
  protected readonly commentTexts = signal<Record<number, string>>({});

  protected setCommentText(id: number, text: string): void {
    this.commentTexts.update((r) => ({ ...r, [id]: text }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** Add the comment typed to a claim; an empty comment, or one not allowed, is refused on its row. */
  protected async addComment(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    const text = (this.commentTexts()[c.id] ?? '').trim();
    if (text === '') {
      this.rowError.set({ id: c.id, message: 'Enter a comment.' });
      return;
    }
    this.acting.set(c.id);
    try {
      const url = `/api/sheets/${encodeURIComponent(sheet)}/claims/${c.id}/comment`;
      const saved = await firstValueFrom(this.http.post<Claim>(url, { by, text }));
      this.commentTexts.update((r) => ({ ...r, [c.id]: '' }));
      this.saved.emit(saved);
    } catch (err) {
      this.rowError.set({
        id: c.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The comment could not be added.',
      });
    } finally {
      this.acting.set(null);
    }
  }

  /** Raise a claim's proofs count by one; a proof that is not allowed is refused on its row. */
  protected async addProof(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    this.acting.set(c.id);
    try {
      const url = `/api/sheets/${encodeURIComponent(sheet)}/claims/${c.id}/proof`;
      const kind = this.proofKind()[c.id] ?? '';
      const saved = await firstValueFrom(this.http.post<Claim>(url, { by, kind }));
      this.proofKind.update((m) => {
        const { [c.id]: _, ...rest } = m;
        return rest;
      });
      this.saved.emit(saved);
    } catch (err) {
      this.rowError.set({
        id: c.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The proof could not be added.',
      });
    } finally {
      this.acting.set(null);
    }
  }

  protected setProofKind(id: number, kind: string): void {
    this.proofKind.update((m) => ({ ...m, [id]: kind }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  protected setReassignTo(id: number, personId: string): void {
    this.reassignTo.update((r) => ({ ...r, [id]: personId }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** Move a claim to the chosen person; a move that is not allowed is refused on its row. */
  protected async reassign(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    const to = this.reassignTo()[c.id] ?? '';
    if (to === '') {
      this.rowError.set({ id: c.id, message: 'Choose the person to move the claim to.' });
      return;
    }
    this.acting.set(c.id);
    try {
      const url = `/api/sheets/${encodeURIComponent(sheet)}/claims/${c.id}/reassign`;
      const moved = await firstValueFrom(this.http.post<Claim>(url, { by, personId: Number(to) }));
      this.reassignTo.update((r) => ({ ...r, [c.id]: '' }));
      this.reassigned.emit(moved);
    } catch (err) {
      this.rowError.set({
        id: c.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The claim could not be moved.',
      });
    } finally {
      this.acting.set(null);
    }
  }

  protected checkedValue(e: Event): boolean {
    return (e.target as HTMLInputElement).checked;
  }

  protected periodName(c: Claim): string {
    return periodOf(this.periods(), this.dueByOf(c))?.name ?? '';
  }

  protected due(c: Claim): string {
    const grade = gradeAt(this.grades(), c.date);
    return dueText(claimDueCents(c, rateAt(this.rates(), grade ?? '', c.date, c.id), this.session.floorOn(), this.session.late(), this.claims(), grade));
  }

  protected dueByOf(c: Claim): string {
    return dueBy(c, this.session.terms());
  }

  protected reviewLate(c: Claim): boolean {
    return isReviewLate(c, this.session.reviewSla(), this.session.today());
  }

  protected pendingLate(c: Claim): boolean {
    return isPendingLate(c, this.session.pendingSla(), this.session.today());
  }

  protected overdue(c: Claim): boolean {
    return isOverdue(c, this.session.terms(), this.session.today(), graceOf(c, this.session.late(), gradeAt(this.grades(), c.date)));
  }

  /** Open a claim's editor: the server locks the claim for this user, or refuses (a viewer, a claim that
   *  cannot be edited, or one another user is editing) on its row. */
  protected async edit(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    // What the screen already knows is refused at once; the server decides the rest.
    const refused = this.editRefusal(c, by);
    if (refused !== null) {
      this.rowError.set({ id: c.id, message: refused });
      return;
    }
    this.acting.set(c.id);
    // The editor fills at once, so what is typed while the lock is taken is not overwritten by it.
    this.openEditor(c);
    let release = (): void => undefined;
    this.lockPending = new Promise<void>((resolve) => (release = resolve));
    try {
      const url = `/api/sheets/${encodeURIComponent(sheet)}/claims/${c.id}/lock`;
      const locked = await firstValueFrom(this.http.post<Claim>(url, { by }));
      this.saved.emit(locked);
    } catch (err) {
      if (this.editingId() === c.id) this.reset();
      this.rowError.set({
        id: c.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The claim could not be edited.',
      });
    } finally {
      this.acting.set(null);
      this.lockPending = null;
      release();
    }
  }

  /** Settles once the claim lock being taken for the open editor is answered (null: none pending). */
  private lockPending: Promise<void> | null = null;

  /** The amount typed in each claim's row, by claim id. */
  protected readonly inlineAmounts = signal<Record<number, string>>({});

  protected setInlineAmount(id: number, amount: string): void {
    this.inlineAmounts.update((r) => ({ ...r, [id]: amount }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** Change a DRAFT claim's amount in its row, keeping its date, note and corrected claim: the claim
   *  form's rules apply (the server decides them); a refusal shows on its row. */
  protected async saveInline(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    const amount = (this.inlineAmounts()[c.id] ?? '').trim();
    if (!/^-?\d+(\.\d{1,2})?$/.test(amount)) {
      this.rowError.set({ id: c.id, message: 'Enter an amount with at most two decimals.' });
      return;
    }
    this.acting.set(c.id);
    try {
      const url = `/api/sheets/${encodeURIComponent(sheet)}/claims/${c.id}`;
      const body = { by, personId: c.personId, amount, date: c.date, note: c.note, corrects: c.corrects ?? '', ref: c.ref ?? '', tags: (c.tags ?? []).join(',') };
      const saved = await firstValueFrom(this.http.put<Claim>(url, body));
      this.inlineAmounts.update((r) => ({ ...r, [c.id]: '' }));
      // The save releases this user's lock, so an editor open on this claim closes.
      if (this.editingId() === c.id) this.reset();
      this.saved.emit(saved);
    } catch (err) {
      this.rowError.set({
        id: c.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The claim could not be saved.',
      });
    } finally {
      this.acting.set(null);
    }
  }

  /** Why the edit button of a claim is refused, as far as the screen can tell; null when it may go ahead. */
  private editRefusal(c: Claim, by: string): string | null {
    // Only a draft can be edited; to change an open claim, void it and add a new one.
    if (c.status !== 'DRAFT') return `A ${c.status} claim cannot be edited; void it and add a new one.`;
    const due = this.dueByOf(c);
    const closed = this.periods().find((p) => p.closed && p.from <= due && due <= p.to);
    if (closed !== undefined) return `Period ${closed.name} is closed: claims due by ${due} cannot be changed.`;
    if (c.lockedBy != null && c.lockedBy !== by) return `The claim is being edited by ${c.lockedBy}.`;
    return null;
  }

  /** Close the editor and release the claim's lock. */
  protected async cancel(): Promise<void> {
    const id = this.editingId();
    const sheet = this.session.sheet();
    const by = this.session.user();
    this.reset();
    if (id === null || sheet === null || by === null) return;
    try {
      const url = `/api/sheets/${encodeURIComponent(sheet)}/claims/${id}/unlock`;
      const c = await firstValueFrom(this.http.post<Claim>(url, { by }));
      if (this.session.sheet() === sheet) this.saved.emit(c);
    } catch {
      // the lock is gone already (a new today, or the claim was removed)
    }
  }

  private openEditor(c: Claim): void {
    this.error.set(null);
    this.lockedToday = this.session.changeToday();
    this.editingId.set(c.id);
    this.amount.set(c.amount);
    this.date.set(c.date);
    this.note.set(c.note);
    this.corrects.set(c.corrects ?? '');
    this.ref.set(c.ref ?? '');
    this.tags.set((c.tags ?? []).join(', '));
  }

  protected reset(): void {
    this.editingId.set(null);
    this.amount.set('');
    this.date.set('');
    this.note.set('');
    this.corrects.set('');
    this.ref.set('');
    this.tags.set('');
    this.error.set(null);
  }

  /** Open, settle, void, approve, reject, delete or restore a claim; a change its status does not allow is refused on its row. */
  protected async act(c: Claim, action: StatusAction): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    this.acting.set(c.id);
    try {
      const url = `/api/sheets/${encodeURIComponent(sheet)}/claims/${c.id}/status`;
      const body =
        action === 'reject'
          ? { by, action, reason: (this.rejectReasons()[c.id] ?? '').trim() }
          : action === 'void'
            ? { by, action, reason: this.chosenVoidReasons()[c.id] ?? '' }
            : action === 'settle' && (this.settleDates()[c.id] ?? '').trim() !== ''
              ? { by, action, on: (this.settleDates()[c.id] ?? '').trim() }
              : { by, action };
      const saved = await firstValueFrom(this.http.post<Claim>(url, body));
      if (action === 'reject') this.rejectReasons.update((r) => ({ ...r, [c.id]: '' }));
      if (action === 'settle') this.settleDates.update((r) => ({ ...r, [c.id]: '' }));
      if (action === 'void') this.chosenVoidReasons.update((r) => ({ ...r, [c.id]: '' }));
      this.saved.emit(saved);
    } catch (err) {
      this.rowError.set({
        id: c.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The claim status could not be changed.',
      });
    } finally {
      this.acting.set(null);
    }
  }

  /** Add a DRAFT claim from the chosen template: its amount and note as they are now, with no date. */
  protected async addFromTemplate(): Promise<void> {
    if (this.busy()) return;
    this.error.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.error.set('Load a sheet first.');
      return;
    }
    const name = this.templateName();
    if (name === '') {
      this.error.set('Choose a template.');
      return;
    }
    this.busy.set(true);
    try {
      const url = `/api/sheets/${encodeURIComponent(sheet)}/claims/from-template`;
      const c = await firstValueFrom(this.http.post<Claim>(url, { by, personId: this.personId(), name }));
      this.saved.emit(c);
    } catch (err) {
      this.error.set(
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
          ? err.error
          : 'The claim could not be added.',
      );
    } finally {
      this.busy.set(false);
    }
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    // A second submit while the first is unanswered is dropped, so it never stores a second record.
    if (this.busy()) return;
    this.error.set(null);
    // Saving the form is the next action: an earlier refusal on a claim's row no longer stands.
    this.rowError.set(null);
    // A save typed while the editor's lock is still being taken waits for it: a refused lock closes the
    // editor and shows its refusal on the claim's row, and then there is nothing to save.
    const editing = this.editingId();
    if (editing !== null && this.lockPending !== null) {
      this.busy.set(true);
      try {
        await this.lockPending;
      } finally {
        this.busy.set(false);
      }
      if (this.editingId() !== editing) return;
    }
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.error.set('Load a sheet first.');
      return;
    }
    const amount = this.amount().trim();
    if (!/^-?\d+(\.\d{1,2})?$/.test(amount)) {
      this.error.set('Enter an amount with at most two decimals.');
      return;
    }
    const body = {
      by,
      personId: this.personId(),
      amount,
      date: this.date().trim(),
      note: this.note().trim(),
      corrects: this.corrects().trim(),
      ref: this.ref().trim(),
      tags: this.tags(),
    };
    const id = this.editingId();
    const url = `/api/sheets/${encodeURIComponent(sheet)}/claims`;
    this.busy.set(true);
    try {
      const c =
        id === null
          ? await firstValueFrom(this.http.post<Claim>(url, body))
          : await firstValueFrom(this.http.put<Claim>(`${url}/${id}`, body));
      this.reset();
      this.saved.emit(c);
    } catch (err) {
      this.error.set(
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
          ? err.error
          : 'The claim could not be saved.',
      );
    } finally {
      this.busy.set(false);
    }
  }
}
