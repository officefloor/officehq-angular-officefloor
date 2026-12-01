import { HttpClient } from '@angular/common/http';
import { Injectable, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { Pools } from '../pools/pools.service';

/** A member of a crew: a person of the sheet. */
export interface CrewMember {
  personId: number;
  name: string;
}

/** A crew of the sheet: its name, its lead (a person of the sheet; null and blank once
 *  the lead has left the sheet) and its members in the order they joined. */
export interface Crew {
  name: string;
  leadId: number | null;
  lead: string;
  members: CrewMember[];
}

/** The crews of the active sheet, in the order they were added. */
@Injectable({ providedIn: 'root' })
export class Crews {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly pools = inject(Pools);
  private request = 0;

  readonly list = signal<Crew[]>([]);

  constructor() {
    effect(() => {
      this.session.loads();
      untracked(() => void this.session.track(this.reload()));
    });
  }

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}/crews`;
  }

  /** Re-read the active sheet's crews from the store; empties them until they arrive. */
  async reload(): Promise<void> {
    const token = ++this.request;
    this.list.set([]);
    const sheet = this.session.sheet();
    if (!sheet) return;
    try {
      const res = await firstValueFrom(this.http.get<{ crews: Crew[] }>(this.base(sheet.id)));
      if (token === this.request && this.session.sheet()?.id === sheet.id) this.list.set(res.crews);
    } catch {
      // the list stays empty
    }
  }

  /** Add a crew with its lead (a person's id). Rejects when the store refuses it. */
  async add(name: string, leadId: number): Promise<void> {
    const { user, sheetId } = this.context();
    const res = await firstValueFrom(this.http.post<{ crews: Crew[] }>(this.base(sheetId), { user, name, leadId }));
    this.take(sheetId, res.crews);
    // a crew is also a pool: re-read the pools so it shows among them with its members
    await this.pools.reload();
  }

  /** Add a person (by id) to a crew. Rejects when the store refuses it. */
  async addMember(crew: string, personId: number): Promise<void> {
    const { user, sheetId } = this.context();
    const res = await firstValueFrom(
      this.http.post<{ crews: Crew[] }>(`${this.base(sheetId)}/members`, { user, crew, personId }),
    );
    this.take(sheetId, res.crews);
    // a crew is also a pool: re-read the pools so it shows among them with its members
    await this.pools.reload();
  }

  private take(sheetId: string, crews: Crew[]): void {
    if (this.session.sheet()?.id === sheetId) {
      this.request++;
      this.list.set(crews);
    }
  }

  private context(): { user: string; sheetId: string } {
    const user = this.session.user();
    const sheet = this.session.sheet();
    if (!user || !sheet) throw new Error('Load a sheet first.');
    return { user, sheetId: sheet.id };
  }
}
