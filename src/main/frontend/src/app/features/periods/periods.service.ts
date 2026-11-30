import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

export interface Period {
  /** Unique on the sheet. */
  name: string;
  /** yyyy-mm-dd, inclusive. */
  from: string;
  /** yyyy-mm-dd, inclusive. */
  to: string;
  /** Whether the period is closed. */
  closed: boolean;
  /** Whether the period is soft-closed: its figures fixed, its claims still changeable. */
  soft: boolean;
  /** The due-total fixed when the period was closed; null while it is open. */
  closedTotal: string | null;
  /** Each person's due-total for the period fixed when it was closed, by person id; empty while it is open. */
  personTotals: Readonly<Record<string, string>>;
}

/** The periods of the active sheet, by from-date; filled with the people when a sheet is loaded. */
@Injectable({ providedIn: 'root' })
export class Periods {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  readonly list = signal<Period[]>([]);

  set(periods: Period[]): void {
    this.list.set(periods);
  }

  /** The period whose dates contain a date (yyyy-mm-dd); undefined when none does. */
  of(date: string): Period | undefined {
    return this.list().find((p) => p.from <= date && date <= p.to);
  }

  /** Close a period, fixing its due-total. Rejects when the store refuses it (already closed). */
  async close(name: string): Promise<void> {
    await this.change(name, 'close');
  }

  /** Soft-close a period, fixing its figures while its claims stay changeable. Rejects when the store
   *  refuses it (not allowed, or already closed or soft-closed). */
  async softClose(name: string): Promise<void> {
    await this.change(name, 'soft-close');
  }

  /** Reopen a closed period, making its due-total live again. Rejects when the store refuses it
   *  (not a steward, or not closed). */
  async reopen(name: string): Promise<void> {
    await this.change(name, 'reopen');
  }

  private async change(name: string, action: 'close' | 'soft-close' | 'reopen'): Promise<void> {
    const user = this.session.user();
    const sheet = this.session.sheet();
    if (!user || !sheet) throw new Error('Load a sheet first.');
    const changed = await firstValueFrom(
      this.http.put<Period>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/periods/${encodeURIComponent(name)}/${action}`,
        { user },
      ),
    );
    if (this.session.sheet()?.id === sheet.id) {
      this.list.update((l) => l.map((p) => (p.name === changed.name ? changed : p)));
    }
  }

  /** Add a period. Rejects when the store refuses it (bad dates, a taken name, an overlap). */
  async add(name: string, from: string, to: string): Promise<void> {
    const user = this.session.user();
    const sheet = this.session.sheet();
    if (!user || !sheet) throw new Error('Load a sheet first.');
    const added = await firstValueFrom(
      this.http.post<Period>(`/api/sheets/${encodeURIComponent(sheet.id)}/periods`, { user, name, from, to }),
    );
    if (this.session.sheet()?.id === sheet.id) {
      this.list.update((l) => [...l, added].sort((a, b) => (a.from < b.from ? -1 : a.from > b.from ? 1 : 0)));
    }
  }

  /** Generate one period per calendar month from the from-date's month to the to-date's month,
   *  leaving out months already named or overlapping a period. Resolves to how many were made;
   *  rejects when the store refuses it (a to-date before the from-date). */
  async generate(from: string, to: string): Promise<number> {
    const user = this.session.user();
    const sheet = this.session.sheet();
    if (!user || !sheet) throw new Error('Load a sheet first.');
    const result = await firstValueFrom(
      this.http.post<{ made: number; periods: Period[] }>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/generate-periods`,
        { user, from, to },
      ),
    );
    if (this.session.sheet()?.id === sheet.id) {
      this.list.set(result.periods);
    }
    return result.made;
  }
}
