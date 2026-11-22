import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

/** A pool member: a person of the sheet, or another pool (`pool` set), with a share percent (two decimals). */
export interface PoolMember {
  /** The person's id; '' for a pool member. */
  personId: string;
  /** The member pool's name; null for a person. */
  pool?: string | null;
  name: string;
  share: string;
  /** Whether the person had a retirement date set when the pool was read. */
  retired: boolean;
  /** The membership's from-date (yyyy-mm-dd), or '' when open. */
  from?: string;
  /** The membership's to-date (yyyy-mm-dd), or '' when open. */
  to?: string;
}

/** Whether the membership's dates (inclusive, either open) include the date; always so when the date is unknown. */
export function memberOn(m: PoolMember, date: string): boolean {
  if (!date) return true;
  return (!m.from || date >= m.from) && (!m.to || date <= m.to);
}

/** A pool: a name and its members, in the order added, with the total share as the store read it. */
export interface Pool {
  name: string;
  members: PoolMember[];
  totalShare: string;
  balanced: boolean;
  /** Whether this pool is a crew: its lead and members at equal shares, changed through the crew. */
  crew?: boolean;
}

/** The key a member is shown and tracked by: the person's id, or pool-<name> for a pool member. */
export function memberKey(m: PoolMember): string {
  return m.pool ? `pool-${m.pool}` : m.personId;
}

/** The prefix of a member select value that names a pool. */
export const POOL_OPTION = 'pool:';

/** The share pattern: a percent with at most two decimals. */
export const SHARE_PATTERN = /^\d{1,3}(\.\d{1,2})?$/;

@Injectable({ providedIn: 'root' })
export class PoolsService {
  private readonly http = inject(HttpClient);
  private loadSeq = 0;

  /** The loaded sheet's pools, in the order added. */
  readonly pools = signal<Pool[]>([]);

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}`;
  }

  /** Re-read the sheet's pools from the store. Only the latest load wins. */
  async reload(sheetId: string): Promise<void> {
    const seq = ++this.loadSeq;
    this.pools.set([]);
    const list = await firstValueFrom(this.http.get<Pool[]>(`${this.base(sheetId)}/pools`));
    if (seq === this.loadSeq) this.pools.set(list);
  }

  /** Add a pool. */
  async add(sheetId: string, user: string, name: string): Promise<void> {
    this.take(await firstValueFrom(this.http.post<Pool[]>(`${this.base(sheetId)}/pools`, { user, name })));
  }

  /** Add a person, or another pool (memberPool), to a pool with a share percent and optional from/to dates. */
  async addMember(
    sheetId: string,
    user: string,
    pool: string,
    personId: string,
    share: string,
    memberPool = '',
    from = '',
    to = '',
  ): Promise<void> {
    this.take(
      await firstValueFrom(
        this.http.post<Pool[]>(`${this.base(sheetId)}/pool-members`, { user, pool, personId, share, memberPool, from, to }),
      ),
    );
  }

  private take(list: Pool[]): void {
    this.loadSeq++;
    this.pools.set(list);
  }
}
