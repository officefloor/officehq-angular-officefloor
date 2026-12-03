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
  /** The most OPEN or PENDING claims a person may have in it; null for no cap. */
  cap?: number | null;
  /** Each person's carried figure for the period fixed when it was closed or soft-closed, by person id; empty
   *  while it is open (and for a period fixed before carried figures were kept). */
  personCarried?: Readonly<Record<string, string>>;
  /** Each person's opening balance for the period (the amounts pasted as opening balances), by person id; it adds
   *  to their carried figure while the period is open. */
  personOpening?: Readonly<Record<string, string>>;
  /** Whether a steward has locked the period: a locked period cannot be reopened. */
  locked?: boolean;
  /** The order the period was added in on its sheet: a larger number was added later. */
  added?: number;
}

/** An action taken on a period's row. */
export type PeriodAction = 'close' | 'soft-close' | 'reopen' | 'lock' | 'unlock';

/** The periods of the active sheet, by from-date; filled with the people when a sheet is loaded. */
@Injectable({ providedIn: 'root' })
export class Periods {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  readonly list = signal<Period[]>([]);

  set(periods: Period[]): void {
    this.list.set(periods);
  }

  /** The fiscal year (FY<yyyy>) a date (yyyy-mm-dd) falls in, for fiscal years starting in a month
   *  (1 to 12): named by the calendar year its first day falls in. */
  static fiscalYear(date: string, startMonth: number): string {
    const year = Number(date.slice(0, 4));
    const month = Number(date.slice(5, 7));
    return `FY${month >= startMonth ? year : year - 1}`;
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

  /** Lock a period so it cannot be reopened. Rejects when the store refuses it (not a steward, or already locked). */
  async lock(name: string): Promise<void> {
    await this.change(name, 'lock');
  }

  /** Unlock a locked period. Rejects when the store refuses it (not a steward, or not locked). */
  async unlock(name: string): Promise<void> {
    await this.change(name, 'unlock');
  }

  private async change(name: string, action: PeriodAction): Promise<void> {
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
  async add(name: string, from: string, to: string, cap = ''): Promise<void> {
    const user = this.session.user();
    const sheet = this.session.sheet();
    if (!user || !sheet) throw new Error('Load a sheet first.');
    const added = await firstValueFrom(
      this.http.post<Period>(`/api/sheets/${encodeURIComponent(sheet.id)}/periods`, { user, name, from, to, cap }),
    );
    if (this.session.sheet()?.id === sheet.id) {
      this.list.update((l) => [...l, added].sort((a, b) => (a.from < b.from ? -1 : a.from > b.from ? 1 : 0)));
    }
  }

  /** Generate one period per calendar month from the from-date's month to the to-date's month,
   *  leaving out months already named or overlapping a period. Resolves to how many were made;
   *  rejects when the store refuses it (a to-date before the from-date). */
  async generate(from: string, to: string): Promise<number> {
    return this.generateWith({ from, to });
  }

  /** Generate the twelve monthly periods of a fiscal year (yyyy), from the sheet's fiscal start month,
   *  as {@link generate} does. Resolves to how many were made; rejects when the store refuses it. */
  async generateFiscalYear(fiscalYear: string): Promise<number> {
    return this.generateWith({ fiscalYear });
  }

  /** Generate the four calendar quarters of a year (yyyy; blank is the sheet's today's year) as periods named
   *  yyyy-Q1 to yyyy-Q4, leaving out quarters already named or overlapping a period. Resolves to how many were
   *  made; rejects when the store refuses it. */
  async generateQuarters(quarterYear: string): Promise<number> {
    return this.generateWith({ quarterYear });
  }

  /** Roll a fiscal year (yyyy) over: generate the next fiscal year's periods and carry each person's open figure
   *  into its first period. Resolves to how many periods were made; rejects when the store refuses it (not a
   *  steward, a bad year, or a year with no periods). */
  async rollover(year: string): Promise<number> {
    const user = this.session.user();
    const sheet = this.session.sheet();
    if (!user || !sheet) throw new Error('Load a sheet first.');
    const result = await firstValueFrom(
      this.http.post<{ made: number; periods: Period[] }>(`/api/sheets/${encodeURIComponent(sheet.id)}/rollover`, {
        user,
        year,
      }),
    );
    if (this.session.sheet()?.id === sheet.id) {
      this.list.set(result.periods);
    }
    return result.made;
  }

  /** Undo the sheet's last rollover (the steward who made it, on the same sheet-today). Rejects when the store
   *  refuses it. */
  async rolloverUndo(): Promise<void> {
    const user = this.session.user();
    const sheet = this.session.sheet();
    if (!user || !sheet) throw new Error('Load a sheet first.');
    const result = await firstValueFrom(
      this.http.post<{ made: number; periods: Period[] }>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/rollover-undo`,
        { user },
      ),
    );
    if (this.session.sheet()?.id === sheet.id) {
      this.list.set(result.periods);
    }
  }

  /** Paste opening balances, one name,period,amount per line. Resolves to how many lines went through;
   *  rejects when the store refuses the paste (any line in error refuses the whole paste). */
  async importOpenings(text: string): Promise<number> {
    const user = this.session.user();
    const sheet = this.session.sheet();
    if (!user || !sheet) throw new Error('Load a sheet first.');
    const result = await firstValueFrom(
      this.http.post<{ imported: number; periods: Period[] }>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/import-openings`,
        { user, text },
      ),
    );
    if (this.session.sheet()?.id === sheet.id) {
      this.list.set(result.periods);
    }
    return result.imported;
  }

  private async generateWith(body: { from?: string; to?: string; fiscalYear?: string; quarterYear?: string }): Promise<number> {
    const user = this.session.user();
    const sheet = this.session.sheet();
    if (!user || !sheet) throw new Error('Load a sheet first.');
    const result = await firstValueFrom(
      this.http.post<{ made: number; periods: Period[] }>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/generate-periods`,
        { user, ...body },
      ),
    );
    if (this.session.sheet()?.id === sheet.id) {
      this.list.set(result.periods);
    }
    return result.made;
  }
}
