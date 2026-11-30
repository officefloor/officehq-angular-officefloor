import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { Claim, ClaimsStore } from '../claims/claims-store';

export interface Plan {
  id: number;
  personId: number;
  /** The amount with two decimals. */
  amount: string;
  /** yyyy-mm-dd */
  start: string;
  /** Every how many days a claim is made; null for a monthly plan. */
  every: number | null;
  /** The day of the month a monthly plan's claims fall on (the month's last day when beyond it); null otherwise. */
  day: number | null;
  /** yyyy-mm-dd */
  end: string;
  /** How many claims the plan has made so far. */
  generated: number;
  /** The first five plan dates (yyyy-mm-dd) after the sheet's today and on or before the end. */
  next: string[];
  /** Whether the plan is paused now (its dates from the pause on are skipped until it is resumed). */
  paused: boolean;
  /** The plan's amount changes, oldest first, each as "<yyyy-mm-dd> amount=<amount>". */
  changes: string[];
  /** The descendant sheet the plan's claims are made on (for the person of the same name there); null for this sheet. */
  sheet: string | null;
}

export interface PlanFields {
  amount: string;
  start: string;
  every: string;
  /** The day of the month (1 to 31), instead of every. */
  day: string;
  end: string;
  /** A descendant sheet's id to make the claims on; blank for this sheet. */
  sheet: string;
}

/** The plans on the active sheet, as the store holds them, in the order they were added. */
@Injectable({ providedIn: 'root' })
export class PlansStore {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly claims = inject(ClaimsStore);

  readonly plans = signal<Plan[]>([]);
  private loads = 0;

  /** Each person's plans, in the order they were added, by the person's id. */
  readonly byPerson = computed(() => {
    const map = new Map<number, Plan[]>();
    for (const p of this.plans()) map.set(p.personId, [...(map.get(p.personId) ?? []), p]);
    return map;
  });

  /** Re-reads the plans of a sheet from the store. */
  async load(sheetId: string): Promise<void> {
    const load = ++this.loads;
    this.plans.set([]);
    const plans = await firstValueFrom(this.http.get<Plan[]>(`/api/sheets/${encodeURIComponent(sheetId)}/plans`));
    if (load === this.loads) this.plans.set(plans);
  }

  /** Gives the person a plan; a refusal becomes an Error carrying the server's reason. */
  async add(personId: number, f: PlanFields): Promise<void> {
    const { sheetId, user } = this.context();
    const plan = await this.send(
      this.http.post<Plan>(`/api/sheets/${encodeURIComponent(sheetId)}/people/${personId}/plans`, { user, ...f }),
    );
    if (this.session.sheetId() === sheetId) {
      this.plans.update((list) => [...list.filter((p) => p.id !== plan.id), plan].sort((a, b) => a.id - b.id));
    }
  }

  /** Pauses (true) or resumes (false) the plan; a refusal becomes an Error carrying the server's reason. */
  async pause(planId: number, paused: boolean): Promise<void> {
    const { sheetId, user } = this.context();
    const plan = await this.send(
      this.http.post<Plan>(`/api/sheets/${encodeURIComponent(sheetId)}/plans/${planId}/pause`, { user, paused }),
    );
    if (this.session.sheetId() === sheetId) {
      this.plans.update((list) => list.map((p) => (p.id === plan.id ? plan : p)));
    }
  }

  /**
   * Changes the plan's amount from the sheet's today on, and that of the claims it made that are still
   * drafts (so the claims are re-read); a refusal becomes an Error carrying the server's reason.
   */
  async changeAmount(planId: number, amount: string): Promise<void> {
    const { sheetId, user } = this.context();
    const plan = await this.send(
      this.http.post<Plan>(`/api/sheets/${encodeURIComponent(sheetId)}/plans/${planId}/amount`, { user, amount }),
    );
    if (this.session.sheetId() === sheetId) {
      this.plans.update((list) => list.map((p) => (p.id === plan.id ? plan : p)));
      await this.claims.load(sheetId);
    }
  }

  /** Makes the plans' claims that are due: resolves to how many were made. */
  async generate(): Promise<number> {
    const { sheetId, user } = this.context();
    const result = await this.send(
      this.http.post<{ made: number; claims: Claim[]; plans: Plan[] }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/plans/generate`,
        { user },
      ),
    );
    if (this.session.sheetId() === sheetId) {
      for (const claim of result.claims) this.claims.added(claim);
      this.plans.set(result.plans);
    }
    return result.made;
  }

  private context(): { sheetId: string; user: string } {
    const sheetId = this.session.sheetId();
    const user = this.session.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    return { sheetId, user };
  }

  private async send<T>(request: Observable<T>): Promise<T> {
    try {
      return await firstValueFrom(request);
    } catch (e) {
      const reason = e instanceof HttpErrorResponse ? (e.error as { error?: unknown } | null)?.error : null;
      throw new Error(typeof reason === 'string' ? reason : 'The change could not be saved.');
    }
  }
}
