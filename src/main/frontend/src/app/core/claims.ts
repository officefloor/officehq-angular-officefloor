import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { People, Person } from './people';
import { dueCents } from './rates';

export interface Claim {
  id: string;
  personId: string;
  /** Two decimals, e.g. "10.00". */
  amount: string;
  /** yyyy-mm-dd */
  date: string;
  note: string;
  status: ClaimStatus;
  /** The claim's number on the sheet, given when opened; "" for a draft or a voided claim. */
  number: string;
  /** The due fixed when the claim was settled, two decimals; "" when none was fixed (it is worked out live). */
  settledDue: string;
  /** The user who opened the claim; "" when it was never opened. That user cannot settle it. */
  openedBy: string;
  /** Bound at its person's last statement: it shows and totals the figure it had then (statedDue). */
  stated: boolean;
  /** The figure bound at the statement, two decimals; "n/a" when it had none; "" when not stated. */
  statedDue: string;
  /** For a correction (a negative amount), the number of the SETTLED claim it corrects; "" otherwise. */
  corrects: string;
  /** yyyy-mm-dd: fixed when the claim was created (its date plus the terms in force on the day it was created). */
  dueBy: string;
  /** Its status log, oldest first: `<STATUS> by <user> on <date> due=<due>`, one line per status it has had. */
  log: string[];
  /** yyyy-mm-dd: the date the claim is deferred until; "" when it was never deferred. */
  deferredUntil: string;
  /** How many proofs the claim has: one above the proof threshold needs one to be settled or approved. */
  proofs: number;
  /** How many of its proofs are receipts (a proof added with no kind chosen is a receipt). */
  proofsReceipt?: number;
  /** How many of its proofs are photos. */
  proofsPhoto?: number;
  /** The number of the claim it was split from; "" when it was not split from one. */
  splitFrom: string;
  /** Added while its period was soft-closed. */
  lateEntry?: boolean;
  /** yyyy-mm-dd: the last sheet-today a reminder was written for the claim; "" when never reminded. */
  reminded?: string;
  /** The user whose open editor locks the claim for everyone else; "" when it is not locked. */
  lockedBy?: string;
  /** Its external reference, unique on the sheet regardless of case; "" when none. */
  ref?: string;
  /** Its tags: lower-cased, sorted, comma separated without spaces; "" when none. */
  tags?: string;
  /** The reason it was voided with, from the sheet's list of void reasons; "" when none. */
  voidReason?: string;
  /** Its comments, in the order written: `<user> on <date>: <text>`. */
  comments?: string[];
  /** The number of the bulk settle (batch) that settled it; "" when none (e.g. settled one at a time). */
  batch?: string;
  /** Its lines, in the order added: `<label> <qty> x <unit>`. With lines, its amount is their total. */
  lines?: string[];
  /** Where it stands among rate saves: a forward-only rate applies to it only when this is above the rate's forwardAfter. */
  mark?: number;
  /** A steward waived its late charge: from then on it bears none, whatever its overdue state. */
  waived?: boolean;
  /** Held: a mark only; a held claim counts in every total all the same. */
  held?: boolean;
  /** The people it is shared with, in the order added: each holder's person id and share (two decimals). */
  shares?: { personId: string; share: string }[];
  /** The user a steward assigned its review to; "" when none. */
  reviewAssigned?: string;
}

/** A claim's tags as a list, sorted. */
export function tagsOf(c: Claim): string[] {
  return c.tags ? c.tags.split(',') : [];
}

/** A claim's tags as shown: sorted, comma and space separated. */
export function shownTags(c: Claim): string {
  return tagsOf(c).join(', ');
}

export type ClaimStatus = 'DRAFT' | 'OPEN' | 'PENDING' | 'SETTLED' | 'VOID' | 'DELETED' | 'REVIEW';

/** A change of a claim's status, as the server's route names it. */
export type ClaimAction = 'open' | 'settle' | 'void' | 'approve' | 'reject' | 'resettle' | 'delete' | 'restore' | 'review';

/** Whether a claim is open: OPEN, or PENDING (settled above the clerk limit, awaiting a steward). */
export function isOpen(c: Claim): boolean {
  return c.status === 'OPEN' || c.status === 'PENDING';
}

/** Only OPEN, PENDING and SETTLED claims count toward claimed, due and every total. */
export function counts(c: Claim): boolean {
  return isOpen(c) || c.status === 'SETTLED';
}

