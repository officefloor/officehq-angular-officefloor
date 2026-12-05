import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

/**
 * A pool member: a person on the sheet (personId) or another pool (memberPool, its name), and the share percent
 * (two decimals).
 */
export interface PoolMember {
  personId: string | null;
  memberPool: string | null;
  name: string;
  share: string;
}

/** A pool: its name and its members, in the order added. */
export interface Pool {
  name: string;
  members: PoolMember[];
}

/** The sheet's pools, in the order added. */
@Injectable({ providedIn: 'root' })
export class Pools {
  private readonly http = inject(HttpClient);

  readonly list = signal<Pool[]>([]);

  /** Reads a sheet's pools from the store (without showing them). */
  fetch(sheetId: string, user: string): Promise<Pool[]> {
    return firstValueFrom(
      this.http.get<Pool[]>(`/api/sheets/${encodeURIComponent(sheetId)}/pools`, { headers: headers(user) }),
    );
  }

  /** Adds a pool; rejects (and changes nothing) when refused. */
  async add(sheetId: string, user: string, name: string): Promise<void> {
    const added = await firstValueFrom(
      this.http.post<Pool>(`/api/sheets/${encodeURIComponent(sheetId)}/pools`, { name }, { headers: headers(user) }),
    );
    this.list.update((l) => [...l.filter((p) => p.name !== added.name), added]);
  }

  /**
   * Adds a member to a pool with a share: a person (by id) or, as "pool:<name>", another pool; rejects (and changes
   * nothing) when refused.
   */
  async addMember(sheetId: string, user: string, pool: string, member: string, share: string): Promise<void> {
    const memberPool = member.startsWith('pool:') ? member.slice(5) : null;
    const personId = memberPool === null ? member : null;
    const pools = await firstValueFrom(
      this.http.post<Pool[]>(
        `/api/sheets/${encodeURIComponent(sheetId)}/pool-members`,
        { pool, personId, memberPool, share },
        { headers: headers(user) },
      ),
    );
    this.list.set(pools);
  }
}

function headers(user: string): HttpHeaders {
  return new HttpHeaders({ 'X-User': user });
}
