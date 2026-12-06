import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

export interface Period {
  id: string;
  /** Unique on the sheet. */
  name: string;
  /** yyyy-mm-dd, inclusive. */
  from: string;
  /** yyyy-mm-dd, inclusive. */
  to: string;
  /** Closed: no claim dated inside it can be added, edited, opened, settled or voided. */
  closed: boolean;
  /** The due-total fixed when it was closed, two decimals; "" while open. */
  closedTotal: string;
  /** Each person's due-total fixed when it was closed, two decimals, by person id; empty while open. */
  personTotals: Record<string, string>;
  /** Soft-closed (with closed): its figures are fixed, but claims due by inside it can still be added and changed. */
  soft?: boolean;
  /** The most OPEN or PENDING claims a person may have in it; "" for no cap. */
  cap?: string;
  /** Each person's carried figure fixed when it was closed or soft-closed, two decimals, by person id; empty while open. */
  personCarried?: Record<string, string>;
  /** Locked by a steward: it cannot be reopened until unlocked. */
  locked?: boolean;
}

/** A date: yyyy-mm-dd. */
export const DATE_PATTERN = /^\d{4}-\d{2}-\d{2}$/;

/** The sheet's periods; no two overlap. */
@Injectable({ providedIn: 'root' })
export class Periods {
  private readonly http = inject(HttpClient);

  readonly list = signal<Period[]>([]);

  /** The periods, by from-date. */
  readonly sorted = computed(() => [...this.list()].sort((a, b) => a.from.localeCompare(b.from)));

  /** The period whose dates contain a date (yyyy-mm-dd); undefined when none does. */
  containing(date: string): Period | undefined {
    return this.list().find((p) => p.from <= date && date <= p.to);
  }

  /** Reads a sheet's periods from the store (without showing them). */
  fetch(sheetId: string, user: string): Promise<Period[]> {
    return firstValueFrom(
      this.http.get<Period[]>(`/api/sheets/${encodeURIComponent(sheetId)}/periods`, {
        headers: headers(user),
      }),
    );
  }

  /** Adds a period; rejects (and changes nothing) when refused. */
  async add(sheetId: string, user: string, name: string, from: string, to: string, cap = ''): Promise<void> {
    const period = await firstValueFrom(
      this.http.post<Period>(
        `/api/sheets/${encodeURIComponent(sheetId)}/periods`,
        { name, from, to, cap },
        { headers: headers(user) },
      ),
    );
    this.list.update((l) => [...l.filter((p) => p.id !== period.id), period]);
  }

  /** Generates monthly periods between two dates; resolves to how many were made; rejects (and changes nothing) when refused. */
  async generate(sheetId: string, user: string, from: string, to: string): Promise<number> {
    const result = await firstValueFrom(
      this.http.post<{ made: number; periods: Period[] }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/periods/generate`,
        { from, to },
        { headers: headers(user) },
      ),
    );
    const ids = new Set(result.periods.map((p) => p.id));
    this.list.update((l) => [...l.filter((p) => !ids.has(p.id)), ...result.periods]);
    return result.made;
  }

  /** Generates a fiscal year's twelve monthly periods as generate does; resolves to how many were made; rejects (and changes nothing) when refused. */
  async generateFiscalYear(sheetId: string, user: string, year: string): Promise<number> {
    const result = await firstValueFrom(
      this.http.post<{ made: number; periods: Period[] }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/periods/generate-fy`,
        { year },
        { headers: headers(user) },
      ),
    );
    const ids = new Set(result.periods.map((p) => p.id));
    this.list.update((l) => [...l.filter((p) => !ids.has(p.id)), ...result.periods]);
    return result.made;
  }

  /**
   * Rolls a fiscal year over (a steward only): generates the next fiscal year's periods and carries each person's
   * open figure into its first period; resolves to how many periods were made; rejects (and changes nothing) when refused.
   */
  async rollover(sheetId: string, user: string, year: string): Promise<number> {
    const result = await firstValueFrom(
      this.http.post<{ made: number; periods: Period[] }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/periods/rollover`,
        { year },
        { headers: headers(user) },
      ),
    );
    const ids = new Set(result.periods.map((p) => p.id));
    this.list.update((l) => [...l.filter((p) => !ids.has(p.id)), ...result.periods]);
    return result.made;
  }

  /**
   * Undoes the sheet's last rollover (the steward who made it, on the same sheet-today): removes the periods it
   * generated; rejects (and changes nothing) when refused.
   */
  async rolloverUndo(sheetId: string, user: string): Promise<void> {
    const result = await firstValueFrom(
      this.http.post<{ made: number; periods: Period[] }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/periods/rollover-undo`,
        {},
        { headers: headers(user) },
      ),
    );
    const ids = new Set(result.periods.map((p) => p.id));
    this.list.update((l) => l.filter((p) => !ids.has(p.id)));
  }

  /** Generates a year's four calendar quarters (yyyy-Q1..yyyy-Q4) as the period form adds them; resolves to how many were made; rejects (and changes nothing) when refused. */
  async generateQuarters(sheetId: string, user: string, year: string): Promise<number> {
    const result = await firstValueFrom(
      this.http.post<{ made: number; periods: Period[] }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/periods/generate-quarters`,
        { year },
        { headers: headers(user) },
      ),
    );
    const ids = new Set(result.periods.map((p) => p.id));
    this.list.update((l) => [...l.filter((p) => !ids.has(p.id)), ...result.periods]);
    return result.made;
  }

  /** Closes a period, fixing its due-total; rejects (and changes nothing) when refused. */
  async close(sheetId: string, user: string, id: string): Promise<void> {
    const period = await firstValueFrom(
      this.http.post<Period>(
        `/api/sheets/${encodeURIComponent(sheetId)}/periods/${encodeURIComponent(id)}/close`,
        null,
        { headers: headers(user) },
      ),
    );
    this.list.update((l) => l.map((p) => (p.id === period.id ? period : p)));
  }

  /** Soft-closes a period, fixing its figures while its claims stay changeable; rejects (and changes nothing) when refused. */
  async softClose(sheetId: string, user: string, id: string): Promise<void> {
    const period = await firstValueFrom(
      this.http.post<Period>(
        `/api/sheets/${encodeURIComponent(sheetId)}/periods/${encodeURIComponent(id)}/soft-close`,
        null,
        { headers: headers(user) },
      ),
    );
    this.list.update((l) => l.map((p) => (p.id === period.id ? period : p)));
  }

  /** Locks (or unlocks) a period, by a steward only; rejects (and changes nothing) when refused. */
  async setLocked(sheetId: string, user: string, id: string, lock: boolean): Promise<void> {
    const period = await firstValueFrom(
      this.http.post<Period>(
        `/api/sheets/${encodeURIComponent(sheetId)}/periods/${encodeURIComponent(id)}/${lock ? 'lock' : 'unlock'}`,
        null,
        { headers: headers(user) },
      ),
    );
    this.list.update((l) => l.map((p) => (p.id === period.id ? period : p)));
  }

  /** Reopens a closed period, making its due-total live again; rejects (and changes nothing) when refused. */
  async reopen(sheetId: string, user: string, id: string): Promise<void> {
    const period = await firstValueFrom(
      this.http.post<Period>(
        `/api/sheets/${encodeURIComponent(sheetId)}/periods/${encodeURIComponent(id)}/reopen`,
        null,
        { headers: headers(user) },
      ),
    );
    this.list.update((l) => l.map((p) => (p.id === period.id ? period : p)));
  }
}

function headers(user: string): HttpHeaders {
  return new HttpHeaders({ 'X-User': user });
}
