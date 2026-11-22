import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Claim } from './claims.service';

export type Grade = 'A' | 'B' | 'C';
export const GRADES: readonly Grade[] = ['A', 'B', 'C'];

/** A grade a person holds from a date (yyyy-mm-dd); `from` null: from the beginning of time. */
export interface GradeFrom {
  grade: Grade;
  from: string | null;
}

export interface Person {
  id: string;
  name: string;
  /** The grade in force on the sheet's today when the person was read. */
  grade: Grade;
  /** Every grade recorded for the person, each from its date; the first has none. */
  grades: GradeFrom[];
  /** Raised by one on every change; an edit sends the version it loaded. */
  version: number;
  /** How many statements were taken for the person. */
  statementCount: number;
  /** The last statement's due-total (two decimals, or 'n/a'); '' when none was taken. */
  statedTotal: string;
  /** The date (yyyy-mm-dd) of the last statement: the sheet's today then; '' when none was taken. */
  statementDate: string;
  /** Whether the person is retired: set as soon as a retirement date is, whatever the date. */
  retired: boolean;
  /** The date (yyyy-mm-dd) the person is retired from; '' when not retired. */
  retiredFrom: string;
  /** Whether the person is on hold: their OPEN claims then count in no live total. */
  held: boolean;
  /** The ids of the people on the sheet named as the person's patrons. */
  patronIds: string[];
}

/** A statement just taken: the person and their claims (newest first) as they now stand. */
export interface StatementResult {
  person: Person;
  claims: Claim[];
}

/** A quick-added claim with its person; `personAdded` when the quick-add added the person. */
export interface QuickAddResult {
  person: Person;
  personAdded: boolean;
  claim: Claim;
}

export interface PersonFields {
  name: string;
  grade: Grade;
  /** The date (yyyy-mm-dd) the grade is in force from; blank: the sheet's today. */
  gradeFrom: string;
}

/**
 * The person's grade in force on `date` (yyyy-mm-dd): the one recorded with the latest from-date on
 * or before it, the first grade applying from the beginning of time.
 */
export function gradeOn(p: Person, date: string): Grade {
  let best: GradeFrom | null = null;
  for (const g of p.grades ?? []) {
    if (g.from !== null && g.from > date) continue;
    if (best === null || (best.from ?? '') < (g.from ?? '')) best = g;
  }
  return best?.grade ?? p.grade;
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

  /** Quick-add a DRAFT claim dated the sheet's today for the named person, adding the person (grade A) when the name is not on the sheet. */
  quickAdd(sheetId: string, user: string, name: string, amount: string): Promise<QuickAddResult> {
    return firstValueFrom(
      this.http.post<QuickAddResult>(`/api/sheets/${encodeURIComponent(sheetId)}/quick-claims`, { user, name, amount }),
    );
  }

  /** Take the person's statement: records their due-total and binds their counting claims to their figures now. */
  statement(sheetId: string, personId: string, user: string): Promise<StatementResult> {
    return firstValueFrom(
      this.http.post<StatementResult>(`${this.url(sheetId)}/${encodeURIComponent(personId)}/statements`, { user }),
    );
  }

  /** Retire the person from a date (yyyy-mm-dd); blank takes the sheet's today. */
  retire(sheetId: string, personId: string, user: string, from: string): Promise<Person> {
    return firstValueFrom(
      this.http.post<Person>(`${this.url(sheetId)}/${encodeURIComponent(personId)}/retire`, { user, from }),
    );
  }

  /** Put the person on hold (true) or take them off it (false). */
  hold(sheetId: string, personId: string, user: string, held: boolean): Promise<Person> {
    return firstValueFrom(
      this.http.put<Person>(`${this.url(sheetId)}/${encodeURIComponent(personId)}/hold`, { user, held }),
    );
  }

  /** Name another person on the sheet (by id) as the person's patron. */
  addPatron(sheetId: string, personId: string, user: string, patronId: string): Promise<Person> {
    return firstValueFrom(
      this.http.post<Person>(`${this.url(sheetId)}/${encodeURIComponent(personId)}/patrons`, { user, patronId }),
    );
  }

  update(sheetId: string, personId: string, user: string, f: PersonFields, version: number): Promise<Person> {
    return firstValueFrom(
      this.http.put<Person>(`${this.url(sheetId)}/${encodeURIComponent(personId)}`, { user, ...f, version }),
    );
  }
}
