import { HttpClient } from '@angular/common/http';
import { Injectable, computed, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

export interface Rate {
  grade: string;
  /** A percent with two decimals, e.g. "12.50". */
  rate: string;
}

/** A percent with two decimals ("12.50") in hundredths of a percent. */
export function toBasisPoints(rate: string): number {
  const [whole, frac = ''] = rate.split('.');
  return Number(whole) * 100 + Number((frac + '00').slice(0, 2));
}

/** Cents times a rate (in hundredths of a percent) divided by 100, in cents rounded half up. */
export function dueCents(cents: number, bp: number): number {
  return Number((BigInt(cents) * BigInt(bp) + 5000n) / 10000n);
}

/** The active sheet's rate per grade; re-read on every sheet load. */
@Injectable({ providedIn: 'root' })
export class Rates {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private seq = 0;

  readonly list = signal<Rate[]>([]);

  /** Each grade's rate in hundredths of a percent; a grade with no rate is absent. */
  readonly byGrade = computed(() => new Map(this.list().map((r) => [r.grade, toBasisPoints(r.rate)])));

  constructor() {
    effect(() => {
      const id = this.session.sheetId();
      this.session.loads();
      void this.reload(id);
    });
  }

  private url(sheet: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}/rates`;
  }

  private async reload(sheet: string | null): Promise<void> {
    const seq = ++this.seq;
    this.list.set([]);
    if (!sheet) return;
    try {
      const rates = await firstValueFrom(this.http.get<Rate[]>(this.url(sheet)));
      if (seq === this.seq) this.list.set(rates);
    } catch {
      /* the list stays empty; the next load tries again */
    }
  }

  async set(grade: string, rate: string): Promise<void> {
    const sheet = this.session.sheetId();
    if (!sheet) throw new Error('No sheet loaded.');
    const r = await firstValueFrom(
      this.http.put<Rate>(this.url(sheet), { grade, rate, user: this.session.user() ?? '' }),
    );
    if (this.session.sheetId() === sheet) {
      this.list.update((l) =>
        [...l.filter((x) => x.grade !== r.grade), r].sort((a, b) => a.grade.localeCompare(b.grade)),
      );
    }
  }
}
