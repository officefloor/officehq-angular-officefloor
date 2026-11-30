import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { dueCents, hundredths } from '../rates/rates-store';

export interface Claim {
  id: number;
  personId: number;
  /** The amount with two decimals, as the store holds it. */
  amount: string;
  /** yyyy-mm-dd */
  date: string;
  note: string;
  status: ClaimStatus;
  /** Given when the claim is opened (1, 2, ... on the sheet; with period numbering on, <period>-1, ... or X-1, ...); null for a draft (or a draft that was voided); a voided claim keeps its number. */
  number: string | null;
  /** The due with two decimals fixed when the claim was settled; null while its due is live. */
  settledDue: string | null;
  /** The signed-in user who opened the claim; null until it is opened. They may not settle it. */
  openedBy: string | null;
  /** Whether the person's last statement binds the claim to a figure. */
  stated: boolean;
  /** The due with two decimals (late charge and floor included) a statement bound the claim to; null when not stated or bound with none (n/a). */
  statedDue: string | null;
  /** The number of the settled claim a correction (a negative amount) corrects; null for any other claim. */
  corrects: string | null;
  /** yyyy-mm-dd: fixed when the claim was created, the terms-th business day after its date, by the terms in force on the day it was created (skipping weekends and the holidays on the sheet then). */
  dueBy: string;
  /** The status log, oldest first: one line per status it has had, `<STATUS> by <user> on <date> due=<due>`. */
  log: string[];
  /** yyyy-mm-dd: the date an open claim was deferred until; null when never deferred. */
  deferredUntil: string | null;
  /** How many proofs have been added to the claim. */
  proofs: number;
  /** How many of its proofs are photos; the rest are receipts. */
  proofPhotos?: number;
  /** The number of the open claim this claim was split off; null for any other claim (the original shows nothing). */
  splitFrom: string | null;
  /** The signed-in user whose open editor locks the claim for everyone else; null when none does. */
  lockedBy: string | null;
  /** Whether it was added while the period its due-by falls in was soft-closed. */
  lateEntry: boolean;
  /** yyyy-mm-dd: the last day a reminder was written for the claim; null when never reminded. */
  reminded: string | null;
  /** The external reference, unique on the sheet without regard to case; null for none. */
  ref: string | null;
  /** The tags: trimmed, lower-cased, without repeats, sorted and comma separated; null for none. */
  tags: string | null;
  /** When it was added, a value of the sequence rates are saved by: a forward-only rate saved after it does not apply to it. */
  seq?: number | null;
  /** The comments, in the order written: `<user> on <date>: <text>`. */
  comments: string[];
  /** The number of the bulk-settle batch that settled the claim; null when none did (settled one at a time, or not settled). */
  batch?: number | null;
  /** The lines, in the order added: `<label> <qty> x <unit>`; with lines, the amount is their total. */
  lines?: string[];
  /** Whether a steward waived its late charge: it bears none from then on. */
  waived?: boolean;
  /** Whether the claim is held: while open or pending it counts in no live total unless a statement binds it. */
  held?: boolean;
  /** The user a REVIEW claim is assigned to for review (null when never assigned). */
  reviewAssigned?: string | null;
  /** The people holding a share of the claim, in the order shared: each holder's id and share percent (two decimals). */
  shares?: ClaimShare[];
}

/** A person holding a share of a claim: their part of its due is the due times the share divided by 100. */
export interface ClaimShare {
  personId: number;
  /** The share percent with two decimals. */
  share: string;
}

/** A holder's part in cents of a claim's due in cents: the due times the share divided by 100, rounded half to even. */
export function sharePartCents(due: bigint, share: string): bigint {
  const [whole, frac = ''] = share.split('.');
  const hundredths = BigInt(whole + frac.padEnd(2, '0').slice(0, 2));
  // part = due * hundredths / 10000, rounded half to even
  const num = due * hundredths;
  const neg = num < 0n;
  const abs = neg ? -num : num;
  let q = abs / 10000n;
  const r = abs % 10000n;
  if (r * 2n > 10000n || (r * 2n === 10000n && q % 2n === 1n)) q += 1n;
  return neg ? -q : q;
}

/**
 * A holder's part in cents of a shared claim: a settled claim keeps its parts as frozen (its settled due
 * times the share divided by 100, see sharePartCents); otherwise the claim's amount times the share divided
 * by 100, times `rate` (hundredths of a percent: the rate, in force on the claim's date, of the holder's own
 * grade in force on that date) divided by 100, rounded like the claim. Null when that grade has no rate (0.00).
 */
export function holderPartCents(claim: Claim, share: string, rate: bigint | null, halfUp: boolean): bigint | null {
  if (claim.settledDue !== null) return sharePartCents(hundredths(claim.settledDue), share);
  if (rate === null) return null;
  // amount in cents * share in hundredths * rate in hundredths / 10^8, rounded once
  const num = hundredths(claim.amount) * hundredths(share) * rate;
  const neg = num < 0n;
  const abs = neg ? -num : num;
  const d = 100000000n;
  let q = abs / d;
  const r = abs % d;
  if (r * 2n > d || (r * 2n === d && (halfUp || q % 2n === 1n))) q += 1n;
  return neg ? -q : q;
}

