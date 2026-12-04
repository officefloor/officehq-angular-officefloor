import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

/**
 * A grade's rate as the server returns it: a percent with two decimals, in force from a date
 * (yyyy-mm-dd), or from the beginning of time when `from` is null.
 */
export interface Rate {
  grade: string;
  rate: string;
  from: string | null;
  /** The date it applies through (yyyy-mm-dd); null when open-ended. */
  to: string | null;
  /** Supplied by the sheet's parent sheets: in force only where the sheet has none of its own. */
  inherited?: boolean;
  /** How many versions the rate has for its grade and from-date; the newest is the one in force. */
  version?: number;
  /**
   * The claims that see this entry: those whose `addedSeq` is above `visibleAfter` (null: every claim) and at
   * most `hiddenFrom` (null: no limit). A rate saved forward-only is seen only by claims added after it was saved,
   * so older claims keep seeing the rates that applied to them (entries with a `hiddenFrom`). The rates in force
   * — the panel, the preview, the calendar — are the entries with no `hiddenFrom`.
   */
  visibleAfter?: number | null;
  hiddenFrom?: number | null;
}

/** Whether an entry is one of the rates in force (not one only older claims still see). */
export function inForce(r: Rate): boolean {
  return r.hiddenFrom === null || r.hiddenFrom === undefined;
}

/** Whether a claim added at `addedSeq` sees the entry (a claim with no sequence sees the rates in force). */
function seenBy(r: Rate, addedSeq: number | undefined): boolean {
  if (addedSeq === undefined) return inForce(r);
  return (r.visibleAfter == null || addedSeq > r.visibleAfter) && (r.hiddenFrom == null || addedSeq <= r.hiddenFrom);
}

/** The rate of a grade a claim added at `addedSeq` sees on a date: as {@link rateOn}, among the entries it sees. */
export function claimRateOn(rates: readonly Rate[], grade: string, date: string | null, addedSeq: number | undefined): string | null {
  const seen = rates.filter((r) => seenBy(r, addedSeq));
  return levelRateOn(seen, false, grade, date) ?? levelRateOn(seen, true, grade, date);
}

/** What the form sends: a blank from-date means from the beginning of time, a blank to-date open-ended. */
export interface RateInput {
  grade: string;
  rate: string;
  from: string;
  to: string;
}

/** A rate preview: the claims whose due would change and the sum of the changes (two decimals). */
export interface RatePreview {
  count: number;
  diff: string;
}

/** What a rate import set: how many, and each rate as set, in order. */
export interface RateImportResult {
  set: number;
  rates: Rate[];
}

