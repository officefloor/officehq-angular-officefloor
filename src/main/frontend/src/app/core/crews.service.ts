import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { PoolsService } from './pools.service';

/** A person of a crew: their id and name. */
export interface CrewPerson {
  personId: string;
  name: string;
}

/** A crew: a name, its lead and its members, in the order added. */
export interface Crew {
  name: string;
  lead: CrewPerson;
  members: CrewPerson[];
}

@Injectable({ providedIn: 'root' })
export class CrewsService {
  private readonly http = inject(HttpClient);
  private readonly pools = inject(PoolsService);
  private loadSeq = 0;

  /** The loaded sheet's crews, in the order added. */
  readonly crews = signal<Crew[]>([]);

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}`;
  }

  /** Re-read the sheet's crews from the store. Only the latest load wins. */
  async reload(sheetId: string): Promise<void> {
    const seq = ++this.loadSeq;
    this.crews.set([]);
    const list = await firstValueFrom(this.http.get<Crew[]>(`${this.base(sheetId)}/crews`));
    if (seq === this.loadSeq) this.crews.set(list);
  }

  /** Add a crew with its lead. */
  async add(sheetId: string, user: string, name: string, leadId: string): Promise<void> {
    this.take(await firstValueFrom(this.http.post<Crew[]>(`${this.base(sheetId)}/crews`, { user, name, leadId })));
    // A crew is also a pool: re-read the pools so it shows among them. Not awaited: the crew is added once the store
    // answers, so its form is free for the next add while the pools catch up.
    void this.pools.reload(sheetId).catch(() => undefined);
  }

  /** Add a person to a crew. */
  async addMember(sheetId: string, user: string, crew: string, personId: string): Promise<void> {
    this.take(await firstValueFrom(this.http.post<Crew[]>(`${this.base(sheetId)}/crew-members`, { user, crew, personId })));
    void this.pools.reload(sheetId).catch(() => undefined);
  }

  private take(list: Crew[]): void {
    this.loadSeq++;
    this.crews.set(list);
  }
}
