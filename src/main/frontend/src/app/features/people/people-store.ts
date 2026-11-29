import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Observable, firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

export type Grade = 'A' | 'B' | 'C';
export const GRADES: readonly Grade[] = ['A', 'B', 'C'];

export interface Person {
  id: number;
  name: string;
  grade: Grade;
}

export interface PersonValues {
  name: string;
  grade: string;
}

/** The people on the active sheet, in the order they were added, as the store holds them. */
@Injectable({ providedIn: 'root' })
export class PeopleStore {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  readonly people = signal<Person[]>([]);
  /** Counts loads, so a slow answer for a sheet loaded before never overwrites a newer one. */
  private loads = 0;

  /** Re-reads the people of a sheet from the store. */
  async load(sheetId: string): Promise<void> {
    const load = ++this.loads;
    this.people.set([]);
    const people = await firstValueFrom(
      this.http.get<Person[]>(`/api/sheets/${encodeURIComponent(sheetId)}/people`),
    );
    if (load === this.loads) this.people.set(people);
  }

  async add(values: PersonValues): Promise<void> {
    const { sheetId, user } = this.context();
    const person = await this.send(
      this.http.post<Person>(`/api/sheets/${encodeURIComponent(sheetId)}/people`, { user, ...values }),
    );
    if (this.session.sheetId() === sheetId) this.people.update((list) => [...list, person]);
  }

  async edit(id: number, values: PersonValues): Promise<void> {
    const { sheetId, user } = this.context();
    const person = await this.send(
      this.http.put<Person>(`/api/sheets/${encodeURIComponent(sheetId)}/people/${id}`, { user, ...values }),
    );
    if (this.session.sheetId() === sheetId) {
      this.people.update((list) => list.map((p) => (p.id === person.id ? person : p)));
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
