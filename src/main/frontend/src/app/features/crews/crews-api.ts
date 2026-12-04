import { Injectable, effect, inject, signal, untracked } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, tap } from 'rxjs';
import { Session } from '../../core/session';
import { PoolsApi } from '../pools/pools-api';

/** A member of a crew: a person of the sheet. */
export interface CrewMember {
  personId: number;
  name: string;
}

/** A crew on a sheet: its name, its lead and its members in the order added. */
export interface Crew {
  name: string;
  /** Null (and lead blank) when the lead has left the sheet. */
  leadId: number | null;
  lead: string;
  members: CrewMember[];
}

/** A crew's due-total in cents: its lead's and members' due-totals added up, n/a (null) skipped. */
export function crewDueCents(crew: Crew, due: ReadonlyMap<number, number | null>): number {
  let cents = 0;
  for (const id of [...(crew.leadId === null ? [] : [crew.leadId]), ...crew.members.map((m) => m.personId)]) {
    const c = due.get(id);
    if (c !== null && c !== undefined) cents += c;
  }
  return cents;
}

/** The key the crews' read of the sheet is marked by (see `Session.whenRead`). */
export const CREWS_READ = 'crews';

/** The sheet's crews (in the order added), re-read on every sheet load. */
@Injectable({ providedIn: 'root' })
export class CrewsApi {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  /** A crew is also a pool: the pools are re-read once a crew or a crew member is added. */
  private readonly pools = inject(PoolsApi);
  private readonly state = signal<readonly Crew[]>([]);
  private seq = 0;

  readonly list = this.state.asReadonly();

  constructor() {
    effect(() => {
      this.session.loads();
      this.session.sheetId();
      this.state.set([]);
      this.reload();
    });
  }

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}`;
  }

  /** Re-read the crews from the store. */
  reload(): void {
    const sheet = this.session.sheetId();
    const seq = ++this.seq;
    if (!sheet) return;
    const load = untracked(() => this.session.loads());
    const done = () => {
      if (this.session.sheetId() === sheet) this.session.markRead(CREWS_READ, load);
    };
    this.http.get<Crew[]>(`${this.base(sheet)}/crews`).subscribe({
      next: (list) => {
        if (seq === this.seq && this.session.sheetId() === sheet) this.state.set(list);
        done();
      },
      error: () => done(),
    });
  }

  /** Add a crew with its lead; refused when blank, already a crew, or the lead is unknown. */
  add(sheetId: string, name: string, leadId: number): Observable<Crew> {
    return this.http.post<Crew>(`${this.base(sheetId)}/crews`, { name, leadId }).pipe(
      tap((added) => {
        if (this.session.sheetId() !== sheetId) return;
        this.seq++;
        this.state.update((l) => [...l.filter((c) => c.name !== added.name), added]);
        this.pools.reload();
      }),
    );
  }

  /** Add a person to a crew; refused when the person leads it or is already in it. */
  addMember(sheetId: string, crew: string, personId: number): Observable<CrewMember> {
    return this.http.post<CrewMember>(`${this.base(sheetId)}/crew-members`, { crew, personId }).pipe(
      tap((added) => {
        if (this.session.sheetId() !== sheetId) return;
        this.seq++;
        this.state.update((l) =>
          l.map((c) =>
            c.name === crew
              ? { ...c, members: [...c.members.filter((m) => m.personId !== added.personId), added] }
              : c,
          ),
        );
        this.pools.reload();
      }),
    );
  }
}
