import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { fixed2, hundredths } from '../rates/rates-store';

export interface PoolMember {
  /** The person's id; null when the member is another pool. */
  personId: number | null;
  /** The person's name, or the member pool's name. */
  name: string;
  /** The member's share percent, two decimals. */
  share: string;
  /** Whether the person has a retirement date set: their share then counts as 0.00 toward the total. */
  retired: boolean;
  /** The member's cut of the sheet's pot, two decimals; blank when the pool is unbalanced or there is no pot. */
  cut: string;
  /** The member pool's id when the member is another pool, else null. */
  memberPoolId: number | null;
  /** The membership's from-date (yyyy-mm-dd); blank for none. */
  from: string;
  /** The membership's to-date (yyyy-mm-dd); blank for none. */
  to: string;
  /** Whether the membership's dates include the sheet's today; a member who is not current is left out entirely. */
  current: boolean;
  /**
   * For each period whose to-date is on or before the sheet's today, in date order: the member's cut as
   * it stood at the end of that period; blank when there was none.
   */
  periods: PeriodCut[];
}

/** A member's cut at the end of a past period (two decimals; blank for none). */
export interface PeriodCut {
  period: string;
  cut: string;
}

/** The optional dates of a membership (yyyy-mm-dd; blank for none). */
export interface MemberDates {
  from: string;
  to: string;
}

/** What to add to a pool: a person, or another pool. */
export type MemberChoice = { personId: number } | { memberPoolId: number };

export interface Pool {
  id: number;
  name: string;
  /** The total of the members' shares (a retired member's share counts as given; a member not current is left out), two decimals. */
  totalShare: string;
  /** Whether the shares total exactly 100.00. */
  balanced: boolean;
  members: PoolMember[];
  /** Whether this is a crew shown as a pool: its lead and members at equal shares; no members can be added. */
  crew: boolean;
}

/** The server's reason for a refusal when it gave one, else the fallback. */
function refusal(e: unknown, fallback: string): Error {
  const why = e instanceof HttpErrorResponse ? (e.error as { error?: unknown } | null)?.error : null;
  return new Error(typeof why === 'string' ? why : fallback);
}

/** The pools on the active sheet, as the store holds them. */
@Injectable({ providedIn: 'root' })
export class PoolsStore {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  /** Every pool on the sheet, in the order added. */
  readonly pools = signal<Pool[]>([]);
  private loads = 0;

  /** Each person's cut total in hundredths: their cuts across every pool they are in (a blank cut adds nothing). */
  private readonly cutHundredths = computed(() => {
    const totals = new Map<number, bigint>();
    for (const pool of this.pools()) {
      for (const m of pool.members) {
        if (m.personId === null || !m.cut) continue;
        totals.set(m.personId, (totals.get(m.personId) ?? 0n) + hundredths(m.cut));
      }
    }
    return totals;
  });

  /** The sheet's cut total: everyone's cut totals added up, two decimals. */
  readonly sheetCutTotal = computed(() => {
    let sum = 0n;
    for (const v of this.cutHundredths().values()) sum += v;
    return fixed2(sum);
  });

  /** A person's cut total in hundredths. */
  cutCentsOf(personId: number): bigint {
    return this.cutHundredths().get(personId) ?? 0n;
  }

  /** A person's cut total, two decimals. */
  cutTotalOf(personId: number): string {
    return fixed2(this.cutHundredths().get(personId) ?? 0n);
  }

  /** Re-reads the pools of a sheet from the store. */
  async load(sheetId: string): Promise<void> {
    const load = ++this.loads;
    this.pools.set([]);
    const pools = await firstValueFrom(this.http.get<Pool[]>(this.url(sheetId)));
    if (load === this.loads) this.pools.set(pools);
  }

  /** Adds a pool; a refusal becomes an Error carrying the server's reason. */
  async add(name: string): Promise<void> {
    const sheetId = this.session.sheetId();
    const user = this.session.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    let pools: Pool[];
    try {
      pools = await firstValueFrom(this.http.post<Pool[]>(this.url(sheetId), { user, name }));
    } catch (e) {
      throw refusal(e, 'The pool could not be added.');
    }
    this.show(sheetId, pools);
  }

  /** Adds a person or another pool to a pool with a share; a refusal becomes an Error carrying the server's reason. */
  async addMember(poolId: number, member: MemberChoice, share: string, dates: MemberDates): Promise<void> {
    const sheetId = this.session.sheetId();
    const user = this.session.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    let pools: Pool[];
    try {
      pools = await firstValueFrom(
        this.http.post<Pool[]>(`${this.url(sheetId)}/${poolId}/members`, { user, ...member, share, ...dates }),
      );
    } catch (e) {
      throw refusal(e, 'The member could not be added.');
    }
    this.show(sheetId, pools);
  }

  private show(sheetId: string, pools: Pool[]): void {
    if (this.session.sheetId() !== sheetId) return;
    ++this.loads;
    this.pools.set(pools);
  }

  private url(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}/pools`;
  }
}
