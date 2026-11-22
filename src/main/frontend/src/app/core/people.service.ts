import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Claim } from './claims.service';

export type Grade = 'A' | 'B' | 'C';
export const GRADES: readonly Grade[] = ['A', 'B', 'C'];

export interface Person {
  id: string;
  name: string;
  grade: Grade;
  /** Raised by one on every change; an edit sends the version it loaded. */
  version: number;
  /** How many statements were taken for the person. */
  statementCount: number;
  /** The last statement's due-total (two decimals, or 'n/a'); '' when none was taken. */
  statedTotal: string;
  /** The date (yyyy-mm-dd) of the last statement: the sheet's today then; '' when none was taken. */
  statementDate: string;
}

/** A statement just taken: the person and their claims (newest first) as they now stand. */
export interface StatementResult {
  person: Person;
  claims: Claim[];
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

  /** Take the person's statement: records their due-total and binds their counting claims to their figures now. */
  statement(sheetId: string, personId: string, user: string): Promise<StatementResult> {
    return firstValueFrom(
      this.http.post<StatementResult>(`${this.url(sheetId)}/${encodeURIComponent(personId)}/statements`, { user }),
    );
  }

  update(sheetId: string, personId: string, user: string, f: PersonFields, version: number): Promise<Person> {
    return firstValueFrom(
      this.http.put<Person>(`${this.url(sheetId)}/${encodeURIComponent(personId)}`, { user, ...f, version }),
    );
  }
}
