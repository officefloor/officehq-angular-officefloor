import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Grade } from './people.service';

export interface Rate {
  grade: Grade;
  /** A percent with two decimals, e.g. "12.50". */
  rate: string;
  /** The date (yyyy-mm-dd) it is in force from; null when it applies from the beginning of time. */
  from: string | null;
  /** The last date (yyyy-mm-dd) it applies through; null when it has no end. */
  to: string | null;
  /** How many versions the rate has (the newest is the one in force); absent where not known. */
  version?: number | null;
  /**
   * Among the rates in force: the ids of the claims the rate prices are above this (null/absent: no bound). A
   * forward-only rate prices only the claims added after it was saved.
   */
  claimsAfter?: number | null;
  /** Among the rates in force: the ids of the claims the rate prices are at most this; null/absent for the rates in force now. */
  claimsThrough?: number | null;
}

/**
 * Whether the rate is one of those pricing the claim with id `claimId` (absent: the rates in force now, which
 * the rates panel, the preview and the calendar show).
 */
function pricesClaim(r: Rate, claimId?: string): boolean {
  if (claimId === undefined) return r.claimsThrough == null;
  const id = Number(claimId);
  return (r.claimsAfter == null || id > r.claimsAfter) && (r.claimsThrough == null || id <= r.claimsThrough);
}

/** A rate preview: claims whose due would differ, and new due minus current due (two decimals). */
export interface RatePreview {
  count: number;
  diff: string;
}

/**
 * The rate in force on `date` (yyyy-mm-dd) among one grade's rates: the one with the latest
 * from-date on or before it, a rate without a from-date applying from the beginning of time.
 * Null when every rate starts later (or there is none), or when that rate's to-date is before `date`.
 * With `claimId`: among the rates pricing that claim (a forward-only rate saved after it was added does not);
 * without: among the rates in force now.
 */
export function rateOn(rates: readonly Rate[], date: string, claimId?: string): string | null {
  let best: Rate | null = null;
  for (const r of rates) {
    if (!pricesClaim(r, claimId)) continue;
    if (r.from !== null && r.from > date) continue;
    if (best === null || (best.from ?? '') < (r.from ?? '')) best = r;
  }
  if (best !== null && best.to != null && best.to < date) return null;
  return best?.rate ?? null;
}

/** Rates ordered by grade, then from-date (one without a from-date first). */
function byGradeThenFrom(a: Rate, b: Rate): number {
  return a.grade.localeCompare(b.grade) || (a.from ?? '').localeCompare(b.from ?? '');
}

/** A percent 0.00 or more with at most two decimals. */
export const RATE_PATTERN = /^(\d{1,5}(\.\d{0,2})?|\.\d{1,2})$/;

/**
 * What is due on `cents` (whole cents) at `rate` (a percent with two decimals): cents times the
 * rate divided by 100, rounded to whole cents half to even (half up when `halfUp`). Exact (BigInt), so large sums never drift.
 */
export function dueCents(cents: number, rate: string, halfUp = false): number {
  const [whole, frac = ''] = rate.trim().split('.');
  const hundredths = BigInt(whole || '0') * 100n + BigInt((frac + '00').slice(0, 2));
  // cents * (hundredths / 100) / 100 = cents * hundredths / 10000, a half rounds to the even cent
  // a negative amount (a correction) rounds the same as its positive, then takes its sign
  const product = BigInt(Math.abs(cents)) * hundredths;
  const q = product / 10000n;
  const r = product % 10000n;
  const rounded = Number(r > 5000n || (r === 5000n && (halfUp || q % 2n === 1n)) ? q + 1n : q);
  return cents < 0 ? -rounded : rounded;
}

/** The rate for each grade on the active sheet, read from and written to the store. */
@Injectable({ providedIn: 'root' })
export class RatesService {
  private readonly http = inject(HttpClient);
  private loadSeq = 0;
  private effectiveSeq = 0;

