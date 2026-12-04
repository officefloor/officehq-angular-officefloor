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
