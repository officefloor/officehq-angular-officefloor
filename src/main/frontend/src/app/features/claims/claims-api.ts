import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

/** A claim as the server returns it: amount with two decimals, date as yyyy-mm-dd. */
export interface Claim {
  id: number;
  personId: number;
  amount: string;
  date: string;
  note: string;
  status: ClaimStatus;
  /** The claim's number on the sheet (1, 2, ... sheet-wide, or <period>-<n> / X-<n> under period numbering), given when it is settled or approved; null before then (a voided settled claim keeps the number it had; claims numbered on opening before this keep theirs). */
  number: string | null;
  /**
   * The due fixed when the claim was settled (two decimals); null while its due is live (not settled,
   * or settled while its grade had no rate) and follows the current rate.
   */
  due: string | null;
  /** The user who opened the claim; null for a claim never opened. That user cannot settle it. */
  openedBy: string | null;
  /** Whether the person's last statement bound this claim to a figure. */
  stated: boolean;
  /** The due the last statement bound it to as shown then, late charge included (two decimals); null when it had none. */
  statedDue: string | null;
  /** The number of the settled claim this correction (a negative amount) corrects; null for any other claim. */
  corrects: string | null;
  /** The claim's place in its person's list: higher is listed first (newest first; a moved claim goes first). */
  listed: number;
  /** The date (yyyy-mm-dd) the claim is due by: fixed when it was created, from the terms in force on the day it was created (the sheet's today then). */
  dueBy: string;
  /** The date (yyyy-mm-dd) an OPEN claim was last deferred to; null when never deferred (see `isDeferred`). */
  deferredUntil: string | null;
  /** How many proofs have been added to the claim. One is needed to settle or approve a claim due above the proof threshold. */
  proofs: number;
  /** How many of the claim's proofs are photos; the rest are receipts. */
  proofPhotos?: number;
  /** The number of the claim this one was split off; null for any other claim (the claim split from shows nothing). */
  splitFrom: string | null;
  /** Whether the claim was added while the period its date lies in was soft-closed. */
  lateEntry?: boolean;
  /** The sheet's today (yyyy-mm-dd) a reminder was last written for the claim; null when never reminded. */
  remindedOn?: string | null;
  /** The claim's external reference; null when it has none. */
  ref?: string | null;
  /** The claim's tags, sorted and comma separated (no spaces); null when it has none. */
  tags?: string | null;
  /** The claim's status log, oldest first: one line per status it has had, `<STATUS> by <user> on <date> due=<due>`. */
  log: string[];
  /** The claim's comments in the order written, each `<user> on <date>: <text>`. */
  comments?: string[];
  /** The claim's lines in the order added, each `<label> <qty> x <unit>`; with lines, its amount is their total. */
  lines?: string[];
  /** Its place in the order claims were added: a forward-only rate applies only to claims added after it was saved. */
  addedSeq?: number;
  /** Whether a steward waived the claim's late charge: from then on it bears none. */
  waived?: boolean;
  /** The user a steward assigned the claim's review to; null when none. */
  reviewAssignee?: string | null;
  /** Whether the claim itself is held: while not bound by a statement it counts in no live total, as a held person's claims. */
  held?: boolean;
  /** The number of the bulk settle (batch) that settled the claim; null when settled one at a time or never. */
  batch?: number | null;
  /** The people the claim is shared with and their share percents (two decimals), in the order added. */
  shares?: ClaimShare[];
}

/** A holder of a share of a claim: the person's id and their share percent (two decimals). */
export interface ClaimShare {
  personId: number;
  share: string;
}

/** A claim's tags, sorted (none when it has none). */
export function tagList(c: Pick<Claim, 'tags'>): string[] {
  return c.tags ? c.tags.split(',').filter((t) => t !== '').sort() : [];
}

/** Claims in list order: newest first, a claim moved to its person first. */
export function byListed(a: Claim, b: Claim): number {
  return b.listed - a.listed || b.id - a.id;
}

/** Whether a claim is a correction: a negative amount, due with no floor and no late charge. */
export function isCorrection(c: Pick<Claim, 'amount'>): boolean {
  return c.amount.trim().startsWith('-');
}

