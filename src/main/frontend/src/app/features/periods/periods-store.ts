import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Observable, firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

export interface Period {
  id: number;
  name: string;
  /** yyyy-mm-dd, inclusive. */
  from: string;
  /** yyyy-mm-dd, inclusive. */
  to: string;
  /** Whether the period is closed: no claim whose due-by falls inside it can change. */
  closed: boolean;
  /** The due-total fixed when it was closed, two decimals; null while open. */
  closedTotal: string | null;
  /** Each person's due-total for it fixed when it was closed, by person id; empty while open. */
  personTotals: Record<string, string>;
  /** Each person's carried figure for it fixed when it was closed, by person id; empty while open. */
  personCarried?: Record<string, string>;
  /** Each person's opening balance for it, by person id: counted in their live carried figure while open. */
  personOpening?: Record<string, string>;
  /** Whether a closed period is soft-closed: its figures are fixed, but its claims can still change. */
  soft: boolean;
  /** The most OPEN or PENDING claims one person may have in it; null for no cap. */
  cap: number | null;
  /** Whether a steward has locked it: a locked period cannot be reopened. */
  locked: boolean;
  /** How many claims belong to it (their due-by falls inside it), VOID and DELETED claims left out. */
  claimsCount: number;
}

/** A date as yyyy-mm-dd. */
export const DATE = /^\d{4}-\d{2}-\d{2}$/;

/** The periods on the active sheet, by from-date, as the store holds them. */
@Injectable({ providedIn: 'root' })
export class PeriodsStore {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  readonly periods = signal<Period[]>([]);
  private loads = 0;

  /** The period whose dates contain the date (yyyy-mm-dd), or undefined when none does. */
  periodOf(date: string): Period | undefined {
    return this.periods().find((p) => p.from <= date && date <= p.to);
  }

  /** Re-reads the periods of a sheet from the store. */
  async load(sheetId: string): Promise<void> {
    const load = ++this.loads;
    this.periods.set([]);
    const periods = await firstValueFrom(
      this.http.get<Period[]>(`/api/sheets/${encodeURIComponent(sheetId)}/periods`),
    );
    if (load === this.loads) this.periods.set(periods);
  }

  /**
   * Adds a period (a blank from-date is the sheet's today) with its cap on open claims per person (null
   * for none); the store refuses a bad one.
   */
  async add(name: string, from: string | null, to: string, cap: string | null = null): Promise<void> {
    const sheetId = this.session.sheetId();
    const user = this.session.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    let period: Period;
    try {
      period = await firstValueFrom(
        this.http.post<Period>(`/api/sheets/${encodeURIComponent(sheetId)}/periods`, { user, name, from, to, cap }),
      );
    } catch (e) {
      const reason = e instanceof HttpErrorResponse ? (e.error as { error?: unknown } | null)?.error : null;
      throw new Error(typeof reason === 'string' ? reason : 'The change could not be saved.');
    }
    if (this.session.sheetId() === sheetId) {
      this.periods.update((list) =>
        [...list, period].sort((a, b) => a.from.localeCompare(b.from) || a.id - b.id),
      );
    }
  }

  /**
   * Generates one period per calendar month from the from-date's month to the to-date's month (a blank
   * from-date is the sheet's today); months already named or overlapping a period are left out. Resolves
   * to how many were made; the store refuses a to-date before the from-date.
   */
  async generate(from: string | null, to: string): Promise<number> {
    return this.generateAt('generate', { from, to });
  }

  /**
   * Generates the twelve monthly periods of fiscal year FY<year> (from the sheet's fiscal start month in
   * that year), exactly as the period generator does. Resolves to how many were made.
   */
  async generateFiscalYear(year: string): Promise<number> {
    return this.generateAt('generate-fy', { year });
  }

  /**
   * Generates the four calendar quarters of a year as periods named <year>-Q1 to <year>-Q4, each as the
   * period form would add it (a quarter that exists or overlaps is left out). Resolves to how many were made.
   */
  async generateQuarters(year: string): Promise<number> {
    return this.generateAt('generate-quarters', { year });
  }

  /**
   * Rolls fiscal year FY<year> over (a steward only): makes the next fiscal year's twelve periods as the
   * fiscal year generator does and carries each person's open figure into the new year's first period.
   * Resolves to how many periods were made.
   */
  async rollover(year: string): Promise<number> {
    return this.generateAt('rollover', { year });
  }

