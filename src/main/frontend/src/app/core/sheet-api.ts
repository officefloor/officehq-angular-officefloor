import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

/** A sheet as the server returns it: its id and its today (yyyy-mm-dd). */
export interface SheetInfo {
  id: string;
  today: string;
}

/** The sheet endpoints. */
@Injectable({ providedIn: 'root' })
export class SheetApi {
  private readonly http = inject(HttpClient);

  load(id: string): Observable<SheetInfo> {
    return this.http.get<SheetInfo>(`/api/sheets/${encodeURIComponent(id)}`);
  }

  setToday(id: string, today: string): Observable<SheetInfo> {
    return this.http.put<SheetInfo>(`/api/sheets/${encodeURIComponent(id)}/today`, { today });
  }
}