/** A claim's tags, sorted; none for a claim without. */
export function tagsOf(claim: Claim): string[] {
  return claim.tags ? claim.tags.split(',') : [];
}

/**
 * Whether the claim's deferral is in effect on the sheet's today: open (or settled while bound), with a deferred-until date after
 * today, and no statement binding it. Until today reaches that date it counts in no total, is not overdue
 * and cannot be settled; while a statement binds it the deferral waits until the binding ends.
 */
export function isDeferred(claim: Claim, today: string | null): boolean {
  return !claim.stated && (claim.status === 'OPEN' || claim.status === 'SETTLED') && claim.deferredUntil !== null && today !== null && today < claim.deferredUntil;
}

/** Whether the claim is a correction: its amount is below zero. */
export function isCorrection(claim: Claim): boolean {
  return claim.amount.startsWith('-') && hundredths(claim.amount) < 0n;
}

/**
 * DRAFT when added; DRAFT -> OPEN -> SETTLED, and DRAFT, OPEN or PENDING -> VOID; a steward may also
 * void a SETTLED claim within 7 days of its settlement. A clerk settling a claim above the clerk limit
 * leaves it PENDING; a steward approves it (SETTLED) or rejects it (OPEN). A DRAFT may be DELETED (it
 * counts nowhere) and restored to DRAFT on the sheet's today it was deleted. Opening a claim whose due is
 * above the review threshold leaves it in REVIEW (unnumbered, counting nowhere) until a steward reviews it (OPEN).
 */
export type ClaimStatus = 'DRAFT' | 'OPEN' | 'PENDING' | 'SETTLED' | 'VOID' | 'DELETED' | 'REVIEW';

/** A status change asked for on the screen. */
export type ClaimAction = 'open' | 'settle' | 'void' | 'approve' | 'reject' | 'resettle' | 'delete' | 'restore' | 'review';

/** Whether a claim in this status is open or waiting on a steward: live, it goes overdue and is held. */
export function isOpenStatus(status: ClaimStatus): boolean {
  return status === 'OPEN' || status === 'PENDING';
}

/** Whether a claim in this status counts toward claimed, due and every total. */
export function counts(status: ClaimStatus): boolean {
  return isOpenStatus(status) || status === 'SETTLED';
}

/** Whether a statement binds the claim's figure now: stated (a pending claim is bound like any other that counts). */
export function isBound(claim: Claim): boolean {
  return claim.stated;
}

/** A hold on a person: from its from-date to its to-date, both inclusive (yyyy-mm-dd; to null for no end). */
export interface Hold {
  from: string;
  to: string | null;
}

/** Whether one of the holds covers the date (yyyy-mm-dd). */
export function heldOn(holds: readonly Hold[], date: string): boolean {
  return holds.some((h) => h.from <= date && (h.to === null || date <= h.to));
}

/**
 * Whether a claim counts in the live totals (claimed, due-total, the sheet's totals, a period's
 * total) given every person's live holds (only a reached retirement's; a hold, the person's or the
 * claim's own, no longer takes a claim out): an open claim dated within one does not, unless a statement binds it (then it counts whatever its date). A claim deferred on today does not count.
 */
export function countsLive(claim: Claim, held: ReadonlyMap<number, readonly Hold[]>, today: string | null): boolean {
  if (isDeferred(claim, today)) return false;
  return (
    claim.status === 'SETTLED' ||
    (isOpenStatus(claim.status) &&
      (isBound(claim) || !heldOn(held.get(claim.personId) ?? [], claim.date)))
  );
}

/** The hold that stands for a reached retirement (see liveHolds): it covers every date. */
export const RETIRED_HOLD_FROM = '0000-01-01';

/**
 * Whether a claim counts in claimed (a person's claimed, the claimed-total): as countsLive, but a hold
 * (its person's or its own) does not take it out; only a reached retirement does.
 */
export function countsClaimed(claim: Claim, held: ReadonlyMap<number, readonly Hold[]>, today: string | null): boolean {
  if (isDeferred(claim, today)) return false;
  const retired = (held.get(claim.personId) ?? []).filter((h) => h.from === RETIRED_HOLD_FROM && h.to === null);
  return (
    claim.status === 'SETTLED' ||
    (isOpenStatus(claim.status) && (isBound(claim) || !heldOn(retired, claim.date)))
  );
}

/** A status log line: `<STATUS> by <user> on <date> due=<due>`. */
const LOG_LINE = /^(DRAFT|OPEN|PENDING|SETTLED|VOID|REVIEW) by .* on (\d{4}-\d{2}-\d{2}) due=\S*$/;

/**
 * The sheet's today on which the claim last went to REVIEW, as its status log records it; null when
 * it is not in REVIEW now (or its log does not record it).
 */