/**
 * The status a claim had at the end of a day (yyyy-mm-dd), as its status log records it (each line dated the
 * sheet's today when the change was made); undefined when the claim had not been added by then.
 */
export function statusAt(c: Claim, end: string): ClaimStatus | undefined {
  let status: ClaimStatus | undefined;
  for (const line of c.log ?? []) {
    const m = /^(\S+) by .* on (\d{4}-\d{2}-\d{2}) due=\S*$/.exec(line);
    if (m && m[2] <= end) status = m[1] as ClaimStatus;
  }
  return status;
}

/**
 * The figure a claim shows and totals, in cents: the due fixed when it was settled; else the figure
 * bound at its person's last statement (a PENDING claim too); else its live due (null when
 * no rate applies).
 */
export function figure(c: Claim, live: () => number | null): number | null {
  if (c.status === 'SETTLED' && c.settledDue) return cents(c.settledDue);
  if (c.stated) return c.statedDue && c.statedDue !== 'n/a' ? cents(c.statedDue) : null;
  return live();
}

/** Whether the claim keeps a figure whatever the rates: one fixed at settling, or one bound at a statement. */
export function keepsFigure(c: Claim): boolean {
  return (
    (c.status === 'SETTLED' && !!c.settledDue) ||
    (c.stated && !!c.statedDue && c.statedDue !== 'n/a')
  );
}

/**
 * Whether a claim is deferred on the sheet's today: it is OPEN (or SETTLED while bound) with a deferred-until date
 * after today, and not bound by a statement. Until then it counts in no total, is not overdue, cannot be settled and
 * is left unbound by a statement. A claim a statement has bound keeps counting (and can be settled) while bound: its
 * deferral takes effect only once the binding ends.
 */
export function deferred(c: Claim, today: string): boolean {
  return (c.status === 'OPEN' || c.status === 'SETTLED') && !c.stated && !!c.deferredUntil && !!today && today < c.deferredUntil;
}

/** A date (yyyy-mm-dd) plus a number of days. */
function plusDays(date: string, days: number): string {
  return new Date(Date.parse(date + 'T00:00:00Z') + days * 86_400_000).toISOString().slice(0, 10);
}

/**
 * The claim's review day (yyyy-mm-dd): the sheet's today when it last went to REVIEW, from its status log; "" when
 * it never did.
 */
export function reviewDay(c: Claim): string {
  const line = [...(c.log ?? [])].reverse().find((l) => l.startsWith('REVIEW '));
  return line?.match(/ on (\d{4}-\d{2}-\d{2})/)?.[1] ?? '';
}

/**
 * Whether a claim is review-late: it is REVIEW, the sheet has a review SLA ("" for none: never late), and its review
 * day plus the SLA days is before the sheet's today.
 */
export function reviewLate(c: Claim, today: string, sla: string): boolean {
  if (c.status !== 'REVIEW' || !today || !/^\d+$/.test(sla ?? '')) return false;
  const day = reviewDay(c);
  return !!day && plusDays(day, parseInt(sla, 10)) < today;
}

/**
 * The claim's pending day (yyyy-mm-dd): the sheet's today when it last went to PENDING, from its status log; "" when
 * it never did.
 */
export function pendingDay(c: Claim): string {
  const line = [...(c.log ?? [])].reverse().find((l) => l.startsWith('PENDING '));
  return line?.match(/ on (\d{4}-\d{2}-\d{2})/)?.[1] ?? '';
}

/**
 * Whether a claim is pending-late: it is PENDING, the sheet has a pending SLA ("" for none: never late), and its
 * pending day plus the SLA days is before the sheet's today.
 */
export function pendingLate(c: Claim, today: string, sla: string): boolean {
  if (c.status !== 'PENDING' || !today || !/^\d+$/.test(sla ?? '')) return false;
  const day = pendingDay(c);
  return !!day && plusDays(day, parseInt(sla, 10)) < today;
}

/**
 * Whether a claim is overdue: it is OPEN or PENDING, not deferred, and its due-by (fixed when it was created) plus
 * its grace days (those of its person's grade in force on its date; 0 for none) is before the sheet's today.
 */
export function overdue(c: Claim, today: string, grace: number): boolean {
  return isOpen(c) && !!today && !deferred(c, today) && plusDays(c.dueBy, grace) < today;
}

