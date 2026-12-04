import { Injectable, effect, inject, signal, untracked } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, tap } from 'rxjs';
import { Session } from '../../core/session';

/**
 * A member of a pool: a person (personId) or another pool (pool, its name), with the share percent (two decimals)
 * and the membership's optional from- and to-dates (yyyy-mm-dd).
 */
export interface PoolMember {
  personId: number | null;
  name: string;
  share: string;
  pool: string | null;
  from: string | null;
  to: string | null;
}

/** The key of a member within its pool: `pool-<name>` for a pool, the person's id for a person. */
export function memberKey(m: PoolMember): string {
  return m.pool !== null ? `pool-${m.pool}` : String(m.personId);
}

/**
 * A pool on a sheet with its members in the order added. A crew is a pool too (crew true): its lead and members at
 * equal shares; members are added to it through the crew, not here.
 */
export interface Pool {
  name: string;
  members: PoolMember[];
  crew?: boolean;
}

/**
 * The pools as they stood at the end of a period whose to-date is on or before the sheet's today: the pools, the pot
 * (null: none) and each person's retirement and holds then, with the to-date (date) as the sheet's today. For a
 * closed (or soft-closed) period: as they stood at the moment it closed, with the sheet's today then as date.
 */
export interface PoolHistory {
  period: string;
  date: string;
  pools: Pool[];
  pot: string | null;
  people: { id: number; retiredFrom: string | null; holds: { from: string | null; to: string | null }[] }[];
}

/** The key the pools' read of the sheet is marked by (see `Session.whenRead`). */
export const POOLS_READ = 'pools';

/** The sheet's pools (in the order added), re-read on every sheet load. */
@Injectable({ providedIn: 'root' })
export class PoolsApi {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly state = signal<readonly Pool[]>([]);
  private readonly historyState = signal<readonly PoolHistory[]>([]);
  private seq = 0;

  readonly list = this.state.asReadonly();
  /** The pools at the end of each period whose to-date is on or before the sheet's today, by from-date. */
  readonly history = this.historyState.asReadonly();

  constructor() {
    effect(() => {
      this.session.loads();
      this.session.sheetId();
      this.state.set([]);
      this.historyState.set([]);
      this.reload();
    });
  }

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}`;
  }

  /** Re-read the pools from the store. */
  reload(): void {
    const sheet = this.session.sheetId();
    const seq = ++this.seq;
    if (!sheet) return;
    const load = untracked(() => this.session.loads());
    let pending = 2;
    const done = () => {
      if (--pending === 0 && this.session.sheetId() === sheet) this.session.markRead(POOLS_READ, load);
    };
    this.http.get<Pool[]>(`${this.base(sheet)}/pools`).subscribe({
      next: (list) => {
        if (seq === this.seq && this.session.sheetId() === sheet) this.state.set(list);
        done();
      },
      error: () => done(),
    });
    this.http.get<PoolHistory[]>(`${this.base(sheet)}/pool-history`).subscribe({
      next: (list) => {
        if (this.session.sheetId() === sheet && untracked(() => this.session.loads()) === load) this.historyState.set(list);
        done();
      },
      error: () => done(),
    });
  }

  /** Add a pool; refused when blank or already a pool. */
  add(sheetId: string, name: string): Observable<Pool> {
    return this.http.post<Pool>(`${this.base(sheetId)}/pools`, { name }).pipe(
      tap((added) => {
        if (this.session.sheetId() !== sheetId) return;
        this.seq++;
        // stored pools come first, then the crews' pools (as the store lists them)
        this.state.update((l) => {
          const rest = l.filter((p) => p.name !== added.name);
          return [...rest.filter((p) => !p.crew), added, ...rest.filter((p) => p.crew)];
        });
      }),
    );
  }

  /** Add a person (or another pool) to a pool with a share and optional dates; refused when not allowed or the share is bad. */
  addMember(
    sheetId: string,
    pool: string,
    member: { personId: number } | { memberPool: string },
    share: string,
    from: string | null = null,
    to: string | null = null,
  ): Observable<PoolMember> {
    return this.http.post<PoolMember>(`${this.base(sheetId)}/pool-members`, { pool, share, from, to, ...member }).pipe(
      tap((added) => {
        if (this.session.sheetId() !== sheetId) return;
        this.seq++;
        this.state.update((l) =>
          l.map((p) =>
            p.name === pool ? { ...p, members: [...p.members.filter((m) => memberKey(m) !== memberKey(added)), added] } : p,
          ),
        );
      }),
    );
  }
}
