import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Grade } from './people';

export interface Rate {
  grade: Grade;
  /** A percent with two decimals, e.g. "12.50". */
  pct: string;
  /** The date (yyyy-mm-dd) the rate is in force from; "" from the beginning of time. */
  from: string;
  /** The date (yyyy-mm-dd) the rate applies through; "" with no end. */
  to: string;
  /** How many versions the grade and from-date's rate has; this one, the newest, is in force. */
  version: number;
  /**
   * Set on a forward-only rate (saved with a from-date on or after the sheet's today): it applies only to claims
   * whose added mark is above this. Absent or null: it applies to every claim.
   */
  forwardAfter?: number | null;
  /** The version this one replaced, which still applies to the claims a forward-only version does not; null when none. */
  older?: Rate | null;
}

/** The newest of a rate's versions that applies to a claim with this added mark (undefined: any claim); undefined when none does. */
function versionFor(rate: Rate, mark: number | undefined): Rate | undefined {
  for (let r: Rate | null | undefined = rate; r; r = r.older) {
    if (mark === undefined || r.forwardAfter == null || mark > r.forwardAfter) return r;
  }
  return undefined;
}

/** A from-date: blank (from the beginning of time) or yyyy-mm-dd. */
export const FROM_PATTERN = /^(\d{4}-\d{2}-\d{2})?$/;

/** A percent of 0.00 or more with up to two decimals. */
export const PCT_PATTERN = /^\d{1,7}(\.\d{1,2})?$/;

/** A percent ("12.5") in hundredths of a percent (1250). */
export function basisPoints(pct: string): number {
  const [whole, frac = ''] = pct.trim().split('.');
  return Number(whole) * 100 + Number((frac + '00').slice(0, 2));
}

/**
 * What is due on an amount in cents at a rate in hundredths of a percent, in cents: the amount
 * times the rate divided by 100, rounded to the cent — half up (a half goes away from zero) when
 * `halfUp`, else half to even (a half goes to the even cent).
 */
export function dueCents(amountCents: number, rateBp: number, halfUp = false): number {
  const product = BigInt(amountCents) * BigInt(rateBp);
  const sign = product < 0n ? -1n : 1n;
  const abs = sign * product;
  let q = abs / 10000n;
  const r = abs % 10000n;
  if (r > 5000n || (r === 5000n && (halfUp || q % 2n === 1n))) q += 1n;
  return Number(sign * q);
}

/**
 * A holder's part of an unsettled shared claim in cents: the amount times their share divided by 100, times the
 * rate of their own grade divided by 100 (both in hundredths of a percent), rounded like the claim.
 */
export function holderPartCents(amountCents: number, shareBp: number, rateBp: number, halfUp = false): number {
  const product = BigInt(amountCents) * BigInt(shareBp) * BigInt(rateBp);
  const sign = product < 0n ? -1n : 1n;
  const abs = sign * product;
  const d = 100_000_000n;
  let q = abs / d;
  const r = abs % d;
  if (r * 2n > d || (r * 2n === d && (halfUp || q % 2n === 1n))) q += 1n;
  return Number(sign * q);
}

/** The sheet's rate for each grade; a grade with no rate is absent. */
@Injectable({ providedIn: 'root' })
export class Rates {
  private readonly http = inject(HttpClient);

  readonly list = signal<Rate[]>([]);

  /**
   * The rates of the sheet's parent sheets, one list per level, the parent first (up to three levels up); then, for
   * a cloned sheet, the sheet it was cloned from and, in the same way, that sheet's parents and source.
   */
  readonly inherited = signal<Rate[][]>([]);

  /** The rates, by grade then from-date (the one from the beginning of time first). */
  readonly sorted = computed(() =>
    [...this.list()].sort((a, b) => a.grade.localeCompare(b.grade) || a.from.localeCompare(b.from)),
  );

