import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

export type Grade = 'A' | 'B' | 'C';
export const GRADES: readonly Grade[] = ['A', 'B', 'C'];

export interface Person {
  id: number;
  name: string;
  grade: Grade;
  /** The stored version, raised by one on every saved edit. */
  version: number;
  /** The date the person is retired from (yyyy-mm-dd); null when not retired. A person with a
   *  date set counts as retired at once, whatever the date. */
  retiredFrom: string | null;
  /** Whether the person is on hold: their OPEN claims then count in no live total. */
  held: boolean;
  /** The ids of the other people on the sheet this person has named as patrons. */
  patrons: number[];
}

/** An edit refused because someone else saved the person since the editor loaded it. */
export class PersonConflict extends Error {
  constructor(
    message: string,
    readonly current: Person,
  ) {
    super(message);
  }
}

/** The active sheet's people, in the order they were added; re-read on every sheet load. */
@Injectable({ providedIn: 'root' })
export class People {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private seq = 0;

  readonly list = signal<Person[]>([]);
  /** The ids of the people on hold. */
  readonly heldIds = computed(() => new Set(this.list().filter((p) => p.held).map((p) => p.id)));
  /** Whether retired people are listed; off when the screen opens, kept across sheet loads. */
  readonly showRetired = signal(false);

  constructor() {
    effect(() => {
      const id = this.session.sheetId();
      this.session.loads();
      void this.reload(id);
    });
  }

  private url(sheet: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}/people`;
  }

  private async reload(sheet: string | null): Promise<void> {
    const seq = ++this.seq;
    this.list.set([]);
    if (!sheet) return;
    try {
      const people = await firstValueFrom(this.http.get<Person[]>(this.url(sheet)));
      if (seq === this.seq) this.list.set(people);
    } catch {
      /* the list stays empty; the next load tries again */
    }
  }

  async add(name: string, grade: string): Promise<void> {
    const sheet = this.requireSheet();
    const p = await firstValueFrom(
      this.http.post<Person>(this.url(sheet), { name, grade, user: this.session.user() ?? '' }),
    );
    if (this.session.sheetId() === sheet) {
      this.list.update((l) => (l.some((x) => x.id === p.id) ? l : [...l, p]));
    }
  }

  /** Save the edit of the person at the version its editor loaded; a stale version is refused
   *  with a PersonConflict carrying the person as now stored, which the list then shows. */
  async edit(id: number, version: number, name: string, grade: string): Promise<void> {
    const sheet = this.requireSheet();
    let p: Person;
    try {
      p = await firstValueFrom(
        this.http.put<Person>(`${this.url(sheet)}/${id}`, {
          name,
          grade,
          version,
          user: this.session.user() ?? '',
        }),
      );
    } catch (err) {
      const body = err instanceof HttpErrorResponse && err.status === 409
        ? (err.error as { error?: string; current?: Person } | null)
        : null;
      if (body?.current) {
        const current = body.current;
        if (this.session.sheetId() === sheet) this.replace(current);
        throw new PersonConflict(body.error ?? 'Someone else has changed this person.', current);
      }
      throw err;
    }
    if (this.session.sheetId() === sheet) this.replace(p);
  }

  /** Retire the person from a date (blank: the sheet's today). */
  async retire(id: number, date: string): Promise<void> {
    const sheet = this.requireSheet();
    const p = await firstValueFrom(
      this.http.put<Person>(`${this.url(sheet)}/${id}/retire`, { date, user: this.session.user() ?? '' }),
    );
    if (this.session.sheetId() === sheet) this.replace(p);
  }

  /** Put the person on hold, or take them off it when held. */
  async toggleHold(id: number): Promise<void> {
    const sheet = this.requireSheet();
    const p = await firstValueFrom(
      this.http.put<Person>(`${this.url(sheet)}/${id}/hold`, { user: this.session.user() ?? '' }),
    );
    if (this.session.sheetId() === sheet) this.replace(p);
  }

  /** Name another person on the sheet as the person's patron. */
  async addPatron(id: number, patronId: number): Promise<void> {
    const sheet = this.requireSheet();
    const p = await firstValueFrom(
      this.http.post<Person>(`${this.url(sheet)}/${id}/patrons`, { patronId, user: this.session.user() ?? '' }),
    );
    if (this.session.sheetId() === sheet) this.replace(p);
  }

  /** Show a person the server has just stored (e.g. by a quick-add) on the sheet it was stored on. */
  stored(sheet: string, p: Person): void {
    if (this.session.sheetId() !== sheet) return;
    this.list.update((l) => (l.some((x) => x.id === p.id) ? l : [...l, p]));
  }

  private replace(p: Person): void {
    this.list.update((l) => l.map((x) => (x.id === p.id ? p : x)));
  }

  private requireSheet(): string {
    const sheet = this.session.sheetId();
    if (!sheet) throw new Error('No sheet loaded.');
    return sheet;
  }
}
