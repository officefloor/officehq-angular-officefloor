import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Observable } from 'rxjs';

export const GRADES = ['A', 'B', 'C'] as const;

/** A person on a sheet as the server returns it. */
export interface Person {
  id: number;
  name: string;
  grade: string;
  /** Goes up by one each time the person is saved. */
  version: number;
}

export interface PersonInput {
  name: string;
  grade: string;
  /** On an edit: the version the editor loaded; the save is refused if it is no longer current. */
  version?: number;
}

/** The person as stored now, when a save was refused because someone else saved them first. */
export function conflictCurrent(e: unknown): Person | null {
  if (e instanceof HttpErrorResponse && e.status === 409) {
    const body = e.error as { current?: Person } | null;
    if (body && body.current && typeof body.current.id === 'number') return body.current;
  }
  return null;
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
