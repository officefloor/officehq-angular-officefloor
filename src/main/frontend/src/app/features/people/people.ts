import { SheetReads } from '../../core/sheet-reads';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

/** A grade code: A, B, C or one added on the sheet (one to three capital letters). */
export type Grade = string;
/** The grades every sheet starts with; the sheet's own list is in {@link Grades}. */
export const GRADES: readonly Grade[] = ['A', 'B', 'C'];

/** A grade recorded for a person from a date (yyyy-mm-dd); null for the first grade they were
 *  given, which applies from the beginning of time. */
export interface GradeFrom {
  grade: Grade;
  from: string | null;
}

/** One hold on a person, from its from-date to its to-date (yyyy-mm-dd, inclusive). A null
 *  from-date reaches back to the beginning of time; a null to-date leaves the hold open-ended. */
export interface Hold {
  from: string | null;
  to: string | null;
}

/** True when one of the holds covers the date (yyyy-mm-dd). */
export function heldOn(holds: readonly Hold[] | undefined, date: string): boolean {
  return (holds ?? []).some((h) => (h.from === null || h.from <= date) && (h.to === null || h.to >= date));
}

export interface Person {
  id: number;
  name: string;
  /** The grade in force on the sheet's today when the server sent the person. */
  grade: Grade;
  /** Every grade recorded for the person, each from its date. */
  grades: GradeFrom[];
  /** The stored version, raised by one on every saved edit. */
  version: number;
  /** The date the person is retired from (yyyy-mm-dd); null when not retired. A person with a
   *  date set is listed as retired at once, whatever the date; their OPEN and PENDING claims leave
   *  the live totals only once the sheet's today reaches it (see retiredOn). */
  retiredFrom: string | null;
  /** Whether the person has any hold. */
  held: boolean;
  /** The person's holds in the order placed: their OPEN claims dated within one, unless bound by
   *  a statement, count in no live total. */
  holds: Hold[];
  /** The ids of the other people on the sheet this person has named as patrons. */
  patrons: number[];
  /** The person's own terms in days in force on the sheet's today; null when they have none. */
  terms: number | null;
  /** Every record of the person's own terms with its from-date (null: from the beginning of time). */
  termsDated?: { terms: number | null; from: string | null }[];
  /** The person's contact (trimmed, lower-cased); null when they have none. */
  contact: string | null;
  /** The person's aliases (trimmed), sorted as names are compared. */
  aliases: string[];
  /** Whether the person's name or an alias is a name or alias on another sheet of the sheet's tree. */
  clashing?: boolean;
  /** The id of the sheet the person was transferred from; null for anyone not transferred. */
  origin?: string | null;
  /** The person's past retirements, each ended by unretiring them, oldest first. */
  retirements?: Retirement[];
  /** The person's tags (trimmed, lower-cased, without repeats), sorted; empty when they have none. */
  tags?: string[];
  /** The reason of a steward's flag on the person; null when never flagged. */
  flagReason?: string | null;
  /** The last day (yyyy-mm-dd, inclusive) the flag is in force; null when never flagged. */
  flagUntil?: string | null;
  /** The user name who may approve or reject the person's PENDING claims as a steward may; null for none. */
  approver?: string | null;
}

/** The reason of the person's flag when it is in force on the date (yyyy-mm-dd); '' otherwise. */
export function flagShownOn(p: Person, date: string | null | undefined): string {
  if (!p.flagReason || !p.flagUntil || !date) return '';
  return date <= p.flagUntil ? p.flagReason : '';
}

/** One snapshot line of a person: the day being left (yyyy-mm-dd) and their due-total on it. */
export interface PersonSnapshot {
  personId: number;
  day: string;
  dueTotal: string;
}

/** A past retirement: from the date retired from to the day unretired (yyyy-mm-dd). */
export interface Retirement {
  from: string;
  to: string;
}

/** The person's grade in force on a date (yyyy-mm-dd): the recorded one with the latest from-date
 *  on or before it (the first grade applies from the beginning of time). */
