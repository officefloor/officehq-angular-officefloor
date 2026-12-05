import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

export type Grade = 'A' | 'B' | 'C';
export const GRADES: readonly Grade[] = ['A', 'B', 'C'];

export interface Person {
  id: string;
  name: string;
  grade: Grade;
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
  /** On hold: their OPEN claims count in no live total (SETTLED ones still do). */
  held: boolean;
  /** The ids of the people on the sheet the person has named as their patrons. */
  patrons: string[];
}

export interface PersonFields {
  name: string;
  grade: Grade;
}

/** The people on the active sheet, in the order they were added. */
@Injectable({ providedIn: 'root' })
export class People {
  private readonly http = inject(HttpClient);

  readonly list = signal<Person[]>([]);

  /** Whether retired people are listed: off when the screen opens, left as it is by loading a sheet. */
  readonly showRetired = signal(false);

  /** Reads a sheet's people from the store (without showing them). */
  fetch(sheetId: string, user: string): Promise<Person[]> {
    return firstValueFrom(
      this.http.get<Person[]>(`/api/sheets/${encodeURIComponent(sheetId)}/people`, {
        headers: headers(user),
      }),
    );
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
   * Saves a person's name and grade over the version the editor loaded; rejects (and changes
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

  /** Takes the person's statement; rejects (and changes nothing) when refused. */
  async statement(sheetId: string, user: string, id: string): Promise<Person> {
    return firstValueFrom(
      this.http.post<Person>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${encodeURIComponent(id)}/statement`,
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

  /** Puts the person on hold, or takes them off it when held; rejects (and changes nothing) when refused. */
  async hold(sheetId: string, user: string, id: string): Promise<void> {
    const person = await firstValueFrom(
      this.http.post<Person>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${encodeURIComponent(id)}/hold`,
        null,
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

  /** Shows a person as the store now has them, adding them to the list when not yet on it. */
  show(person: Person): void {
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