export function reviewDayOf(claim: Claim): string | null {
  if (claim.status !== 'REVIEW') return null;
  let day: string | null = null;
  for (const line of claim.log ?? []) {
    const m = LOG_LINE.exec(line);
    if (m && m[1] === 'REVIEW') day = m[2];
  }
  return day;
}

/**
 * The sheet's today on which the claim last went to PENDING, as its status log records it; null when
 * it is not PENDING now (or its log does not record it).
 */
export function pendingDayOf(claim: Claim): string | null {
  if (claim.status !== 'PENDING') return null;
  let day: string | null = null;
  for (const line of claim.log ?? []) {
    const m = LOG_LINE.exec(line);
    if (m && m[1] === 'PENDING') day = m[2];
  }
  return day;
}

/**
 * The status the claim had at the end of the day (yyyy-mm-dd), as its status log records it: the
 * last line dated on or before it; null when its log begins after the day (it was added later). A
 * claim with no log lines (stored before the log began) is taken to have had its status now.
 */
export function statusAsOf(claim: Claim, end: string): ClaimStatus | null {
  if (!claim.log.length) return claim.status;
  let status: ClaimStatus | null = null;
  for (const line of claim.log) {
    const m = LOG_LINE.exec(line);
    if (m && m[2] <= end) status = m[1] as ClaimStatus;
  }
  return status;
}

/**
 * Whether a claim counts in a period's due-total: by the status it had at the end of the period's
 * last day (see statusAsOf), as countsLive says otherwise; a claim deferred on today, or one open then
 * and still open now and dated within a hold of its person (unless bound), is left out.
 */
export function countsAsOf(
  claim: Claim,
  end: string,
  held: ReadonlyMap<number, readonly Hold[]>,
  today: string | null,
): boolean {
  const status = statusAsOf(claim, end);
  if (status === null || isDeferred(claim, today)) return false;
  return (
    status === 'SETTLED' ||
    (isOpenStatus(status) &&
      (isBound(claim) ||
        !isOpenStatus(claim.status) ||
        !heldOn(held.get(claim.personId) ?? [], claim.date)))
  );
}

/**
 * A claim's figure in cents: fixed when it was settled, else the figure a statement bound it to,
 * otherwise its rate figure at the given rate (hundredths of a percent), with no floor (the floor is
 * applied before the late charge, see claimDueCents); null when it has none.
 */
export function figureCents(claim: Claim, rate: bigint | null, halfUp = false): bigint | null {
  if (claim.settledDue !== null) return hundredths(claim.settledDue);
  if (isBound(claim)) return claim.statedDue === null ? null : hundredths(claim.statedDue);
  if (rate === null) return null;
  return dueCents(hundredths(claim.amount), rate, halfUp);
}

/**
 * Whether a claim is overdue on the sheet's today: open and not deferred, with the date it goes overdue
 * after (its due-by plus its grade's grace, see LateTerms.overdueFrom; the due-by when not given) before today.
 */
export function isOverdue(claim: Claim, today: string | null, overdueFrom: string = claim.dueBy): boolean {
  return isOpenStatus(claim.status) && today !== null && overdueFrom < today && !isDeferred(claim, today);
}

/**
 * What a late charge needs: the sheet's today and its late percent in hundredths; and how
 * a claim's live figures round: half up when `halfUp` says so (see roundsHalfUp), else half to even.
 */
export interface LateTerms {
  today: string | null;
  /** The late percent, in hundredths, in force on a date (yyyy-mm-dd): what a 30-day boundary on it charges. */
  latePct: (date: string) => bigint;
  /**
   * The date (yyyy-mm-dd) a claim goes overdue after: its due-by plus the grace days, in force on its date,
   * of its person's grade in force on that date. The late charge's 30-day boundaries count from it.
   */
  overdueFrom: (claim: Claim) => string;
  halfUp: (claim: Claim) => boolean;
}

/**
 * Whether the claim's live figures round half up: when the date it rounds by is before the policy
 * date (blank for the sheet's today). A correction rounds by the date of the settled claim of its
 * person it corrects (found among `ofPerson`), not its own. A rounding mode in force on that date
 * (`roundingOn`, blank for none) decides instead, when there is one.
 */
export function roundsHalfUp(claim: Claim, ofPerson: readonly Claim[], policyDate: string, today: string | null,
    roundingOn: (date: string) => string = () => ''): boolean {
  let date = claim.date;
  if (isCorrection(claim) && claim.corrects !== null) {
    const corrected = ofPerson.find((c) => c.number === claim.corrects && c.status === 'SETTLED');
    if (corrected) date = corrected.date;
  }
  const mode = roundingOn(date);
  if (mode === 'half-up') return true;
  if (mode === 'half-even') return false;
  const policy = policyDate || today;
  if (!policy) return false;
  return date < policy;
}

/**
 * The late charge on a claim in cents: for an overdue claim, for each full 30 days it is overdue, the
 * late percent in force on that boundary date (its due-by plus 30, 60, 90 ... days) of its figure
 * plus the charges of the boundaries before it, rounded like the claim, and the charges added up; 0 otherwise. A settled claim's figure
 * already holds the charge frozen in when it was settled, and a bound claim's the charge its statement showed.
 */
