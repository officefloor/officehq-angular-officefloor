import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Rate, dueCents, rateOn } from './rates.service';

export interface Claim {
  id: string;
  personId: string;
  /** Two decimals, e.g. "10.50". */
  amount: string;
  /** yyyy-mm-dd */
  date: string;
  note: string;
  status: ClaimStatus;
  /** The number the claim got when opened (kept when voided, never reused); '' for a claim never opened. */
  number: string;
  /** The due fixed when settled (two decimals); '' when not settled or no rate applied then. */
  settledDue: string;
  /** The user who opened the claim; '' when it was never opened. */
  openedBy: string;
  /** Whether the person's last statement bound the claim to `statedDue`. */
  stated: boolean;
  /** The figure a statement bound the claim to (two decimals); '' when not bound, or bound at n/a. */
  statedDue: string;
  /** The number of the SETTLED claim this correction (a negative amount) corrects; '' when not a correction. */
  corrects: string;
  /** The date that decides how the claim's figures round (yyyy-mm-dd): the corrected claim's date for a correction, else its own. */
  roundDate: string;
  /** The due-by (yyyy-mm-dd), fixed when the claim was created: the terms-th business day after its date (skipping weekends and the sheet's holidays), by the terms in force on the day it was created (the person's own, else their grade's, else the sheet's then). */
  dueBy: string;
  /** Its status log, oldest first: one "<STATUS> by <user> on <date> due=<due>" line per status it has had. */
  log: string[];
  /** The date (yyyy-mm-dd) the claim was last deferred until; '' when never deferred. */
  deferredUntil: string;
  /** How many proofs the claim carries. */
  proofs: number;
  /** How many of its proofs are receipts. */
  proofsReceipt: number;
  /** How many of its proofs are photos. */
  proofsPhoto: number;
  /** The number of the claim this claim was split from; '' when it was not split off another. */
  splitFrom: string;
  /** The user whose open editor locks the claim for everyone else; '' when no one is editing it. */
  lockedBy: string;
  /** Added while the period its due-by falls in was soft-closed. */
  lateEntry?: boolean;
  /** The last sheet-today (yyyy-mm-dd) a reminder was written for the claim; '' when never reminded. */
  remindedOn?: string;
  /** A steward waived the claim's late charge: it bears none from then on. */
  waived?: boolean;
  /** The claim is held (it still counts in every total). */
  held?: boolean;
  /** The claim's external reference (trimmed); '' when it has none. */
  ref?: string;
  /** The claim's tags, sorted, comma and space separated ("a, b"); '' when it has none. */
  tags?: string;
  /** The reason the claim was voided with, from the sheet's void reasons; '' when none. */
  voidReason?: string;
  /** Its comments, oldest first: one "<user> on <date>: <text>" line each. */
  comments?: string[];
  /** The number of the bulk settle batch that settled the claim; '' when none (or settled one at a time). */
  batch?: string;
  /** Its lines, in the order added: one "<label> <qty> x <unit>" each; with lines the amount is their total. */
  lines?: string[];
  /** The sheet-today (yyyy-mm-dd) the claim last went to REVIEW; '' when never. */
  reviewOn?: string;
  /** The sheet-today (yyyy-mm-dd) the claim last went to PENDING; '' when never. */
  pendingOn?: string;
  /** The shares other people hold of the claim's due, in the order added: the holder and the percent (two decimals). */
  shares?: ClaimShare[];
  /** The user a steward assigned the claim to review; '' when none. */
  reviewAssigned?: string;
}

/** A person's share of a claim's due: a percent with two decimals, more than 0.00. */
export interface ClaimShare {
  personId: string;
  share: string;
}

/**
 * A holder's part of a claim's due, in whole cents: the due times the share divided by 100, rounded half to even.
 */
export function sharePartCents(dueCents: number, share: string): number {
  const n = BigInt(dueCents) * BigInt(toCents(share)); // in 1/10000 of a cent
  const d = 10_000n;
  const neg = n < 0n;
  const a = neg ? -n : n;
  let q = a / d;
  const r = a % d;
  if (r * 2n > d || (r * 2n === d && q % 2n === 1n)) q += 1n;
  return Number(neg ? -q : q);
}

