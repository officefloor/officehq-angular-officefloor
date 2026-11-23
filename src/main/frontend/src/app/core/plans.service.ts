import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Claim } from './claims.service';

/** A person's plan: a claim of `amount` on every plan date up to the end — the start, then every `every` days, or
 *  (when `day` is set) monthly on that day of the month. */
export interface Plan {
  id: string;
  personId: string;
  amount: string;
  start: string;
  /** Every N days; blank for a monthly plan. */
  every: string;
  /** Day of the month (1 to 31) for a monthly plan; blank otherwise. */
  day: string;
  end: string;
  /** How many claims the plan has made so far. */
  generated: number;
  /** The first five plan dates after the sheet's today and on or before the end, comma and space separated. */
  nextDates: string;
  /** Whether the plan is paused (not yet resumed): yes or no. */
  paused: string;
  /** The plan's amount changes, oldest first, each as "<date> amount=<amount>". */
  changes: string[];
  /** The descendant sheet the plan makes its claims on (for the person of the same name there); blank: this sheet. */
  sheet: string;
}

/** What a generate made: how many claims, the claims in the order made, and the sheet's plans now. */
export interface PlansGenerated {
  made: number;
  claims: Claim[];
  plans: Plan[];
}

/** The loaded sheet's plans. */
@Injectable({ providedIn: 'root' })
export class PlansService {
  private readonly http = inject(HttpClient);
  private loadSeq = 0;

  /** The loaded sheet's plans, in the order added. */
  readonly plans = signal<Plan[]>([]);

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}`;
  }

  /** Forget the plans shown (another sheet is being loaded). */
  clear(): void {
    this.loadSeq++;
    this.plans.set([]);
  }

  /** Re-read the sheet's plans from the store. Only the latest load wins. */
  async reload(sheetId: string): Promise<void> {
    const seq = ++this.loadSeq;
    const list = await firstValueFrom(this.http.get<Plan[]>(`${this.base(sheetId)}/plans`));
    if (seq === this.loadSeq) this.plans.set(list);
  }

  /** Give the person a plan. */
  async add(
    sheetId: string,
    personId: string,
    user: string,
    f: { amount: string; start: string; every: string; day: string; end: string; sheet: string },
  ): Promise<void> {
    this.take(
      await firstValueFrom(
        this.http.post<Plan[]>(`${this.base(sheetId)}/people/${encodeURIComponent(personId)}/plans`, { user, ...f }),
      ),
    );
  }

  /** Pause (true) or resume (false) a plan from the sheet's today. */
  async pause(sheetId: string, planId: string, user: string, on: boolean): Promise<void> {
    this.take(
      await firstValueFrom(
        this.http.post<Plan[]>(`${this.base(sheetId)}/plans/${encodeURIComponent(planId)}/${on ? 'pause' : 'resume'}`, { user }),
      ),
    );
  }

  /** Change a plan's amount from the sheet's today: claims generated from then on take it, and its claims still DRAFT are edited to it. */
  async changeAmount(sheetId: string, planId: string, user: string, amount: string): Promise<void> {
    this.take(
      await firstValueFrom(
        this.http.put<Plan[]>(`${this.base(sheetId)}/plans/${encodeURIComponent(planId)}`, { user, amount }),
      ),
    );
  }

  /** Make every plan's due claims. */
  async generate(sheetId: string, user: string): Promise<PlansGenerated> {
    const result = await firstValueFrom(this.http.post<PlansGenerated>(`${this.base(sheetId)}/plans/generate`, { user }));
    this.take(result.plans);
    return result;
  }

  private take(list: Plan[]): void {
    this.loadSeq++;
    this.plans.set(list);
  }
}
