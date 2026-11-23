import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

export interface Period {
  /** Unique on the sheet. */
  name: string;
  /** yyyy-mm-dd, inclusive. */
  from: string;
  /** yyyy-mm-dd, inclusive. */
  to: string;
  /** Closed: its due-total is fixed and no claim dated in it can change. */
  closed: boolean;
  /** The due-total fixed when it was closed (two decimals); null while open. */
  closedTotal: string | null;
  /** Each person's due-total for it fixed when it was closed (two decimals), by person id; empty while open. */
  personTotals?: Record<string, string>;
  /** Soft-closed: its figures are fixed as when closed, but claims dated in it can still change (closed is false). */
  soft?: boolean;
  /** The most OPEN or PENDING claims a person may have in it; null when there is no cap. */
  cap?: number | null;
  /** Each person's carried figure for it fixed when it was closed or soft-closed (two decimals), by person id; empty while open. */
  personCarried?: Record<string, string>;
  /** Each person's opening balance pasted for it (two decimals), by person id: added to their live carried figure while open. */
  personOpening?: Record<string, string>;
  /** Locked by a steward: it cannot be reopened until unlocked. */
  locked?: boolean;
  /**
   * Every pool member's cut for it fixed when it was closed or soft-closed (two decimals), by pool name then member key;
   * empty while open.
   */
  poolCuts?: Record<string, Record<string, string>>;
}

/** The fiscal year (FY<yyyy>, by the calendar year its first day falls in) that `date` (yyyy-mm-dd) falls in. */
export function fiscalYearOf(date: string, startMonth: number): string {
  const year = Number(date.slice(0, 4));
  const month = Number(date.slice(5, 7));
  return `FY${month >= startMonth ? year : year - 1}`;
}

/** The period whose dates (inclusive) contain `date` (yyyy-mm-dd); null when none does. Periods never overlap. */
export function periodOf(periods: readonly Period[], date: string): Period | null {
  return periods.find((p) => p.from <= date && date <= p.to) ?? null;
}

/** The periods on the active sheet, read from and written to the store. */
@Injectable({ providedIn: 'root' })
export class PeriodsService {
  private readonly http = inject(HttpClient);
  private loadSeq = 0;