/**
 * A holder's live part of a shared claim, in whole cents: the claim's amount times the share divided by 100, times
 * `rate` (the rate of the holder's own grade in force on the claim's date) divided by 100, rounded like the claim
 * (half up when `halfUp`, else half to even); 0 when the holder's grade has no rate.
 */
export function holderPartCents(amountCents: number, share: string, rate: string | null, halfUp: boolean): number {
  if (rate === null) return 0;
  const [whole, frac = ''] = rate.trim().split('.');
  const hundredths = BigInt(whole || '0') * 100n + BigInt((frac + '00').slice(0, 2));
  const product = BigInt(Math.abs(amountCents)) * BigInt(toCents(share)) * hundredths; // in 1/10^8 of a cent
  const d = 100_000_000n;
  let q = product / d;
  const r = product % d;
  if (r * 2n > d || (r * 2n === d && (halfUp || q % 2n === 1n))) q += 1n;
  const n = Number(q);
  return amountCents < 0 ? -n : n;
}

/** Whether the claim is review-late: REVIEW, the sheet has a review SLA, and its review day plus the SLA days is before the sheet's today. */
export function isReviewLate(c: Claim, today: string, sla: string): boolean {
  if (c.status !== 'REVIEW' || !today || !c.reviewOn || !/^\d+$/.test(sla)) return false;
  const due = new Date(Date.parse(c.reviewOn) + Number(sla) * 86_400_000).toISOString().slice(0, 10);
  return due < today;
}

/** Whether the claim is pending-late: PENDING, the sheet has a pending SLA, and its pending day plus the SLA days is before the sheet's today. */
export function isPendingLate(c: Claim, today: string, sla: string): boolean {
  if (c.status !== 'PENDING' || !today || !c.pendingOn || !/^\d+$/.test(sla)) return false;
  const due = new Date(Date.parse(c.pendingOn) + Number(sla) * 86_400_000).toISOString().slice(0, 10);
  return due < today;
}

/** A claim's tags as a list, sorted; empty when it has none. */
export function tagsOf(c: Claim): string[] {
  return (c.tags ?? '').split(',').map((t) => t.trim()).filter((t) => t);
}

/** A claim's tags as the claim form takes them back: comma separated. */
export function tagsText(c: Claim): string {
  return tagsOf(c).join(',');
}

/**
 * Whether the claim is deferred now: OPEN (or SETTLED while a statement bound it), not bound by a statement, and the sheet's
 * today has not reached its deferred-until date. A deferral of a bound claim takes effect only once the binding ends.
 */
export function isDeferred(c: Claim, today: string): boolean {
  return (c.status === 'OPEN' || c.status === 'SETTLED') && !c.stated && !!c.deferredUntil && !!today && today < c.deferredUntil;
}

/**
 * DRAFT when added; DRAFT -> OPEN -> SETTLED, and DRAFT, OPEN or PENDING -> VOID; a steward may void a SETTLED claim within 7 days of settling it. A clerk settling
 * above the clerk limit sends an OPEN claim to PENDING; a steward approves it (SETTLED) or rejects it (OPEN).
 * A DRAFT claim may be deleted (DELETED, counted nowhere) and restored to DRAFT on the sheet-today it was deleted.
 * Opening a claim whose due is above the review threshold in force on its date sends it to REVIEW (counted nowhere, unnumbered);
 * a steward's review opens it (numbered then). A REVIEW claim may be voided.
 */
export type ClaimStatus = 'DRAFT' | 'OPEN' | 'PENDING' | 'SETTLED' | 'VOID' | 'DELETED' | 'REVIEW';
export type ClaimAction = 'open' | 'settle' | 'void' | 'approve' | 'reject' | 'delete' | 'restore' | 'review';

/** Whether the claim is open: OPEN, or PENDING a steward's approval. */
export function isOpen(c: Claim): boolean {
  return c.status === 'OPEN' || c.status === 'PENDING';
}

