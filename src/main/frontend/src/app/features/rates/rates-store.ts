import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

export interface Rate {
  grade: string;
  /** The percent with two decimals, as the store holds it. */
  pct: string;
  /** yyyy-mm-dd the rate is in force from; null for the beginning of time. */
  from: string | null;
  /** yyyy-mm-dd the rate applies through; null for no end. */
  to: string | null;
  /** How many versions the rate has; the newest is the one in force. */
  version: number;
  /** When it was saved, a value of the sequence claims are added by; null when not known. */
  seq?: number | null;
  /**
   * Whether it is forward-only: saved with a from-date on or after the sheet's today, it applies only to
   * claims added after it was saved (claims already on the sheet keep the rates that applied to them).
   */
  forward?: boolean;
  /** The earlier sets of the same grade and from-date, oldest first: claims added before this one keep them. */
  earlier?: RateSet[];
}

/** An earlier set of a rate: its percent, to-date, when it was saved and whether it was forward-only. */
export interface RateSet {
  pct: string;
  to: string | null;
  seq: number;
  forward: boolean;
}

/** When a claim was added: a forward-only rate saved after it does not apply to it (null: every rate does). */
export interface Added {
  seq?: number | null;
}

/** Whether a set saved at the sequence value applies to the claim (forward-only sets only to claims added after it). */
function appliesTo(forward: boolean | undefined, seq: number | null | undefined, claim: Added | undefined): boolean {
  if (!forward || claim?.seq == null || seq == null) return true;
  return seq < claim.seq;
}

/**
 * The rates as they apply to a claim: each rate's newest set that applies to it, or an earlier one when
 * a forward-only set saved after the claim was added replaced it; left out when none applies.
 */
function applyingTo(rates: Rate[], claim: Added | undefined): Rate[] {
  if (claim?.seq == null) return rates;
  const out: Rate[] = [];
  for (const r of rates) {
    if (appliesTo(r.forward, r.seq, claim)) {
      out.push(r);
      continue;
    }
    const earlier = [...(r.earlier ?? [])].reverse().find((e) => appliesTo(e.forward, e.seq, claim));
    if (earlier) out.push({ ...r, pct: earlier.pct, to: earlier.to, seq: earlier.seq, forward: earlier.forward });
  }
  return out;
}

/** A from-date as yyyy-mm-dd. */
export const FROM = /^\d{4}-\d{2}-\d{2}$/;

/** A percent of 0.00 or more with at most two decimals. */
export const PCT = /^\d{1,7}(\.\d{1,2})?$/;

/** Shown for a due that cannot be worked out because its grade has no rate. */
export const NA = 'n/a';

/** A two-decimal value in hundredths, exactly. */
export function hundredths(value: string): bigint {
  const negative = value.startsWith('-');
  const [whole, frac = ''] = (negative ? value.slice(1) : value).split('.');
  const abs = BigInt(whole) * 100n + BigInt((frac + '00').slice(0, 2));
  return negative ? -abs : abs;
}

/** Hundredths as a value with two decimals. */
export function fixed2(total: bigint): string {
  const abs = total < 0n ? -total : total;
  return `${total < 0n ? '-' : ''}${abs / 100n}.${String(abs % 100n).padStart(2, '0')}`;
}

/**
 * The due on an amount in cents at a rate in hundredths of a percent, in cents: the amount times
 * the rate divided by 100, rounded half to even to whole cents (1.025 -> 1.02, 1.035 -> 1.04); a
 * negative amount (a correction) rounds the same way below zero. With `halfUp` a half rounds away
 * from zero instead (1.025 -> 1.03): a claim dated before the sheet's policy date rounds so.
 */
export function dueCents(amountCents: bigint, rateHundredths: bigint, halfUp = false): bigint {
  if (amountCents < 0n) return -dueCents(-amountCents, rateHundredths, halfUp);
  const product = amountCents * rateHundredths;
  const q = product / 10000n;
  const r = product % 10000n;
  if (r > 5000n || (r === 5000n && (halfUp || q % 2n === 1n))) return q + 1n;
  return q;
}

/** The rate for each grade on the active sheet, as the store holds them. */
@Injectable({ providedIn: 'root' })
export class RatesStore {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  /** Every rate on the sheet, by grade and then from-date (no from-date first). */
  readonly rates = signal<Rate[]>([]);
  /**
   * The rates set on each of the sheet's ancestors, parent first (up to three levels), then, for a cloned
   * sheet, on the sheet it was cloned from and its own fallbacks: a grade with no rate in force on the
   * sheet on a date falls back on them in turn.
   */
  readonly inherited = signal<Rate[][]>([]);
  /** Each grade's rate in force on the sheet's today, in hundredths of a percent; absent when none is. */
  readonly byGrade = computed(() => {
    const today = this.session.today() ?? '';
    const map = new Map<string, bigint>();
    const grades = [...this.rates(), ...this.inherited().flat()].map((r) => r.grade);
    for (const g of new Set(grades)) {
      const rate = this.inForce(g, today);
      if (rate) map.set(g, hundredths(rate.pct));
    }
    return map;
  });
  private loads = 0;

