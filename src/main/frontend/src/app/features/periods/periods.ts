import { SheetReads } from '../../core/sheet-reads';
import { HttpClient } from '@angular/common/http';
import { Injectable, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

export interface Period {
  name: string;
  /** yyyy-mm-dd, inclusive. */
  from: string;
  /** yyyy-mm-dd, inclusive. */
  to: string;
  closed: boolean;
  /** The due-total fixed when the period was closed; null while open. */
  closedTotal: string | null;
  /** Each person's due-total for the period fixed when it was closed, by person id; empty while open. */
  closedPeople: Record<string, string>;
  /** Each person's carried figure fixed when it was closed or soft-closed (by person id); empty while open. */
  closedCarried?: Record<string, string>;
  /** Each person's opening balance for the period (by person id; absent for none): adds to their live carried figure. */
  openings?: Record<string, string>;
  /** Soft-closed: its figures are fixed while its claims can still change. */
  soft: boolean;
  /** The most OPEN or PENDING claims a person may have in the period; null when none. */
  cap: number | null;
  /** Locked by a steward: it cannot be reopened until unlocked. */
  locked?: boolean;
}

/** Whether a period's figures are fixed: closed or soft-closed. */
export function fixed(p: Period): boolean {
  return p.closed || p.soft;
}

/** The period whose dates contain the date; undefined when none does. */
export function periodOf(periods: Period[], date: string): Period | undefined {
  return periods.find((p) => p.from <= date && date <= p.to);
}

/** The fiscal year (FY<yyyy>, named by the calendar year its first day falls in) a date (yyyy-mm-dd)
 *  falls in, for fiscal years starting in month {@code startMonth} (1 to 12). */
export function fiscalYearOf(date: string, startMonth: number): string {
  const year = Number(date.slice(0, 4));
  const month = Number(date.slice(5, 7));
  return 'FY' + String(month >= startMonth ? year : year - 1).padStart(4, '0');
}

/** The active sheet's periods, by from-date; re-read on every sheet load. */
@Injectable({ providedIn: 'root' })
export class Periods {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly reads = inject(SheetReads);
  private seq = 0;

  readonly list = signal<Period[]>([]);

  constructor() {
    effect(() => {
      const id = this.session.sheetId();
      this.session.loads();
      void this.reads.track(this.reload(id));
    });
  }

  private url(sheet: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}/periods`;
  }

  private async reload(sheet: string | null): Promise<void> {
    const seq = ++this.seq;
    this.list.set([]);
    if (!sheet) return;
    try {
      const periods = await firstValueFrom(this.http.get<Period[]>(this.url(sheet)));
      if (seq === this.seq) this.list.set(periods);
    } catch {
      /* the list stays empty; the next load tries again */
    }
  }

  async add(name: string, from: string, to: string, cap = ''): Promise<void> {
    const sheet = this.session.sheetId();
    if (!sheet) throw new Error('No sheet loaded.');
    const p = await firstValueFrom(
      this.http.post<Period>(this.url(sheet), { name, from, to, cap, user: this.session.user() ?? '' }),
    );
    this.put(sheet, p);
  }

  /** Make one period per month between the dates; resolves to how many were made. */
  async generate(from: string, to: string): Promise<number> {
    const sheet = this.session.sheetId();
    if (!sheet) throw new Error('No sheet loaded.');
    const r = await firstValueFrom(
      this.http.post<{ made: number; periods: Period[] }>(`${this.url(sheet)}/generate`, {
        from,
        to,
        user: this.session.user() ?? '',
      }),
    );
    for (const p of r.periods) this.put(sheet, p);
    return r.made;
  }

  /** Make the fiscal year's twelve monthly periods as {@link generate} does; resolves to how many were made. */
  async generateFiscalYear(year: string): Promise<number> {
    const sheet = this.session.sheetId();
    if (!sheet) throw new Error('No sheet loaded.');
    const r = await firstValueFrom(
      this.http.post<{ made: number; periods: Period[] }>(`${this.url(sheet)}/generate-fy`, {
        year,
        user: this.session.user() ?? '',
      }),
    );
    for (const p of r.periods) this.put(sheet, p);
    return r.made;
  }

  /** Make the calendar year's four quarterly periods (yyyy-Q1..yyyy-Q4), leaving out any whose name
   *  is taken or whose days overlap; resolves to how many were made. */
  async generateQuarters(year: string): Promise<number> {
    const sheet = this.session.sheetId();
    if (!sheet) throw new Error('No sheet loaded.');
    const r = await firstValueFrom(
      this.http.post<{ made: number; periods: Period[] }>(`${this.url(sheet)}/generate-quarters`, {
        year,
        user: this.session.user() ?? '',
      }),
    );
    for (const p of r.periods) this.put(sheet, p);
    return r.made;
  }

  /** Roll the fiscal year over (a steward only): make the next fiscal year's monthly periods and carry
   *  each person's open figure into its first period. Resolves to how many periods were made. */
  async rollover(year: string): Promise<number> {
    const sheet = this.session.sheetId();
    if (!sheet) throw new Error('No sheet loaded.');
    const r = await firstValueFrom(
      this.http.post<{ made: number; periods: Period[] }>(`${this.url(sheet)}/rollover`, {
        year,
        user: this.session.user() ?? '',
      }),
    );
    for (const p of r.periods) this.put(sheet, p);
    return r.made;
  }

  /** Undo the sheet's last rollover (the steward who made it, on the same sheet-today): its periods
   *  are removed and its opening balances taken back. */
  async undoRollover(): Promise<void> {
    const sheet = this.session.sheetId();
    if (!sheet) throw new Error('No sheet loaded.');
    const r = await firstValueFrom(
      this.http.post<{ made: number; periods: Period[] }>(`${this.url(sheet)}/rollover/undo`, {
        user: this.session.user() ?? '',
      }),
    );
    if (this.session.sheetId() === sheet) {
      this.seq++;
      this.list.set([...r.periods].sort((a, b) => a.from.localeCompare(b.from)));
    }
  }

  /** Paste opening balances (lines of name,period,amount), each adding to a person's carried figure
   *  for a period; the whole paste is refused on any bad line. Resolves to how many lines went through. */
  async importOpenings(text: string): Promise<number> {
    const sheet = this.session.sheetId();
    if (!sheet) throw new Error('No sheet loaded.');
    const r = await firstValueFrom(
      this.http.post<{ count: number; periods: Period[] }>(
        `/api/sheets/${encodeURIComponent(sheet)}/openings/import`,
        { text, user: this.session.user() ?? '' },
      ),
    );
    for (const p of r.periods) this.put(sheet, p);
    return r.count;
  }

  /** Close a period, fixing its due-total; refused when it is already closed. */
  close(name: string): Promise<void> {
    return this.act(name, 'close');
  }

  /** Soft-close a period, fixing its figures while its claims can still change. */
  softClose(name: string): Promise<void> {
    return this.act(name, 'soft-close');
  }

  /** Reopen a closed period, making its due-total live again; a steward only. */
  reopen(name: string): Promise<void> {
    return this.act(name, 'reopen');
  }

  /** Lock a period so it cannot be reopened; a steward only. */
  lock(name: string): Promise<void> {
    return this.act(name, 'lock');
  }

  /** Unlock a locked period; a steward only. */
  unlock(name: string): Promise<void> {
    return this.act(name, 'unlock');
  }

  private async act(name: string, action: 'close' | 'soft-close' | 'reopen' | 'lock' | 'unlock'): Promise<void> {
    const sheet = this.session.sheetId();
    if (!sheet) throw new Error('No sheet loaded.');
    const p = await firstValueFrom(
      this.http.put<Period>(`${this.url(sheet)}/${encodeURIComponent(name)}`, {
        action,
        user: this.session.user() ?? '',
      }),
    );
    this.put(sheet, p);
  }

  private put(sheet: string, p: Period): void {
    if (this.session.sheetId() === sheet) {
      this.list.update((l) =>
        [...l.filter((x) => x.name !== p.name), p].sort((a, b) => a.from.localeCompare(b.from)),
      );
    }
  }
}