/**
 * A claim's late charge in cents on its figure (null for none): when it is overdue, for each full 30 days it is
 * overdue, the late percent (in hundredths of a percent) in force on that boundary date (its due-by plus its grace
 * days, then plus 30, 60, 90 ... days) of the figure plus the charges of the boundaries before it (compounding),
 * each rounded like due, added up; a boundary whose percent is 0.00 adds nothing; else 0 (always 0 once waived).
 * It follows the sheet's today, except while the claim is bound by a statement (its bound figure has the charge as
 * shown then). A settled claim has it frozen in its due.
 */
export function lateCharge(
  c: Claim,
  fig: number | null,
  today: string,
  latePctOn: (date: string) => number,
  halfUp: boolean,
  grace: number,
): number {
  if (fig === null || isCorrection(c) || c.waived || !overdue(c, today, grace)) return 0;
  const dueBy = Date.parse(plusDays(c.dueBy, grace) + 'T00:00:00Z');
  const days = (Date.parse(today + 'T00:00:00Z') - dueBy) / 86_400_000;
  const periods = Math.floor(days / 30);
  let total = 0;
  for (let k = 1; k <= periods; k++) {
    const boundary = new Date(dueBy + 30 * k * 86_400_000).toISOString().slice(0, 10);
    const bp = latePctOn(boundary);
    if (bp !== 0) total += dueCents(fig + total, bp, halfUp);
  }
  return total;
}

/**
 * A claim's due in cents: its figure (null for none) raised first to at least the floor in force on its date
 * (`floorCents`), then its late charge worked out on that floored figure on top. A settled claim's fixed due and a correction take no floor. A claim bound by
 * a statement (not settled) shows its bound figure as it is: its due as shown then, late charge and floor included.
 */
export function dueWithCharge(
  c: Claim,
  fig: number | null,
  today: string,
  latePctOn: (date: string) => number,
  floorCents: number,
  halfUp: boolean,
  grace: number,
): number | null {
  if (fig === null) return null;
  if (c.stated && !(c.status === 'SETTLED' && c.settledDue)) return fig;
  if (isCorrection(c) || (c.status === 'SETTLED' && c.settledDue)) {
    return fig + lateCharge(c, fig, today, latePctOn, halfUp, grace);
  }
  const floored = Math.max(fig, floorCents);
  return floored + lateCharge(c, floored, today, latePctOn, halfUp, grace);
}

/** A correction is a claim with a negative amount: it has no floor and no late charge. */
export function isCorrection(c: Claim): boolean {
  return cents(c.amount) < 0;
}

export interface ClaimFields {
  amount: string;
  /** Blank takes the sheet's today. */
  date: string;
  note: string;
  /** For a correction (a negative amount): the number of the SETTLED claim it corrects. */
  corrects: string;
  /** The external reference (surrounding spaces removed; blank = none); refused when already used on the sheet. */
  ref: string;
  /** Comma separated tags: each trimmed and lower-cased, repeats dropped (blank = none). */
  tags: string;
}

/** An amount of 0.00 or more with up to two decimals. */
export const AMOUNT_PATTERN = /^\d+(\.\d{1,2})?$/;

/** A claim form's amount: up to two decimals, negative for a correction. */
export const CLAIM_AMOUNT_PATTERN = /^-?\d+(\.\d{1,2})?$/;

/** An amount ("12.5", "3.40", "-0.30") in whole cents. */
export function cents(amount: string): number {
  const t = amount.trim();
  const neg = t.startsWith('-');
  const [whole, frac = ''] = (neg ? t.slice(1) : t).split('.');
  const abs = Number(whole) * 100 + Number((frac + '00').slice(0, 2));
  return neg ? -abs : abs;
}

/** Whole cents as an amount with two decimals ("-0.30" for a negative). */
export function money(c: number): string {
  const abs = Math.abs(c);
  return `${c < 0 ? '-' : ''}${Math.floor(abs / 100)}.${String(abs % 100).padStart(2, '0')}`;
}

/** The claims on the active sheet, newest first. */
@Injectable({ providedIn: 'root' })
export class Claims {
  private readonly http = inject(HttpClient);
  private readonly people = inject(People);

  readonly list = signal<Claim[]>([]);

