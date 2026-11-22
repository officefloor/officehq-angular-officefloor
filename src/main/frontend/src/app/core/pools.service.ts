import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

/** A pool member: a person of the sheet with a share percent (two decimals). */
export interface PoolMember {
  personId: string;
  name: string;
  share: string;
  /** Whether the person had a retirement date set when the pool was read. */
  retired: boolean;
}

/** A pool: a name and its members, in the order added, with the total share as the store read it. */
export interface Pool {
  name: string;
  members: PoolMember[];
  totalShare: string;
  balanced: boolean;
}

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

  /** Add a person to a pool with a share percent. */
  async addMember(sheetId: string, user: string, pool: string, personId: string, share: string): Promise<void> {
    this.take(
      await firstValueFrom(this.http.post<Pool[]>(`${this.base(sheetId)}/pool-members`, { user, pool, personId, share })),
    );
  }

  private take(list: Pool[]): void {
    this.loadSeq++;
    this.pools.set(list);
  }
}
