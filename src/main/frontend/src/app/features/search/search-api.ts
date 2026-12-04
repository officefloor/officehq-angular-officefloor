import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

/** A person found by a tree search: their sheet, name and due-total as that sheet shows it now. */
export interface SearchHit {
  sheet: string;
  name: string;
  dueTotal: string;
  /** The grade in force on that sheet's today. */
  grade: string;
}

/** The tree search endpoint of a sheet. */
@Injectable({ providedIn: 'root' })
export class SearchApi {
  private readonly http = inject(HttpClient);

  search(sheetId: string, text: string): Observable<SearchHit[]> {
    return this.http.get<SearchHit[]>(`/api/sheets/${encodeURIComponent(sheetId)}/search`, {
      params: new HttpParams().set('q', text),
    });
  }

  /** Every person of the tree: this sheet's first in list order, then the other sheets' by sheet id. */
  treePeople(sheetId: string): Observable<SearchHit[]> {
    return this.search(sheetId, '');
  }
}
