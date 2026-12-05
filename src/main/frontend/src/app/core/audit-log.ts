import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

/** Reads a sheet's audit lines as the audit file holds them, newest first. */
@Injectable({ providedIn: 'root' })
export class AuditLog {
  private readonly http = inject(HttpClient);

  /** The sheet's audit lines, newest first; with a name, only the lines about that person. */
  fetch(sheetId: string, user: string, name: string): Promise<string[]> {
    let params = new HttpParams();
    if (name.trim()) params = params.set('name', name.trim());
    return firstValueFrom(
      this.http.get<string[]>(`/api/sheets/${encodeURIComponent(sheetId)}/audit`, {
        headers: new HttpHeaders({ 'X-User': user }),
        params,
      }),
    );
  }

  /** A claim's timeline: the audit lines about it, newest first. */
  claimTimeline(sheetId: string, user: string, claimId: string): Promise<string[]> {
    return firstValueFrom(
      this.http.get<string[]>(
        `/api/sheets/${encodeURIComponent(sheetId)}/claims/${encodeURIComponent(claimId)}/timeline`,
        { headers: new HttpHeaders({ 'X-User': user }) },
      ),
    );
  }

  /** The sheet's activity: "<user> <EVENT> <count>" lines, sorted by user then event. */
  activity(sheetId: string, user: string): Promise<string[]> {
    return firstValueFrom(
      this.http.get<string[]>(`/api/sheets/${encodeURIComponent(sheetId)}/activity`, {
        headers: new HttpHeaders({ 'X-User': user }),
      }),
    );
  }
}