export function lateCents(claim: Claim, figure: bigint | null, late: LateTerms): bigint {
  if (figure === null || claim.settledDue !== null || isBound(claim) || late.today === null || !isOpenStatus(claim.status)) return 0n;
  if (isCorrection(claim)) return 0n; // a correction never takes a late charge
  if (isDeferred(claim, late.today)) return 0n; // a deferred claim is not overdue
  if (claim.waived) return 0n; // a waived claim bears no late charge
  const [y, m, d] = late.overdueFrom(claim).split('-').map(Number);
  const [ty, tm, td] = late.today.split('-').map(Number);
  const overdueDays = daysFromCivil(ty, tm, td) - daysFromCivil(y, m, d);
  if (overdueDays <= 0) return 0n;
  const dueByDay = daysFromCivil(y, m, d);
  const halfUp = late.halfUp(claim);
  let total = 0n;
  for (let n = 1; n <= Math.floor(overdueDays / 30); n++) {
    const pct = late.latePct(civilFromDays(dueByDay + 30 * n));
    if (pct !== 0n) total += dueCents(figure + total, pct, halfUp); // compounds on the charges before it
  }
  return total;
}

/** A day count from 1970-01-01 as yyyy-mm-dd. */
function civilFromDays(z: number): string {
  z += 719468;
  const era = Math.floor(z / 146097);
  const doe = z - era * 146097;
  const yoe = Math.floor((doe - Math.floor(doe / 1460) + Math.floor(doe / 36524) - Math.floor(doe / 146096)) / 365);
  const doy = doe - (365 * yoe + Math.floor(yoe / 4) - Math.floor(yoe / 100));
  const mp = Math.floor((5 * doy + 2) / 153);
  const d = doy - Math.floor((153 * mp + 2) / 5) + 1;
  const m = mp + (mp < 10 ? 3 : -9);
  const y = yoe + era * 400 + (m <= 2 ? 1 : 0);
  return `${String(y).padStart(4, '0')}-${String(m).padStart(2, '0')}-${String(d).padStart(2, '0')}`;
}

/**
 * What the claim is due in cents: its figure raised to the floor in force on its date (in cents), plus
 * the late charge worked out on that floored figure (the floor applied before the late charge); a settled claim's figure is frozen, and a
 * correction takes no floor and no charge; null when it has no figure.
 */
export function claimDueCents(claim: Claim, rate: bigint | null, floorCents: bigint, late: LateTerms): bigint | null {
  const figure = figureCents(claim, rate, late.halfUp(claim));
  // a bound claim's figure is its due as the statement showed it, late charge and floor included
  if (figure === null || claim.settledDue !== null || isBound(claim) || isCorrection(claim)) return figure;
  const floored = figure < floorCents ? floorCents : figure;
  return floored + lateCents(claim, floored, late);
}

function daysFromCivil(y: number, m: number, d: number): number {
  const yy = m <= 2 ? y - 1 : y;
  const era = Math.floor(yy / 400);
  const yoe = yy - era * 400;
  const doy = Math.floor((153 * (m + (m > 2 ? -3 : 9)) + 2) / 5) + d - 1;
  const doe = yoe * 365 + Math.floor(yoe / 4) - Math.floor(yoe / 100) + doy;
  return era * 146097 + doe - 719468;
}

export interface ClaimValues {
  amount: string;
  /** Blank for the sheet's today. */
  date: string;
  note: string;
  /** The number of the settled claim a correction corrects; blank for none. */
  corrects: string;
  /** The external reference; blank for none. */
  ref: string;
  /** The tags, comma separated as typed; blank for none. */
  tags: string;
}

/** An amount with at most two decimals; a negative one is a correction. */
export const AMOUNT = /^-?\d+(\.\d{1,2})?$/;

/** A claim number: digits only. */
export const NUMBER = /^(\d+|\S.*-\d+)$/;

/** An amount in whole cents, so sums never pick up floating-point error. */
export function cents(amount: string): number {
  const negative = amount.startsWith('-');
  const [whole, frac = ''] = (negative ? amount.slice(1) : amount).split('.');
  const abs = Number(whole) * 100 + Number((frac + '00').slice(0, 2));
  return negative ? -abs : abs;
}

/** Whole cents as an amount with two decimals. */
export function money(total: number): string {
  const abs = Math.abs(total);
  return `${total < 0 ? '-' : ''}${Math.floor(abs / 100)}.${String(abs % 100).padStart(2, '0')}`;
}

/** The claims on the active sheet, newest first, as the store holds them. */
@Injectable({ providedIn: 'root' })
export class ClaimsStore {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  readonly claims = signal<Claim[]>([]);
  /** Counts the loads that have answered: a claim's editor left open (locked by the user) is reopened then. */
  readonly loaded = signal(0);
  /** The ids of the claims selected for a bulk action. */
  readonly selected = signal<ReadonlySet<number>>(new Set());
  /** Counts loads, so a slow answer for a sheet loaded before never overwrites a newer one. */
  private loads = 0;
  /** Every tag ever used on the sheet, as the store last listed them. */
  private readonly usedTags = signal<string[]>([]);

