import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

/** A grade code: one to three capital letters (A, B and C on every sheet, and any the sheet has added). */
export type Grade = string;

/** One of a person's grades, in force from its from-date (yyyy-mm-dd; "" from the beginning of time). */
export interface GradeFrom {
  grade: Grade;
  from: string;
}

export interface Person {
  id: string;
  name: string;
  /** The grade in force on the sheet's today when the store answered; see gradeOn for any date. */
  grade: Grade;
  /** Every grade recorded for the person, each with the date it is in force from. */
  grades: GradeFrom[];
  /** Bumped on every save; an edit sends back the version it loaded. */
  version: number;
  /** How many statements the person has had. */
  statementCount: number;
  /** The last statement's due-total, two decimals ("n/a" when it had none); "" with no statement. */
  statedTotal: string;
  /** The sheet's today (yyyy-mm-dd) the last statement was taken on; "" with no statement. */
  statementDate: string;
  /** Retired once a retirement date is set, whatever the date. */
  retired: boolean;
  /** The date (yyyy-mm-dd) the person is retired from; "" when not retired. */
  retiredFrom: string;
  /** Whether the person has any hold, whatever its dates. */
  held: boolean;
  /** The person's holds, oldest first: their unstated OPEN and PENDING claims dated within one count in no live total. */
  holds: Hold[];
  /** The ids of the people on the sheet the person has named as their patrons, in the order they were named. */
  patrons: string[];
  /** Whether the signed-in user watches the person. */
  watched: boolean;
  /** The person's own terms in days in force on the sheet's today; "" when they have none. */
  terms: string;
  /** The person's contact, trimmed and lower-cased; "" when they have none. */
  contact: string;
  /** The person's aliases, sorted as names are compared. */
  aliases: string[];
  /** Whether the person's name or an alias is already used on another sheet of the sheet's tree. */
  clashing: boolean;
  /** The id of the sheet the person was transferred from; "" when they were never transferred. */
  origin: string;
  /** The person's past retirements, in the order they ended: each from its from-date to the day they were unretired. */
  pastRetirements: Hold[];
  /** The person's tags: lower-cased, sorted, comma separated without spaces; "" when none. */
  tags?: string;
  /** The person's snapshot lines, oldest first: the day being left and their due-total on it ("n/a" when none). */
  snapshots?: string[];
  /** The person's statement lines still standing ("<statement date> <due-total>", "n/a" when none), oldest first. */
  statementLines?: string[];
  /** The reason of the person's flag in force on the sheet's today; "" when none is. */
  flag?: string;
  /** The user who may approve or reject the person's PENDING claims as a steward may; "" when none. */
  approver?: string;
}

/** A hold: from its from-date to its to-date, both inclusive (yyyy-mm-dd; to "" = open-ended). */
export interface Hold {
  from: string;
  to: string;
}

export interface PersonFields {
  name: string;
  grade: Grade;
  /** On an edit: the date the grade is in force from (yyyy-mm-dd; "" = the sheet's today). */
  gradeFrom?: string;
  /** The person's own terms in days ("" = none of their own). */
  terms?: string;
  /** The date the terms are in force from (yyyy-mm-dd; "" = from the beginning of time). */
  termsFrom?: string;
  /** The person's contact ("" = none); stored trimmed and lower-cased. */
  contact?: string;
  /** The person's tags, comma separated: each trimmed and lower-cased, repeats dropped ("" = none). */
  tags?: string;
}

/** A person's tags as a list, sorted. */
export function personTagsOf(p: Person): string[] {
  return p.tags ? p.tags.split(',') : [];
}

/** The person's grade in force on a date (yyyy-mm-dd): the one with the latest from-date on or before it. */
export function gradeOn(p: Person, date: string): Grade {
  return gradeIn(p.grades ?? [], date) ?? p.grade;
}

/** The person's name as the screen shows it: "<name> (<grade in force on the date>)". */
export function nameWithGrade(p: Person, date: string): string {
  return `${p.name} (${gradeOn(p, date)})`;
}

/** The grade in force on a date (yyyy-mm-dd) among dated grades; undefined when none is. */
export function gradeIn(grades: readonly GradeFrom[], date: string): Grade | undefined {
  let best: GradeFrom | undefined;
  for (const g of grades) {
    if (g.from > date) continue;
    if (!best || g.from > best.from) best = g;
  }
  return best?.grade;
}

