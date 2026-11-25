import { SheetReads } from '../../core/sheet-reads';
import { HttpClient } from '@angular/common/http';
import { Injectable, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

/** A member of a pool: a person or another pool, their share percent (two decimals), and whether they are retired
 *  (a retired member's share counts toward the pool's total, but is spread over the others' cuts). */
export interface PoolMember {
  personId: number;
  name: string;
  share: string;
  retired: boolean;
  /** Their cut of the pool's pot (two decimals); '' when the pool is unbalanced or has no pot. */
  cut: string;
  /** When the member is another pool, its name (personId is then 0); null for a person. */
  pool: string | null;
  /** The membership's from-date and to-date (yyyy-mm-dd); null when open. */
  from: string | null;
  to: string | null;
  /** Whether the dates include the sheet's today; a member that is not current is left out of the pool. */
  current: boolean;
  /** For every period whose to-date is on or before the sheet's today, the member's cut as it stood at
   *  the end of that period (two decimals; '' when there was none). */
  periodCuts: PeriodCut[];
}

/** A member's cut as it stood at the end of a period. */
export interface PeriodCut {
  period: string;
  cut: string;
}

/** A pool: its name, members in the order added, the total of their shares, and whether that total
 *  is exactly 100.00. */
export interface Pool {
  name: string;
  members: PoolMember[];
  totalShare: string;
  balanced: boolean;
  /** A crew shown as a pool: its lead and members at equal shares, kept by the crew. */
  crew: boolean;
}

/** The sheet's pools, in the order added; re-read on every sheet load. */
@Injectable({ providedIn: 'root' })
export class Pools {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly reads = inject(SheetReads);
  private seq = 0;

  readonly list = signal<Pool[]>([]);

  constructor() {
    effect(() => {
      const id = this.session.sheetId();
      this.session.loads();
      this.list.set([]);
      void this.reads.track(this.reload(id));
    });
  }

  private url(sheet: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}/pools`;
  }

  async reload(sheet: string | null = this.session.sheetId()): Promise<void> {
    const seq = ++this.seq;
    if (!sheet) return;
    try {
      const list = await firstValueFrom(this.http.get<Pool[]>(this.url(sheet)));
      if (seq === this.seq && this.session.sheetId() === sheet) this.list.set(list);
    } catch {
      /* stays as it was; the next load tries again */
    }
  }

  /** Add a pool; throws with the refusal. */
  async add(name: string): Promise<void> {
    await this.post(this.url(this.requireSheet()), { name });
  }

  /** Add a person, or another pool (by name), to a pool with a share; throws with the refusal. */
  async addMember(
    pool: string,
    member: { personId: number } | { pool: string },
    share: string,
    from = '',
    to = '',
  ): Promise<void> {
    const sheet = this.requireSheet();
    await this.post(`${this.url(sheet)}/${encodeURIComponent(pool)}/members`, { ...member, share, from, to });
  }

  private requireSheet(): string {
    const sheet = this.session.sheetId();
    if (!sheet) throw new Error('No sheet loaded.');
    return sheet;
  }

  private async post(url: string, body: object): Promise<void> {
    const sheet = this.session.sheetId();
    const seq = ++this.seq;
    const list = await firstValueFrom(this.http.post<Pool[]>(url, { ...body, user: this.session.user() ?? '' }));
    if (seq === this.seq && this.session.sheetId() === sheet) this.list.set(list);
  }
}
