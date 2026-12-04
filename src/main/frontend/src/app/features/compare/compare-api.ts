import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

/** A sheet's summary due-total per grade; exists is false (no totals) for a sheet never loaded. */
export interface GradeDueTotals {
  exists: boolean;
  gradeDueTotals: Record<string, string>;
}

/** Reads another sheet's figures to compare this sheet with. */
@Injectable({ providedIn: 'root' })
export class CompareApi {
  private readonly http = inject(HttpClient);

  gradeDueTotals(sheetId: string): Observable<GradeDueTotals> {
    return this.http.get<GradeDueTotals>(`/api/sheets/${encodeURIComponent(sheetId)}/grade-due-totals`);
  }
}
