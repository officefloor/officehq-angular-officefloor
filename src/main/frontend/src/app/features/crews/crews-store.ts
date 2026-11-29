import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { PoolsStore } from '../pools/pools-store';

export interface CrewMember {
  personId: number;
  name: string;
}

export interface Crew {
  id: number;
  name: string;
  /** The lead's person id and name; a null id and blank name when the lead left the sheet. */
  leadId: number | null;
  leadName: string;
  /** The members besides the lead, in the order added. */
  members: CrewMember[];
}

/** The server's reason for a refusal when it gave one, else the fallback. */
function refusal(e: unknown, fallback: string): Error {
  const why = e instanceof HttpErrorResponse ? (e.error as { error?: unknown } | null)?.error : null;
  return new Error(typeof why === 'string' ? why : fallback);
}

/** The crews on the active sheet, as the store holds them. */
@Injectable({ providedIn: 'root' })
export class CrewsStore {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  /** A crew is also a pool: the pools are read again once a crew or crew member is added. */
  private readonly pools = inject(PoolsStore);

  /** Every crew on the sheet, in the order added. */
  readonly crews = signal<Crew[]>([]);
  private loads = 0;

  /** Re-reads the crews of a sheet from the store. */
  async load(sheetId: string): Promise<void> {
    const load = ++this.loads;
    this.crews.set([]);
    const crews = await firstValueFrom(this.http.get<Crew[]>(this.url(sheetId)));
    if (load === this.loads) this.crews.set(crews);
  }

  /** Adds a crew with its lead; a refusal becomes an Error carrying the server's reason. */
  async add(name: string, leadId: number): Promise<void> {
    await this.post('', { name, leadId }, 'The crew could not be added.');
  }

  /** Adds a person to a crew; a refusal becomes an Error carrying the server's reason. */
  async addMember(crewId: number, personId: number): Promise<void> {
    await this.post(`/${crewId}/members`, { personId }, 'The member could not be added.');
  }

  private async post(path: string, body: object, fallback: string): Promise<void> {
    const sheetId = this.session.sheetId();
    const user = this.session.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    let crews: Crew[];
    try {
      crews = await firstValueFrom(this.http.post<Crew[]>(this.url(sheetId) + path, { user, ...body }));
    } catch (e) {
      throw refusal(e, fallback);
    }
    if (this.session.sheetId() !== sheetId) return;
    ++this.loads;
    this.crews.set(crews);
    await this.pools.load(sheetId).catch(() => undefined);
  }

  private url(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}/crews`;
  }
}
