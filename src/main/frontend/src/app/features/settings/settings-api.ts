import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

/** A user name's role on a sheet: clerk (the default for any name) or steward. */
export interface Role {
  user: string;
  role: string;
}

/** A sheet's settings: assigned roles, the clerk limit (two decimals; null: no limit) and the floor (two decimals). */
export interface Settings {
  roles: Role[];
  clerkLimit: string | null;
  floor: string;
  /** Whole days after a claim's date that it is due by. */
  terms: string;
  /** The late percent (two decimals) charged per full 30 days a claim is overdue. */
  latePct: string;
  /** The policy date (yyyy-mm-dd) the rounding turns on; null: the sheet's today. */
  policyDate: string | null;
  /** The date (yyyy-mm-dd) from which claims opened are numbered within their period; null: off. */
  periodNumberingFrom: string | null;
  /** Grade A's own terms (whole days); null: it uses the sheet's terms. */
  termsA: string | null;
  /** Grade B's own terms (whole days); null: it uses the sheet's terms. */
  termsB: string | null;
  /** Grade C's own terms (whole days); null: it uses the sheet's terms. */
  termsC: string | null;
  /** The cap (two decimals) on a person's due-total; null: none. */
  cap: string | null;
}

/** The settings to change: a null one is left as it is; a blank clerk limit means no limit. */
export interface SettingsChange {
  clerkLimit: string | null;
  floor: string | null;
  terms: string | null;
  latePct: string | null;
  /** A blank policy date means the sheet's today. */
  policyDate: string | null;
  /** A blank period numbering from-date turns period numbering off. */
  periodNumberingFrom: string | null;
  termsA: string | null;
  termsB: string | null;
  termsC: string | null;
  /** A blank cap means none. */
  cap: string | null;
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

  save(sheetId: string, change: SettingsChange): Observable<Settings> {
    return this.http.put<Settings>(`${this.base(sheetId)}/settings`, change);
  }

  setRole(sheetId: string, role: Role): Observable<Settings> {
    return this.http.put<Settings>(`${this.base(sheetId)}/roles`, role);
  }
}
