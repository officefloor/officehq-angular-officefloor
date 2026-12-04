import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

/** The snapshot-comparison endpoint of a sheet. */
@Injectable({ providedIn: 'root' })
export class SnapshotsApi {
  private readonly http = inject(HttpClient);

  /** One line `<name> <then> <now>` per person, in list order, trimmed. */
  compare(sheetId: string, from: string, to: string): Observable<string[]> {
    const params = new HttpParams().set('from', from).set('to', to);
    return this.http.get<string[]>(`/api/sheets/${encodeURIComponent(sheetId)}/snapshot-compare`, { params });
  }
}
