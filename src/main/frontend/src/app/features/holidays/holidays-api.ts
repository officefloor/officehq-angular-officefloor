import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

/** A holiday of a sheet: its date (yyyy-mm-dd). Adding one re-fixes the due-by of every claim not SETTLED or VOID due on or after it. */
export interface Holiday {
  date: string;
}

/** The holidays endpoints of a sheet. */
@Injectable({ providedIn: 'root' })
export class HolidaysApi {
  private readonly http = inject(HttpClient);

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}/holidays`;
  }

  /** The sheet's holidays, by date. */
  list(sheetId: string): Observable<Holiday[]> {
    return this.http.get<Holiday[]>(this.base(sheetId));
  }

  /** Add a holiday; refused when the date is already on the list. */
  add(sheetId: string, date: string): Observable<Holiday> {
    return this.http.post<Holiday>(this.base(sheetId), { date });
  }
}