/**
 * A claim starts DRAFT, is opened (OPEN) then settled (SETTLED). A clerk settling one whose due is above
 * the clerk limit makes it PENDING instead: a steward approves it (SETTLED) or rejects it (OPEN again).
 * A DRAFT, OPEN or PENDING claim can be voided (VOID). A DRAFT can be deleted (DELETED: it counts nowhere)
 * and restored to DRAFT on the sheet's today it was deleted. Opening one whose due is above the review
 * threshold makes it REVIEW instead (unnumbered, counted in no total): a steward's review makes it OPEN.
 */
export type ClaimStatus = 'DRAFT' | 'OPEN' | 'PENDING' | 'SETTLED' | 'VOID' | 'DELETED' | 'REVIEW';

/** A change of a claim's status. */
export type ClaimAction = 'open' | 'settle' | 'void' | 'approve' | 'reject' | 'delete' | 'restore' | 'review';

/** Whether a claim is open in every total: OPEN, or PENDING a steward's approval. */
export function isOpen(c: Pick<Claim, 'status'>): boolean {
  return c.status === 'OPEN' || c.status === 'PENDING';
}

/**
 * Whether a claim is deferred on the sheet's today: OPEN and deferred to a date after it. Until then it
 * counts in no total, is not overdue, cannot be settled and is not bound by a statement. While a statement
 * binds it the deferral waits (a claim settled while bound is deferred once the binding ends).
 */
export function isDeferred(c: Pick<Claim, 'status' | 'deferredUntil' | 'stated'>, today: string | null): boolean {
  return !c.stated && (c.status === 'OPEN' || c.status === 'SETTLED')
    && c.deferredUntil != null && today !== null && c.deferredUntil > today;
}

/**
 * Whether a claim is review-late on the sheet's today: in REVIEW, and its review day (the sheet's today it
 * last went to REVIEW, as its status log records it) plus the review SLA (whole days) is before today.
 * Never late when the sheet has no review SLA.
 */
export function isReviewLate(c: Pick<Claim, 'status' | 'log'>, sla: string | null, today: string | null): boolean {
  if (c.status !== 'REVIEW' || sla == null || sla === '' || today === null) return false;
  const days = Number(sla);
  if (!Number.isInteger(days)) return false;
  let reviewDay: string | null = null;
  for (const line of c.log ?? []) {
    const m = /^REVIEW by .* on (\d{4}-\d{2}-\d{2}) due=/.exec(line);
    if (m) reviewDay = m[1];
  }
  if (reviewDay === null) return false;
  const [y, mo, d] = reviewDay.split('-').map(Number);
  const limit = new Date(Date.UTC(y, mo - 1, d + days)).toISOString().slice(0, 10);
  return limit < today;
}

/**
 * Whether a claim is pending-late on the sheet's today: PENDING, and its pending day (the sheet's today it
 * last went to PENDING, as its status log records it) plus the pending SLA (whole days) is before today.
 * Never late when the sheet has no pending SLA.
 */
export function isPendingLate(c: Pick<Claim, 'status' | 'log'>, sla: string | null, today: string | null): boolean {
  if (c.status !== 'PENDING' || sla == null || sla === '' || today === null) return false;
  const days = Number(sla);
  if (!Number.isInteger(days)) return false;
  let pendingDay: string | null = null;
  for (const line of c.log ?? []) {
    const m = /^PENDING by .* on (\d{4}-\d{2}-\d{2}) due=/.exec(line);
    if (m) pendingDay = m[1];
  }
  if (pendingDay === null) return false;
  const [y, mo, d] = pendingDay.split('-').map(Number);
  const limit = new Date(Date.UTC(y, mo - 1, d + days)).toISOString().slice(0, 10);
  return limit < today;
}

/** A hold on a person: from a date to a date (yyyy-mm-dd, both inclusive); null from: the start, null to: open-ended. */
export interface HoldSpan {
  from: string | null;
  to: string | null;
}

/** Whether a statement bound the claim to a figure (a PENDING claim included). */
export function isBound(c: Pick<Claim, 'stated' | 'status'>): boolean {
  return c.stated;
}

/**
 * Whether the claim is kept out of the live totals by the given spans (its person's retirement once reached),
 * unless bound by a statement. A hold (the person's or the claim's) no longer keeps a claim out of any total —
 * it only takes the person's cut in the pools.
 */
export function heldBy(c: Claim, holds: readonly HoldSpan[]): boolean {
  if (isBound(c)) return false;
  return holds.some((h) => (h.from === null || h.from <= c.date) && (h.to === null || c.date <= h.to));
}