  /** The sheet's last bulk-settle batch as the store held it when the sheet was loaded ("" for none). */
  readonly sheetLastBatch = signal('');

  /** The number of the sheet's last bulk-settle batch (even once its claims left the sheet); "" when there has been none. */
  readonly lastBatch = computed(() => {
    const last = Math.max(Number(this.sheetLastBatch() || 0), ...this.list().map((c) => Number(c.batch || 0)));
    return last > 0 ? String(last) : '';
  });

  /** The active sheet's today (yyyy-mm-dd; "" with no sheet): it decides which claims are deferred. */
  readonly today = signal('');

  /** The ids of the claims ticked for a bulk action. */
  readonly selected = signal<ReadonlySet<string>>(new Set());

  /** Ticks or unticks a claim for a bulk action. */
  select(id: string, on: boolean): void {
    this.selected.update((s) => {
      const next = new Set(s);
      if (on) next.add(id);
      else next.delete(id);
      return next;
    });
  }

  /**
   * The claims that count toward the live totals: OPEN, PENDING and SETTLED, but not one left out as retired
   * (see leftOut), nor one deferred past the sheet's today.
   */
  private readonly counted = computed(() => {
    const today = this.today();
    return this.list().filter((c) => counts(c) && !deferred(c, today) && !this.leftOut(c, today));
  });

  /**
   * The claims that count toward claimed and the claimed-total: OPEN, PENDING and SETTLED, held or not (a hold
   * leaves only the due figures), but not one left out as retired (see retiredOut), nor one deferred past the
   * sheet's today.
   */
  private readonly claimedCounted = computed(() => {
    const today = this.today();
    return this.list().filter((c) => counts(c) && !deferred(c, today) && !this.retiredOut(c, today));
  });

  /** Whether a claim is left out as retired: open now, not bound by a statement, and its person's retirement date is reached on the sheet's today. */
  private retiredOut(c: Claim, today: string): boolean {
    if (!isOpen(c) || c.stated) return false;
    const person = this.people.list().find((p) => p.id === c.personId);
    return !!person?.retiredFrom && !!today && today >= person.retiredFrom;
  }

  /**
   * Whether a claim is left out of the live totals: only as retired (see retiredOut). A hold — the claim's or its
   * person's — leaves nothing out of any total; it only takes the person out of the pools' cuts.
   */
  private leftOut(c: Claim, today: string): boolean {
    return this.retiredOut(c, today);
  }

  /**
   * Whether a claim counts toward a period ending on a day (yyyy-mm-dd): the status it had at the end of that
   * day (see statusAt) is OPEN, PENDING or SETTLED, and the live rules do not leave it out — deferred past the
   * sheet's today, or left out as retired (see leftOut).
   */
  countsAtEnd(c: Claim, end: string): boolean {
    const status = statusAt(c, end);
    if (status !== 'OPEN' && status !== 'PENDING' && status !== 'SETTLED') return false;
    const today = this.today();
    if (deferred(c, today)) return false;
    return !this.leftOut(c, today);
  }

  /** Each person's claimed (held claims count; leaving out claims that correct another), in cents, by person id. */
  readonly claimedByPerson = computed(() => {
    const out = new Map<string, number>();
    for (const c of this.claimedCounted()) if (!c.corrects) out.set(c.personId, (out.get(c.personId) ?? 0) + cents(c.amount));
    return out;
  });

  /** Each person's number of claims per status, by person id. */
  readonly statusCountsByPerson = computed(() => {
    const out = new Map<string, Map<string, number>>();
    for (const c of this.list()) {
      const counts = out.get(c.personId) ?? new Map<string, number>();
      counts.set(c.status, (counts.get(c.status) ?? 0) + 1);
      out.set(c.personId, counts);
    }
    return out;
  });

  /** Each person's counted claims (OPEN and SETTLED), by person id. */
  readonly countedByPerson = computed(() => {
    const out = new Map<string, Claim[]>();
    for (const c of this.counted()) out.set(c.personId, [...(out.get(c.personId) ?? []), c]);
    return out;
  });

  /** Everyone's claimed (held claims count; leaving out claims that correct another) added up, in cents. */
  readonly total = computed(() => this.claimedCounted().reduce((s, c) => (c.corrects ? s : s + cents(c.amount)), 0));

