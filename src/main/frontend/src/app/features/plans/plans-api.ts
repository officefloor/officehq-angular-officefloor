import { Injectable, effect, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Session } from '../../core/session';
import { Claim } from '../claims/claims-api';

/**
 * A person's plan: an amount every `every` days, or monthly on day `day` of the month (the other null), from
 * start to end (yyyy-mm-dd), how many claims it has made, and its next dates: the first five plan dates
 * after the sheet's today and on or before its end.
 */
export interface Plan {
  id: number;
  personId: number;
  amount: string;
  start: string;
  every: number | null;
  day: number | null;
  end: string;
  generated: number;
  nextDates: string[];
  /** Whether the plan is paused now: its dates from the day paused to the day resumed are skipped. */
  paused: boolean;
  /** Its amount changes, oldest first, each as `<date> amount=<amount>`. */
  changes: string[];
  /** The descendant sheet its claims are generated on, for the person of the same name; null: this sheet. */
  sheet: string | null;
}

/** A generate done: how many claims were made, those claims, and every plan as it is now. */
/** A plan after its amount changed, and the DRAFT claims of this sheet it edited to the new amount. */
export interface PlanAmountResult {
  plan: Plan;
  claims: Claim[];
}

export interface GenerateResult {
  made: number;
  claims: Claim[];
  plans: Plan[];
}

/** The plan endpoints of a sheet. */
@Injectable({ providedIn: 'root' })
export class PlansApi {
  private readonly http = inject(HttpClient);

  private sheet(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}`;
  }

  /** The sheet's plans, in the order they were added. */
  list(sheetId: string): Observable<Plan[]> {
    return this.http.get<Plan[]>(`${this.sheet(sheetId)}/plans`);
  }

  /** Add a plan to a person (a blank start: the sheet's today; a blank sheet: this sheet). */
  add(sheetId: string, personId: number, body: { amount: string; start: string; every: string; day: string; end: string; sheet: string }): Observable<Plan> {
    return this.http.post<Plan>(`${this.sheet(sheetId)}/people/${personId}/plans`, body);
  }

  /** Pause a running plan from the sheet's today, or resume a paused one. */
  setPaused(sheetId: string, planId: number, paused: boolean): Observable<Plan> {
    return this.http.post<Plan>(`${this.sheet(sheetId)}/plans/${planId}/${paused ? 'pause' : 'resume'}`, {});
  }

  /** Change a plan's amount from the sheet's today; its DRAFT claims are edited to it. */
  changeAmount(sheetId: string, planId: number, amount: string): Observable<PlanAmountResult> {
    return this.http.post<PlanAmountResult>(`${this.sheet(sheetId)}/plans/${planId}/amount`, { amount });
  }

  /** Make the plans' due DRAFT claims. */
  generate(sheetId: string): Observable<GenerateResult> {
    return this.http.post<GenerateResult>(`${this.sheet(sheetId)}/plans/generate`, {});
  }
}

/** The active sheet's plans, re-read every time a sheet is (re-)loaded. */
@Injectable({ providedIn: 'root' })
export class PlansStore {
  private readonly session = inject(Session);
  private readonly api = inject(PlansApi);
  private readonly state = signal<readonly Plan[]>([]);
  private seq = 0;

  readonly plans = this.state.asReadonly();

  constructor() {
    effect(() => {
      this.session.loads();
      const sheet = this.session.sheetId();
      this.state.set([]);
      const seq = ++this.seq;
      if (!sheet) return;
      this.api.list(sheet).subscribe({
        next: (list) => {
          if (seq === this.seq && this.session.sheetId() === sheet) this.state.set(list);
        },
        error: () => undefined,
      });
    });
  }

  /** A plan just added. */
  added(plan: Plan): void {
    this.state.update((list) => [...list.filter((p) => p.id !== plan.id), plan].sort((a, b) => a.id - b.id));
  }

  /** A plan just changed. */
  changed(plan: Plan): void {
    this.state.update((list) => list.map((p) => (p.id === plan.id ? plan : p)));
  }

  /** Every plan as just returned by the store. */
  replace(plans: Plan[]): void {
    this.seq++;
    this.state.set(plans);
  }
}
