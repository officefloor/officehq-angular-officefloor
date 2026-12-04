import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

/** The duplicate-claims endpoint of a sheet. */
@Injectable({ providedIn: 'root' })
export class DuplicatesApi {
  private readonly http = inject(HttpClient);

  /** One line `<name> <date> <amount> x<count>` per person, date and amount with two or more live claims. */
  load(sheetId: string): Observable<string[]> {
    return this.http.get<string[]>(`/api/sheets/${encodeURIComponent(sheetId)}/duplicates`);
  }
}