/** Only OPEN, PENDING and SETTLED claims count toward claimed, due-total and every total; claimed also leaves out corrections. */
export function counts(c: Claim): boolean {
  return isOpen(c) || c.status === 'SETTLED';
}

/**
 * Whether the claim counts in live totals: it counts, is not deferred as of the sheet's `today`, and is not an open (OPEN or PENDING) claim,
 * unbound by a statement, its person has left out (`heldOn`: retired). A hold leaves no claim out of a total.
 */
export function countsLive(c: Claim, heldOn: (date: string) => boolean, today: string): boolean {
  return counts(c) && !isDeferred(c, today) && !(isOpen(c) && !isBound(c) && heldOn(c.date));
}

/**
 * Whether the claim counts toward claimed: it counts, is not deferred as of `today`, and is not an open (OPEN or PENDING) claim,
 * unbound by a statement, its person has left out (`retired`). A hold (the person's or the claim's) does not take it
 * out of claimed: only its due leaves the totals while held.
 */
export function countsClaimed(c: Claim, retired: boolean, today: string): boolean {
  return counts(c) && !isDeferred(c, today) && !(isOpen(c) && !isBound(c) && retired);
}

/**
 * The status the claim had at the end of `end` (yyyy-mm-dd), as its status log records it: the last
 * line dated on or before it; null when the claim was added after it.
 */
export function statusAsOf(c: Claim, end: string): ClaimStatus | null {
  let status: ClaimStatus | null = null;
  for (const line of c.log ?? []) {
    const m = /^(\S+) by .* on (\d{4}-\d{2}-\d{2}) due=/.exec(line);
    if (m && m[2] <= end) status = m[1] as ClaimStatus;
  }
  return status;
}

/**
 * Whether the claim counts in a period ending `end`: by the status it had then (OPEN, PENDING or
 * SETTLED), and not deferred now nor (open now, unbound) dated within one of its person's holds.
 */
export function countsAsOf(c: Claim, end: string, heldOn: (date: string) => boolean, today: string): boolean {
  // A settled claim since voided: its frozen figure leaves every total, of every period too.
  if (c.status === 'VOID' && !!c.settledDue) return false;
  const status = statusAsOf(c, end);
  if (status === null) return false;
  const open = status === 'OPEN' || status === 'PENDING';
  if (!open && status !== 'SETTLED') return false;
  if (isDeferred(c, today)) return false;
  // A retired person's claim still open (OPEN or PENDING) now, unbound, is left out; a hold leaves nothing out.
  return !(isOpen(c) && !isBound(c) && heldOn(c.date));
}

/** Whether the claim keeps the figure fixed when it was settled: SETTLED, or a settled claim since voided. */
export function keepsSettledDue(c: Claim): boolean {
  return c.status === 'SETTLED' || (c.status === 'VOID' && !!c.settledDue);
}

/** Whether a statement binds the claim's figure now: it was bound (a PENDING claim too, like any claim that counts). */
export function isBound(c: Claim): boolean {
  return c.stated;
}

export interface ClaimFields {
  amount: string;
  /** Blank takes the sheet's today. */
  date: string;
  note: string;
  /** The number of the settled claim a negative amount corrects; ignored for any other amount. */
  corrects: string;
  /** The external reference (trimmed by the store); blank for none. Unique on the sheet, without regard to case. */
  ref: string;
  /** The tags, comma separated (each trimmed and lower-cased, repeats dropped, by the store); blank for none. */
  tags: string;
}

/** An amount with at most two decimals; a negative one is a correction. */
export const AMOUNT_PATTERN = /^-?(\d{1,12}(\.\d{0,2})?|\.\d{1,2})$/;

/** Whether the claim is a correction: no floor and no late charge on its due. */
export function isCorrection(c: Claim): boolean {
  return !!c.corrects;
}

/** An amount ("12.3") in whole cents, so sums are exact. */
export function toCents(amount: string): number {
  const t = amount.trim();
  const negative = t.startsWith('-');
  const [whole, frac = ''] = (negative ? t.slice(1) : t).split('.');
  const cents = Number(whole || '0') * 100 + Number((frac + '00').slice(0, 2));
  return negative ? -cents : cents;
}

