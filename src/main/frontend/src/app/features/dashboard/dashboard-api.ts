import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

/** A steward's dashboard counts; each null when the signed-in user is not a steward (as of the as-of date). */
export interface DashboardCounts {
  pending: number | null;
  review: number | null;
  overdue: number | null;
}

/** The dashboard endpoint of a sheet. */
@Injectable({ providedIn: 'root' })
export class DashboardApi {
  private readonly http = inject(HttpClient);

  /** The counts for the signed-in user. */
  load(sheetId: string): Observable<DashboardCounts> {
    return this.http.get<DashboardCounts>(`/api/sheets/${encodeURIComponent(sheetId)}/dashboard`);
  }
}