  /**
   * The grade's rate in force on a date (yyyy-mm-dd): the one whose from-date is the latest on or
   * before it, a rate with no from-date applying from the beginning of time; undefined when none does,
   * or when that rate's to-date is before the date (a rate applies through its to-date). When the sheet
   * has none in force, the parent's rate for the grade and date is used, then the parent's parent, and so on.
   */
  inForce(grade: string, date: string, claim?: Added): Rate | undefined {
    for (const list of [this.rates(), ...this.inherited()]) {
      const rate = RatesStore.inForceIn(applyingTo(list, claim), grade, date);
      if (rate) return rate;
    }
    return undefined;
  }

  /** The grade's rate in force on a date among the rates of one sheet; undefined when none is. */
  private static inForceIn(rates: Rate[], grade: string, date: string): Rate | undefined {
    let best: Rate | undefined;
    for (const r of rates) {
      if (r.grade !== grade || (r.from !== null && r.from > date)) continue;
      if (!best || (best.from ?? '') < (r.from ?? '')) best = r;
    }
    return best && (best.to === null || best.to >= date) ? best : undefined;
  }

  /**
   * The grade's rate in force on a date in hundredths of a percent, or null when none is. Given a claim,
   * the rate that applies to it: a forward-only rate saved after the claim was added does not.
   */
  rateOn(grade: string, date: string, claim?: Added): bigint | null {
    const rate = this.inForce(grade, date, claim);
    return rate ? hundredths(rate.pct) : null;
  }

  /** The grade's rate in force on the sheet's today with two decimals, or n/a when none is. */
  current(grade: string): string {
    return this.inForce(grade, this.session.today() ?? '')?.pct ?? NA;
  }

  /** The grade's rate in force on the first day of a month (yyyy-mm) with two decimals, or n/a when none is. */
  monthRate(grade: string, month: string): string {
    return this.inForce(grade, `${month}-01`)?.pct ?? NA;
  }

  /** Re-reads the rates of a sheet from the store. */
  async load(sheetId: string): Promise<void> {
    const load = ++this.loads;
    this.rates.set([]);
    this.inherited.set([]);
    const [rates, inherited] = await Promise.all([
      firstValueFrom(this.http.get<Rate[]>(`/api/sheets/${encodeURIComponent(sheetId)}/rates`)),
      firstValueFrom(this.http.get<Rate[][]>(`/api/sheets/${encodeURIComponent(sheetId)}/inherited-rates`)),
    ]);
    if (load === this.loads) {
      this.rates.set(rates);
      this.inherited.set(inherited);
    }
  }

  /** Re-reads the rates of the sheet's ancestors from the store (after its parent changes). */
  async loadInherited(sheetId: string): Promise<void> {
    const load = this.loads;
    const inherited = await firstValueFrom(
      this.http.get<Rate[][]>(`/api/sheets/${encodeURIComponent(sheetId)}/inherited-rates`),
    );
    if (load === this.loads && this.session.sheetId() === sheetId) this.inherited.set(inherited);
  }

  /**
   * Sets the grade's rate from a from-date (null for the beginning of time) through a to-date (null
   * for no end), replacing any from then.
   */
  async set(grade: string, pct: string, from: string | null, to: string | null = null): Promise<void> {
    const sheetId = this.session.sheetId();
    const user = this.session.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    const rate = await this.send(
      this.http.put<Rate>(
        `/api/sheets/${encodeURIComponent(sheetId)}/rates/${encodeURIComponent(grade)}`,
        { user, pct, from, to },
      ),
    );
    if (this.session.sheetId() === sheetId) {
      this.rates.update((list) =>
        [...list.filter((r) => r.grade !== rate.grade || r.from !== rate.from), rate].sort(
          (a, b) => a.grade.localeCompare(b.grade) || (a.from ?? '').localeCompare(b.from ?? ''),
        ),
      );
    }
  }

  /**
   * Withdraws the newest version of the grade's rate from a from-date (null for the beginning of time):
   * the version before it applies again; with none the rate is gone. A steward only.
   */
  async withdraw(grade: string, from: string | null): Promise<void> {
    const sheetId = this.session.sheetId();
    const user = this.session.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    const rates = await this.send(
      this.http.post<Rate[]>(
        `/api/sheets/${encodeURIComponent(sheetId)}/rates/${encodeURIComponent(grade)}/withdraw`,
        { user, from },
      ),
    );
    if (this.session.sheetId() === sheetId) this.rates.set(rates);
  }

  /**
   * Imports lines of grade,rate,from,to, each set as the rate form would; all or nothing. Re-reads the
   * sheet's rates afterwards. Resolves to how many were set.
   */
  async importRates(text: string): Promise<number> {
    const sheetId = this.session.sheetId();
    const user = this.session.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    const result = await this.send(
      this.http.post<{ set: number }>(`/api/sheets/${encodeURIComponent(sheetId)}/import-rates`, { user, text }),
    );
    if (this.session.sheetId() === sheetId) {
      const rates = await firstValueFrom(this.http.get<Rate[]>(`/api/sheets/${encodeURIComponent(sheetId)}/rates`));
      if (this.session.sheetId() === sheetId) this.rates.set(rates);
    }
    return result.set;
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
