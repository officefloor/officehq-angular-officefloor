import { HttpClient } from '@angular/common/http';
import { Injectable, computed, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { Claim, Claims } from '../claims/claims';

/** A person's plan: an amount, a start, every N days or monthly on a day of the month (the other
 *  null), an end and how many claims it has made. */
export interface Plan {
  id: number;
  personId: number;
  amount: string;
  start: string;
  every: number | null;
  day: number | null;
  end: string;
  generated: number;
  /** The first five plan dates after the sheet's today, on or before the end, comma and space separated. */
  nextDates: string;
  /** Whether the plan is paused now. */
  paused: boolean;
  /** Its amount changes, oldest first, each as "<date> amount=<amount>". */
  changes: string[];
  /** The descendant sheet the plan makes its claims on; null for its own sheet. */
  targetSheet: string | null;
}

/** The values of the plan form, as typed. */
export interface PlanValues {
  amount: string;
  start: string;
  every: string;
  day: string;
  end: string;
  /** A descendant sheet whose same-named person the claims are made for; blank for this sheet. */
  sheet: string;
}

/** The active sheet's plans, in the order they were added; re-read on every sheet load. */
@Injectable({ providedIn: 'root' })
export class Plans {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly claims = inject(Claims);
  private seq = 0;

  readonly list = signal<Plan[]>([]);

  /** Each person's plans, in the order they were added. */
  readonly byPerson = computed(() => {
    const out = new Map<number, Plan[]>();
    for (const p of this.list()) {
      const l = out.get(p.personId);
      if (l) l.push(p);
      else out.set(p.personId, [p]);
    }
    return out;
  });

  constructor() {
    effect(() => {
      const id = this.session.sheetId();
      this.session.loads();
      this.list.set([]);
      void this.reload(id);
    });
    // Next dates follow the sheet's today: re-read the plans when it changes.
    effect(() => {
      const today = this.session.today();
      const id = untracked(() => this.session.sheetId());
      if (today) void this.reload(id);
    });
  }

  private url(sheet: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}`;
  }

  private async reload(sheet: string | null): Promise<void> {
    const seq = ++this.seq;
    if (!sheet) return;
    try {
      const list = await firstValueFrom(this.http.get<Plan[]>(`${this.url(sheet)}/plans`));
      if (seq === this.seq && this.session.sheetId() === sheet) this.list.set(list);
    } catch {
      /* stays as it was; the next load tries again */
    }
  }

  private show(sheet: string, list: Plan[]): void {
    ++this.seq;
    if (this.session.sheetId() === sheet) this.list.set(list);
  }

  /** Add a plan to a person; throws with the refusal. */
  async add(personId: number, v: PlanValues): Promise<void> {
    const sheet = this.session.sheetId();
    if (!sheet) throw new Error('No sheet loaded.');
    const list = await firstValueFrom(
      this.http.post<Plan[]>(`${this.url(sheet)}/people/${personId}/plans`, { ...v, user: this.session.user() ?? '' }),
    );
    this.show(sheet, list);
  }

  /** Pause (true) or resume (false) a plan; throws with the refusal. */
  async pause(planId: number, paused: boolean): Promise<void> {
    const sheet = this.session.sheetId();
    if (!sheet) throw new Error('No sheet loaded.');
    const list = await firstValueFrom(
      this.http.post<Plan[]>(`${this.url(sheet)}/plans/${planId}/pause`, { paused, user: this.session.user() ?? '' }),
    );
    this.show(sheet, list);
  }

  /** Change a plan's amount from the sheet's today on (its DRAFT claims take it too); throws with the refusal. */
  async changeAmount(planId: number, amount: string): Promise<void> {
    const sheet = this.session.sheetId();
    if (!sheet) throw new Error('No sheet loaded.');
    const list = await firstValueFrom(
      this.http.post<Plan[]>(`${this.url(sheet)}/plans/${planId}/amount`, { amount, user: this.session.user() ?? '' }),
    );
    this.show(sheet, list);
    // the plan's DRAFT claims took the new amount: show them as now stored
    await this.claims.refetch(sheet);
  }

  /** Make the DRAFT claims every plan is due; how many were made. Throws with the refusal. */
  async generate(): Promise<number> {
    const sheet = this.session.sheetId();
    if (!sheet) throw new Error('No sheet loaded.');
    const r = await firstValueFrom(
      this.http.post<{ made: number; claims: Claim[]; plans: Plan[] }>(`${this.url(sheet)}/plans/generate`, {
        user: this.session.user() ?? '',
      }),
    );
    for (const c of r.claims) this.claims.added(sheet, c);
    this.show(sheet, r.plans);
    return r.made;
  }
}
