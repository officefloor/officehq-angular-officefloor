import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

export interface Rate {
  grade: string;
  /** A percent with two decimals, e.g. "12.50". */
  rate: string;
  /** The date (yyyy-mm-dd) it applies from; null when it applies from the beginning of time. */
  from: string | null;
  /** The date (yyyy-mm-dd) it applies through; null when it has no end. */
  to?: string | null;
}

/** Orders rates by grade, then from-date with the one from the start first. */
function byGradeThenFrom(a: Rate, b: Rate): number {
  if (a.grade !== b.grade) return a.grade < b.grade ? -1 : 1;
  if (a.from === b.from) return 0;
  if (a.from === null) return -1;
  if (b.from === null) return 1;
  return a.from < b.from ? -1 : 1;
}

/** The rates of each grade on the active sheet; filled with the people when a sheet is loaded. */
@Injectable({ providedIn: 'root' })
export class Rates {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  readonly list = signal<Rate[]>([]);

  /** Each grade's rates, the one from the start first, then by from-date; a grade with none is absent. */
  readonly byGrade = computed(() => {
    const out = new Map<string, Rate[]>();
    for (const r of [...this.list()].sort(byGradeThenFrom)) {
      const l = out.get(r.grade);
      if (l) l.push(r);
      else out.set(r.grade, [r]);
    }
    return out;
  });

  /** Each grade's rate in force on the sheet's today; a grade with none in force is absent. */
  readonly current = computed(() => {
    const today = this.session.sheet()?.today ?? '';
    const out = new Map<string, string>();
    for (const g of this.byGrade().keys()) {
      const r = this.rateOn(g, today);
      if (r !== undefined) out.set(g, r);
    }
    return out;
  });

  /**
   * The grade's rate in force on a date (yyyy-mm-dd): the one whose from-date is the latest on or
   * before it, else the one from the start; undefined when none applies, or when that one's
   * to-date is before the date.
   */
  rateOn(grade: string, date: string): string | undefined {
    let found: Rate | undefined;
    for (const r of this.byGrade().get(grade) ?? []) {
      if (r.from === null || r.from <= date) found = r;
    }
    if (found?.to && found.to < date) return undefined;
    return found?.rate;
  }

  set(rates: Rate[]): void {
    this.list.set(rates);
  }

  /** Set a grade's rate from a date (blank: from the start) through a date (blank: no end). Rejects when the store refuses it. */
  async save(grade: string, rate: string, from: string, to = ''): Promise<void> {
    const user = this.session.user();
    const sheet = this.session.sheet();
    if (!user || !sheet) throw new Error('Load a sheet first.');
    const saved = await firstValueFrom(
      this.http.put<Rate>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/rates/${encodeURIComponent(grade)}`,
        { user, rate, from: from || null, to: to || null },
      ),
    );
    if (this.session.sheet()?.id === sheet.id) {
      this.list.update((l) => [...l.filter((r) => r.grade !== saved.grade || r.from !== saved.from), saved]);
    }
  }

  /**
   * Preview a candidate rate for a grade, saving nothing: how many OPEN and PENDING claims would show a
   * different due and the sum of the differences. Rejects when the store refuses it.
   */
  async preview(grade: string, rate: string): Promise<{ count: number; diff: string }> {
    const user = this.session.user();
    const sheet = this.session.sheet();
    if (!user || !sheet) throw new Error('Load a sheet first.');
    return firstValueFrom(
      this.http.post<{ count: number; diff: string }>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/rate-preview`,
        { user, grade, rate },
      ),
    );
  }
}
