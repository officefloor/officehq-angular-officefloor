import { HttpClient } from '@angular/common/http';
import { Injectable, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

/**
 * A member of a pool with a share percent (two decimals): a person of the sheet (personId set, pool null) or
 * another pool of the sheet (pool its name, personId null).
 */
export interface PoolMember {
  personId: number | null;
  pool: string | null;
  name: string;
  share: string;
  /** Whether the person is retired (a retirement date set, whatever the date): they have no cut, their share spread over the others. */
  retired: boolean;
  /** The membership's from-date (yyyy-mm-dd), null when not set. */
  from: string | null;
  /** The membership's to-date (yyyy-mm-dd), null when not set. */
  to: string | null;
}

/**
 * Whether a membership's dates include the day: a member whose dates do not include the sheet's today is left
 * out of its pool entirely (no share in the total, no cut). With no day known, every membership is in force.
 */
export function inForce(m: PoolMember, day: string | null): boolean {
  if (day === null) return true;
  return (m.from == null || m.from <= day) && (m.to == null || day <= m.to);
}

/** A pool of the sheet: its members, their total share (two decimals) and whether it is exactly 100.00. */
export interface Pool {
  name: string;
  members: PoolMember[];
  totalShare: string;
  balanced: boolean;
}

/** The pools of the active sheet, in the order they were added. */
@Injectable({ providedIn: 'root' })
export class Pools {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private request = 0;

  readonly list = signal<Pool[]>([]);

  constructor() {
    effect(() => {
      this.session.loads();
      untracked(() => void this.session.track(this.reload()));
    });
  }

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}/pools`;
  }

  /** Re-read the active sheet's pools from the store; empties them until they arrive. */
  async reload(): Promise<void> {
    const token = ++this.request;
    this.list.set([]);
    const sheet = this.session.sheet();
    if (!sheet) return;
    try {
      const res = await firstValueFrom(this.http.get<{ pools: Pool[] }>(this.base(sheet.id)));
      if (token === this.request && this.session.sheet()?.id === sheet.id) this.list.set(res.pools);
    } catch {
      // the list stays empty
    }
  }

  /** Add a pool. Rejects when the store refuses it. */
  async add(name: string): Promise<void> {
    const { user, sheetId } = this.context();
    const res = await firstValueFrom(this.http.post<{ pools: Pool[] }>(this.base(sheetId), { user, name }));
    this.take(sheetId, res.pools);
  }

  /**
   * Add a member — a person by id, or another pool by name — to a pool with a share percent and optional from- and to-dates. Rejects when the
   * store refuses it.
   */
  async addMember(
    pool: string,
    member: { personId: number } | { memberPool: string },
    share: string,
    dates: { from: string | null; to: string | null } = { from: null, to: null },
  ): Promise<void> {
    const { user, sheetId } = this.context();
    const res = await firstValueFrom(
      this.http.post<{ pools: Pool[] }>(`${this.base(sheetId)}/members`, { user, pool, ...member, share, ...dates }),
    );
    this.take(sheetId, res.pools);
  }

  private take(sheetId: string, pools: Pool[]): void {
    if (this.session.sheet()?.id === sheetId) {
      this.request++;
      this.list.set(pools);
    }
  }

  private context(): { user: string; sheetId: string } {
    const user = this.session.user();
    const sheet = this.session.sheet();
    if (!user || !sheet) throw new Error('Load a sheet first.');
    return { user, sheetId: sheet.id };
  }
}
