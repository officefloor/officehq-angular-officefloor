import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, tap } from 'rxjs';
import { PoolsApi } from '../pools/pools-api';

/** A period of a sheet: a name unique on the sheet, from and to dates (yyyy-mm-dd), inclusive. */
export interface Period {
  name: string;
  from: string;
  to: string;
  /** Whether the period is closed (its figures fixed): unless soft, no claim dated in it can then change. */
  closed?: boolean;
  /** Whether the period is soft-closed: its figures are fixed but claims dated in it can still change. */
  soft?: boolean;
  /** The due-total fixed when the period was closed (two decimals); null while it is open. */
  closedTotal?: string | null;
  /** Each person's due-total for it fixed when it was closed, by person id (empty while open; absent: 0.00). */
  personTotals?: Readonly<Record<string, string>>;
  /** Each person's carried figure for it fixed when it was closed, by person id (null: not fixed, shown live). */
  personCarried?: Readonly<Record<string, string>> | null;
  /** The most OPEN or PENDING claims a person may have in it; null when there is no cap. */
  cap?: number | null;
  /** Each person's opening figure pasted for it, by person id (absent: none); adds to their carried figure. */
  openings?: Readonly<Record<string, string>>;
  /** Whether a steward has locked the period: a locked period cannot be reopened. */
  locked?: boolean;
}

/** The body of adding a period: its cap as typed (a whole number, blank for none). */
export interface PeriodInput {
  name: string;
  from: string;
  to: string;
  cap: string;
}

/** A generate done: how many periods were made, and those periods, by month. */
export interface GenerateResult {
  made: number;
  periods: Period[];
}

/** The periods endpoints of a sheet. */
@Injectable({ providedIn: 'root' })
export class PeriodsApi {
  private readonly http = inject(HttpClient);
  private readonly pools = inject(PoolsApi);

  /** A close, soft-close or reopen fixes (or frees) the pool members' cuts for the period: re-read them. */
  private refreshCuts<T>(): (o: Observable<T>) => Observable<T> {
    return tap(() => this.pools.reload());
  }

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}/periods`;
  }

  /** The sheet's periods, by from-date. */
  list(sheetId: string): Observable<Period[]> {
    return this.http.get<Period[]>(this.base(sheetId));
  }

  add(sheetId: string, period: PeriodInput): Observable<Period> {
    return this.http.post<Period>(this.base(sheetId), period);
  }

  /** Make one period per calendar month from the from-date's month to the to-date's month. */
  generate(sheetId: string, from: string, to: string): Observable<GenerateResult> {
    return this.http.post<GenerateResult>(`${this.base(sheetId)}/generate`, { from, to });
  }

  /** Make the twelve monthly periods of the fiscal year FY<year>, as the monthly generate does. */
  generateFy(sheetId: string, year: string): Observable<GenerateResult> {
    return this.http.post<GenerateResult>(`${this.base(sheetId)}/generate-fy`, { year });
  }

  /** Roll the fiscal year FY<year> over (stewards only): make the next fiscal year's periods and carry each
   * person's open figure into its first period. */
  rollover(sheetId: string, year: string): Observable<GenerateResult> {
    return this.http.post<GenerateResult>(`/api/sheets/${encodeURIComponent(sheetId)}/rollover`, { year });
  }

  /** Undo the sheet's last rollover (only its steward, on the same sheet-today, while no claim belongs to
   * a period it generated): its periods are removed and its openings taken back. */
  rolloverUndo(sheetId: string): Observable<GenerateResult> {
    return this.http.post<GenerateResult>(`/api/sheets/${encodeURIComponent(sheetId)}/rollover/undo`, {});
  }

  /** Make the four calendar quarters of the year, named <year>-Q1 to <year>-Q4; clashing quarters are left out. */
  generateQuarters(sheetId: string, year: string): Observable<GenerateResult> {
    return this.http.post<GenerateResult>(`${this.base(sheetId)}/generate-quarters`, { year });
  }

  /** Close a period, fixing its due-total and its pool members' cuts as they are now. */
  close(sheetId: string, name: string): Observable<Period> {
    return this.http.post<Period>(`${this.base(sheetId)}/${encodeURIComponent(name)}/close`, {}).pipe(this.refreshCuts());
  }

  /** Soft-close a period, fixing its due-total as it is now while its claims can still change. */
  softClose(sheetId: string, name: string): Observable<Period> {
    return this.http.post<Period>(`${this.base(sheetId)}/${encodeURIComponent(name)}/soft-close`, {}).pipe(this.refreshCuts());
  }

  /** Paste opening balances (lines of name,period,amount), all or none: how many lines went through. */
  importOpenings(sheetId: string, text: string): Observable<{ count: number }> {
    return this.http.post<{ count: number }>(`/api/sheets/${encodeURIComponent(sheetId)}/openings`, { text });
  }

  /** Lock a period (stewards only): it cannot be reopened until unlocked. */
  lock(sheetId: string, name: string): Observable<Period> {
    return this.http.post<Period>(`${this.base(sheetId)}/${encodeURIComponent(name)}/lock`, {});
  }

  /** Unlock a locked period (stewards only). */
  unlock(sheetId: string, name: string): Observable<Period> {
    return this.http.post<Period>(`${this.base(sheetId)}/${encodeURIComponent(name)}/unlock`, {});
  }

  /** Reopen a closed period (stewards only), making its due-total and its pool members' cuts live again. */
  reopen(sheetId: string, name: string): Observable<Period> {
    return this.http.post<Period>(`${this.base(sheetId)}/${encodeURIComponent(name)}/reopen`, {}).pipe(this.refreshCuts());
  }
}

/** The period whose dates (inclusive) contain the date; null when none does. */
export function periodOf(periods: readonly Period[], date: string): Period | null {
  return periods.find((p) => p.from <= date && date <= p.to) ?? null;
}

/** The fiscal year (FY<yyyy>, by the calendar year its first day falls in) a date (yyyy-mm-dd) falls in,
 *  when fiscal years start on the first of the given month (1 to 12). */
export function fiscalYearOf(date: string, startMonth: number): string {
  const year = Number(date.slice(0, 4));
  const month = Number(date.slice(5, 7));
  if (!year || !month) return '';
  return `FY${month >= startMonth ? year : year - 1}`;
}

/** A sheet's periods with one added, kept by from-date. */
export function withPeriod(periods: readonly Period[], added: Period): Period[] {
  return [...periods.filter((p) => p.name !== added.name), added].sort((a, b) => a.from.localeCompare(b.from));
}
