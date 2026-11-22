import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Grade } from './people.service';

export interface Rate {
  grade: Grade;
  /** A percent with two decimals, e.g. "12.50". */
  rate: string;
}

/** A percent 0.00 or more with at most two decimals. */
export const RATE_PATTERN = /^(\d{1,5}(\.\d{0,2})?|\.\d{1,2})$/;

/**
 * What is due on `cents` (whole cents) at `rate` (a percent with two decimals): cents times the
 * rate divided by 100, rounded half up to whole cents. Exact (BigInt), so large sums never drift.
 */
export function dueCents(cents: number, rate: string): number {
  const [whole, frac = ''] = rate.trim().split('.');
  const hundredths = BigInt(whole || '0') * 100n + BigInt((frac + '00').slice(0, 2));
  // cents * (hundredths / 100) / 100 = cents * hundredths / 10000, half rounds away from zero
  const product = BigInt(cents) * hundredths;
  return Number((product + 5000n) / 10000n);
}

/** The rate for each grade on the active sheet, read from and written to the store. */
@Injectable({ providedIn: 'root' })
export class RatesService {
  private readonly http = inject(HttpClient);
  private loadSeq = 0;

  /** The rates on the loaded sheet; a grade without one is absent. */
  readonly rates = signal<Rate[]>([]);
  readonly byGrade = computed(() => {
    const m = new Map<Grade, string>();
    for (const r of this.rates()) m.set(r.grade, r.rate);
    return m;
  });

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}/rates`;
  }

  /** Re-read the sheet's rates from the store. Only the latest load wins. */
  async reload(sheetId: string): Promise<void> {
    const seq = ++this.loadSeq;
    this.rates.set([]);
    const list = await firstValueFrom(this.http.get<Rate[]>(this.base(sheetId)));
    if (seq === this.loadSeq) this.rates.set(list);
  }

  async set(sheetId: string, user: string, grade: Grade, rate: string): Promise<Rate> {
    const saved = await firstValueFrom(
      this.http.put<Rate>(`${this.base(sheetId)}/${encodeURIComponent(grade)}`, { user, rate }),
    );
    this.rates.update((list) =>
      [...list.filter((r) => r.grade !== saved.grade), saved].sort((a, b) => a.grade.localeCompare(b.grade)),
    );
    return saved;
  }
}