  /** Every tag ever used on the sheet, sorted: those the store lists and those the claims carry now. */
  readonly tags = computed(() => {
    const all = new Set(this.usedTags());
    for (const c of this.claims()) for (const t of tagsOf(c)) all.add(t);
    return [...all].sort();
  });

  /** Each person's claims, newest first. */
  readonly byPerson = computed(() => {
    const map = new Map<number, Claim[]>();
    for (const c of this.claims()) {
      const list = map.get(c.personId);
      if (list) list.push(c);
      else map.set(c.personId, [c]);
    }
    return map;
  });

  /** Each person's count of claims in each status, by the person's id. */
  readonly statusCounts = computed(() => {
    const map = new Map<number, Map<ClaimStatus, number>>();
    for (const c of this.claims()) {
      let counts = map.get(c.personId);
      if (!counts) map.set(c.personId, (counts = new Map()));
      counts.set(c.status, (counts.get(c.status) ?? 0) + 1);
    }
    return map;
  });

  /** How many of the person's claims are in the status. */
  statusCount(personId: number, status: ClaimStatus): number {
    return this.statusCounts().get(personId)?.get(status) ?? 0;
  }

  /** Each person's holds, by the person's id; the people store keeps it in step with the people it holds. */
  readonly held = signal<ReadonlyMap<number, readonly Hold[]>>(new Map());

  /**
   * Each person's claimed, in cents: only open and settled claims count (a held one too; only a reached retirement
   * leaves an unbound open claim out); a claim that corrects another is left out.
   */
  readonly claimedCents = computed(() => {
    const map = new Map<number, number>();
    const held = this.held();
    const today = this.session.today();
    for (const c of this.claims()) {
      if (countsClaimed(c, held, today) && c.corrects === null) map.set(c.personId, (map.get(c.personId) ?? 0) + cents(c.amount));
    }
    return map;
  });

  /** Everyone's claimed added up, with two decimals. */
  readonly total = computed(() => money([...this.claimedCents().values()].reduce((a, b) => a + b, 0)));

  claimed(personId: number): string {
    return money(this.claimedCents().get(personId) ?? 0);
  }

  /** Re-reads the claims of a sheet from the store. */
  async load(sheetId: string): Promise<void> {
    const load = ++this.loads;
    this.claims.set([]);
    this.usedTags.set([]);
    this.selected.set(new Set());
    const [claims, tags] = await Promise.all([
      firstValueFrom(this.http.get<Claim[]>(`/api/sheets/${encodeURIComponent(sheetId)}/claims`)),
      firstValueFrom(this.http.get<string[]>(`/api/sheets/${encodeURIComponent(sheetId)}/tags`)),
    ]);
    if (load === this.loads) {
      this.claims.set(claims);
      this.usedTags.set(tags);
      this.loaded.update((n) => n + 1);
    }
  }