  /**
   * Whether a claim's live figures (the rate step and the late charge) round half up: the date that
   * decides — for a correction, the date of the claim of the same person it corrects; else its own —
   * is before the policy date (yyyy-mm-dd). On or after it they round half to even.
   */
  roundsHalfUp(c: Claim, policyDate: string): boolean {
    let date = c.date;
    if (c.corrects) {
      const corrected = this.list().find((o) => o.personId === c.personId && o.number === c.corrects);
      if (corrected) date = corrected.date;
    }
    return date < policyDate;
  }

  /** The tags ever given to a claim on the sheet, as last read from the store. */
  readonly storedTags = signal<string[]>([]);

  /** Every tag ever used on the sheet, sorted: those read from the store and those the claims shown carry. */
  readonly usedTags = computed(() => {
    const all = new Set(this.storedTags());
    for (const c of this.list()) for (const t of tagsOf(c)) all.add(t);
    return [...all].sort();
  });

  /** Reads the tags ever used on a sheet from the store (without showing them). */
  fetchTags(sheetId: string, user: string): Promise<string[]> {
    return firstValueFrom(
      this.http.get<string[]>(`/api/sheets/${encodeURIComponent(sheetId)}/tags`, {
        headers: headers(user),
      }),
    );
  }

  /** Reads a sheet's claims from the store (without showing them). */
  fetch(sheetId: string, user: string): Promise<Claim[]> {
    return firstValueFrom(
      this.http.get<Claim[]>(`/api/sheets/${encodeURIComponent(sheetId)}/claims`, {
        headers: headers(user),
      }),
    );
  }

  /** Re-reads the sheet's claims from the store and shows them. */
  async reload(sheetId: string, user: string): Promise<void> {
    this.list.set(await this.fetch(sheetId, user));
  }

