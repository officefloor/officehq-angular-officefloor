import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

/** A user name's role on a sheet: clerk (the default for any name) or steward. */
export interface Role {
  user: string;
  role: string;
}

/** A sheet's settings: assigned roles and the clerk limit (two decimals; null: no limit). */
export interface Settings {
  roles: Role[];
  clerkLimit: string | null;
}

/** The roles and settings endpoints of a sheet. */
@Injectable({ providedIn: 'root' })
export class SettingsApi {
  private readonly http = inject(HttpClient);

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}`;
  }

  load(sheetId: string): Observable<Settings> {
    return this.http.get<Settings>(`${this.base(sheetId)}/settings`);
  }

  save(sheetId: string, clerkLimit: string): Observable<Settings> {
    return this.http.put<Settings>(`${this.base(sheetId)}/settings`, { clerkLimit });
  }

  setRole(sheetId: string, role: Role): Observable<Settings> {
    return this.http.put<Settings>(`${this.base(sheetId)}/roles`, role);
  }
}