  /** The periods on the loaded sheet, by from-date. */
  readonly periods = signal<Period[]>([]);

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}/periods`;
  }

  /** Re-read the sheet's periods from the store. Only the latest load wins. */
  async reload(sheetId: string): Promise<void> {
    const seq = ++this.loadSeq;
    this.periods.set([]);
    const list = await firstValueFrom(this.http.get<Period[]>(this.base(sheetId)));
    if (seq === this.loadSeq) this.periods.set([...list].sort(byFrom));
  }

  /**
   * Paste opening balances, one per line of name,period,amount; one refused line changes nothing. How many lines
   * went through. The periods are then re-read so their openings show.
   */
  async importOpenings(sheetId: string, user: string, text: string): Promise<number> {
    const res = await firstValueFrom(
      this.http.post<{ imported: number }>(`/api/sheets/${encodeURIComponent(sheetId)}/import-openings`, { user, text }),
    );
    const seq = ++this.loadSeq;
    const list = await firstValueFrom(this.http.get<Period[]>(this.base(sheetId)));
    if (seq === this.loadSeq) this.periods.set([...list].sort(byFrom));
    return res.imported;
  }

  /** Add a period, with an optional cap (blank: none); refused by the store when its name is taken, its dates or cap are bad or it overlaps another. */
  async add(sheetId: string, user: string, name: string, from: string, to: string, cap = ''): Promise<Period> {
    const saved = await firstValueFrom(this.http.post<Period>(this.base(sheetId), { user, name, from, to, cap }));
    this.periods.update((list) => [...list.filter((p) => p.name !== saved.name), saved].sort(byFrom));
    return saved;
  }

  /** Generate one yyyy-mm period per calendar month from..to; months taken or overlapping are left out. How many were made. */
  async generate(sheetId: string, user: string, from: string, to: string): Promise<number> {
    const res = await firstValueFrom(
      this.http.post<{ made: number; periods: Period[] }>(`${this.base(sheetId)}/generate`, { user, from, to }),
    );
    const names = new Set(res.periods.map((p) => p.name));
    this.periods.update((list) => [...list.filter((p) => !names.has(p.name)), ...res.periods].sort(byFrom));
    return res.made;
  }

  /** Generate the calendar year's four <yyyy>-Q1..Q4 periods; quarters taken or overlapping are left out. How many were made. */
  async generateQuarters(sheetId: string, user: string, year: string): Promise<number> {
    const res = await firstValueFrom(
      this.http.post<{ made: number; periods: Period[] }>(`${this.base(sheetId)}/generate-quarters`, { user, year }),
    );
    const names = new Set(res.periods.map((p) => p.name));
    this.periods.update((list) => [...list.filter((p) => !names.has(p.name)), ...res.periods].sort(byFrom));
    return res.made;
  }

  /** Generate the fiscal year's twelve yyyy-mm periods, as generate does over its months. How many were made. */
  async generateFy(sheetId: string, user: string, year: string): Promise<number> {
    const res = await firstValueFrom(
      this.http.post<{ made: number; periods: Period[] }>(`${this.base(sheetId)}/generate-fy`, { user, year }),
    );
    const names = new Set(res.periods.map((p) => p.name));
    this.periods.update((list) => [...list.filter((p) => !names.has(p.name)), ...res.periods].sort(byFrom));
    return res.made;
  }

  /** Roll a fiscal year over (a steward only): the next year's periods are made and open figures carried in. How many periods were made. */
  async rollover(sheetId: string, user: string, year: string): Promise<number> {
    const res = await firstValueFrom(
      this.http.post<{ made: number; periods: Period[] }>(`${this.base(sheetId)}/rollover`, { user, year }),
    );
    await this.reload(sheetId);
    return res.made;
  }

  /**
   * Undo the sheet's last rollover (only the steward who made it, on the same sheet-today): the periods it generated
   * are removed and the openings it set taken back. The periods are then re-read. How many periods were removed.
   */
  async rolloverUndo(sheetId: string, user: string): Promise<number> {
    const res = await firstValueFrom(
      this.http.post<{ made: number }>(`${this.base(sheetId)}/rollover-undo`, { user }),
    );
    await this.reload(sheetId);
    return res.made;
  }

  /** Close a period, fixing its due-total; refused by the store when it is missing or already closed. */
  async close(sheetId: string, user: string, name: string): Promise<Period> {
    const saved = await firstValueFrom(
      this.http.post<Period>(`${this.base(sheetId)}/${encodeURIComponent(name)}/close`, { user }),
    );
    this.periods.update((list) => list.map((p) => (p.name === saved.name ? saved : p)));
    return saved;
  }

  /** Soft-close a period, fixing its figures while its claims can still change; refused by the store when it is missing or already (soft-)closed. */
  async softClose(sheetId: string, user: string, name: string): Promise<Period> {
    const saved = await firstValueFrom(
      this.http.post<Period>(`${this.base(sheetId)}/${encodeURIComponent(name)}/soft-close`, { user }),
    );
    this.periods.update((list) => list.map((p) => (p.name === saved.name ? saved : p)));
    return saved;
  }

  /** Reopen a closed period (steward only): its due-total is live again; refused by the store otherwise. */
  async reopen(sheetId: string, user: string, name: string): Promise<Period> {
    const saved = await firstValueFrom(
      this.http.post<Period>(`${this.base(sheetId)}/${encodeURIComponent(name)}/reopen`, { user }),
    );
    this.periods.update((list) => list.map((p) => (p.name === saved.name ? saved : p)));
    return saved;
  }

  /** Lock (steward only) a period so it cannot be reopened; refused by the store when it is already locked. */
  async lock(sheetId: string, user: string, name: string): Promise<Period> {
    return this.post(sheetId, user, name, 'lock');
  }

  /** Unlock (steward only) a locked period; refused by the store when it is not locked. */
  async unlock(sheetId: string, user: string, name: string): Promise<Period> {
    return this.post(sheetId, user, name, 'unlock');
  }

  private async post(sheetId: string, user: string, name: string, action: string): Promise<Period> {
    const saved = await firstValueFrom(
      this.http.post<Period>(`${this.base(sheetId)}/${encodeURIComponent(name)}/${action}`, { user }),
    );
    this.periods.update((list) => list.map((p) => (p.name === saved.name ? saved : p)));
    return saved;
  }
}

function byFrom(a: Period, b: Period): number {
  return a.from.localeCompare(b.from) || a.name.localeCompare(b.name);
}
