import { SheetReads } from '../../core/sheet-reads';
import { HttpClient } from '@angular/common/http';
import { Injectable, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { Pools } from '../pools/pools';

/** A person in a crew: its lead or a member. */
export interface CrewMember {
  personId: number;
  name: string;
}

/** A crew: its name, its lead (null when the lead has left the sheet) and its members in the order added. */
export interface Crew {
  name: string;
  lead: CrewMember | null;
  members: CrewMember[];
}

/** A crew's due-total in cents: its lead's and its members' due-totals added up, n/a (null) and
 *  unknown skipped. */
export function crewDueCents(crew: Crew, totals: ReadonlyMap<number, number | null>): number {
  const ids = [...(crew.lead ? [crew.lead.personId] : []), ...crew.members.map((m) => m.personId)];
  let sum = 0;
  for (const id of ids) sum += totals.get(id) ?? 0;
  return sum;
}

/** The sheet's crews, in the order added; re-read on every sheet load. */
@Injectable({ providedIn: 'root' })
export class Crews {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly reads = inject(SheetReads);
  private readonly pools = inject(Pools);
  private seq = 0;

  readonly list = signal<Crew[]>([]);

  constructor() {
    effect(() => {
      const id = this.session.sheetId();
      this.session.loads();
      this.list.set([]);
      void this.reads.track(this.reload(id));
    });
  }

  private url(sheet: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}/crews`;
  }

  async reload(sheet: string | null = this.session.sheetId()): Promise<void> {
    const seq = ++this.seq;
    if (!sheet) return;
    try {
      const list = await firstValueFrom(this.http.get<Crew[]>(this.url(sheet)));
      if (seq === this.seq && this.session.sheetId() === sheet) this.list.set(list);
    } catch {
      /* stays as it was; the next load tries again */
    }
  }

  /** Add a crew with its lead; throws with the refusal. */
  async add(name: string, leadId: number): Promise<void> {
    await this.post(this.url(this.requireSheet()), { name, leadId });
  }

  /** Add a person to a crew; throws with the refusal. */
  async addMember(crew: string, personId: number): Promise<void> {
    const sheet = this.requireSheet();
    await this.post(`${this.url(sheet)}/${encodeURIComponent(crew)}/members`, { personId });
  }

  private requireSheet(): string {
    const sheet = this.session.sheetId();
    if (!sheet) throw new Error('No sheet loaded.');
    return sheet;
  }

  private async post(url: string, body: object): Promise<void> {
    const sheet = this.session.sheetId();
    const seq = ++this.seq;
    const list = await firstValueFrom(this.http.post<Crew[]>(url, { ...body, user: this.session.user() ?? '' }));
    if (seq === this.seq && this.session.sheetId() === sheet) this.list.set(list);
    await this.pools.reload(sheet); // a crew is also a pool
  }
}
