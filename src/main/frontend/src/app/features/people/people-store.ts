import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, effect, inject, signal } from '@angular/core';
import { Observable, firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { Claim, ClaimsStore, Hold, RETIRED_HOLD_FROM } from '../claims/claims-store';
import { PoolsStore } from '../pools/pools-store';
import { CrewsStore } from '../crews/crews-store';

/** The people of a sheet as read from the store, with their patron links, the signed-in user's watches and the aliases. */
interface PeopleRead {
  people: Person[];
  links: { personId: number; patronId: number }[];
  watched: number[];
  aliasLinks: { personId: number; alias: string }[];
}

/** A grade's code: one to three capital letters. */
export type Grade = string;
/** The grades every sheet has; a sheet may add more (see GradesStore.codes). */
export const GRADES: readonly Grade[] = ['A', 'B', 'C'];

/** A grade a person holds from its from-date on (yyyy-mm-dd; null for the beginning of time). */
export interface GradeFrom {
  grade: Grade;
  from: string | null;
}

/**
 * The grade in force on a date (yyyy-mm-dd): the one whose from-date is the latest on or before it,
 * a grade with no from-date applying from the beginning of time; the stored grade when none does.
 */
export function gradeOn(person: Person, date: string): Grade {
  let best: GradeFrom | undefined;
  for (const g of person.grades ?? []) {
    if (g.from !== null && g.from > date) continue;
    if (!best || (best.from ?? '') <= (g.from ?? '')) best = g;
  }
  return best?.grade ?? person.grade;
}

/** A person's name as the screen shows it: "<name> (<grade in force on the date>)". */
export function nameWithGrade(person: Person, date: string): string {
  return `${person.name} (${gradeOn(person, date)})`;
}

export interface Person {
  id: number;
  name: string;
  /** The grade in force on the sheet's today when the person was read. */
  grade: Grade;
  /** Every grade recorded for the person, oldest first. */
  grades: GradeFrom[];
  /** The version of the person as stored; an edit is made from it. */
  version: number;
  /** How many statements were taken of the person. */
  statementCount: number;
  /** The last statement's due-total (two decimals, or n/a); null before any. */
  statedTotal: string | null;
  /** The last statement's date (the sheet's today when taken), yyyy-mm-dd; null before any. */
  statementDate: string | null;
  /** Whether a retirement date is set: the person counts as retired at once, whatever the date. */
  retired: boolean;
  /** The date the person is retired from, yyyy-mm-dd; null when not retired. */
  retiredFrom: string | null;
  /** The person's past retirements, oldest first: from the retired-from date to the day unretired. */
  retirements?: Retirement[];
  /** Whether the person has any hold. */
  held: boolean;
  /** Every hold of the person, oldest first: their open claims dated within one count in no live total. */
  holds: Hold[];
  /** The person's own terms in days; blank for none. */
  terms: string;
  /** The person's contact (lower-cased); blank for none. */
  contact: string;
  /** The person's tags: lower-cased, without repeats, sorted and comma separated; blank for none. */
  tags?: string;
  /** Whether the person's name or an alias is also a name or alias on another sheet of the sheet's tree. */
  clashing?: boolean | null;
  /** The sheet the person was transferred from; blank for anyone else (null where not worked out). */
  origin?: string | null;
  /** One line per snapshot written for the person, oldest first: "<the day being left> <due-total>" (null where not worked out). */
  snapshots?: string[] | null;
  /** One line per statement still standing, oldest first by date: "<statement date> <due-total>" (null where not worked out). */
  statementLines?: string[] | null;
  /** The reason of the person's flag as stored, in force or not; blank for none (null where not worked out). */
  flagReason?: string | null;
  /** The until-date (yyyy-mm-dd, inclusive) of the person's flag; blank for none (null where not worked out). */
  flagUntil?: string | null;
  /** The user who may approve or reject the person's pending claims; blank for none (null where not worked out). */
  approver?: string | null;
}

/** A person's tags, sorted; none for a person without. */
export function personTagsOf(person: Person): string[] {
  return person.tags ? person.tags.split(',') : [];
}

/** A past retirement: the date retired from and the day unretired, yyyy-mm-dd. */
export interface Retirement {
  from: string;
  to: string;
}

/** An edit refused because someone else changed the person first; carries the person as stored now. */
export class PersonConflict extends Error {
  constructor(message: string, readonly current: Person) {
    super(message);
  }
}

export interface PersonValues {
  name: string;
  grade: string;
  /** The date the grade is recorded from (yyyy-mm-dd); blank for the sheet's today. */
  gradeFrom: string;
  /** The person's own terms in whole days; blank for none. */
  terms: string;
  /** The date the terms are recorded from (yyyy-mm-dd); blank or absent for the beginning of time. */
  termsFrom?: string;
  /** The person's contact; blank for none. */
  contact: string;
  /** The person's tags, comma separated as typed; blank for none. */
  tags: string;
}

/** The people on the active sheet, in the order they were added, as the store holds them. */
@Injectable({ providedIn: 'root' })
export class PeopleStore {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly claims = inject(ClaimsStore);
  private readonly pools = inject(PoolsStore);
  private readonly crews = inject(CrewsStore);

  readonly people = signal<Person[]>([]);
  /** The people added from this screen since the sheet was loaded: listed even to a restricted user until the next load. */
  readonly addedHere = signal<ReadonlySet<number>>(new Set());
  /** Each person's patrons' ids, by the person's id. */
  readonly patrons = signal<ReadonlyMap<number, readonly number[]>>(new Map());
  /** Each person's aliases, sorted as names are compared, by the person's id. */
  readonly aliases = signal<ReadonlyMap<number, readonly string[]>>(new Map());
  /** The ids of the people the signed-in user watches on the active sheet. */
  readonly watched = signal<ReadonlySet<number>>(new Set());
  /** The ids of the people selected for a bulk grade. */
  readonly selected = signal<ReadonlySet<number>>(new Set());
  /** Whether retired people are listed; belongs to the screen, so loading a sheet leaves it as it is. */
  readonly showRetired = signal(false);
  /** Counts loads, so a slow answer for a sheet loaded before never overwrites a newer one. */
  private loads = 0;

  constructor() {
    // the claims' totals leave out open claims dated within their person's holds, and, from the day
    // their retirement date is reached (the sheet's today on or after it), all their open and pending claims
    effect(() => {
      const today = this.session.today();
      this.claims.held.set(new Map(this.people().map((p) => [p.id, liveHolds(p, today)])));
    });
  }

  /** Re-reads the people of a sheet from the store. */
  async load(sheetId: string): Promise<void> {
    const load = ++this.loads;
    this.people.set([]);
    this.addedHere.set(new Set());
    this.selected.set(new Set());
    this.patrons.set(new Map());
    this.aliases.set(new Map());
    this.watched.set(new Set());
    const read = await this.read(sheetId);
    if (load !== this.loads) return;
    this.show(read);
  }

  /** Reads the people of a sheet, their patrons, the signed-in user's watches and the aliases from the store. */
  private async read(sheetId: string): Promise<PeopleRead> {
    const user = this.session.user();
    const [people, links, watched, aliasLinks] = await Promise.all([
      firstValueFrom(this.http.get<Person[]>(`/api/sheets/${encodeURIComponent(sheetId)}/people`)),
      firstValueFrom(
        this.http.get<{ personId: number; patronId: number }[]>(`/api/sheets/${encodeURIComponent(sheetId)}/patrons`),
      ),
      user
        ? firstValueFrom(
            this.http.get<number[]>(
              `/api/sheets/${encodeURIComponent(sheetId)}/watches/${encodeURIComponent(user)}`,
            ),
          )
        : Promise.resolve([] as number[]),
      firstValueFrom(
        this.http.get<{ personId: number; alias: string }[]>(`/api/sheets/${encodeURIComponent(sheetId)}/aliases`),
      ),
    ]);
    return { people, links, watched, aliasLinks };
  }

  /** Shows what was read for the sheet. */
  private show({ people, links, watched, aliasLinks }: PeopleRead): void {
    const patrons = new Map<number, number[]>();
    for (const l of links) patrons.set(l.personId, [...(patrons.get(l.personId) ?? []), l.patronId]);
    this.people.set(people);
    this.patrons.set(patrons);
    const aliases = new Map<number, string[]>();
    for (const a of aliasLinks) aliases.set(a.personId, [...(aliases.get(a.personId) ?? []), a.alias]);
    this.aliases.set(aliases);
    this.watched.set(new Set(watched));
  }

  async add(values: PersonValues): Promise<void> {
    const { sheetId, user } = this.context();
    const person = await this.send(
      this.http.post<Person>(`/api/sheets/${encodeURIComponent(sheetId)}/people`, { user, ...values }),
    );
    if (this.session.sheetId() === sheetId) {
      this.people.update((list) => [...list, person]);
      this.markAdded([person.id]);
    }
  }

  private markAdded(ids: number[]): void {
    this.addedHere.update((set) => new Set([...set, ...ids]));
  }

  /**
   * Imports lines of name,grade,terms,contact: a line naming a person on the sheet (by name or alias)
   * updates them as the person form's edit would, any other adds a person as the form would; all or
   * nothing. Resolves to how many were added and how many updated.
   */
  async importPeople(text: string): Promise<{ added: number; updated: number }> {
    const { sheetId, user } = this.context();
    const result = await this.send(
      this.http.post<{ added: number; updated: number; people: Person[]; updatedPeople: Person[] }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/import-people`,
        { user, text },
      ),
    );
    if (this.session.sheetId() === sheetId) {
      const byId = new Map(result.updatedPeople.map((p) => [p.id, p]));
      this.people.update((list) => [
        ...list.map((p) => {
          const u = byId.get(p.id);
          return u ? { ...u, clashing: u.clashing ?? p.clashing, origin: u.origin ?? p.origin, snapshots: u.snapshots ?? p.snapshots, statementLines: u.statementLines ?? p.statementLines, flagReason: u.flagReason ?? p.flagReason, flagUntil: u.flagUntil ?? p.flagUntil, approver: u.approver ?? p.approver } : p;
        }),
        ...result.people,
      ]);
      this.markAdded(result.people.map((p) => p.id));
    }
    return { added: result.added, updated: result.updated };
  }

  /**
   * Quick-adds a draft claim of the amount, dated the sheet's today, for the named person; the store
   * adds the person with grade A first when the name is not on the sheet. All or nothing.
   */
  async quickAdd(values: { name: string; amount: string }): Promise<void> {
    const { sheetId, user } = this.context();
    const added = await this.send(
      this.http.post<{ person: Person; claim: Claim; personAdded: boolean }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/quick-claims`,
        { user, ...values },
      ),
    );
    if (this.session.sheetId() !== sheetId) return;
    if (!this.people().some((p) => p.id === added.person.id)) {
      this.people.update((list) => [...list, added.person]);
      if (added.personAdded) this.markAdded([added.person.id]);
    }
    this.claims.added(added.claim);
  }

  /** Saves an edit made from `version` of the person; refused with a PersonConflict when the
   *  stored person has moved on, after taking the stored values into the list. */
  async edit(id: number, version: number, values: PersonValues): Promise<void> {
    const { sheetId, user } = this.context();
    let person: Person;
    try {
      person = await firstValueFrom(
        this.http.put<Person>(`/api/sheets/${encodeURIComponent(sheetId)}/people/${id}`, { user, version, ...values }),
      );
    } catch (e) {
      const body = e instanceof HttpErrorResponse ? (e.error as { error?: unknown; person?: Person } | null) : null;
      if (e instanceof HttpErrorResponse && e.status === 409 && body?.person && typeof body.error === 'string') {
        this.replace(sheetId, body.person);
        throw new PersonConflict(body.error, body.person);
      }
      const reason = body?.error;
      throw new Error(typeof reason === 'string' ? reason : 'The change could not be saved.');
    }
    this.replace(sheetId, person);
  }

  /** Selects or unselects a person for a bulk grade. */
  select(id: number, on: boolean): void {
    this.selected.update((set) => {
      const next = new Set(set);
      if (on) next.add(id);
      else next.delete(id);
      return next;
    });
  }

  /**
   * Gives the selected people the grade from the from-date (blank for the sheet's today), each in
   * list order exactly as the person form would; the number changed.
   */
  async bulkGrade(grade: string, from: string): Promise<number> {
    const { sheetId, user } = this.context();
    const personIds = [...this.selected()];
    const result = await this.send(
      this.http.post<{ changed: number; people: Person[] }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/bulk-grade`,
        { user, personIds, grade, from },
      ),
    );
    if (this.session.sheetId() === sheetId) {
      for (const person of result.people) this.replace(sheetId, person);
      this.selected.set(new Set());
    }
    return result.changed;
  }

  /**
   * Merges a grade into another (a steward only): everyone whose grade in force today is the merged
   * grade is given the other from the sheet's today, in list order; the number changed.
   */
  async mergeGrade(from: string, into: string): Promise<number> {
    const { sheetId, user } = this.context();
    const result = await this.send(
      this.http.post<{ changed: number; people: Person[] }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/grade-merges`,
        { user, from, into },
      ),
    );
    if (this.session.sheetId() === sheetId) {
      for (const person of result.people) this.replace(sheetId, person);
    }
    return result.changed;
  }

  /**
   * Holds the selected people from the from-date (blank for the sheet's today) to the to-date (blank
   * for none), each in list order exactly as the row's hold would; the number held.
   */
  async bulkHold(from: string, to: string): Promise<number> {
    const { sheetId, user } = this.context();
    const personIds = [...this.selected()];
    const result = await this.send(
      this.http.post<{ held: number; people: Person[] }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/bulk-hold`,
        { user, personIds, from, to },
      ),
    );
    if (this.session.sheetId() === sheetId) {
      for (const person of result.people) this.replace(sheetId, person);
      this.selected.set(new Set());
    }
    return result.held;
  }

  /**
   * Retires the selected people from the date (blank for the sheet's today), each in list order
   * exactly as the row's retire would; the number retired.
   */
  async bulkRetire(from: string): Promise<number> {
    const { sheetId, user } = this.context();
    const personIds = [...this.selected()];
    const result = await this.send(
      this.http.post<{ retired: number; people: Person[] }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/bulk-retire`,
        { user, personIds, from },
      ),
    );
    await this.pools.load(sheetId).catch(() => undefined);
    if (this.session.sheetId() === sheetId) {
      for (const person of result.people) this.replace(sheetId, person);
      this.selected.set(new Set());
    }
    return result.retired;
  }

  /**
   * Merges the person into another (a steward only): their claims and pool memberships move, so the
   * claims and pools are read again before the people are, and the merged person leaves the list last.
   */
  async merge(id: number, intoId: number): Promise<void> {
    const { sheetId, user } = this.context();
    await this.send(
      this.http.post<{ from: string; into: string }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${id}/merge`, { user, intoId },
      ),
    );
    const load = ++this.loads;
    await Promise.all([this.claims.load(sheetId), this.pools.load(sheetId), this.crews.load(sheetId)]);
    const read = await this.read(sheetId);
    if (load !== this.loads || this.session.sheetId() !== sheetId) return;
    this.selected.update((selected) => {
      const next = new Set(selected);
      next.delete(id);
      return next;
    });
    this.show(read);
  }

  /**
   * Undoes the last merge into the person (the steward who made it, on the day it was made): the merged
   * person comes back with their claims, so the claims are read again before the people are.
   */
  async mergeUndo(id: number): Promise<void> {
    const { sheetId, user } = this.context();
    await this.send(
      this.http.post<{ name: string; from: string }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${id}/merge-undo`, { user },
      ),
    );
    const load = ++this.loads;
    await Promise.all([this.claims.load(sheetId), this.pools.load(sheetId), this.crews.load(sheetId)]);
    const read = await this.read(sheetId);
    if (load !== this.loads || this.session.sheetId() !== sheetId) return;
    this.show(read);
  }

  /**
   * Transfers the person to another sheet by its id (a steward only): they leave this sheet with their
   * claims, patron links and pool memberships, so the claims and pools are read again before the people are.
   */
  async transfer(id: number, toSheet: string): Promise<void> {
    const { sheetId, user } = this.context();
    await this.send(
      this.http.post<{ name: string; to: string }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${id}/transfer`, { user, toSheet },
      ),
    );
    const load = ++this.loads;
    await Promise.all([this.claims.load(sheetId), this.pools.load(sheetId), this.crews.load(sheetId)]);
    const read = await this.read(sheetId);
    if (load !== this.loads || this.session.sheetId() !== sheetId) return;
    this.selected.update((selected) => {
      const next = new Set(selected);
      next.delete(id);
      return next;
    });
    this.show(read);
  }

  /**
   * Undoes the transfer that brought the person to this sheet (the steward who made it, on the day they
   * arrived): they go back to the sheet they came from, so the sheet is read again as after a transfer.
   */
  async transferUndo(id: number): Promise<void> {
    const { sheetId, user } = this.context();
    await this.send(
      this.http.post<{ name: string; to: string }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${id}/transfer-undo`, { user },
      ),
    );
    const load = ++this.loads;
    await Promise.all([this.claims.load(sheetId), this.pools.load(sheetId), this.crews.load(sheetId)]);
    const read = await this.read(sheetId);
    if (load !== this.loads || this.session.sheetId() !== sheetId) return;
    this.selected.update((selected) => {
      const next = new Set(selected);
      next.delete(id);
      return next;
    });
    this.show(read);
  }

  /** Swaps the person with the one above (up) or below (down) them in the list, then re-reads the list. */
  async move(id: number, direction: 'up' | 'down'): Promise<void> {
    const { sheetId, user } = this.context();
    await this.send(
      this.http.put<{ personId: number; position: number }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${id}/move`, { user, direction },
      ),
    );
    const load = ++this.loads;
    const read = await this.read(sheetId);
    if (load !== this.loads || this.session.sheetId() !== sheetId) return;
    this.show(read);
  }

  /** Retires the person from the date (blank for the sheet's today). */
  async retire(id: number, from: string): Promise<void> {
    const { sheetId, user } = this.context();
    const person = await this.send(
      this.http.put<Person>(`/api/sheets/${encodeURIComponent(sheetId)}/people/${id}/retire`, { user, from }),
    );
    await this.pools.load(sheetId).catch(() => undefined);
    this.replace(sheetId, person);
  }

  /** Unretires the person on the sheet's today, keeping the retirement as a past one. */
  async unretire(id: number): Promise<void> {
    const { sheetId, user } = this.context();
    const person = await this.send(
      this.http.put<Person>(`/api/sheets/${encodeURIComponent(sheetId)}/people/${id}/unretire`, { user }),
    );
    await this.pools.load(sheetId).catch(() => undefined);
    this.replace(sheetId, person);
  }

  /** Starts (on) or stops (off) the signed-in user watching the person. */
  async watch(id: number, on: boolean): Promise<void> {
    const { sheetId, user } = this.context();
    const result = await this.send(
      this.http.put<{ personId: number; watched: boolean }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${id}/watch`,
        { user, on },
      ),
    );
    if (this.session.sheetId() !== sheetId || this.session.user() !== user) return;
    this.watched.update((set) => {
      const next = new Set(set);
      if (result.watched) next.add(result.personId);
      else next.delete(result.personId);
      return next;
    });
  }

  /** Names another person on the sheet as the person's patron. */
  async addPatron(id: number, patronId: number): Promise<void> {
    const { sheetId, user } = this.context();
    const added = await this.send(
      this.http.post<{ personId: number; patronIds: number[] }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${id}/patrons`,
        { user, patronId },
      ),
    );
    if (this.session.sheetId() === sheetId) {
      this.patrons.update((map) => new Map(map).set(added.personId, added.patronIds));
    }
  }

  /** Gives the person an alias, unique on the sheet among the names and aliases. */
  async addAlias(id: number, alias: string): Promise<void> {
    const { sheetId, user } = this.context();
    const added = await this.send(
      this.http.post<{ personId: number; aliases: string[] }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${id}/aliases`,
        { user, alias },
      ),
    );
    if (this.session.sheetId() === sheetId) {
      this.aliases.update((map) => new Map(map).set(added.personId, added.aliases));
    }
  }

  /** Adds a hold to the person: from its from-date (blank for the sheet's today) to its to-date (blank for none). */
  async hold(id: number, from: string, to: string): Promise<void> {
    const { sheetId, user } = this.context();
    const person = await this.send(
      this.http.post<Person>(`/api/sheets/${encodeURIComponent(sheetId)}/people/${id}/holds`, { user, from, to }),
    );
    this.replace(sheetId, person);
  }

  /** Flags the person with a reason until a date (blank for the sheet's today). Stewards only. */
  async flag(id: number, reason: string, until: string): Promise<void> {
    const { sheetId, user } = this.context();
    const person = await this.send(
      this.http.put<Person>(`/api/sheets/${encodeURIComponent(sheetId)}/people/${id}/flag`, { user, reason, until }),
    );
    this.replace(sheetId, person);
  }

  /** Sets the person's approver (blank clears it): that user may approve or reject their pending claims. */
  async setApprover(id: number, approver: string): Promise<void> {
    const { sheetId, user } = this.context();
    const person = await this.send(
      this.http.put<Person>(`/api/sheets/${encodeURIComponent(sheetId)}/people/${id}/approver`, { user, approver }),
    );
    this.replace(sheetId, person);
  }

  /** Takes a statement of the person: their due-total now (or as of the date, when one is given), binding their counting claims to their figures. */
  async statement(id: number, asOf = ''): Promise<void> {
    const { sheetId, user } = this.context();
    const taken = await this.send(
      this.http.post<{ person: Person; claims: Claim[] }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${id}/statements`,
        { user, asOf },
      ),
    );
    if (this.session.sheetId() !== sheetId) return;
    this.claims.replacePerson(id, taken.claims);
    this.replace(sheetId, taken.person);
  }

  /** Cancels the person's last statement: the claims it bound are live again. Stewards only. */
  async cancelStatement(id: number): Promise<void> {
    const { sheetId, user } = this.context();
    const done = await this.send(
      this.http.post<{ person: Person; claims: Claim[] }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${id}/statements/cancel`,
        { user },
      ),
    );
    if (this.session.sheetId() !== sheetId) return;
    this.claims.replacePerson(id, done.claims);
    this.replace(sheetId, done.person);
  }

  private replace(sheetId: string, person: Person): void {
    if (this.session.sheetId() === sheetId) {
      this.people.update((list) => list.map((p) => (p.id === person.id ? { ...person, clashing: person.clashing ?? p.clashing, origin: person.origin ?? p.origin, snapshots: person.snapshots ?? p.snapshots, statementLines: person.statementLines ?? p.statementLines, flagReason: person.flagReason ?? p.flagReason, flagUntil: person.flagUntil ?? p.flagUntil, approver: person.approver ?? p.approver } : p)));
    }
  }

  private context(): { sheetId: string; user: string } {
    const sheetId = this.session.sheetId();
    const user = this.session.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    return { sheetId, user };
  }

  /** Sends a change; a refusal becomes an Error carrying the server's reason. */
  private async send<T>(request: Observable<T>): Promise<T> {
    try {
      return await firstValueFrom(request);
    } catch (e) {
      const reason = e instanceof HttpErrorResponse ? (e.error as { error?: unknown } | null)?.error : null;
      throw new Error(typeof reason === 'string' ? reason : 'The change could not be saved.');
    }
  }
}

/**
 * The holds a person's live totals go by on the sheet's today: their holds, and, once their
 * retirement date is reached, one covering every date (as a hold's would, their open and pending
 * claims leave the totals; settled and statement-bound claims still count).
 */
export function liveHolds(person: Person, today: string | null): Hold[] {
  // A hold no longer takes claims out of any total (it only bears on pool cuts); only a reached retirement does.
  if (!person.retiredFrom || today === null || today < person.retiredFrom) return [];
  return [{ from: RETIRED_HOLD_FROM, to: null }];
}