/** Whole cents shown with two decimals. */
export function formatCents(cents: number): string {
  const abs = Math.abs(cents);
  const whole = Math.floor(abs / 100);
  const frac = String(abs % 100).padStart(2, '0');
  return `${cents < 0 ? '-' : ''}${whole}.${frac}`;
}

/** What makes the late charge: the sheet's today (yyyy-mm-dd) and the late percent by date (each claim keeps its own due-by). */
export interface Late {
  today: string;
  /** The late percent in force on a date (each 30-day boundary is charged the one in force on it), two decimals, e.g. "10.00". */
  pct: (date: string) => string;
  /** The policy date in force (yyyy-mm-dd): a claim dated before it rounds half up, on or after it half to even. */
  policy: string;
  /** The rounding mode in force on a claim's date ('half-up', 'half-even'; '' or absent: none, the policy date decides). */
  mode?: (date: string) => string;
  /** The grace days of a claim: those of its person's grade in force on its date, in force on that date (0: none). */
  grace?: (c: Claim) => number;
}

/** A date (yyyy-mm-dd) plus whole days. */
export function plusDays(date: string, days: number): string {
  return days ? new Date(Date.parse(date) + days * 86_400_000).toISOString().slice(0, 10) : date;
}

/** The date a claim's overdue counting starts from: its due-by plus its grace days (the due-by shown is unchanged). */
export function graceDueBy(c: Claim, grace = 0): string {
  return c.dueBy ? plusDays(c.dueBy, grace) : c.dueBy;
}

/** Whether the claim's figures round half up: the rounding mode in force on its date when one is; else the date deciding it is before the policy date (else half to even). */
export function roundsHalfUp(c: Claim, late: Late): boolean {
  const mode = c.date ? late.mode?.(c.date) : '';
  if (mode === 'half-up') return true;
  if (mode === 'half-even') return false;
  const date = c.roundDate || c.date;
  return !!late.policy && !!date && date < late.policy;
}

/**
 * A claim's due in whole cents: the figure fixed when it was settled (any late charge frozen in),
 * else the due the person's last statement bound it to (late charge and floor included, as shown then),
 * otherwise its floored figure — the greater of the sheet's floor in force on the claim's date (`floorCents`)
 * and its figure at the rate of the person's grade (`rates`) in force on the claim's date — plus the late
 * charge worked out on that floored figure as of the sheet's today; null (n/a)
 * when it has no figure. A correction has no floor and no late charge.
 */
export function claimDueCents(c: Claim, rates: readonly Rate[], floorCents: (date: string) => number, late: Late): number | null {
  if (keepsSettledDue(c) && c.settledDue) return toCents(c.settledDue);
  if (isBound(c)) return c.statedDue ? toCents(c.statedDue) : null;
  const rate = rateOn(rates, c.date, c.id);
  const figure = rate === null ? null : dueCents(toCents(c.amount), rate, roundsHalfUp(c, late));
  if (figure === null) return null;
  const floored = isCorrection(c) ? figure : Math.max(figure, floorCents(c.date));
  return floored + lateCents(c, floored, late);
}

/**
 * The late charge in whole cents on an overdue claim's figure, compounding: for each full 30 days it is
 * overdue, the late percent in force on that boundary date (its due-by plus 30, 60, 90 ... days) of the
 * figure plus the charges of the boundaries before it, each rounded as the claim's date and the policy date say, added up; 0 when it is not overdue.
 */
export function lateCents(c: Claim, figureCents: number, late: Late): number {
  const grace = late.grace?.(c) ?? 0;
  if (c.waived || isCorrection(c) || !isOverdue(c, late.today, grace)) return 0;
  const dueBy = Date.parse(graceDueBy(c, grace));
  const days = Math.round((Date.parse(late.today) - dueBy) / 86_400_000);
  const periods = Math.floor(days / 30);
  const halfUp = roundsHalfUp(c, late);
  let total = 0;
  for (let k = 1; k <= periods; k++) {
    const boundary = new Date(dueBy + 30 * k * 86_400_000).toISOString().slice(0, 10);
    const pct = late.pct(boundary);
    if (pct && Number(pct) !== 0) total += dueCents(figureCents + total, pct, halfUp);
  }
  return total;
}

