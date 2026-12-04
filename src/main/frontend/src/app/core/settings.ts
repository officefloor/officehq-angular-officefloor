import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

/** A role a sheet assigns to a user name; any name with none is a clerk. */
export interface RoleAssignment {
  user: string;
  role: string;
}

export interface SheetSettings {
  /** The clerk limit with two decimals; "" for no limit. */
  clerkLimit: string;
  roles: RoleAssignment[];
}

/** The roles a user name can have. */
export const ROLES = ['clerk', 'steward'] as const;

/** An amount of 0.00 or more with up to two decimals, or blank. */
export const LIMIT_PATTERN = /^(\d{1,12}(\.\d{1,2})?)?$/;

const EMPTY: SheetSettings = { clerkLimit: '', roles: [] };

/** The sheet's settings: its clerk limit and the role it assigns to each user name. */
@Injectable({ providedIn: 'root' })
export class Settings {
  private readonly http = inject(HttpClient);

  readonly current = signal<SheetSettings>(EMPTY);

  reset(): void {
    this.current.set(EMPTY);
  }

  /** Reads a sheet's settings from the store (without showing them). */
  fetch(sheetId: string, user: string): Promise<SheetSettings> {
    return firstValueFrom(
      this.http.get<SheetSettings>(`/api/sheets/${encodeURIComponent(sheetId)}/settings`, {
        headers: headers(user),
      }),
    );
  }

  /** Sets the clerk limit ("" no limit); rejects (and changes nothing) when refused. */
  async setClerkLimit(sheetId: string, user: string, value: string): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/clerk-limit`,
          { value },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** Assigns a role to a user name; rejects (and changes nothing) when refused. */
  async setRole(sheetId: string, user: string, name: string, role: string): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.post<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/roles`,
          { user: name, role },
          { headers: headers(user) },
        ),
      ),
    );
  }
}

function headers(user: string): HttpHeaders {
  return new HttpHeaders({ 'X-User': user });
}