  /**
   * A grade's rate in force on a date (yyyy-mm-dd): the one with the latest from-date on or before
   * it, unless that one's to-date is before the date; when none of the sheet's own applies, the
   * nearest parent sheet's rate for the grade and date; undefined when none applies.
   */
  inForce(grade: Grade, date: string, mark?: number): Rate | undefined {
    for (const level of [this.list(), ...this.inherited()]) {
      const r = inForceAmong(level, grade, date, mark);
      if (r) return r;
    }
    return undefined;
  }

  /**
   * A claim's rate figure on an amount in cents at a grade's rate in force on a date, in cents (no floor:
   * the floor is applied last, over the figure plus its late charge); null when no rate applies. It rounds
   * half up when `halfUp`, else half to even. Given the claim's added mark, a forward-only rate saved after the
   * claim was added is passed over for the version before it (or left out when it has none).
   */
  due(amountCents: number, grade: Grade, date: string, halfUp: boolean, mark?: number): number | null {
    const r = this.inForce(grade, date, mark);
    return r === undefined ? null : dueCents(amountCents, basisPoints(r.pct), halfUp);
  }

  /** Reads the rates of a sheet's parent sheets from the store, parent first (without showing them). */
  fetchInherited(sheetId: string, user: string): Promise<Rate[][]> {
    return firstValueFrom(
      this.http.get<Rate[][]>(`/api/sheets/${encodeURIComponent(sheetId)}/inherited-rates`, {
        headers: headers(user),
      }),
    );
  }

  /** Reads a sheet's rates from the store (without showing them). */
  fetch(sheetId: string, user: string): Promise<Rate[]> {
    return firstValueFrom(
      this.http.get<Rate[]>(`/api/sheets/${encodeURIComponent(sheetId)}/rates`, {
        headers: headers(user),
      }),
    );
  }

  /** Sets a grade's rate from a from-date ("" from the start) through a to-date ("" no end), replacing one already there; rejects (and changes nothing) when refused. */
  async set(sheetId: string, user: string, grade: Grade, pct: string, from: string, to: string): Promise<void> {
    const rate = await firstValueFrom(
      this.http.put<Rate>(
        `/api/sheets/${encodeURIComponent(sheetId)}/rates/${encodeURIComponent(grade)}`,
        { pct, from, to },
        { headers: headers(user) },
      ),
    );
    this.list.update((l) => [...l.filter((r) => r.grade !== rate.grade || r.from !== rate.from), rate]);
  }

  /**
   * Withdraws the newest version of a grade's rate from a from-date ("" from the start), steward only: the version
   * before it applies again, or the rate is gone when there is none. Shows the rates as they now are; rejects (and
   * changes nothing) when refused.
   */
  async withdraw(sheetId: string, user: string, grade: Grade, from: string): Promise<void> {
    await firstValueFrom(
      this.http.post<Rate>(
        `/api/sheets/${encodeURIComponent(sheetId)}/rates/${encodeURIComponent(grade)}/withdraw`,
        { from },
        { headers: headers(user) },
      ),
    );
    this.list.set(await this.fetch(sheetId, user));
  }

  /**
   * Imports lines of grade,rate,from,to: each set in order as the rate form sets one, all or none; rejects (and
   * changes nothing) when any line is refused. Shows the rates as they now are and gives back how many were set.
   */
  async importRates(sheetId: string, user: string, text: string): Promise<number> {
    const result = await firstValueFrom(
      this.http.post<{ set: number }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/rates/import`,
        { text },
        { headers: headers(user) },
      ),
    );
    this.list.set(await this.fetch(sheetId, user));
    return result.set;
  }
}

/** A grade's rate in force on a date among these rates only (see Rates.inForce). */
function inForceAmong(rates: Rate[], grade: Grade, date: string, mark?: number): Rate | undefined {
  let best: Rate | undefined;
  for (const newest of rates) {
    const r = versionFor(newest, mark);
    if (!r || r.grade !== grade || r.from > date) continue;
    if (!best || r.from > best.from) best = r;
  }
  return best && best.to && best.to < date ? undefined : best;
}

function headers(user: string): HttpHeaders {
  return new HttpHeaders({ 'X-User': user });
}
