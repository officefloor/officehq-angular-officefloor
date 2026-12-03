import { HttpClient } from '@angular/common/http';
import { Injectable, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { Claim, Claims } from '../claims/claims.service';

/** A person's plan: a DRAFT claim of the amount every N days (or on a day of every month) from the start up to the end. */
export interface Plan {
  id: number;
  personId: number;
  amount: string;
  start: string;
  /** Every N days, or null for a monthly plan. */
  every: number | null;
  /** The day of the month (1 to 31) a monthly plan runs on, or null. */
  day: number | null;
  end: string;
  /** How many claims the plan has made so far. */
  generated: number;
  /** The first five plan dates after the sheet's today and on or before the end (yyyy-mm-dd). */
  nextDates: string[];
  /** Whether the plan is paused now: its dates from the day paused until resumed are skipped. */
  paused: boolean;
  /** The plan's amount changes, oldest first: the day made (yyyy-mm-dd) and the new amount. */
  changes: { date: string; amount: string }[];
  /** The descendant sheet the plan's claims are made on, or null for its own sheet. */
  sheet: string | null;
}

/** The plans on the active sheet, in the order they were added; re-read each time a sheet is loaded. */
@Injectable({ providedIn: 'root' })
export class Plans {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly claims = inject(Claims);
  private request = 0;

  readonly list = signal<Plan[]>([]);

  constructor() {
    effect(() => {
      this.session.loads();
      // The next dates depend on the sheet's today, so re-read when it changes.
      this.session.sheet()?.today;
      untracked(() => this.reload().catch(() => this.list.set([])));
    });
  }

  async reload(): Promise<void> {
    const token = ++this.request;
    this.list.set([]);
    const sheet = this.session.sheet();
    if (!sheet) return;
    const plans = await firstValueFrom(this.http.get<Plan[]>(`/api/sheets/${encodeURIComponent(sheet.id)}/plans`));
    if (token === this.request && this.session.sheet()?.id === sheet.id) this.list.set(plans);
  }

  /** Add a plan to a person. Rejects when the store refuses it. */
  async add(personId: number, f: { amount: string; start: string; every: string; day: string; end: string; sheet: string }): Promise<void> {
    const { user, sheetId } = this.context();
    const plan = await firstValueFrom(
      this.http.post<Plan>(`/api/sheets/${encodeURIComponent(sheetId)}/people/${personId}/plans`, { user, ...f }),
    );
    if (this.session.sheet()?.id === sheetId) this.list.update((l) => [...l, plan]);
  }

  /** Pause (on) or resume (off) a plan as of the sheet's today. Rejects when the store refuses it. */
  async setPaused(planId: number, on: boolean): Promise<void> {
    const { user, sheetId } = this.context();
    const plan = await firstValueFrom(
      this.http.post<Plan>(
        `/api/sheets/${encodeURIComponent(sheetId)}/plans/${planId}/${on ? 'pause' : 'resume'}`,
        { user },
      ),
    );
    if (this.session.sheet()?.id === sheetId) this.list.update((l) => l.map((p) => (p.id === plan.id ? plan : p)));
  }

  /** Change a plan's amount as of the sheet's today. Rejects when the store refuses it. */
  async setAmount(planId: number, amount: string): Promise<void> {
    const { user, sheetId } = this.context();
    const plan = await firstValueFrom(
      this.http.post<Plan>(`/api/sheets/${encodeURIComponent(sheetId)}/plans/${planId}/amount`, { user, amount }),
    );
    if (this.session.sheet()?.id !== sheetId) return;
    this.list.update((l) => l.map((p) => (p.id === plan.id ? plan : p)));
    // The plan's drafts took the new amount: re-read the sheet's claims to show them.
    try {
      const res = await firstValueFrom(
        this.http.get<{ claims: Claim[] }>(`/api/sheets/${encodeURIComponent(sheetId)}/people`),
      );
      if (this.session.sheet()?.id === sheetId) {
        const fresh = new Map(res.claims.map((c) => [c.id, c]));
        this.claims.list.update((l) => l.map((c) => fresh.get(c.id) ?? c));
      }
    } catch {
      // the change went through; the claims show on the next load
    }
  }

  /** Make the plans' due claims; resolves to how many were made. */
  async generate(): Promise<number> {
    const { user, sheetId } = this.context();
    const res = await firstValueFrom(
      this.http.post<{ made: number; claims: Claim[]; plans: Plan[] }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/generate-plans`,
        { user },
      ),
    );
    if (this.session.sheet()?.id === sheetId) {
      this.claims.list.update((l) => [...[...res.claims].reverse(), ...l]);
      this.list.set(res.plans);
    }
    return res.made;
  }

  private context(): { user: string; sheetId: string } {
    const user = this.session.user();
    const sheet = this.session.sheet();
    if (!user || !sheet) throw new Error('Load a sheet first.');
    return { user, sheetId: sheet.id };
  }
}
