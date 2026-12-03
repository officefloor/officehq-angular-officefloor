import { HttpClient } from '@angular/common/http';
import { Injectable, computed, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { CutPerson, cutsOf } from './pool-cuts';
import { Pool } from './pools.service';

/**
 * The pools, people and pot for a period: as they stood at its end (its to-date the sheet's today then), or — once
 * it is closed or soft-closed — as they stood the moment it was, fixed from then on.
 */
interface PeriodPools {
  period: string;
  today: string;
  to: string;
  pot: string | null;
  pools: Pool[];
  people: CutPerson[];
}

/** A period with each pool's members' cuts for it: fixed at its close, or as they stood at its end. */
export interface PeriodCuts {
  period: string;
  /** By pool name then member key; a member with no cut then is absent. */
  cuts: Map<string, Map<string, string>>;
}

/**
 * The cut history: for every closed or soft-closed period, each pool member's cut fixed as it stood the moment it
 * was closed; for every other period whose to-date is on or before the sheet's today, each pool member's cut as
 * it stood at the end of that period (the pool, its members, the pot and the holds as they were then).
 */
@Injectable({ providedIn: 'root' })
export class PoolHistory {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private request = 0;

  private readonly raw = signal<PeriodPools[]>([]);

  /** The closed periods and those ended by the sheet's today, by to-date (earliest first), with their cuts. */
  readonly periods = computed<PeriodCuts[]>(() =>
    [...this.raw()]
      .sort((a, b) => (a.to < b.to ? -1 : a.to > b.to ? 1 : 0))
      .map((p) => ({ period: p.period, cuts: cutsOf(p.pools, p.people, p.pot, p.today) })),
  );

  constructor() {
    effect(() => {
      this.session.loads();
      this.session.sheet()?.today;
      untracked(() => void this.session.track(this.reload()));
    });
  }

  /** Re-read the history from the store; empties it until it arrives. */
  async reload(): Promise<void> {
    const token = ++this.request;
    this.raw.set([]);
    const sheet = this.session.sheet();
    if (!sheet) return;
    try {
      const res = await firstValueFrom(
        this.http.get<{ periods: PeriodPools[] }>(`/api/sheets/${encodeURIComponent(sheet.id)}/pools/history`),
      );
      if (token === this.request && this.session.sheet()?.id === sheet.id) this.raw.set(res.periods);
    } catch {
      // the history stays empty
    }
  }
}
