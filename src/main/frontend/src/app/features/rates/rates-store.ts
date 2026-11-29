import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

export interface Rate {
  grade: string;
  /** The percent with two decimals, as the store holds it. */
  pct: string;
}

/** A percent of 0.00 or more with at most two decimals. */
export const PCT = /^\d{1,7}(\.\d{1,2})?$/;

/** Shown for a due that cannot be worked out because its grade has no rate. */
export const NA = 'n/a';

/** A two-decimal value in hundredths, exactly. */
export function hundredths(value: string): bigint {
  const [whole, frac = ''] = value.split('.');
  return BigInt(whole) * 100n + BigInt((frac + '00').slice(0, 2));
}

/** Hundredths as a value with two decimals. */
export function fixed2(total: bigint): string {
  return `${total / 100n}.${String(total % 100n).padStart(2, '0')}`;
}

/**
 * The due on an amount in cents at a rate in hundredths of a percent, in cents: the amount times
 * the rate divided by 100, rounded half up (away from zero) to whole cents.
 */
export function dueCents(amountCents: bigint, rateHundredths: bigint): bigint {
  return (amountCents * rateHundredths + 5000n) / 10000n;
}

/** The rate for each grade on the active sheet, as the store holds them. */
@Injectable({ providedIn: 'root' })
export class RatesStore {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  readonly rates = signal<Rate[]>([]);
  /** Each grade's rate in hundredths of a percent; a grade with no rate is absent. */
  readonly byGrade = computed(() => new Map(this.rates().map((r) => [r.grade, hundredths(r.pct)])));
  private loads = 0;

  /** The grade's rate with two decimals, or n/a when it has none. */
  current(grade: string): string {
    return this.rates().find((r) => r.grade === grade)?.pct ?? NA;
  }

  /** Re-reads the rates of a sheet from the store. */
  async load(sheetId: string): Promise<void> {
    const load = ++this.loads;
    this.rates.set([]);
    const rates = await firstValueFrom(
      this.http.get<Rate[]>(`/api/sheets/${encodeURIComponent(sheetId)}/rates`),
    );
    if (load === this.loads) this.rates.set(rates);
  }

  async set(grade: string, pct: string): Promise<void> {
    const sheetId = this.session.sheetId();
    const user = this.session.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    const rate = await this.send(
      this.http.put<Rate>(
        `/api/sheets/${encodeURIComponent(sheetId)}/rates/${encodeURIComponent(grade)}`,
        { user, pct },
      ),
    );
    if (this.session.sheetId() === sheetId) {
      this.rates.update((list) => [...list.filter((r) => r.grade !== rate.grade), rate]);
    }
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
