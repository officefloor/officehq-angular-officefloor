import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

/** The audit viewer endpoint of a sheet: reads the audit file, records nothing. */
@Injectable({ providedIn: 'root' })
export class AuditApi {
  private readonly http = inject(HttpClient);

  /** The sheet's audit lines, newest first; with a name, only those whose name= or person= is it. */
  lines(sheetId: string, name: string): Observable<string[]> {
    const params = new HttpParams().set('name', name);
    return this.http.get<string[]>(`/api/sheets/${encodeURIComponent(sheetId)}/audit`, { params });
  }

  /** The sheet's activity: one "<user> <EVENT> <count>" line per user and event, sorted by user then event. */
  activity(sheetId: string): Observable<string[]> {
    return this.http.get<string[]>(`/api/sheets/${encodeURIComponent(sheetId)}/activity`);
  }
}