/**
 * Whether a claim counts toward due and every due total (claimed: see `outOfClaimed`): only OPEN, PENDING and SETTLED ones do,
 * and an OPEN or PENDING one only while it is not held (see `heldBy`).
 */
export function counts(c: Claim, held = false, deferred = false): boolean {
  // a deferral (see `isDeferred`) keeps it out whatever its status; a hold only an OPEN or PENDING one
  return !deferred && (c.status === 'SETTLED' || (isOpen(c) && !held));
}

const LOG_LINE = /^(\S+) by .* on (\d{4}-\d{2}-\d{2}) due=\S*$/;

/**
 * The status a claim had at the end of a day (yyyy-mm-dd) as its status log records it: that of its last
 * line dated on or before it; null when it had none then (added after it). A claim with no log is taken
 * at its status now.
 */
export function statusAt(c: Pick<Claim, 'status' | 'log'>, date: string): ClaimStatus | null {
  if (!c.log?.length) return c.status;
  let status: ClaimStatus | null = null;
  for (const line of c.log) {
    const m = LOG_LINE.exec(line);
    if (m && m[2] <= date) status = m[1] as ClaimStatus;
  }
  // a voided settlement is reversed: its frozen figure leaves every total, whatever the day
  if (status !== null && c.status === 'VOID' && c.log.some((l) => l.startsWith('SETTLED '))) return 'VOID';
  return status;
}

/**
 * Whether a claim is kept out of claimed: a hold (the person's or the claim's) does not take it out —
 * only its person's retirement reached on the sheet's today does (unless bound by a statement), or a deferral.
 */
export function outOfClaimed(c: Claim, retired: boolean, today: string | null): boolean {
  return (retired && !isBound(c)) || isDeferred(c, today);
}

/** The whole cents of the claims that count toward claimed, leaving out corrections (`held`: whether the claim is held). */
export function countedCents(claims: readonly Claim[], held: (c: Claim) => boolean = () => false,
  deferred: (c: Claim) => boolean = () => false): number {
  // a correction (a claim that corrects another) is left out of claimed
  return claims.reduce((sum, c) => (counts(c, held(c), deferred(c)) && !c.corrects ? sum + toCents(c.amount) : sum), 0);
}

/** The answer to a bulk open: how many were opened and refused, and the claims opened. */
export interface BulkOpenResult {
  opened: number;
  refused: number;
  claims: Claim[];
}

/** The answer to a bulk re-date: how many were re-dated and refused, and the claims re-dated. */
export interface BulkRedateResult {
  redated: number;
  refused: number;
  claims: Claim[];
}

/** The answer to a bulk settle: how many were settled (or went to PENDING) and refused, those claims, and its batch number (null: it settled none). */
export interface BulkSettleResult {
  settled: number;
  refused: number;
  claims: Claim[];
  batch: number | null;
}

/** The answer to a bulk void: how many were voided and refused, and the claims voided. */
export interface BulkVoidResult {
  voided: number;
  refused: number;
  claims: Claim[];
}

/** The answer to a bulk reassign: how many were moved and refused, and the claims moved. */
export interface BulkReassignResult {
  reassigned: number;
  refused: number;
  claims: Claim[];
}

/** The answer to a split: the claim split (with the rest of its amount) and the new claim split off it. */
export interface SplitResult {
  claim: Claim;
  split: Claim;
}

/** A claim as entered: a blank date takes the sheet's today. */
export interface ClaimInput {
  amount: string;
  date: string;
  note: string;
  /** The number of the settled claim a correction corrects; blank for none. */
  corrects: string;
  /** The claim's external reference (surrounding spaces removed); blank for none. */
  ref?: string;
  /** The claim's tags, comma separated (each trimmed and lower-cased, repeats dropped); blank for none. */
  tags?: string;
}

/** The claims endpoints of a sheet. */
@Injectable({ providedIn: 'root' })
export class ClaimsApi {
  private readonly http = inject(HttpClient);

