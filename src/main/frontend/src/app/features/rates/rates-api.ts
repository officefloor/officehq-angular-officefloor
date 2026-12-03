import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

/** A grade's rate as the server returns it: a percent with two decimals. */
export interface Rate {
  grade: string;
  rate: string;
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

  set(sheetId: string, rate: Rate): Observable<Rate> {
    return this.http.put<Rate>(this.base(sheetId), rate);
  }
}

const RATE = /^\d{1,3}(\.\d{1,2})?$/;

/** Whether an entered rate is a percent from 0.00 to 100.00 with up to two decimals. */
export function validRate(rate: string): boolean {
  const t = rate.trim();
  return RATE.test(t) && Number(t) <= 100;
}

/**
 * The due on an amount (in whole cents) at a rate (a percent with two decimals): amount times
 * rate divided by 100, rounded half up (away from zero) to whole cents. Null when there is no rate.
 */
export function dueCents(cents: number, rate: string | null): number | null {
  if (rate === null) return null;
  const [whole, frac = ''] = rate.trim().split('.');
  const hundredths = BigInt(whole) * 100n + BigInt((frac + '00').slice(0, 2));
  // cents * (hundredths / 100) / 100 = cents * hundredths / 10000, rounded half up.
  const product = BigInt(cents) * hundredths;
  return Number((product + 5000n) / 10000n);
}
