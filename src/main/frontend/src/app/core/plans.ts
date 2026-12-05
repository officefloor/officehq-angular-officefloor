import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Claims } from './claims';

/**
 * A person's plan: an amount, a start, either every N days or monthly on a day of the month (`day`, null for an
 * every-N-days plan) and an end, with how many claims it has made so far and its next dates after the sheet's today.
 */
export interface Plan {
  id: string;
  personId: string;
  amount: string;
  start: string;
  every: number;
  end: string;
  generated: number;
  day: number | null;
  /** The first five plan dates after the sheet's today and on or before the end, comma and space separated. */
  nextDates: string;
  /** Whether the plan is paused now (paused and not yet resumed): its dates from the pause on are skipped. */
  paused: boolean;
  /** The plan's amount changes, oldest first, each as `<date> amount=<amount>`. */
  changes: string[];
  /** The descendant sheet the plan's claims are made on, or '' for the plan's own sheet. */
  sheet: string;
}

/** The plan form's fields as typed. */
export interface PlanFields {
  amount: string;
  start: string;
  every: string;
  day: string;
  end: string;
  /** A descendant sheet's id to make the claims on, or blank for this sheet. */
  sheet: string;
}

/**
 * The sheet's plans, in the order they were added. Generating makes a DRAFT claim for every plan date (the start,
 * then every N days, up to the end and the sheet's today) that has none yet, by the claim form's rules.
 */
@Injectable({ providedIn: 'root' })
export class Plans {
  private readonly http = inject(HttpClient);
  private readonly claims = inject(Claims);

  /** The plans, in the order they were added. */
  readonly list = signal<Plan[]>([]);

  /** Reads a sheet's plans from the store (without showing them). */
  async fetch(sheetId: string, user: string): Promise<Plan[]> {
    return firstValueFrom(
      this.http.get<Plan[]>(`/api/sheets/${encodeURIComponent(sheetId)}/plans`, { headers: headers(user) }),
    );
  }

  /** Adds a plan to a person; rejects (and changes nothing) when refused. */
  async add(sheetId: string, user: string, personId: string, f: PlanFields): Promise<void> {
    const plan = await firstValueFrom(
      this.http.post<Plan>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${encodeURIComponent(personId)}/plans`,
        f,
        { headers: headers(user) },
      ),
    );
    this.list.update((l) => [...l, plan]);
  }

  /**
   * Pauses (true) or resumes (false) a plan on the sheet's today and shows it as now stored; rejects (and changes
   * nothing) when refused: pausing a paused plan or resuming a running one.
   */
  async setPaused(sheetId: string, user: string, planId: string, paused: boolean): Promise<void> {
    const plan = await firstValueFrom(
      this.http.post<Plan>(
        `/api/sheets/${encodeURIComponent(sheetId)}/plans/${encodeURIComponent(planId)}/${paused ? 'pause' : 'resume'}`,
        null,
        { headers: headers(user) },
      ),
    );
    this.list.update((l) => l.map((p) => (p.id === plan.id ? plan : p)));
  }

  /**
   * Changes a plan's amount from the sheet's today and shows it as now stored; claims generated from then on take
   * it. Rejects (and changes nothing) when refused: a bad amount.
   */
  async changeAmount(sheetId: string, user: string, planId: string, amount: string): Promise<void> {
    const plan = await firstValueFrom(
      this.http.post<Plan>(
        `/api/sheets/${encodeURIComponent(sheetId)}/plans/${encodeURIComponent(planId)}/amount`,
        { amount },
        { headers: headers(user) },
      ),
    );
    this.list.update((l) => l.map((p) => (p.id === plan.id ? plan : p)));
  }

  /** Makes the claims every plan is due; shows them and the plans' counts, and gives back how many were made. */
  async generate(sheetId: string, user: string): Promise<number> {
    const result = await firstValueFrom(
      this.http.post<{ made: number }>(`/api/sheets/${encodeURIComponent(sheetId)}/plans/generate`, null, {
        headers: headers(user),
      }),
    );
    const [plans] = await Promise.all([this.fetch(sheetId, user), this.claims.reload(sheetId, user)]);
    this.list.set(plans);
    return result.made;
  }
}

function headers(user: string): HttpHeaders {
  return new HttpHeaders({ 'X-User': user });
}