  private sheet(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}`;
  }

  /** Every tag ever used on a claim of the sheet, sorted. */
  tags(sheetId: string): Observable<string[]> {
    return this.http.get<string[]>(`${this.sheet(sheetId)}/tags`);
  }

  /** Every claim on the sheet, newest first. */
  list(sheetId: string): Observable<Claim[]> {
    return this.http.get<Claim[]>(`${this.sheet(sheetId)}/claims`);
  }

  add(sheetId: string, personId: number, claim: ClaimInput): Observable<Claim> {
    return this.http.post<Claim>(`${this.sheet(sheetId)}/people/${personId}/claims`, claim);
  }

  /** Add a DRAFT claim with a template's amount and note as stored now, dated like a claim added with no date. */
  addFromTemplate(sheetId: string, personId: number, template: string): Observable<Claim> {
    return this.http.post<Claim>(`${this.sheet(sheetId)}/people/${personId}/claims/from-template`, { template });
  }

  update(sheetId: string, id: number, claim: ClaimInput): Observable<Claim> {
    return this.http.put<Claim>(`${this.sheet(sheetId)}/claims/${id}`, claim);
  }

  /** Open a claim's editor: locks the claim for other users and answers with it as stored now; refused for a claim that cannot be edited or that another user is editing. */
  lock(sheetId: string, id: number): Observable<Claim> {
    return this.http.post<Claim>(`${this.sheet(sheetId)}/claims/${id}/lock`, {});
  }

  /** Cancel a claim's editor: releases the signed-in user's lock on it. */
  unlock(sheetId: string, id: number): Observable<number[]> {
    return this.http.delete<number[]>(`${this.sheet(sheetId)}/claims/${id}/lock`);
  }

  /** The ids of the claims whose editor the signed-in user holds open (locked). */
  locks(sheetId: string): Observable<number[]> {
    return this.http.get<number[]>(`${this.sheet(sheetId)}/claim-locks`);
  }

  /** Open the selected claims that can be opened (unnumbered until settled); the rest are refused. */
  bulkOpen(sheetId: string, ids: readonly number[]): Observable<BulkOpenResult> {
    return this.http.post<BulkOpenResult>(`${this.sheet(sheetId)}/claims/bulk-open`, { ids });
  }

  /** Re-date the selected claims in list order by the rules of re-dating one; the rest are refused. */
  bulkRedate(sheetId: string, ids: readonly number[], date: string): Observable<BulkRedateResult> {
    return this.http.post<BulkRedateResult>(`${this.sheet(sheetId)}/claims/bulk-redate`, { ids, date });
  }

  /** Settle the selected claims in list order by the rules of settling one; the rest are refused. */
  bulkSettle(sheetId: string, ids: readonly number[]): Observable<BulkSettleResult> {
    return this.http.post<BulkSettleResult>(`${this.sheet(sheetId)}/claims/bulk-settle`, { ids });
  }

  /** Void the selected claims in list order exactly as voiding one (with the reason, when the sheet has void reasons); the rest are refused. */
  bulkVoid(sheetId: string, ids: readonly number[], reason: string): Observable<BulkVoidResult> {
    return this.http.post<BulkVoidResult>(`${this.sheet(sheetId)}/claims/bulk-void`, { ids, reason });
  }

  /** Move the selected claims to a person in list order by the rules of moving one; the rest are refused. */
  bulkReassign(sheetId: string, ids: readonly number[], personId: number): Observable<BulkReassignResult> {
    return this.http.post<BulkReassignResult>(`${this.sheet(sheetId)}/claims/bulk-reassign`, { ids, personId });
  }

  /** Move a DRAFT, OPEN or PENDING claim to another person on the sheet (a steward only). */
  reassign(sheetId: string, id: number, personId: number): Observable<Claim> {
    return this.http.put<Claim>(`${this.sheet(sheetId)}/claims/${id}/person`, { personId });
  }

  /** Waive an OPEN or PENDING claim's late charge (a steward only). */
  waive(sheetId: string, id: number): Observable<Claim> {
    return this.http.post<Claim>(`${this.sheet(sheetId)}/claims/${id}/waive`, {});
  }

  /** Assign a REVIEW claim's review to a user (a steward only). */
  assignReview(sheetId: string, id: number, user: string): Observable<Claim> {
    return this.http.put<Claim>(`${this.sheet(sheetId)}/claims/${id}/review-assignee`, { user });
  }

  /** Hold an OPEN or PENDING claim, or release it when held. */
  hold(sheetId: string, id: number): Observable<Claim> {
    return this.http.post<Claim>(`${this.sheet(sheetId)}/claims/${id}/hold`, {});
  }

  /** Re-settle a SETTLED claim at the figure it would have today as an open, unbound claim (a steward only). */
  resettle(sheetId: string, id: number): Observable<Claim> {
    return this.http.put<Claim>(`${this.sheet(sheetId)}/claims/${id}/resettle`, {});
  }

  /** Re-date an OPEN or PENDING claim (stewards only). */
  redate(sheetId: string, id: number, date: string): Observable<Claim> {
    return this.http.put<Claim>(`${this.sheet(sheetId)}/claims/${id}/date`, { date });
  }

  /** Set a DRAFT, OPEN or PENDING claim's due-by directly (stewards only); it stays as set. */
  setDueBy(sheetId: string, id: number, dueBy: string): Observable<Claim> {
    return this.http.put<Claim>(`${this.sheet(sheetId)}/claims/${id}/due-by`, { dueBy });
  }

  /** The audit lines about the claim, newest first, as the audit file holds them. */
  timeline(sheetId: string, id: number): Observable<string[]> {
    return this.http.get<string[]>(`${this.sheet(sheetId)}/claims/${id}/timeline`);
  }

  /** Remind an OPEN or PENDING claim, once per sheet's today. */
  remind(sheetId: string, id: number): Observable<Claim> {
    return this.http.post<Claim>(`${this.sheet(sheetId)}/claims/${id}/remind`, {});
  }

  /** Defer an OPEN claim to a date after the sheet's today. */
  defer(sheetId: string, id: number, until: string): Observable<Claim> {
    return this.http.put<Claim>(`${this.sheet(sheetId)}/claims/${id}/defer`, { until });
  }

  /** Part-settle an OPEN claim: split the amount off it and settle the new claim at once. */
  settlePart(sheetId: string, id: number, amount: string): Observable<SplitResult> {
    return this.http.post<SplitResult>(`${this.sheet(sheetId)}/claims/${id}/settle-part`, { amount });
  }

  /** Split an amount off an OPEN claim into a new OPEN claim. */
  split(sheetId: string, id: number, amount: string): Observable<SplitResult> {
    return this.http.post<SplitResult>(`${this.sheet(sheetId)}/claims/${id}/split`, { amount });
  }

  /** Raise a claim's proofs count by one (not on a SETTLED or VOID claim); a proof of the kind given (receipt when none is). */
  addProof(sheetId: string, id: number, kind?: string): Observable<Claim> {
    const query = kind ? `?kind=${encodeURIComponent(kind)}` : '';
    return this.http.put<Claim>(`${this.sheet(sheetId)}/claims/${id}/proof${query}`, {});
  }

  /** Add a line (label, quantity, unit amount) to a DRAFT claim: its amount becomes the lines' total. */
  addLine(sheetId: string, id: number, line: { label: string; qty: string; unit: string }): Observable<Claim> {
    return this.http.post<Claim>(`${this.sheet(sheetId)}/claims/${id}/lines`, line);
  }

  /** Comment on a claim (in any status), kept with the signed-in user and the sheet's today. */
  addComment(sheetId: string, id: number, text: string): Observable<Claim> {
    return this.http.post<Claim>(`${this.sheet(sheetId)}/claims/${id}/comments`, { text });
  }

  /** Share a claim with another person on the sheet at a share percent (two decimals). */
  shareClaim(sheetId: string, id: number, personId: string, share: string): Observable<Claim> {
    return this.http.post<Claim>(`${this.sheet(sheetId)}/claims/${id}/shares`, { personId, share });
  }

  /** Change a claim's status; a reject carries its reason. */
  changeStatus(sheetId: string, id: number, action: ClaimAction, reason?: string, on?: string): Observable<Claim> {
    return this.http.put<Claim>(`${this.sheet(sheetId)}/claims/${id}/status`, { action, reason: reason ?? null, on: on || null });
  }
}

const AMOUNT = /^-?\d{1,12}(\.\d{1,2})?$/;

/** Whether an entered amount has up to two decimals (negative for a correction). */
export function validAmount(amount: string): boolean {
  return AMOUNT.test(amount.trim());
}

/** An amount ("12.5", "3.40") in whole cents, so sums stay exact. */
export function toCents(amount: string): number {
  const text = amount.trim();
  const negative = text.startsWith('-');
  const [whole, frac = ''] = (negative ? text.slice(1) : text).split('.');
  const cents = Number(whole) * 100 + Number((frac + '00').slice(0, 2));
  return negative ? -cents : cents;
}

/** Whole cents shown with two decimals. */
export function formatCents(cents: number): string {
  const sign = cents < 0 ? '-' : '';
  const abs = Math.abs(cents);
  const whole = Math.floor(abs / 100);
  const frac = String(abs % 100).padStart(2, '0');
  return `${sign}${whole}.${frac}`;
}
