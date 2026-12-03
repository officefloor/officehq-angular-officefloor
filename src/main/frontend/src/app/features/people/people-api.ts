import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

export const GRADES = ['A', 'B', 'C'] as const;

/** A person on a sheet as the server returns it. */
export interface Person {
  id: number;
  name: string;
  grade: string;
}

export interface PersonInput {
  name: string;
  grade: string;
}

/** The people endpoints of a sheet. */
@Injectable({ providedIn: 'root' })
export class PeopleApi {
  private readonly http = inject(HttpClient);

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}/people`;
  }

  list(sheetId: string): Observable<Person[]> {
    return this.http.get<Person[]>(this.base(sheetId));
  }

  add(sheetId: string, person: PersonInput): Observable<Person> {
    return this.http.post<Person>(this.base(sheetId), person);
  }

  update(sheetId: string, id: number, person: PersonInput): Observable<Person> {
    return this.http.put<Person>(`${this.base(sheetId)}/${id}`, person);
  }
}