  /**
   * Opens a claim's editor: locks the claim for the user until the editor is saved or cancelled (or the
   * sheet's today changes). The store refuses a claim that cannot be edited or that another user's editor locks.
   */
  async lock(id: number): Promise<void> {
    const { sheetId, user } = this.context();
    const claim = await this.send(
      this.http.put<Claim>(`/api/sheets/${encodeURIComponent(sheetId)}/claims/${id}/lock`, { user }),
    );
    if (this.session.sheetId() === sheetId) {
      this.claims.update((list) => list.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /** Cancels a claim's editor: releases the user's lock on it (shown released at once). */
  async unlock(id: number): Promise<void> {
    const { sheetId, user } = this.context();
    this.claims.update((list) => list.map((c) => (c.id === id && c.lockedBy === user ? { ...c, lockedBy: null } : c)));
    await this.send(this.http.put<Claim>(`/api/sheets/${encodeURIComponent(sheetId)}/claims/${id}/unlock`, { user }));
  }

  /** Shows every claim unlocked: a change of the sheet's today releases every lock. */
  unlockedAll(): void {
    this.claims.update((list) => list.map((c) => (c.lockedBy ? { ...c, lockedBy: null } : c)));
  }

  async add(personId: number, values: ClaimValues): Promise<void> {
    const { sheetId, user } = this.context();
    const claim = await this.send(
      this.http.post<Claim>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${personId}/claims`,
        { user, ...values },
      ),
    );
    if (this.session.sheetId() === sheetId) this.claims.update((list) => [claim, ...list]);
  }

  /** Adds a DRAFT claim to the person with the named template's amount and note as the store holds them now. */
  async addFromTemplate(personId: number, template: string): Promise<void> {
    const { sheetId, user } = this.context();
    const claim = await this.send(
      this.http.post<Claim>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${personId}/template-claims`,
        { user, template },
      ),
    );
    if (this.session.sheetId() === sheetId) this.claims.update((list) => [claim, ...list]);
  }

  async edit(id: number, values: ClaimValues): Promise<void> {
    const { sheetId, user } = this.context();
    const claim = await this.send(
      this.http.put<Claim>(`/api/sheets/${encodeURIComponent(sheetId)}/claims/${id}`, { user, ...values }),
    );
    if (this.session.sheetId() === sheetId) {
      this.claims.update((list) => list.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /**
   * Opens, settles (as of a date on or before the sheet's today, when given), voids, approves or rejects
   * (with a reason) a claim; the store refuses a change its status, or the user's role, does not allow.
   */
  async changeStatus(id: number, action: ClaimAction, reason?: string, on?: string): Promise<void> {
    const { sheetId, user } = this.context();
    const claim = await this.send(
      this.http.put<Claim>(`/api/sheets/${encodeURIComponent(sheetId)}/claims/${id}/status`, { user, action, reason, on }),
    );
    if (this.session.sheetId() === sheetId) {
      this.claims.update((list) => list.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /** Defers an open claim until a date after the sheet's today; the store refuses any other. */
  async defer(id: number, until: string): Promise<void> {
    const { sheetId, user } = this.context();
    const claim = await this.send(
      this.http.put<Claim>(`/api/sheets/${encodeURIComponent(sheetId)}/claims/${id}/defer`, { user, until }),
    );
    if (this.session.sheetId() === sheetId) {
      this.claims.update((list) => list.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /**
   * Re-dates an open or pending claim (a steward only); its due-by and any figure a statement bound stay,
   * so it stays in its period (that of its due-by) and keeps its number. The store refuses any other.
   */
  async redate(id: number, date: string): Promise<void> {
    const { sheetId, user } = this.context();
    const claim = await this.send(
      this.http.put<Claim>(`/api/sheets/${encodeURIComponent(sheetId)}/claims/${id}/date`, { user, date }),
    );
    if (this.session.sheetId() === sheetId) {
      this.claims.update((list) => list.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /**
   * Splits an amount (above 0.00, below the claim's amount) off an open claim: the claim keeps the rest,
   * unbound from any statement, and a new open claim with the amount split off is listed under the person.
   */
  async split(id: number, amount: string): Promise<void> {
    const { sheetId, user } = this.context();
    const result = await this.send(
      this.http.post<{ original: Claim; created: Claim }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/claims/${id}/split`,
        { user, amount },
      ),
    );
    if (this.session.sheetId() === sheetId) {
      this.claims.update((list) => [result.created, ...list.map((c) => (c.id === result.original.id ? result.original : c))]);
    }
  }

  /**
   * Part-settles an open claim: splits the amount off as {@link split} does and settles the new claim at once
   * (PENDING when a clerk's settle is above the clerk limit); the store refuses the whole action otherwise.
   */
  async settlePart(id: number, amount: string): Promise<void> {
    const { sheetId, user } = this.context();
    const result = await this.send(
      this.http.post<{ original: Claim; created: Claim }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/claims/${id}/settle-part`,
        { user, amount },
      ),
    );
    if (this.session.sheetId() === sheetId) {
      this.claims.update((list) => [result.created, ...list.map((c) => (c.id === result.original.id ? result.original : c))]);
    }
  }

  /** Reminds an open or pending claim on the sheet's today, once per day; the store refuses any other. */
  async remind(id: number): Promise<void> {
    const { sheetId, user } = this.context();
    const claim = await this.send(
      this.http.put<Claim>(`/api/sheets/${encodeURIComponent(sheetId)}/claims/${id}/remind`, { user }),
    );
    if (this.session.sheetId() === sheetId) {
      this.claims.update((list) => list.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /** Waives the late charge of an open or pending claim, once; only a steward may, and the store refuses any other. */
  async waive(id: number): Promise<void> {
    const { sheetId, user } = this.context();
    const claim = await this.send(
      this.http.put<Claim>(`/api/sheets/${encodeURIComponent(sheetId)}/claims/${id}/waive`, { user }),
    );
    if (this.session.sheetId() === sheetId) {
      this.claims.update((list) => list.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /** Shares a claim with another person on the sheet, for a share percent; the store refuses what it does not allow. */
  async share(id: number, personId: number, share: string): Promise<void> {
    const { sheetId, user } = this.context();
    const claim = await this.send(
      this.http.post<Claim>(`/api/sheets/${encodeURIComponent(sheetId)}/claims/${id}/shares`, { user, personId, share }),
    );
    if (this.session.sheetId() === sheetId) {
      this.claims.update((list) => list.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /** Assigns a REVIEW claim's review to a user; only a steward may, and the store refuses anything else. */
  async assignReview(id: number, assignee: string): Promise<void> {
    const { sheetId, user } = this.context();
    const claim = await this.send(
      this.http.put<Claim>(`/api/sheets/${encodeURIComponent(sheetId)}/claims/${id}/review-assign`, { user, assignee }),
    );
    if (this.session.sheetId() === sheetId) {
      this.claims.update((list) => list.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /** Sets a DRAFT, OPEN or PENDING claim's due-by directly; only a steward may, and the store refuses anything else. */
  async setDueBy(id: number, dueBy: string): Promise<void> {
    const { sheetId, user } = this.context();
    const claim = await this.send(
      this.http.put<Claim>(`/api/sheets/${encodeURIComponent(sheetId)}/claims/${id}/due-by`, { user, dueBy }),
    );
    if (this.session.sheetId() === sheetId) {
      this.claims.update((list) => list.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /** Holds an open or pending claim, or releases it when held; the store refuses a claim in any other status. */
  async hold(id: number): Promise<void> {
    const { sheetId, user } = this.context();
    const claim = await this.send(
      this.http.put<Claim>(`/api/sheets/${encodeURIComponent(sheetId)}/claims/${id}/hold`, { user }),
    );
    if (this.session.sheetId() === sheetId) {
      this.claims.update((list) => list.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /** Adds one proof to a claim that is not settled or void; the store refuses any other. */
  async addProof(id: number, kind: string | null = null): Promise<void> {
    const { sheetId, user } = this.context();
    const claim = await this.send(
      this.http.post<Claim>(`/api/sheets/${encodeURIComponent(sheetId)}/claims/${id}/proof`, { user, kind }),
    );
    if (this.session.sheetId() === sheetId) {
      this.claims.update((list) => list.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /**
   * The claim's timeline: the audit lines about it, newest first, each as the audit file holds them
   * (those carrying its number; for a claim with no number, those naming its person, amount and date).
   */
  async timeline(id: number): Promise<string[]> {
    const { sheetId } = this.context();
    return this.send(this.http.get<string[]>(`/api/sheets/${encodeURIComponent(sheetId)}/claims/${id}/timeline`));
  }

  /** Adds a comment to a claim of any status, written by the signed-in user on the sheet's today; an empty one is refused. */
  async addComment(id: number, text: string): Promise<void> {
    const { sheetId, user } = this.context();
    const claim = await this.send(
      this.http.post<Claim>(`/api/sheets/${encodeURIComponent(sheetId)}/claims/${id}/comments`, { user, text }),
    );
    if (this.session.sheetId() === sheetId) {
      this.claims.update((list) => list.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /**
   * Adds a line to a draft claim (label, whole quantity of at least 1, unit amount with two decimals); the
   * claim's amount becomes its lines' total. The store refuses a claim that is not a draft, in a closed
   * period, or locked by another user.
   */
  async addLine(id: number, line: { label: string; qty: string; unit: string }): Promise<void> {
    const { sheetId, user } = this.context();
    const claim = await this.send(
      this.http.post<Claim>(`/api/sheets/${encodeURIComponent(sheetId)}/claims/${id}/lines`, { user, ...line }),
    );
    if (this.session.sheetId() === sheetId) {
      this.claims.update((list) => list.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /**
   * Moves a draft, open or pending claim to another person (a steward only): it keeps its number and
   * date, loses any figure a statement bound it to, and is listed as its new person's newest claim.
   */
  async reassign(id: number, personId: number): Promise<void> {
    const { sheetId, user } = this.context();
    const claim = await this.send(
      this.http.put<Claim>(`/api/sheets/${encodeURIComponent(sheetId)}/claims/${id}/person`, { user, personId }),
    );
    if (this.session.sheetId() === sheetId) {
      this.claims.update((list) => [claim, ...list.filter((c) => c.id !== claim.id)]);
    }
  }

  /** Selects or unselects a claim for a bulk action. */
  select(id: number, on: boolean): void {
    this.selected.update((set) => {
      const next = new Set(set);
      if (on) next.add(id);
      else next.delete(id);
      return next;
    });
  }

  /**
   * Opens the selected claims together: each that can be opened is opened and numbered in list
   * order; each that cannot is left as it is. The selection is cleared once the store has answered.
   */
  async bulkOpen(): Promise<{ opened: number; refused: number }> {
    const { sheetId, user } = this.context();
    const claimIds = [...this.selected()];
    if (!claimIds.length) throw new Error('Select the claims to open.');
    const result = await this.send(
      this.http.post<{ opened: number; refused: number; claims: Claim[] }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/bulk-open`,
        { user, claimIds },
      ),
    );
    if (this.session.sheetId() === sheetId) {
      const byId = new Map(result.claims.map((c) => [c.id, c]));
      this.claims.update((list) => list.map((c) => byId.get(c.id) ?? c));
      this.selected.set(new Set());
    }
    return { opened: result.opened, refused: result.refused };
  }

  /**
   * Moves the selected claims to another person together, each in list order by the rules of moving
   * one claim; each that cannot move is left as it is. A moved claim is listed as its new person's
   * newest claim. The selection is cleared once the store has answered.
   */
  async bulkReassign(personId: number): Promise<{ reassigned: number; refused: number }> {
    const { sheetId, user } = this.context();
    const claimIds = [...this.selected()];
    if (!claimIds.length) throw new Error('Select the claims to move.');
    const result = await this.send(
      this.http.post<{ reassigned: number; refused: number; claims: Claim[] }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/bulk-reassign`,
        { user, claimIds, personId },
      ),
    );
    if (this.session.sheetId() === sheetId) {
      const moved = new Set(result.claims.map((c) => c.id));
      this.claims.update((list) => [...[...result.claims].reverse(), ...list.filter((c) => !moved.has(c.id))]);
      this.selected.set(new Set());
    }
    return { reassigned: result.reassigned, refused: result.refused };
  }

  /**
   * Re-dates the selected claims together, each in list order by the rules of re-dating one claim;
   * each that cannot be re-dated is left as it is. The selection is cleared once the store has answered.
   */
  async bulkRedate(date: string): Promise<{ redated: number; refused: number }> {
    const { sheetId, user } = this.context();
    const claimIds = [...this.selected()];
    if (!claimIds.length) throw new Error('Select the claims to re-date.');
    const result = await this.send(
      this.http.post<{ redated: number; refused: number; claims: Claim[] }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/bulk-redate`,
        { user, claimIds, date },
      ),
    );
    if (this.session.sheetId() === sheetId) {
      const changed = new Map(result.claims.map((c) => [c.id, c]));
      this.claims.update((list) => list.map((c) => changed.get(c.id) ?? c));
      this.selected.set(new Set());
    }
    return { redated: result.redated, refused: result.refused };
  }

  /**
   * Settles the selected claims together, each in list order by the rules of settling one claim; a
   * claim left PENDING counts as settled, one that cannot be settled is left as it is. The selection
   * is cleared once the store has answered.
   */
  async bulkSettle(): Promise<{ settled: number; refused: number }> {
    const { sheetId, user } = this.context();
    const claimIds = [...this.selected()];
    if (!claimIds.length) throw new Error('Select the claims to settle.');
    const result = await this.send(
      this.http.post<{ settled: number; refused: number; claims: Claim[]; lastBatch: number }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/bulk-settle`,
        { user, claimIds },
      ),
    );
    if (this.session.sheetId() === sheetId) {
      const byId = new Map(result.claims.map((c) => [c.id, c]));
      this.claims.update((list) => list.map((c) => byId.get(c.id) ?? c));
      this.selected.set(new Set());
      this.session.lastBatch.set(result.lastBatch || null);
    }
    return { settled: result.settled, refused: result.refused };
  }

  /**
   * Voids the selected claims together, each in list order by the rules of voiding one claim (with the
   * void reason chosen, while the sheet has a list); each that cannot be voided is left as it is. The
   * selection is cleared once the store has answered.
   */
  async bulkVoid(reason: string): Promise<{ voided: number; refused: number }> {
    const { sheetId, user } = this.context();
    const claimIds = [...this.selected()];
    if (!claimIds.length) throw new Error('Select the claims to void.');
    const result = await this.send(
      this.http.post<{ voided: number; refused: number; claims: Claim[] }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/bulk-void`,
        { user, claimIds, reason },
      ),
    );
    if (this.session.sheetId() === sheetId) {
      const byId = new Map(result.claims.map((c) => [c.id, c]));
      this.claims.update((list) => list.map((c) => byId.get(c.id) ?? c));
      this.selected.set(new Set());
    }
    return { voided: result.voided, refused: result.refused };
  }

  /**
   * Pastes lines of name,amount,date,note, each a claim for the named person added (or a matching draft
   * updated) and opened; all or nothing. Resolves to how many lines went through.
   */
  async paste(text: string): Promise<number> {
    const { sheetId, user } = this.context();
    const result = await this.send(
      this.http.post<{ added: number; claims: Claim[] }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/paste-claims`,
        { user, text },
      ),
    );
    if (this.session.sheetId() === sheetId) {
      for (const claim of result.claims) {
        if (this.claims().some((c) => c.id === claim.id)) {
          this.claims.update((list) => list.map((c) => (c.id === claim.id ? claim : c)));
        } else {
          this.added(claim);
        }
      }
    }
    return result.added;
  }

  /** Takes in a claim the store has just added (by a quick-add), newest first. */
  added(claim: Claim): void {
    this.claims.update((list) => [claim, ...list]);
  }

  /** Takes in a person's claims as the store holds them now (after a statement rebound them). */
  replacePerson(personId: number, claims: Claim[]): void {
    const byId = new Map(claims.map((c) => [c.id, c]));
    this.claims.update((list) => list.map((c) => (c.personId === personId ? (byId.get(c.id) ?? c) : c)));
  }

  private context(): { sheetId: string; user: string } {
    const sheetId = this.session.sheetId();
    const user = this.session.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    return { sheetId, user };
  }

  /** Sends a change; a refusal becomes an Error carrying the server's reason. */
  private async send<T>(request: Observable<T>): Promise<T> {
    try {
      return await firstValueFrom(request);
    } catch (e) {
      const reason = e instanceof HttpErrorResponse ? (e.error as { error?: unknown } | null)?.error : null;
      throw new Error(typeof reason === 'string' ? reason : 'The change could not be saved.');
    }
  }
}
