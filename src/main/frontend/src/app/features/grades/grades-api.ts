import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

/** A grade of a sheet: a retired grade can no longer be chosen for a person (those on it keep it). */
export interface Grade {
  grade: string;
  retired: boolean;
}

/** The grades endpoints of a sheet. */
@Injectable({ providedIn: 'root' })
export class GradesApi {
  private readonly http = inject(HttpClient);

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}/grades`;
  }

  /** Every grade of the sheet, in order, and whether it is retired. */
  list(sheetId: string): Observable<Grade[]> {
    return this.http.get<Grade[]>(this.base(sheetId));
  }

  /** Retire a grade; refused when it is already retired. */
  retire(sheetId: string, grade: string): Observable<Grade> {
    return this.http.post<Grade>(`${this.base(sheetId)}/retire`, { grade });
  }

  /** Add a grade (one to three capital letters, not yet a grade); refused otherwise. */
  add(sheetId: string, grade: string): Observable<Grade> {
    return this.http.post<Grade>(this.base(sheetId), { grade });
  }

  /** A steward merges a grade into another: answers how many people were given the other grade. */
  merge(sheetId: string, from: string, into: string): Observable<{ merged: number }> {
    return this.http.post<{ merged: number }>(`${this.base(sheetId)}/merge`, { from, into });
  }
}
