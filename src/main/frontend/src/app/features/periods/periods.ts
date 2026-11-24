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
  /** Soft-closed: its figures are fixed while its claims can still change. */
  soft: boolean;
}

/** Whether a period's figures are fixed: closed or soft-closed. */
export function fixed(p: Period): boolean {
  return p.closed || p.soft;
}

/** The period whose dates contain the date; undefined when none does. */
export function periodOf(periods: Period[], date: string): Period | undefined {
  return periods.find((p) => p.from <= date && date <= p.to);
}

/** The active sheet's periods, by from-date; re-read on every sheet load. */
@Injectable({ providedIn: 'root' })
export class Periods {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private seq = 0;

  readonly list = signal<Period[]>([]);

  constructor() {
    effect(() => {
      const id = this.session.sheetId();
      this.session.loads();
      void this.reload(id);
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

  async add(name: string, from: string, to: string): Promise<void> {
    const sheet = this.session.sheetId();
    if (!sheet) throw new Error('No sheet loaded.');
    const p = await firstValueFrom(
      this.http.post<Period>(this.url(sheet), { name, from, to, user: this.session.user() ?? '' }),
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

  private async act(name: string, action: 'close' | 'soft-close' | 'reopen'): Promise<void> {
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
