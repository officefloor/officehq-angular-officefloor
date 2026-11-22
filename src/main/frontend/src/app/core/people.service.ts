import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

export type Grade = 'A' | 'B' | 'C';
export const GRADES: readonly Grade[] = ['A', 'B', 'C'];

export interface Person {
  id: string;
  name: string;
  grade: Grade;
  /** Raised by one on every change; an edit sends the version it loaded. */
  version: number;
}

export interface PersonFields {
  name: string;
  grade: Grade;
}

/** The people on a sheet, read from and written to the store. */
@Injectable({ providedIn: 'root' })
export class PeopleService {
  private readonly http = inject(HttpClient);

  private url(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}/people`;
  }

  list(sheetId: string): Promise<Person[]> {
    return firstValueFrom(this.http.get<Person[]>(this.url(sheetId)));
  }

  add(sheetId: string, user: string, f: PersonFields): Promise<Person> {
    return firstValueFrom(this.http.post<Person>(this.url(sheetId), { user, ...f }));
  }

  update(sheetId: string, personId: string, user: string, f: PersonFields, version: number): Promise<Person> {
    return firstValueFrom(
      this.http.put<Person>(`${this.url(sheetId)}/${encodeURIComponent(personId)}`, { user, ...f, version }),
    );
  }
}