/** The people on the active sheet, in list order (by position; new people go to the end). */
@Injectable({ providedIn: 'root' })
export class People {
  private readonly http = inject(HttpClient);

  readonly list = signal<Person[]>([]);

  /**
   * The ids of the people this screen added to the list itself (by show) since the sheet was last loaded: a
   * restricted user still sees, until the next load, a person they have just added.
   */
  readonly addedHere = signal<ReadonlySet<string>>(new Set());

  /** Whether retired people are listed: off when the screen opens, left as it is by loading a sheet. */
  readonly showRetired = signal(false);

  /** The ids of the people ticked for a bulk action. */
  readonly selected = signal<ReadonlySet<string>>(new Set());

  /** Ticks or unticks a person for a bulk action. */
  select(id: string, on: boolean): void {
    this.selected.update((s) => {
      const next = new Set(s);
      if (on) next.add(id);
      else next.delete(id);
      return next;
    });
  }

  /**
   * Gives the ticked people a grade from a from-date ("" = the sheet's today), in list order, as the person form
   * would; rejects (and changes nothing) when refused. Shows the people as they now are, unticks them all and
   * gives back how many were changed.
   */
  async bulkGrade(sheetId: string, user: string, grade: Grade, from: string): Promise<number> {
    const ids = [...this.selected()];
    const result = await firstValueFrom(
      this.http.post<{ graded: number }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/bulk-grade`,
        { ids, grade, from },
        { headers: headers(user) },
      ),
    );
    this.selected.set(new Set());
    this.list.set(await this.fetch(sheetId, user));
    return result.graded;
  }

  /**
   * Retires the ticked people from a date ("" = the sheet's today), in list order, each as the row's retire does;
   * rejects (and changes nothing) when refused. Shows the people as they now are, unticks them all and gives back
   * how many were retired.
   */
  async bulkRetire(sheetId: string, user: string, from: string): Promise<number> {
    const ids = [...this.selected()];
    const result = await firstValueFrom(
      this.http.post<{ retired: number }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/bulk-retire`,
        { ids, from },
        { headers: headers(user) },
      ),
    );
    this.selected.set(new Set());
    this.list.set(await this.fetch(sheetId, user));
    return result.retired;
  }

  /**
   * Holds the ticked people from a from-date ("" = the sheet's today) to an optional to-date ("" = open-ended), in
   * list order, each as the row's hold does; rejects (and changes nothing) when refused. Shows the people as they
   * now are, unticks them all and gives back how many were held.
   */
  async bulkHold(sheetId: string, user: string, from: string, to: string): Promise<number> {
    const ids = [...this.selected()];
    const result = await firstValueFrom(
      this.http.post<{ held: number }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/bulk-hold`,
        { ids, from, to },
        { headers: headers(user) },
      ),
    );
    this.selected.set(new Set());
    this.list.set(await this.fetch(sheetId, user));
    return result.held;
  }

  /** Reads a sheet's people from the store (without showing them). */
  fetch(sheetId: string, user: string): Promise<Person[]> {
    return firstValueFrom(
      this.http.get<Person[]>(`/api/sheets/${encodeURIComponent(sheetId)}/people`, {
        headers: headers(user),
      }),
    );
  }

  /**
   * Imports lines of name,grade,terms,contact: a person per line, in order, all or none; rejects (and changes
   * nothing) when any line is refused. A line naming a person on the sheet (by name or alias) updates them.
   * Shows the people as they now are and gives back how many were added and how many updated.
   */
  async importPeople(
    sheetId: string,
    user: string,
    text: string,
  ): Promise<{ added: number; updated: number }> {
    const result = await firstValueFrom(
      this.http.post<{ added: number; updated: number }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/import`,
        { text },
        { headers: headers(user) },
      ),
    );
    this.list.set(await this.fetch(sheetId, user));
    return { added: result.added, updated: result.updated ?? 0 };
  }

  /** Adds a person; rejects (and changes nothing) when the store refuses it. */
  async add(sheetId: string, user: string, f: PersonFields): Promise<void> {
    const person = await firstValueFrom(
      this.http.post<Person>(`/api/sheets/${encodeURIComponent(sheetId)}/people`, f, {
        headers: headers(user),
      }),
    );
    this.list.update((l) => [...l, person]);
  }

  /**
   * Saves a person's name and grade (from its from-date) over the version the editor loaded; rejects (and changes
   * nothing) when refused — with a 409 when someone else has saved the person since.
   */
  async edit(sheetId: string, user: string, id: string, f: PersonFields, version: number): Promise<void> {
    const person = await firstValueFrom(
      this.http.put<Person>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${encodeURIComponent(id)}`,
        { ...f, version },
        { headers: headers(user) },
      ),
    );
    this.list.update((l) => l.map((p) => (p.id === person.id ? person : p)));
  }

  /**
   * Gives the person a grade from the sheet's today from their row, as the person form would; rejects (and
   * changes nothing) when refused.
   */
  async inlineGrade(sheetId: string, user: string, id: string, grade: Grade): Promise<void> {
    const person = await firstValueFrom(
      this.http.post<Person>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${encodeURIComponent(id)}/grade`,
        { grade },
        { headers: headers(user) },
      ),
    );
    this.list.update((l) => l.map((p) => (p.id === person.id ? person : p)));
  }

  /**
   * Takes the person's statement, as of a date on or before the sheet's today (blank = now); rejects (and
   * changes nothing) when refused.
   */
  async statement(sheetId: string, user: string, id: string, asof = ''): Promise<Person> {
    return firstValueFrom(
      this.http.post<Person>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${encodeURIComponent(id)}/statement`,
        { asof },
        { headers: headers(user) },
      ),
    );
  }

  /** Cancels the person's last statement (a steward only); rejects (and changes nothing) when refused. */
  async cancelStatement(sheetId: string, user: string, id: string): Promise<Person> {
    return firstValueFrom(
      this.http.post<Person>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${encodeURIComponent(id)}/statement/cancel`,
        null,
        { headers: headers(user) },
      ),
    );
  }

  /** Retires the person from a date (blank = the sheet's today); rejects (and changes nothing) when refused. */
  async retire(sheetId: string, user: string, id: string, from: string): Promise<void> {
    const person = await firstValueFrom(
      this.http.post<Person>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${encodeURIComponent(id)}/retire`,
        { from },
        { headers: headers(user) },
      ),
    );
    this.replace(person);
  }

  /** Unretires the person on the sheet's today; rejects (and changes nothing) when they are not retired. */
  async unretire(sheetId: string, user: string, id: string): Promise<void> {
    const person = await firstValueFrom(
      this.http.post<Person>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${encodeURIComponent(id)}/unretire`,
        null,
        { headers: headers(user) },
      ),
    );
    this.replace(person);
  }

  /**
   * Adds a hold to the person from a from-date ("" = the sheet's today) to an optional to-date ("" = open-ended);
   * rejects (and changes nothing) when refused.
   */
  async hold(sheetId: string, user: string, id: string, from: string, to: string): Promise<void> {
    const person = await firstValueFrom(
      this.http.post<Person>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${encodeURIComponent(id)}/hold`,
        { from, to },
        { headers: headers(user) },
      ),
    );
    this.replace(person);
  }

  /**
   * A steward flags the person with a reason until a date ("" = the sheet's today); rejects (and changes nothing)
   * when refused: a blank reason, a bad date, or a user who is not a steward.
   */
  async flag(sheetId: string, user: string, id: string, reason: string, until: string): Promise<void> {
    const person = await firstValueFrom(
      this.http.post<Person>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${encodeURIComponent(id)}/flag`,
        { reason, until },
        { headers: headers(user) },
      ),
    );
    this.replace(person);
  }

  /** Sets the person's approver (a user name; "" = none); rejects (and changes nothing) when refused. */
  async setApprover(sheetId: string, user: string, id: string, approver: string): Promise<void> {
    const person = await firstValueFrom(
      this.http.post<Person>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${encodeURIComponent(id)}/approver`,
        { user: approver },
        { headers: headers(user) },
      ),
    );
    this.replace(person);
  }

  /** Starts (true) or stops (false) the signed-in user watching the person; rejects (and changes nothing) when refused. */
  async watch(sheetId: string, user: string, id: string, watched: boolean): Promise<void> {
    const person = await firstValueFrom(
      this.http.post<Person>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${encodeURIComponent(id)}/watch`,
        { watched },
        { headers: headers(user) },
      ),
    );
    this.replace(person);
  }

  /** Names another person on the sheet as the person's patron; rejects (and changes nothing) when refused. */
  async addPatron(sheetId: string, user: string, id: string, patronId: string): Promise<void> {
    const person = await firstValueFrom(
      this.http.post<Person>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${encodeURIComponent(id)}/patrons`,
        { patronId },
        { headers: headers(user) },
      ),
    );
    this.replace(person);
  }

  /**
   * Merges the person into another on the sheet (a steward only); rejects (and changes nothing) when refused.
   * Shows the people as they now are, the merged person gone.
   */
  async merge(sheetId: string, user: string, id: string, intoId: string): Promise<void> {
    await firstValueFrom(
      this.http.post<Person>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${encodeURIComponent(id)}/merge`,
        { intoId },
        { headers: headers(user) },
      ),
    );
    this.selected.update((s) => {
      const next = new Set(s);
      next.delete(id);
      return next;
    });
    this.list.set(await this.fetch(sheetId, user));
  }

  /**
   * Undoes the last merge into the person (the steward who made it, on the sheet-today it was made); rejects (and
   * changes nothing) when refused. Shows the people as they now are, the merged person back at the end.
   */
  async undoMerge(sheetId: string, user: string, id: string): Promise<void> {
    await firstValueFrom(
      this.http.post<Person>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${encodeURIComponent(id)}/merge-undo`,
        {},
        { headers: headers(user) },
      ),
    );
    this.list.set(await this.fetch(sheetId, user));
  }

  /**
   * Transfers the person to another sheet by id (a steward only); rejects (and changes nothing) when refused.
   * Shows the people as they now are, the transferred person gone.
   */
  async transfer(sheetId: string, user: string, id: string, toSheetId: string): Promise<void> {
    await firstValueFrom(
      this.http.post<Person>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${encodeURIComponent(id)}/transfer`,
        { toSheetId },
        { headers: headers(user) },
      ),
    );
    this.selected.update((s) => {
      const next = new Set(s);
      next.delete(id);
      return next;
    });
    this.list.set(await this.fetch(sheetId, user));
  }

  /**
   * Undoes the transfer that brought the person to this sheet (a steward only, on the sheet-today they arrived);
   * rejects (and changes nothing) when refused. Shows the people as they now are, the person gone back.
   */
  async undoTransfer(sheetId: string, user: string, id: string): Promise<void> {
    await firstValueFrom(
      this.http.post<Person>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${encodeURIComponent(id)}/transfer-undo`,
        {},
        { headers: headers(user) },
      ),
    );
    this.selected.update((s) => {
      const next = new Set(s);
      next.delete(id);
      return next;
    });
    this.list.set(await this.fetch(sheetId, user));
  }

  /**
   * Moves the person one place up or down the list, swapping them with their neighbour; rejects (and changes
   * nothing) when refused (the top person moving up, the bottom one down). Shows the people in their new order.
   */
  async move(sheetId: string, user: string, id: string, direction: 'up' | 'down'): Promise<void> {
    const people = await firstValueFrom(
      this.http.post<Person[]>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${encodeURIComponent(id)}/move`,
        { direction },
        { headers: headers(user) },
      ),
    );
    this.list.set(people);
  }

  /** Gives the person an alias; rejects (and changes nothing) when refused. */
  async addAlias(sheetId: string, user: string, id: string, alias: string): Promise<void> {
    const person = await firstValueFrom(
      this.http.post<Person>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${encodeURIComponent(id)}/aliases`,
        { alias },
        { headers: headers(user) },
      ),
    );
    this.replace(person);
  }

  /** Shows a person as the store now has them, adding them to the list when not yet on it. */
  show(person: Person): void {
    if (!this.list().some((p) => p.id === person.id)) this.addedHere.update((s) => new Set([...s, String(person.id)]));
    this.list.update((l) => (l.some((p) => p.id === person.id) ? l.map((p) => (p.id === person.id ? person : p)) : [...l, person]));
  }

  /** Shows a person as the store now has them. */
  replace(person: Person): void {
    this.list.update((l) => l.map((p) => (p.id === person.id ? person : p)));
  }

  /** Re-reads one person from the store and shows them as they are now; undefined when gone. */
  async reload(sheetId: string, user: string, id: string): Promise<Person | undefined> {
    const person = (await this.fetch(sheetId, user)).find((p) => p.id === id);
    if (person) this.list.update((l) => l.map((p) => (p.id === id ? person : p)));
    return person;
  }
}

function headers(user: string): HttpHeaders {
  return new HttpHeaders({ 'X-User': user });
}