  /**
   * Undoes the sheet's last rollover (only its steward, on the sheet-today it was made, while no claim belongs
   * to a period it made): its periods are removed and its openings taken back; the periods are re-read.
   */
  async rolloverUndo(): Promise<void> {
    const sheetId = this.session.sheetId();
    const user = this.session.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    try {
      await firstValueFrom(
        this.http.post(`/api/sheets/${encodeURIComponent(sheetId)}/periods/rollover-undo`, { user }),
      );
    } catch (e) {
      const reason = e instanceof HttpErrorResponse ? (e.error as { error?: unknown } | null)?.error : null;
      throw new Error(typeof reason === 'string' ? reason : 'The change could not be saved.');
    }
    if (this.session.sheetId() === sheetId) await this.load(sheetId);
  }

  private async generateAt(path: string, body: Record<string, unknown>): Promise<number> {
    const sheetId = this.session.sheetId();
    const user = this.session.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    let result: { made: number; periods: Period[] };
    try {
      result = await firstValueFrom(
        this.http.post<{ made: number; periods: Period[] }>(
          `/api/sheets/${encodeURIComponent(sheetId)}/periods/${path}`,
          { user, ...body },
        ),
      );
    } catch (e) {
      const reason = e instanceof HttpErrorResponse ? (e.error as { error?: unknown } | null)?.error : null;
      throw new Error(typeof reason === 'string' ? reason : 'The change could not be saved.');
    }
    if (this.session.sheetId() === sheetId) {
      this.periods.update((list) =>
        [...list, ...result.periods].sort((a, b) => a.from.localeCompare(b.from) || a.id - b.id),
      );
    }
    return result.made;
  }

  /** Closes a period, fixing its due-total; the store refuses one already closed. */
  close(id: number): Promise<void> {
    return this.change(id, 'close');
  }

  /** Soft-closes an open period, fixing its figures while its claims stay open to change. */
  softClose(id: number): Promise<void> {
    return this.change(id, 'soft-close');
  }

  /** Reopens a closed period, making its due-total live again; the store refuses all but a steward. */
  reopen(id: number): Promise<void> {
    return this.change(id, 'reopen');
  }

  /** Locks a period so it cannot be reopened; the store refuses all but a steward. */
  lock(id: number): Promise<void> {
    return this.change(id, 'lock');
  }

  /** Unlocks a locked period; the store refuses all but a steward. */
  unlock(id: number): Promise<void> {
    return this.change(id, 'unlock');
  }

  private async change(id: number, action: 'close' | 'soft-close' | 'reopen' | 'lock' | 'unlock'): Promise<void> {
    const sheetId = this.session.sheetId();
    const user = this.session.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    let period: Period;
    try {
      period = await firstValueFrom(
        this.http.put<Period>(`/api/sheets/${encodeURIComponent(sheetId)}/periods/${id}/${action}`, { user }),
      );
    } catch (e) {
      const reason = e instanceof HttpErrorResponse ? (e.error as { error?: unknown } | null)?.error : null;
      throw new Error(typeof reason === 'string' ? reason : 'The change could not be saved.');
    }
    if (this.session.sheetId() === sheetId) {
      this.periods.update((list) =>
        list.map((p) => (p.id === period.id ? { ...period, personOpening: p.personOpening } : p)),
      );
    }
  }

  /**
   * Pastes opening balances: lines of name,period,amount, each adding its amount to the person's
   * carried figure for the period. Every line is checked first; one bad line refuses them all. Resolves
   * to how many lines went through, with the periods re-read.
   */
  async pasteOpenings(text: string): Promise<number> {
    const sheetId = this.session.sheetId();
    const user = this.session.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    let result: { added: number };
    try {
      result = await firstValueFrom(
        this.http.post<{ added: number }>(`/api/sheets/${encodeURIComponent(sheetId)}/openings`, { user, text }),
      );
    } catch (e) {
      const reason = e instanceof HttpErrorResponse ? (e.error as { error?: unknown } | null)?.error : null;
      throw new Error(typeof reason === 'string' ? reason : 'The change could not be saved.');
    }
    if (this.session.sheetId() === sheetId) await this.load(sheetId);
    return result.added;
  }
}
