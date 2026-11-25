import { HttpClient } from '@angular/common/http';
import { Injectable, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { Claim, Claims } from '../claims/claims';

/** A person's statements: how many were taken, and the last one's due-total and date. */
export interface StatementSummary {
  personId: number;
  count: number;
  /** Two decimals or n/a; null when none was taken. */
  dueTotal: string | null;
  /** yyyy-mm-dd; null when none was taken. */
  date: string | null;
  /** Every statement still standing, in the order they were taken. */
  lines?: StatementLine[];
}

/** One statement: the date it was taken on (yyyy-mm-dd) and its due-total (two decimals or n/a). */
export interface StatementLine {
  date: string;
  dueTotal: string;
}

interface StatementTaken {
  summary: StatementSummary;
  claims: Claim[];
}

/** The active sheet's statement summaries per person; re-read on every sheet load. */
@Injectable({ providedIn: 'root' })
export class Statements {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly claims = inject(Claims);
  private seq = 0;

  readonly byPerson = signal<Map<number, StatementSummary>>(new Map());

  constructor() {
    effect(() => {
      const id = this.session.sheetId();
      this.session.loads();
      void this.reload(id);
    });
  }

  private url(sheet: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}`;
  }

  private async reload(sheet: string | null): Promise<void> {
    const seq = ++this.seq;
    this.byPerson.set(new Map());
    if (!sheet) return;
    try {
      const list = await firstValueFrom(this.http.get<StatementSummary[]>(`${this.url(sheet)}/statements`));
      if (seq === this.seq) this.byPerson.set(new Map(list.map((s) => [s.personId, s])));
    } catch {
      /* the summaries stay empty; the next load tries again */
    }
  }

  /** Forget a person's statements (their person was merged away). */
  drop(personId: number): void {
    this.byPerson.update((m) => {
      const next = new Map(m);
      next.delete(personId);
      return next;
    });
  }

  /** Take the person's statement: binds their counting claims to their figures as of now, or as of
   *  {@code asOf} (yyyy-mm-dd, on or before the sheet's today) when given. */
  async take(personId: number, asOf = ''): Promise<void> {
    const sheet = this.session.sheetId();
    if (!sheet) throw new Error('No sheet loaded.');
    const res = await firstValueFrom(
      this.http.post<StatementTaken>(`${this.url(sheet)}/people/${personId}/statement`, {
        user: this.session.user() ?? '',
        asOf,
      }),
    );
    if (this.session.sheetId() !== sheet) return;
    this.claims.replacePerson(sheet, personId, res.claims);
    this.byPerson.update((m) => new Map(m).set(personId, res.summary));
  }

  /** Cancel the person's last statement (a steward only): the claims it bound become live again. */
  async cancel(personId: number): Promise<void> {
    const sheet = this.session.sheetId();
    if (!sheet) throw new Error('No sheet loaded.');
    const res = await firstValueFrom(
      this.http.post<StatementTaken>(`${this.url(sheet)}/people/${personId}/statement/cancel`, {
        user: this.session.user() ?? '',
      }),
    );
    if (this.session.sheetId() !== sheet) return;
    this.claims.replacePerson(sheet, personId, res.claims);
    this.byPerson.update((m) => new Map(m).set(personId, res.summary));
  }
}