/** The rates endpoints of a sheet. */
@Injectable({ providedIn: 'root' })
export class RatesApi {
  private readonly http = inject(HttpClient);

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}/rates`;
  }

  list(sheetId: string): Observable<Rate[]> {
    return this.http.get<Rate[]>(this.base(sheetId));
  }

  set(sheetId: string, rate: RateInput): Observable<Rate> {
    return this.http.put<Rate>(this.base(sheetId), rate);
  }

  /** Withdraw the newest version of a grade's rate from a from-date (null: from the start); answers with the sheet's rates. */
  withdraw(sheetId: string, grade: string, from: string | null): Observable<Rate[]> {
    return this.http.post<Rate[]>(`${this.base(sheetId)}/withdraw`, { grade, from: from ?? '' });
  }

  /** Set every pasted line of grade,rate,from,to in order, or none when any line is refused. */
  importRates(sheetId: string, text: string): Observable<RateImportResult> {
    return this.http.post<RateImportResult>(`${this.base(sheetId)}/import`, { text });
  }

  /** How many open or pending claims of a grade would change due under a candidate rate; nothing is saved. */
  preview(sheetId: string, grade: string, rate: string): Observable<RatePreview> {
    return this.http.post<RatePreview>(`${this.base(sheetId)}/preview`, { grade, rate, from: '', to: '' });
  }
}

/**
 * The rate of a grade in force on a date (yyyy-mm-dd): the one with the latest from-date on or
 * before it, a rate with no from-date applying from the beginning of time. Null when none applies
 * — none is in force, or the one that would apply ended (its to-date) before the date — or there
 * is no date to judge by. The sheet's own rates come first; where none of them is in force, the
 * rates its parent sheets supply (marked inherited) apply.
 */
export function rateOn(rates: readonly Rate[], grade: string, date: string | null): string | null {
  // the sheet's own rate, else the one its parent sheets supply
  const live = rates.filter(inForce);
  return levelRateOn(live, false, grade, date) ?? levelRateOn(live, true, grade, date);
}

function levelRateOn(rates: readonly Rate[], inherited: boolean, grade: string, date: string | null): string | null {
  if (date === null) return null;
  let best: Rate | null = null;
  for (const r of rates) {
    if (r.grade !== grade || !!r.inherited !== inherited) continue;
    if (r.from !== null && r.from > date) continue;
    if (best === null || (best.from ?? '') < (r.from ?? '')) best = r;
  }
  if (best === null || (best.to !== null && best.to < date)) return null;
  return best.rate;
}

/** A grade a person holds from a date (yyyy-mm-dd); a null from-date applies from the beginning of time. */
export interface GradeFrom {
  grade: string;
  from: string | null;
}

/**
 * The grade in force on a date (yyyy-mm-dd): the one with the latest from-date on or before it.
 * Null when none applies (or there is no date to judge by).
 */
export function gradeOn(grades: readonly GradeFrom[], date: string | null): string | null {
  if (date === null) return null;
  let best: GradeFrom | null = null;
  for (const g of grades) {
    if (g.from !== null && g.from > date) continue;
    if (best === null || (best.from ?? '') <= (g.from ?? '')) best = g;
  }
  return best?.grade ?? null;
}

/** A sheet's rates with one replaced or added: a grade and from-date that exist are replaced. */
export function withRate(rates: readonly Rate[], saved: Rate): Rate[] {
  return [...rates.filter((r) => r.inherited || !inForce(r) || !(r.grade === saved.grade && r.from === saved.from)), saved].sort(
    (a, b) => a.grade.localeCompare(b.grade) || (a.from ?? '').localeCompare(b.from ?? ''),
  );
}

const DATE = /^\d{4}-\d{2}-\d{2}$/;

/** Whether an entered from-date is blank or a yyyy-mm-dd date. */
export function validFrom(from: string): boolean {
  const t = from.trim();
  if (!t) return true;
  if (!DATE.test(t)) return false;
  const d = new Date(t + 'T00:00:00Z');
  return !Number.isNaN(d.getTime()) && d.toISOString().slice(0, 10) === t;
}

const RATE = /^\d{1,5}(\.\d{1,2})?$/;

/** Whether an entered rate is a percent from 0.00 to 99999.99 with up to two decimals. */
export function validRate(rate: string): boolean {
  const t = rate.trim();
  return RATE.test(t) && Number(t) <= 99999.99;
}

/**
 * The due on an amount (in whole cents) at a rate (a percent with two decimals): amount times
 * rate divided by 100, rounded half to even (banker's rounding) to whole cents — or half up (away from
 * zero) when `halfUp`. Null when there is no rate.
 */
export function dueCents(cents: number, rate: string | null, halfUp = false): number | null {
  if (rate === null) return null;
  const [whole, frac = ''] = rate.trim().split('.');
  const hundredths = BigInt(whole) * 100n + BigInt((frac + '00').slice(0, 2));
  // cents * (hundredths / 100) / 100 = cents * hundredths / 10000, rounded half to even.
  // A negative amount (a correction) rounds symmetrically: round its size, then restore the sign.
  const signed = BigInt(cents) * hundredths;
  const negative = signed < 0n;
  const product = negative ? -signed : signed;
  let quotient = product / 10000n;
  const remainder = product % 10000n;
  if (remainder > 5000n || (remainder === 5000n && (halfUp || quotient % 2n === 1n))) quotient += 1n;
  return Number(negative ? -quotient : quotient);
}
