import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Observable, firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

export interface RoleEntry {
  user: string;
  role: string;
}

interface SettingsResponse {
  /** Two decimals; null for no limit. */
  clerkLimit: string | null;
  roles: RoleEntry[];
}

/** The roles a user name may have: clerk is the default for any name. */
export const ROLES = ['clerk', 'steward'] as const;

/** A clerk limit of 0.00 or more with at most two decimals. */
export const LIMIT = /^\d{1,9}(\.\d{1,2})?$/;

/** The active sheet's settings (its clerk limit) and the roles set on it, as the store holds them. */
@Injectable({ providedIn: 'root' })
export class SettingsStore {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  readonly clerkLimit = signal<string | null>(null);
  readonly roles = signal<RoleEntry[]>([]);
  private loads = 0;

  /** Re-reads a sheet's settings from the store. */
  async load(sheetId: string): Promise<void> {
    const load = ++this.loads;
    this.clerkLimit.set(null);
    this.roles.set([]);
    const s = await firstValueFrom(
      this.http.get<SettingsResponse>(`/api/sheets/${encodeURIComponent(sheetId)}/settings`),
    );
    if (load === this.loads) this.apply(s);
  }

  /** Sets a user name's role on the sheet. */
  async setRole(name: string, role: string): Promise<void> {
    const { sheetId, user } = this.context();
    const entry = await this.send(
      this.http.put<RoleEntry>(
        `/api/sheets/${encodeURIComponent(sheetId)}/roles/${encodeURIComponent(name)}`,
        { user, role },
      ),
    );
    if (this.session.sheetId() === sheetId) {
      this.roles.update((list) =>
        [...list.filter((r) => r.user !== entry.user), entry].sort((a, b) => a.user.localeCompare(b.user)),
      );
    }
  }

  /** Saves the sheet's clerk limit (null for none). */
  async save(clerkLimit: string | null): Promise<void> {
    const { sheetId, user } = this.context();
    const s = await this.send(
      this.http.put<SettingsResponse>(`/api/sheets/${encodeURIComponent(sheetId)}/settings`, { user, clerkLimit }),
    );
    if (this.session.sheetId() === sheetId) this.apply(s);
  }

  private apply(s: SettingsResponse): void {
    this.clerkLimit.set(s.clerkLimit);
    this.roles.set(s.roles);
  }

  private context(): { sheetId: string; user: string } {
    const sheetId = this.session.sheetId();
    const user = this.session.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    return { sheetId, user };
  }

  /** Sends a change; a refusal becomes an Error carrying the server's reason. */
  private async send<T>(request: Observable<T>): Promise<T> {
    try {
      return await firstValueFrom(request);
    } catch (e) {
      const reason = e instanceof HttpErrorResponse ? (e.error as { error?: unknown } | null)?.error : null;
      throw new Error(typeof reason === 'string' ? reason : 'The change could not be saved.');
    }
  }
}
