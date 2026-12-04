import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Grade } from './people';

export interface Rate {
  grade: Grade;
  /** A percent with two decimals, e.g. "12.50". */
  pct: string;
}

/** A percent of 0.00 or more with up to two decimals. */
export const PCT_PATTERN = /^\d{1,7}(\.\d{1,2})?$/;

/** A percent ("12.5") in hundredths of a percent (1250). */
export function basisPoints(pct: string): number {
  const [whole, frac = ''] = pct.trim().split('.');
  return Number(whole) * 100 + Number((frac + '00').slice(0, 2));
}

/**
 * What is due on an amount in cents at a rate in hundredths of a percent, in cents: the amount
 * times the rate divided by 100, rounded half up (a half rounds away from zero) to the cent.
 */
export function dueCents(amountCents: number, rateBp: number): number {
  const product = BigInt(amountCents) * BigInt(rateBp);
  const sign = product < 0n ? -1n : 1n;
  return Number((sign * (sign * product + 5000n)) / 10000n);
}

/** The sheet's rate for each grade; a grade with no rate is absent. */
@Injectable({ providedIn: 'root' })
export class Rates {
  private readonly http = inject(HttpClient);

  readonly list = signal<Rate[]>([]);

  /** Each grade's rate in hundredths of a percent, by grade. */
  readonly byGrade = computed(() => new Map(this.list().map((r) => [r.grade, basisPoints(r.pct)])));

  /** What is due on an amount in cents at a grade's rate, in cents; null when the grade has no rate. */
  due(amountCents: number, grade: Grade): number | null {
    const bp = this.byGrade().get(grade);
    return bp === undefined ? null : dueCents(amountCents, bp);
  }

  /** Reads a sheet's rates from the store (without showing them). */
  fetch(sheetId: string, user: string): Promise<Rate[]> {
    return firstValueFrom(
      this.http.get<Rate[]>(`/api/sheets/${encodeURIComponent(sheetId)}/rates`, {
        headers: headers(user),
      }),
    );
  }

  /** Sets a grade's rate; rejects (and changes nothing) when refused. */
  async set(sheetId: string, user: string, grade: Grade, pct: string): Promise<void> {
    const rate = await firstValueFrom(
      this.http.put<Rate>(
        `/api/sheets/${encodeURIComponent(sheetId)}/rates/${encodeURIComponent(grade)}`,
        { pct },
        { headers: headers(user) },
      ),
    );
    this.list.update((l) => [...l.filter((r) => r.grade !== rate.grade), rate]);
  }
}

function headers(user: string): HttpHeaders {
  return new HttpHeaders({ 'X-User': user });
}