  /**
   * Opens the ticked claims together, in list order; each that cannot be opened is left as it is. Shows the
   * claims as they now are, unticks them all and gives back how many were opened and refused.
   */
  async bulkOpen(sheetId: string, user: string): Promise<{ opened: number; refused: number }> {
    const ids = [...this.selected()];
    const result = await firstValueFrom(
      this.http.post<{ opened: number; refused: number }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/claims/bulk-open`,
        { ids },
        { headers: headers(user) },
      ),
    );
    this.selected.set(new Set());
    await this.reload(sheetId, user);
    return result;
  }

  /**
   * Settles the ticked claims together, in list order, by the rules of settling one (a claim above a clerk's
   * limit goes to PENDING and counts as settled); each that cannot be settled is left as it is. Shows the
   * claims as they now are, unticks them all and gives back how many were settled and refused.
   */
  async bulkSettle(sheetId: string, user: string): Promise<{ settled: number; refused: number }> {
    const ids = [...this.selected()];
    const result = await firstValueFrom(
      this.http.post<{ settled: number; refused: number }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/claims/bulk-settle`,
        { ids },
        { headers: headers(user) },
      ),
    );
    this.selected.set(new Set());
    await this.reload(sheetId, user);
    return result;
  }

  /**
   * Moves the ticked claims to the person together, in list order, by the rules of moving one; each that cannot
   * be moved is left as it is. Shows the claims as they now are, unticks them all and gives back how many were
   * moved and refused.
   */
  async bulkReassign(sheetId: string, user: string, personId: string): Promise<{ reassigned: number; refused: number }> {
    const ids = [...this.selected()];
    const result = await firstValueFrom(
      this.http.post<{ reassigned: number; refused: number }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/claims/bulk-reassign`,
        { ids, personId },
        { headers: headers(user) },
      ),
    );
    this.selected.set(new Set());
    await this.reload(sheetId, user);
    return result;
  }

  /**
   * Re-dates the ticked claims together to the date (blank: the sheet's today), in list order, by the rules of
   * re-dating one; each that cannot be re-dated is left as it is. Shows the claims as they now are, unticks them
   * all and gives back how many were re-dated and refused.
   */
  async bulkRedate(sheetId: string, user: string, date: string): Promise<{ redated: number; refused: number }> {
    const ids = [...this.selected()];
    const result = await firstValueFrom(
      this.http.post<{ redated: number; refused: number }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/claims/bulk-redate`,
        { ids, date },
        { headers: headers(user) },
      ),
    );
    this.selected.set(new Set());
    await this.reload(sheetId, user);
    return result;
  }

  /**
   * Voids the ticked claims together with the reason (blank when none), in list order, by the rules of voiding
   * one; each that cannot be voided is left as it is. Shows the claims as they now are, unticks them all and gives
   * back how many were voided and refused.
   */
  async bulkVoid(sheetId: string, user: string, reason: string): Promise<{ voided: number; refused: number }> {
    const ids = [...this.selected()];
    const result = await firstValueFrom(
      this.http.post<{ voided: number; refused: number }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/claims/bulk-void`,
        { ids, reason },
        { headers: headers(user) },
      ),
    );
    this.selected.set(new Set());
    await this.reload(sheetId, user);
    return result;
  }

  /** Adds a claim to a person; rejects (and changes nothing) when refused. */
  async add(sheetId: string, user: string, personId: string, f: ClaimFields): Promise<void> {
    const claim = await firstValueFrom(
      this.http.post<Claim>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${encodeURIComponent(personId)}/claims`,
        f,
        { headers: headers(user) },
      ),
    );
    this.list.update((l) => [claim, ...l]);
  }

  /**
   * Quick-adds a DRAFT claim of the amount, dated the sheet's today, for the person with the name (added
   * with grade A when not on the sheet); rejects (and changes nothing) when refused. Shows the claim and
   * gives back its person.
   */
  async quickAdd(sheetId: string, user: string, f: { name: string; amount: string }): Promise<Person> {
    const made = await firstValueFrom(
      this.http.post<{ person: Person; claim: Claim }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/quick-add`,
        f,
        { headers: headers(user) },
      ),
    );
    this.list.update((l) => [made.claim, ...l]);
    return made.person;
  }

  /**
   * Pastes lines of name,amount,date,note: per line an OPEN claim for the named person (a matching DRAFT is
   * updated and opened instead), all or none; rejects (and changes nothing) when any line or opening is refused.
   * Shows the claims and gives back how many lines went through.
   */
  async paste(sheetId: string, user: string, text: string): Promise<number> {
    const result = await firstValueFrom(
      this.http.post<{ added: number }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/claims/paste`,
        { text },
        { headers: headers(user) },
      ),
    );
    await this.reload(sheetId, user);
    return result.added;
  }

  /** Saves a claim's amount, date, note, the number it corrects and its reference; rejects (and changes nothing) when refused. */
  async edit(sheetId: string, user: string, id: string, f: ClaimFields): Promise<void> {
    const claim = await firstValueFrom(
      this.http.put<Claim>(
        `/api/sheets/${encodeURIComponent(sheetId)}/claims/${encodeURIComponent(id)}`,
        f,
        { headers: headers(user) },
      ),
    );
    this.list.update((l) => l.map((c) => (c.id === claim.id ? claim : c)));
  }

  /**
   * Opens a claim's editor: locks the claim for every other user until it is saved or cancelled, or the sheet's
   * today changes; rejects (and locks nothing) when refused.
   */
  async lock(sheetId: string, user: string, id: string): Promise<Claim> {
    const claim = await firstValueFrom(
      this.http.post<Claim>(
        `/api/sheets/${encodeURIComponent(sheetId)}/claims/${encodeURIComponent(id)}/lock`,
        null,
        { headers: headers(user) },
      ),
    );
    this.list.update((l) => l.map((c) => (c.id === claim.id ? claim : c)));
    return claim;
  }

  /** Cancels a claim's editor: releases the lock the user holds on it. */
  async unlock(sheetId: string, user: string, id: string): Promise<void> {
    const claim = await firstValueFrom(
      this.http.post<Claim>(
        `/api/sheets/${encodeURIComponent(sheetId)}/claims/${encodeURIComponent(id)}/unlock`,
        null,
        { headers: headers(user) },
      ),
    );
    this.list.update((l) => l.map((c) => (c.id === claim.id ? claim : c)));
  }

  /**
   * Moves a claim to another person on the sheet; rejects (and changes nothing) when refused. Re-reads the
   * claims so the moved claim lists as its new person's newest.
   */
  async reassign(sheetId: string, user: string, id: string, personId: string): Promise<void> {
    await firstValueFrom(
      this.http.post<Claim>(
        `/api/sheets/${encodeURIComponent(sheetId)}/claims/${encodeURIComponent(id)}/reassign`,
        { personId },
        { headers: headers(user) },
      ),
    );
    await this.reload(sheetId, user);
  }

  /**
   * Splits an amount off an OPEN claim into a new OPEN claim; rejects (and changes nothing) when refused. Re-reads
   * the claims so the original's new amount and the new claim (newest first) show.
   */
  async split(sheetId: string, user: string, id: string, amount: string): Promise<void> {
    await firstValueFrom(
      this.http.post<Claim>(
        `/api/sheets/${encodeURIComponent(sheetId)}/claims/${encodeURIComponent(id)}/split`,
        { amount },
        { headers: headers(user) },
      ),
    );
    await this.reload(sheetId, user);
  }

  /**
   * Part-settles an OPEN claim: splits the amount off it and settles the new claim at once (PENDING above the
   * clerk limit); rejects (and changes nothing) when refused. Re-reads the claims so both show.
   */
  async settlePart(sheetId: string, user: string, id: string, amount: string): Promise<void> {
    await firstValueFrom(
      this.http.post<Claim>(
        `/api/sheets/${encodeURIComponent(sheetId)}/claims/${encodeURIComponent(id)}/settle-part`,
        { amount },
        { headers: headers(user) },
      ),
    );
    await this.reload(sheetId, user);
  }

  /**
   * Defers an OPEN claim until a date after the sheet's today; rejects (and changes nothing) when refused. Re-reads
   * the claims so a statement unbinding it shows.
   */
  async defer(sheetId: string, user: string, id: string, until: string): Promise<void> {
    const claim = await firstValueFrom(
      this.http.post<Claim>(
        `/api/sheets/${encodeURIComponent(sheetId)}/claims/${encodeURIComponent(id)}/defer`,
        { until },
        { headers: headers(user) },
      ),
    );
    this.list.update((l) => l.map((c) => (c.id === claim.id ? claim : c)));
  }

  /**
   * Reminds an OPEN or PENDING claim on the sheet's today; rejects (and changes nothing) when refused — a claim in
   * any other status, or one already reminded today.
   */
  async remind(sheetId: string, user: string, id: string): Promise<void> {
    const claim = await firstValueFrom(
      this.http.post<Claim>(
        `/api/sheets/${encodeURIComponent(sheetId)}/claims/${encodeURIComponent(id)}/remind`,
        {},
        { headers: headers(user) },
      ),
    );
    this.list.update((l) => l.map((c) => (c.id === claim.id ? claim : c)));
  }

  /**
   * A steward waives an OPEN or PENDING claim's late charge; rejects (and changes nothing) when refused — anyone
   * but a steward, a claim in any other status, or one already waived.
   */
  async waive(sheetId: string, user: string, id: string): Promise<void> {
    const claim = await firstValueFrom(
      this.http.post<Claim>(
        `/api/sheets/${encodeURIComponent(sheetId)}/claims/${encodeURIComponent(id)}/waive`,
        {},
        { headers: headers(user) },
      ),
    );
    this.list.update((l) => l.map((c) => (c.id === claim.id ? claim : c)));
  }

  /**
   * Holds an OPEN or PENDING claim, or releases it when held; rejects (and changes nothing) when refused — a viewer,
   * or a claim in any other status.
   */
  async hold(sheetId: string, user: string, id: string): Promise<void> {
    const claim = await firstValueFrom(
      this.http.post<Claim>(
        `/api/sheets/${encodeURIComponent(sheetId)}/claims/${encodeURIComponent(id)}/hold`,
        {},
        { headers: headers(user) },
      ),
    );
    this.list.update((l) => l.map((c) => (c.id === claim.id ? claim : c)));
  }

  /**
   * Shares a claim with another person on the sheet; rejects (and changes nothing) when refused — the claim's own
   * person, a person already holding a share, shares totalling more than 100.00, a share not more than 0.00, or a
   * SETTLED, VOID or DELETED claim.
   */
  async share(sheetId: string, user: string, id: string, personId: string, share: string): Promise<void> {
    const claim = await firstValueFrom(
      this.http.post<Claim>(
        `/api/sheets/${encodeURIComponent(sheetId)}/claims/${encodeURIComponent(id)}/share`,
        { personId, share },
        { headers: headers(user) },
      ),
    );
    this.list.update((l) => l.map((c) => (c.id === claim.id ? claim : c)));
  }

  /** Comments a claim; rejects (and changes nothing) when refused — an empty comment, a viewer, an archived sheet. */
  async comment(sheetId: string, user: string, id: string, text: string): Promise<void> {
    const claim = await firstValueFrom(
      this.http.post<Claim>(
        `/api/sheets/${encodeURIComponent(sheetId)}/claims/${encodeURIComponent(id)}/comment`,
        { text },
        { headers: headers(user) },
      ),
    );
    this.list.update((l) => l.map((c) => (c.id === claim.id ? claim : c)));
  }

  /**
   * Adds a line to a DRAFT claim (its amount becomes its lines added up); rejects (and changes nothing) when
   * refused — an invalid line, a claim that is not a DRAFT, in a closed period or locked by another user. Re-reads
   * the claims so every figure follows the new amount.
   */
  async addLine(sheetId: string, user: string, id: string, line: { label: string; qty: string; unit: string }): Promise<void> {
    await firstValueFrom(
      this.http.post<Claim>(
        `/api/sheets/${encodeURIComponent(sheetId)}/claims/${encodeURIComponent(id)}/lines`,
        line,
        { headers: headers(user) },
      ),
    );
    await this.reload(sheetId, user);
  }

  /**
   * A steward sets a DRAFT, OPEN or PENDING claim's due-by directly (it stays as set: a later holiday does not move
   * it); rejects (and changes nothing) when refused. Re-reads the claims so its due-by, period and figures show.
   */
  async setDueBy(sheetId: string, user: string, id: string, dueBy: string): Promise<void> {
    await firstValueFrom(
      this.http.post<Claim>(
        `/api/sheets/${encodeURIComponent(sheetId)}/claims/${encodeURIComponent(id)}/due-by`,
        { dueBy },
        { headers: headers(user) },
      ),
    );
    await this.reload(sheetId, user);
  }

  /**
   * A steward re-dates an OPEN or PENDING claim; rejects (and changes nothing) when refused. Re-reads the claims
   * so its new date, period and number show.
   */
  async redate(sheetId: string, user: string, id: string, date: string): Promise<void> {
    await firstValueFrom(
      this.http.post<Claim>(
        `/api/sheets/${encodeURIComponent(sheetId)}/claims/${encodeURIComponent(id)}/redate`,
        { date },
        { headers: headers(user) },
      ),
    );
    await this.reload(sheetId, user);
  }

  /**
   * A steward assigns a REVIEW claim's review to a user; rejects (and changes nothing) when refused. Re-reads the
   * claims so the assignment shows.
   */
  async assignReview(sheetId: string, user: string, id: string, assignee: string): Promise<void> {
    await firstValueFrom(
      this.http.post<Claim>(
        `/api/sheets/${encodeURIComponent(sheetId)}/claims/${encodeURIComponent(id)}/review-assign`,
        { user: assignee },
        { headers: headers(user) },
      ),
    );
    await this.reload(sheetId, user);
  }

  /**
   * Adds a proof of a kind (receipt or photo; "" none chosen: a receipt) to a claim (not a SETTLED or VOID one, nor one in a closed period); rejects (and changes nothing)
   * when refused.
   */
  async addProof(sheetId: string, user: string, id: string, kind = ''): Promise<void> {
    const claim = await firstValueFrom(
      this.http.post<Claim>(
        `/api/sheets/${encodeURIComponent(sheetId)}/claims/${encodeURIComponent(id)}/proof`,
        { kind },
        { headers: headers(user) },
      ),
    );
    this.list.update((l) => l.map((c) => (c.id === claim.id ? claim : c)));
  }

  /**
   * Changes a claim's status (a rejection with its reason typed, a void with its reason chosen); rejects (and changes nothing) when its status
   * does not allow it.
   */
  async act(sheetId: string, user: string, id: string, action: ClaimAction, reason?: string): Promise<void> {
    const claim = await firstValueFrom(
      this.http.post<Claim>(
        `/api/sheets/${encodeURIComponent(sheetId)}/claims/${encodeURIComponent(id)}/${action}`,
        action === 'reject' || action === 'void'
          ? { reason: reason ?? '' }
          : action === 'settle' && reason
            ? { on: reason }
            : null,
        { headers: headers(user) },
      ),
    );
    this.list.update((l) => l.map((c) => (c.id === claim.id ? claim : c)));
  }
}

function headers(user: string): HttpHeaders {
  return new HttpHeaders({ 'X-User': user });
}