/** Whether the claim is overdue: open (OPEN or PENDING), not deferred, and its due-by (fixed when created) plus its grace days is before the sheet's today. */
export function isOverdue(c: Claim, today: string, grace = 0): boolean {
  return isOpen(c) && !isDeferred(c, today) && !!today && !!c.dueBy && graceDueBy(c, grace) < today;
}

/** Whether the claim keeps a figure that does not follow the rates: fixed when settled, or bound by a statement. */
export function hasFrozenDue(c: Claim): boolean {
  return (keepsSettledDue(c) && !!c.settledDue) || (isBound(c) && !!c.statedDue);
}

/** The claims on a sheet, read from and written to the store. */
@Injectable({ providedIn: 'root' })
export class ClaimsService {
  private readonly http = inject(HttpClient);

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}`;
  }

  /** Every tag ever used on a claim of the sheet, sorted. */
  tagsUsed(sheetId: string): Promise<string[]> {
    return firstValueFrom(this.http.get<string[]>(`${this.base(sheetId)}/tags`));
  }

  /** The audit lines about the claim, newest first, as the audit file holds them. */
  timeline(sheetId: string, claimId: string): Promise<string[]> {
    return firstValueFrom(
      this.http.get<string[]>(`${this.base(sheetId)}/claims/${encodeURIComponent(claimId)}/timeline`),
    );
  }

  /** Every claim on the sheet, newest first. */
  list(sheetId: string): Promise<Claim[]> {
    return firstValueFrom(this.http.get<Claim[]>(`${this.base(sheetId)}/claims`));
  }

  add(sheetId: string, personId: string, user: string, f: ClaimFields): Promise<Claim> {
    return firstValueFrom(
      this.http.post<Claim>(`${this.base(sheetId)}/people/${encodeURIComponent(personId)}/claims`, { user, ...f }),
    );
  }

  update(sheetId: string, claimId: string, user: string, f: ClaimFields): Promise<Claim> {
    return firstValueFrom(
      this.http.put<Claim>(`${this.base(sheetId)}/claims/${encodeURIComponent(claimId)}`, { user, ...f }),
    );
  }

  /** Open, settle (as of a date, when given), void, approve or reject (with a reason) a claim; refused by the store when its status does not allow it. */
  changeStatus(sheetId: string, claimId: string, user: string, action: ClaimAction, reason?: string, on?: string): Promise<Claim> {
    return firstValueFrom(
      this.http.put<Claim>(`${this.base(sheetId)}/claims/${encodeURIComponent(claimId)}/status`, { user, action, reason, on }),
    );
  }

  /** Defer an OPEN claim until a date after the sheet's today; the store refuses anything else. */
  defer(sheetId: string, claimId: string, user: string, until: string): Promise<Claim> {
    return firstValueFrom(
      this.http.put<Claim>(`${this.base(sheetId)}/claims/${encodeURIComponent(claimId)}/defer`, { user, until }),
    );
  }

  /**
   * Re-date an OPEN or PENDING claim (stewards only); the store refuses a date after the person's retirement,
   * a claim in a closed period or a new date inside one.
   */
  redate(sheetId: string, claimId: string, user: string, date: string): Promise<Claim> {
    return firstValueFrom(
      this.http.put<Claim>(`${this.base(sheetId)}/claims/${encodeURIComponent(claimId)}/date`, { user, date }),
    );
  }

  /** Set a DRAFT, OPEN or PENDING claim's due-by directly (stewards only); it then stays as set. */
  setDueBy(sheetId: string, claimId: string, user: string, dueBy: string): Promise<Claim> {
    return firstValueFrom(
      this.http.put<Claim>(`${this.base(sheetId)}/claims/${encodeURIComponent(claimId)}/due-by`, { user, dueBy }),
    );
  }

  /** Open a claim's editor: lock it for other users; refused for a claim that cannot be edited or another user holds. */
  lock(sheetId: string, claimId: string, user: string): Promise<Claim> {
    return firstValueFrom(
      this.http.post<Claim>(`${this.base(sheetId)}/claims/${encodeURIComponent(claimId)}/lock`, { user }),
    );
  }

  /** Close a claim's editor without saving, releasing the user's lock on it. */
  unlock(sheetId: string, claimId: string, user: string): Promise<Claim> {
    return firstValueFrom(
      this.http.post<Claim>(`${this.base(sheetId)}/claims/${encodeURIComponent(claimId)}/unlock`, { user }),
    );
  }

  /** Remind an OPEN or PENDING claim; the store refuses any other status or a second reminder on the same sheet-today. */
  remind(sheetId: string, claimId: string, user: string): Promise<Claim> {
    return firstValueFrom(
      this.http.post<Claim>(`${this.base(sheetId)}/claims/${encodeURIComponent(claimId)}/remind`, { user }),
    );
  }

  /** Waive an OPEN or PENDING claim's late charge; the store refuses anyone but a steward, any other status or a second waiver. */
  waive(sheetId: string, claimId: string, user: string): Promise<Claim> {
    return firstValueFrom(
      this.http.post<Claim>(`${this.base(sheetId)}/claims/${encodeURIComponent(claimId)}/waive`, { user }),
    );
  }

  /**
   * Share a claim with another person on the sheet; the store refuses the claim's own person, a person already holding
   * a share, shares totalling more than 100.00, a share of 0.00 or less, or a SETTLED, VOID or DELETED claim.
   */
  share(sheetId: string, claimId: string, user: string, personId: string, share: string): Promise<Claim> {
    return firstValueFrom(
      this.http.post<Claim>(`${this.base(sheetId)}/claims/${encodeURIComponent(claimId)}/shares`, { user, personId, share }),
    );
  }

  /** A steward assigns a REVIEW claim to a user; the store refuses a blank user, any other status or anyone but a steward. */
  assignReview(sheetId: string, claimId: string, user: string, assignee: string): Promise<Claim> {
    return firstValueFrom(
      this.http.post<Claim>(`${this.base(sheetId)}/claims/${encodeURIComponent(claimId)}/review-assign`, { user, assignee }),
    );
  }

  /** Hold an OPEN or PENDING claim, or release it when held; the store refuses any other status. */
  hold(sheetId: string, claimId: string, user: string): Promise<Claim> {
    return firstValueFrom(
      this.http.post<Claim>(`${this.base(sheetId)}/claims/${encodeURIComponent(claimId)}/hold`, { user }),
    );
  }

  /** Comment a claim; the store refuses an empty comment, a viewer, an archived sheet or the as-of view. */
  addComment(sheetId: string, claimId: string, user: string, text: string): Promise<Claim> {
    return firstValueFrom(
      this.http.post<Claim>(`${this.base(sheetId)}/claims/${encodeURIComponent(claimId)}/comments`, { user, text }),
    );
  }

  /** Add a line to a DRAFT claim; the store refuses a bad line, a claim that is not a DRAFT, one in a closed period or locked by another user. */
  addLine(sheetId: string, claimId: string, user: string, line: { label: string; qty: string; unit: string }): Promise<Claim> {
    return firstValueFrom(
      this.http.post<Claim>(`${this.base(sheetId)}/claims/${encodeURIComponent(claimId)}/lines`, { user, ...line }),
    );
  }

  /** Raise the claim's proofs count by one; the store refuses a SETTLED or VOID claim, or one in a closed period. */
  addProof(sheetId: string, claimId: string, user: string, kind?: string): Promise<Claim> {
    return firstValueFrom(
      this.http.post<Claim>(`${this.base(sheetId)}/claims/${encodeURIComponent(claimId)}/proofs`, { user, kind }),
    );
  }

  /** Re-settle a SETTLED claim (a steward only) at the figure it would have today as an open, unbound claim. */
  resettle(sheetId: string, claimId: string, user: string): Promise<Claim> {
    return firstValueFrom(
      this.http.post<Claim>(`${this.base(sheetId)}/claims/${encodeURIComponent(claimId)}/resettle`, { user }),
    );
  }

  /**
   * Split an amount off an OPEN claim: the original (keeping the rest) and the new OPEN claim. The store refuses
   * any other status, a deferred claim, a closed period, an amount not between 0.00 and the claim's, or a role that may not open.
   */
  split(sheetId: string, claimId: string, user: string, amount: string): Promise<{ original: Claim; created: Claim }> {
    return firstValueFrom(
      this.http.post<{ original: Claim; created: Claim }>(
        `${this.base(sheetId)}/claims/${encodeURIComponent(claimId)}/split`,
        { user, amount },
      ),
    );
  }

  /**
   * Part-settle an OPEN claim: split the amount off and settle the new claim at once (PENDING above the clerk limit).
   * The store refuses the whole action when the split or the settle would be refused.
   */
  settlePart(sheetId: string, claimId: string, user: string, amount: string): Promise<{ original: Claim; created: Claim }> {
    return firstValueFrom(
      this.http.post<{ original: Claim; created: Claim }>(
        `${this.base(sheetId)}/claims/${encodeURIComponent(claimId)}/settle-part`,
        { user, amount },
      ),
    );
  }

  /** Move a DRAFT, OPEN or PENDING claim to another person (a steward only); the store refuses anything else. */
  reassign(sheetId: string, claimId: string, user: string, personId: string): Promise<Claim> {
    return firstValueFrom(
      this.http.put<Claim>(`${this.base(sheetId)}/claims/${encodeURIComponent(claimId)}/person`, { user, personId }),
    );
  }

  /** Paste lines of name,amount,date,note: per line, in order, a claim added or its matching DRAFT updated, then opened; refused whole when any line fails. */
  paste(sheetId: string, user: string, text: string): Promise<{ added: number; claims: Claim[] }> {
    return firstValueFrom(
      this.http.post<{ added: number; claims: Claim[] }>(`${this.base(sheetId)}/paste-claims`, { user, text }),
    );
  }

  /** Open the selected claims in list order; each that cannot be opened is refused and left as it is. */
  bulkOpen(sheetId: string, user: string, claimIds: string[]): Promise<{ opened: number; refused: number }> {
    return firstValueFrom(
      this.http.post<{ opened: number; refused: number }>(`${this.base(sheetId)}/claims/bulk-open`, { user, claimIds }),
    );
  }

  /** Settle the selected claims all or nothing, in list order by the single-settle rules; a claim sent to PENDING counts as settled. */
  bulkSettle(
    sheetId: string,
    user: string,
    claimIds: string[],
  ): Promise<{ settled: number; refused: number; lastBatch: string }> {
    return firstValueFrom(
      this.http.post<{ settled: number; refused: number; lastBatch: string }>(`${this.base(sheetId)}/claims/bulk-settle`, { user, claimIds }),
    );
  }

  /** Move the selected claims to one person in list order by the single-move rules; each that cannot is refused. */
  bulkReassign(
    sheetId: string,
    user: string,
    personId: string,
    claimIds: string[],
  ): Promise<{ reassigned: number; refused: number }> {
    return firstValueFrom(
      this.http.post<{ reassigned: number; refused: number }>(`${this.base(sheetId)}/claims/bulk-reassign`, {
        user,
        personId,
        claimIds,
      }),
    );
  }

  /** Re-date the selected claims in list order by the row's re-date rules; each that cannot is refused. Blank date: the sheet's today. */
  bulkRedate(sheetId: string, user: string, date: string, claimIds: string[]): Promise<{ redated: number; refused: number }> {
    return firstValueFrom(
      this.http.post<{ redated: number; refused: number }>(`${this.base(sheetId)}/claims/bulk-redate`, {
        user,
        date,
        claimIds,
      }),
    );
  }

  bulkVoid(sheetId: string, user: string, reason: string, claimIds: string[]): Promise<{ voided: number; refused: number }> {
    return firstValueFrom(
      this.http.post<{ voided: number; refused: number }>(`${this.base(sheetId)}/claims/bulk-void`, {
        user,
        reason,
        claimIds,
      }),
    );
  }
}
