import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

/** A sheet as the server returns it: its id, its today (yyyy-mm-dd), whether it is archived and its last settle batch (null: none). */
export interface SheetInfo {
  id: string;
  today: string;
  archived: boolean;
  lastBatch?: number | null;
  /** The parent sheet id; null: none. */
  parent?: string | null;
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

  archive(id: string): Observable<SheetInfo> {
    return this.http.post<SheetInfo>(`/api/sheets/${encodeURIComponent(id)}/archive`, {});
  }

  /** Clone the sheet to another, never used, id: answers with the clone. */
  clone(id: string, to: string): Observable<SheetInfo> {
    return this.http.post<SheetInfo>(`/api/sheets/${encodeURIComponent(id)}/clone`, { to });
  }
}
