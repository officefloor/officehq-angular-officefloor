import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

/** The columns of the people list each user may switch off on their screen, in the order they are offered. */
export const PEOPLE_COLUMNS = [
  'claimed',
  'due-total',
  'excess',
  'statement-count',
  'stated-total',
  'statement-date',
  'overdue-count',
  'overdue-total',
  'patrons',
  'backing',
  'hold',
  'retired',
  'terms',
  'contact',
  'aliases',
] as const;
export type PeopleColumn = (typeof PEOPLE_COLUMNS)[number];

/** The people-list columns the signed-in user has switched off on a sheet, as the server returns them. */
export interface UserColumns {
  hidden: string[];
}

/** The signed-in user's column endpoints, kept per sheet and per user. */
@Injectable({ providedIn: 'root' })
export class ColumnsApi {
  private readonly http = inject(HttpClient);

  load(sheetId: string): Observable<UserColumns> {
    return this.http.get<UserColumns>(`/api/user-columns/${encodeURIComponent(sheetId)}`);
  }

  save(sheetId: string, hidden: readonly string[]): Observable<UserColumns> {
    return this.http.put<UserColumns>(`/api/user-columns/${encodeURIComponent(sheetId)}`, { hidden });
  }
}