  /** The rates on the loaded sheet, by grade then from-date; a grade without one is absent. */
  readonly rates = signal<Rate[]>([]);
  /**
   * The rates in force on the loaded sheet, by grade then from-date: its own, with its parent sheets' (up to three
   * levels up) filling every date it has none of its own for a grade; after them, when the sheet is a clone, the
   * sheet it was cloned from (and so on up that sheet's parents and source).
   */
  readonly effective = signal<Rate[]>([]);
  /** Each grade's rates in force (every from-date), parent sheets' included; a grade without one is absent. */
  readonly byGrade = computed(() => {
    const m = new Map<Grade, Rate[]>();
    for (const r of this.effective()) {
      const list = m.get(r.grade);
      if (list) list.push(r);
      else m.set(r.grade, [r]);
    }
    return m;
  });

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}/rates`;
  }

  /** Re-read the sheet's rates from the store. Only the latest load wins. */
  async reload(sheetId: string): Promise<void> {
    const seq = ++this.loadSeq;
    this.rates.set([]);
    this.effective.set([]);
    ++this.effectiveSeq;
    const [list, effective] = await Promise.all([
      firstValueFrom(this.http.get<Rate[]>(this.base(sheetId))),
      firstValueFrom(this.http.get<Rate[]>(`${this.base(sheetId)}/effective`)),
    ]);
    if (seq === this.loadSeq) {
      this.rates.set([...list].sort(byGradeThenFrom));
      this.effective.set([...effective].sort(byGradeThenFrom));
    }
  }

  /** Re-read the rates in force on the sheet (its parent sheets' included). Only the latest read wins. */
  private async reloadEffective(sheetId: string): Promise<void> {
    const seq = ++this.effectiveSeq;
    const effective = await firstValueFrom(this.http.get<Rate[]>(`${this.base(sheetId)}/effective`));
    if (seq === this.effectiveSeq) this.effective.set([...effective].sort(byGradeThenFrom));
  }

  /** How many OPEN and PENDING claims on the grade would show a different due at `rate` on every date, and the sum of the differences. Stores nothing. */
  preview(sheetId: string, grade: Grade, rate: string): Promise<RatePreview> {
    return firstValueFrom(
      this.http.get<RatePreview>(`${this.base(sheetId)}/${encodeURIComponent(grade)}/preview`, { params: { rate } }),
    );
  }

  /** Import pasted lines of grade,rate,from,to: all are checked first, then each is set in order. Re-reads the rates. */
  async importRates(sheetId: string, user: string, text: string): Promise<number> {
    const res = await firstValueFrom(
      this.http.post<{ set: number }>(`/api/sheets/${encodeURIComponent(sheetId)}/import-rates`, { user, text }),
    );
    await this.reload(sheetId);
    return res.set;
  }

  /**
   * Withdraw the newest version of the grade's rate for `from` (null: the one without a from-date): the version
   * before it applies again, or with none the rate is gone. Re-reads the rates.
   */
  async withdraw(sheetId: string, user: string, grade: Grade, from: string | null): Promise<void> {
    await firstValueFrom(
      this.http.post(`${this.base(sheetId)}/${encodeURIComponent(grade)}/withdraw`, { user, from: from ?? '' }),
    );
    const seq = ++this.loadSeq;
    const list = await firstValueFrom(this.http.get<Rate[]>(this.base(sheetId)));
    if (seq === this.loadSeq) this.rates.set([...list].sort(byGradeThenFrom));
    await this.reloadEffective(sheetId);
  }

  /** Set the grade's rate from `from` (blank: from the beginning of time), replacing one with that from-date. */
  async set(sheetId: string, user: string, grade: Grade, rate: string, from: string, to = ''): Promise<Rate> {
    const saved = await firstValueFrom(
      this.http.put<Rate>(`${this.base(sheetId)}/${encodeURIComponent(grade)}`, { user, rate, from, to }),
    );
    const fromOf = saved.from ?? null;
    this.rates.update((list) =>
      [...list.filter((r) => r.grade !== saved.grade || r.from !== fromOf), { ...saved, from: fromOf, to: saved.to ?? null }].sort(
        byGradeThenFrom,
      ),
    );
    await this.reloadEffective(sheetId);
    return saved;
  }
}
