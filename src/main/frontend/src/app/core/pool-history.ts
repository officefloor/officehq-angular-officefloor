import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Claims } from './claims';
import { Pool } from './pools';
import { bigMoney, cutsByPool } from './pool-cuts';

/**
 * A period's pools as they stood at the end of its to-date, or, once it is closed or soft-closed, as they stood at
 * that moment (frozen): the period's name and to-date (yyyy-mm-dd), the day its cuts are taken on (yyyy-mm-dd), the
 * pot then ("" for none), the pools then, and the ids of the people retired then and of those on hold on that day.
 */
export interface PoolHistoryEntry {
  period: string;
  to: string;
  pot: string;
  pools: Pool[];
  retired: string[];
  held: string[];
  day: string;
  frozen: boolean;
}

function potCents(pot: string): number | null {
  if (!pot) return null;
  const [whole, frac = ''] = pot.split('.');
  return Number(whole) * 100 + Number((frac + '00').slice(0, 2));
}

/**
 * Each member's cut as it stood at the end of every period whose to-date is on or before the sheet's today, or, for a
 * closed or soft-closed period, as it stood when it was closed.
 */
@Injectable({ providedIn: 'root' })
export class PoolHistory {
  private readonly http = inject(HttpClient);
  private readonly claims = inject(Claims);

  readonly list = signal<PoolHistoryEntry[]>([]);

  /** Reads a sheet's pool history from the store (without showing it). */
  fetch(sheetId: string, user: string): Promise<PoolHistoryEntry[]> {
    return firstValueFrom(
      this.http.get<PoolHistoryEntry[]>(`/api/sheets/${encodeURIComponent(sheetId)}/pool-history`, {
        headers: new HttpHeaders({ 'X-User': user }),
      }),
    );
  }

  /**
   * The periods ended by the sheet's today or closed (with their cuts fixed then), by from-date, each with its cuts as money by pool name and then by
   * member key (a member with no cut then is absent).
   */
  readonly ended = computed(() => {
    const today = this.claims.today();
    return this.list()
      .filter((e) => e.frozen || (!!today && e.to <= today))
      .map((e) => {
        const byPool = cutsByPool(e.pools, e.day || e.to, potCents(e.pot), new Set(e.retired), new Set(e.held));
        const cuts = new Map<string, Record<string, string>>();
        for (const [name, c] of byPool) {
          cuts.set(name, Object.fromEntries(Object.entries(c).map(([k, v]) => [k, bigMoney(v)])));
        }
        return { period: e.period, cuts };
      });
  });
}