export function gradeOn(p: Person, date: string | null): Grade {
  let best: GradeFrom | null = null;
  for (const g of p.grades ?? []) {
    if (g.from !== null && (date === null || g.from > date)) continue;
    if (best === null || (best.from ?? '') < (g.from ?? '')) best = g;
  }
  return best?.grade ?? p.grade;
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
  private readonly reads = inject(SheetReads);
  private seq = 0;

  readonly list = signal<Person[]>([]);
  /** Each person's holds, by person id. */
  readonly holdsById = computed(() => new Map(this.list().map((p) => [p.id, p.holds ?? []] as const)));
  /** Each person's retirement date (yyyy-mm-dd; null when not retired), by id: from the day the sheet's
   *  today reaches it, their OPEN and PENDING claims, unless bound by a statement, count in no live total. */
  readonly retiredById = computed(() => new Map(this.list().map((p) => [p.id, p.retiredFrom] as const)));
  /** Each person's snapshot lines, oldest first, by person id. */
  readonly snapshots = signal<ReadonlyMap<number, PersonSnapshot[]>>(new Map());
  /** The ids of the people the signed-in user watches on the active sheet. */
  readonly watched = signal<ReadonlySet<number>>(new Set());
  /** Whether retired people are listed; off when the screen opens, kept across sheet loads. */
  readonly showRetired = signal(false);
  /** The ids of the people ticked for a bulk grade; cleared on every sheet load. */
  readonly selected = signal<ReadonlySet<number>>(new Set());
  /** The ids of the people the signed-in user added on this screen since the sheet was loaded; a
   *  restricted user still sees these until the next load. Cleared on every sheet load. */
  readonly addedHere = signal<ReadonlySet<number>>(new Set());

  constructor() {
    effect(() => {
      const id = this.session.sheetId();
      this.session.loads();
      void this.reads.track(this.reload(id));
    });
  }

  private url(sheet: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}/people`;
  }

  private async reload(sheet: string | null): Promise<void> {
    const seq = ++this.seq;
    this.list.set([]);
    this.watched.set(new Set());
    this.snapshots.set(new Map());
    this.selected.set(new Set());
    this.addedHere.set(new Set());
    if (!sheet) return;
    try {
      const [people, watched, snapshots] = await Promise.all([
        firstValueFrom(this.http.get<Person[]>(this.url(sheet))),
        firstValueFrom(
          this.http.get<number[]>(`/api/sheets/${encodeURIComponent(sheet)}/watches`, {
            params: { user: this.session.user() ?? '' },
          }),
        ),
        this.fetchSnapshots(sheet),
      ]);
      if (seq === this.seq) {
        this.list.set(people);
        this.watched.set(new Set(watched));
        this.snapshots.set(snapshots);
      }
    } catch {
      /* the list stays empty; the next load tries again */
    }
  }

  /** Add a person; `terms` is their own terms in days, blank for none; `contact` blank for none;
   *  `tags` comma separated, blank for none. */
  async add(name: string, grade: string, terms: string, contact: string, tags = '', termsFrom = ''): Promise<void> {
    const sheet = this.requireSheet();
    const p = await firstValueFrom(
      this.http.post<Person>(this.url(sheet), { name, grade, terms, termsFrom, contact, tags, user: this.session.user() ?? '' }),
    );
    if (this.session.sheetId() === sheet) {
      this.list.update((l) => (l.some((x) => x.id === p.id) ? l : [...l, p]));
      this.addedHere.update((ids) => new Set([...ids, p.id]));
    }
  }

  /** Save the edit of the person at the version its editor loaded; a stale version is refused
   *  with a PersonConflict carrying the person as now stored, which the list then shows. */
  async edit(id: number, version: number, name: string, grade: string, gradeFrom: string, terms: string, contact: string, tags = '', termsFrom = ''): Promise<void> {
    const sheet = this.requireSheet();
    let p: Person;
    try {
      p = await firstValueFrom(
        this.http.put<Person>(`${this.url(sheet)}/${id}`, {
          name,
          grade,
          gradeFrom,
          terms,
          termsFrom,
          contact,
          tags,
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

  /** Unretire a retired person on the sheet's today; their retirement is kept as a past one. */
  async unretire(id: number): Promise<void> {
    const sheet = this.requireSheet();
    const p = await firstValueFrom(
      this.http.put<Person>(`${this.url(sheet)}/${id}/unretire`, { user: this.session.user() ?? '' }),
    );
    if (this.session.sheetId() === sheet) this.replace(p);
  }

  /** Add a hold on the person from a date (blank: the sheet's today) to an optional to-date. */
  async hold(id: number, from: string, to: string): Promise<void> {
    const sheet = this.requireSheet();
    const p = await firstValueFrom(
      this.http.put<Person>(`${this.url(sheet)}/${id}/hold`, { from, to, user: this.session.user() ?? '' }),
    );
    if (this.session.sheetId() === sheet) this.replace(p);
  }

  /** Flag the person with a reason until a date (a steward only). */
  async flag(id: number, reason: string, until: string): Promise<void> {
    const sheet = this.requireSheet();
    const p = await firstValueFrom(
      this.http.put<Person>(`${this.url(sheet)}/${id}/flag`, { reason, until, user: this.session.user() ?? '' }),
    );
    if (this.session.sheetId() === sheet) this.replace(p);
  }

  /** Name the user who may approve or reject the person's pending claims (blank clears it). */
  async setApprover(id: number, approver: string): Promise<void> {
    const sheet = this.requireSheet();
    const p = await firstValueFrom(
      this.http.put<Person>(`${this.url(sheet)}/${id}/approver`, { approver, user: this.session.user() ?? '' }),
    );
    if (this.session.sheetId() === sheet) this.replace(p);
  }

  /** Swap the person with the one above or below in the list; the list is then shown as stored. */
  async move(id: number, direction: 'up' | 'down'): Promise<void> {
    const sheet = this.requireSheet();
    const people = await firstValueFrom(
      this.http.post<Person[]>(`${this.url(sheet)}/${id}/move`, { direction, user: this.session.user() ?? '' }),
    );
    if (this.session.sheetId() === sheet) {
      this.seq++;
      this.list.set(people);
    }
  }

  /** Start (true) or stop (false) watching the person as the signed-in user. */
  async watch(id: number, on: boolean): Promise<void> {
    const sheet = this.requireSheet();
    const ids = await firstValueFrom(
      this.http.put<number[]>(`${this.url(sheet)}/${id}/watch`, { on, user: this.session.user() ?? '' }),
    );
    if (this.session.sheetId() === sheet) this.watched.set(new Set(ids));
  }

  /** Name another person on the sheet as the person's patron. */
  async addPatron(id: number, patronId: number): Promise<void> {
    const sheet = this.requireSheet();
    const p = await firstValueFrom(
      this.http.post<Person>(`${this.url(sheet)}/${id}/patrons`, { patronId, user: this.session.user() ?? '' }),
    );
    if (this.session.sheetId() === sheet) this.replace(p);
  }

  /** Merge the person into another person on the sheet (a steward only). The list is not changed
   *  here: the merge moves claims, patrons and pool memberships, so the caller re-reads those first
   *  and then the people ({@link refetch}). */
  async merge(id: number, intoId: number): Promise<void> {
    const sheet = this.requireSheet();
    await firstValueFrom(
      this.http.post<Person>(`${this.url(sheet)}/${id}/merge`, { intoId, user: this.session.user() ?? '' }),
    );
  }

  /** Undo the last merge into the person (the steward who made it, on the same sheet-today): the
   *  merged person is back with the claims and aliases that came from them. As with {@link merge},
   *  the caller re-reads. */
  async mergeUndo(id: number): Promise<void> {
    const sheet = this.requireSheet();
    await firstValueFrom(
      this.http.post<Person>(`${this.url(sheet)}/${id}/merge-undo`, { user: this.session.user() ?? '' }),
    );
  }

  /** Transfer the person to another sheet by id (a steward only). The list is not changed here:
   *  the person leaves with their claims, patron links and pool memberships, so the caller re-reads
   *  those and then the people ({@link refetch}). */
  async transfer(id: number, to: string): Promise<void> {
    const sheet = this.requireSheet();
    await firstValueFrom(
      this.http.post<Person>(`${this.url(sheet)}/${id}/transfer`, { to, user: this.session.user() ?? '' }),
    );
  }

  /** Undo the transfer that brought the person to this sheet (a steward, on the day they arrived):
   *  they go back to the sheet they came from. As with {@link transfer}, the caller re-reads. */
  async transferUndo(id: number): Promise<void> {
    const sheet = this.requireSheet();
    await firstValueFrom(
      this.http.post<Person>(`${this.url(sheet)}/${id}/transfer-undo`, { user: this.session.user() ?? '' }),
    );
  }

  /** Re-read the sheet's people without clearing the list first. */
  async refetch(sheet: string): Promise<void> {
    const seq = ++this.seq;
    const [people, snapshots] = await Promise.all([
      firstValueFrom(this.http.get<Person[]>(this.url(sheet))),
      this.fetchSnapshots(sheet),
    ]);
    if (seq === this.seq && this.session.sheetId() === sheet) {
      this.list.set(people);
      this.snapshots.set(snapshots);
      const ids = new Set(people.map((p) => p.id));
      this.watched.update((w) => new Set([...w].filter((id) => ids.has(id))));
      this.selected.update((w) => new Set([...w].filter((id) => ids.has(id))));
    }
  }

  /** The sheet's snapshot lines, oldest first, grouped by person id, re-read from the store. */
  snapshotsOf(sheet: string): Promise<Map<number, PersonSnapshot[]>> {
    return this.fetchSnapshots(sheet);
  }

  /** The sheet's snapshot lines, oldest first, grouped by person id. */
  private async fetchSnapshots(sheet: string): Promise<Map<number, PersonSnapshot[]>> {
    const lines = await firstValueFrom(
      this.http.get<PersonSnapshot[]>(`/api/sheets/${encodeURIComponent(sheet)}/snapshots`),
    );
    const byPerson = new Map<number, PersonSnapshot[]>();
    for (const s of lines) {
      const list = byPerson.get(s.personId) ?? [];
      list.push(s);
      byPerson.set(s.personId, list);
    }
    return byPerson;
  }

  /** Add an alias to the person. */
  async addAlias(id: number, alias: string): Promise<void> {
    const sheet = this.requireSheet();
    const p = await firstValueFrom(
      this.http.post<Person>(`${this.url(sheet)}/${id}/aliases`, { alias, user: this.session.user() ?? '' }),
    );
    if (this.session.sheetId() === sheet) this.replace(p);
  }

  /** Tick or untick a person for a bulk grade. */
  select(id: number, on: boolean): void {
    this.selected.update((s) => {
      const next = new Set(s);
      if (on) next.add(id);
      else next.delete(id);
      return next;
    });
  }

  /** Give the ticked people a grade from a date (blank: the sheet's today) together, in list
   *  order, as the person form would; how many were changed. */
  async bulkGrade(grade: string, gradeFrom: string): Promise<number> {
    const sheet = this.requireSheet();
    const r = await firstValueFrom(
      this.http.post<{ changed: number; people: Person[] }>(`${this.url(sheet)}/bulk-grade`, {
        personIds: [...this.selected()],
        grade,
        gradeFrom,
        user: this.session.user() ?? '',
      }),
    );
    if (this.session.sheetId() === sheet) {
      for (const p of r.people) this.replace(p);
      this.selected.set(new Set());
    }
    return r.changed;
  }

  /** A steward merges grade {@code from} into {@code into}: everyone whose grade in force today is
   *  {@code from} is given {@code into} from the sheet's today; how many were changed. */
  async mergeGrade(from: string, into: string): Promise<number> {
    const sheet = this.requireSheet();
    const r = await firstValueFrom(
      this.http.post<{ changed: number; people: Person[] }>(
        `/api/sheets/${encodeURIComponent(sheet)}/grades/merge`,
        { from, into, user: this.session.user() ?? '' },
      ),
    );
    if (this.session.sheetId() === sheet) for (const p of r.people) this.replace(p);
    return r.changed;
  }

  /** Retire the ticked people from a date (blank: the sheet's today) together, in list order,
   *  as each row's retire would; how many were retired. */
  async bulkRetire(date: string): Promise<number> {
    const sheet = this.requireSheet();
    const r = await firstValueFrom(
      this.http.post<{ retired: number; people: Person[] }>(`${this.url(sheet)}/bulk-retire`, {
        personIds: [...this.selected()],
        date,
        user: this.session.user() ?? '',
      }),
    );
    if (this.session.sheetId() === sheet) {
      for (const p of r.people) this.replace(p);
      this.selected.set(new Set());
    }
    return r.retired;
  }

  /** Hold the ticked people from a from-date (blank: the sheet's today) to an optional to-date
   *  together, in list order, as each row's hold would; how many were held. */
  async bulkHold(from: string, to: string): Promise<number> {
    const sheet = this.requireSheet();
    const r = await firstValueFrom(
      this.http.post<{ held: number; people: Person[] }>(`${this.url(sheet)}/bulk-hold`, {
        personIds: [...this.selected()],
        from,
        to,
        user: this.session.user() ?? '',
      }),
    );
    if (this.session.sheetId() === sheet) {
      for (const p of r.people) this.replace(p);
      this.selected.set(new Set());
    }
    return r.held;
  }

  /** Show a person the server has just stored (e.g. by a quick-add) on the sheet it was stored on;
   *  `added` when that store created them. */
  stored(sheet: string, p: Person, added = false): void {
    if (this.session.sheetId() !== sheet) return;
    this.list.update((l) => (l.some((x) => x.id === p.id) ? l : [...l, p]));
    if (added) this.addedHere.update((ids) => new Set([...ids, p.id]));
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
