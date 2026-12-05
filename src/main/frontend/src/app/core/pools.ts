import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

/** A pool member: a person on the sheet and their share percent (two decimals). */
export interface PoolMember {
  personId: string;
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

  /** Adds a person to a pool with a share; rejects (and changes nothing) when refused. */
  async addMember(sheetId: string, user: string, pool: string, personId: string, share: string): Promise<void> {
    const pools = await firstValueFrom(
      this.http.post<Pool[]>(
        `/api/sheets/${encodeURIComponent(sheetId)}/pool-members`,
        { pool, personId, share },
        { headers: headers(user) },
      ),
    );
    this.list.set(pools);
  }
}

function headers(user: string): HttpHeaders {
  return new HttpHeaders({ 'X-User': user });
}
