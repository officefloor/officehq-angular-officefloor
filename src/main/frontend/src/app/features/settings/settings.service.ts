import { HttpClient } from '@angular/common/http';
import { Injectable, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

export type Role = 'clerk' | 'steward';
export const ROLES: readonly Role[] = ['clerk', 'steward'];

export interface RoleAssignment {
  user: string;
  role: Role;
}

export interface SheetSettings {
  roles: RoleAssignment[];
  /** The clerk limit with two decimals; null when there is no limit. */
  clerkLimit: string | null;
}

/** The active sheet's settings: the role of each user name and the clerk limit. Re-read on each sheet load. */
@Injectable({ providedIn: 'root' })
export class Settings {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private request = 0;

  readonly roles = signal<RoleAssignment[]>([]);
  readonly clerkLimit = signal<string | null>(null);

  constructor() {
    effect(() => {
      this.session.loads();
      untracked(() => void this.reload());
    });
  }

  private async reload(): Promise<void> {
    const token = ++this.request;
    this.apply(null);
    const sheet = this.session.sheet();
    if (!sheet) return;
    try {
      const res = await firstValueFrom(this.http.get<SheetSettings>(this.base(sheet.id)));
      if (token === this.request && this.session.sheet()?.id === sheet.id) this.apply(res);
    } catch {
      // left empty; the next load reads them again
    }
  }

  private apply(s: SheetSettings | null): void {
    this.roles.set(s?.roles ?? []);
    this.clerkLimit.set(s?.clerkLimit ?? null);
  }

  /** Assign a role to a user name. Rejects when the store refuses it. */
  async setRole(name: string, role: string): Promise<void> {
    const { user, sheetId } = this.context();
    const res = await firstValueFrom(this.http.post<SheetSettings>(`${this.base(sheetId)}/roles`, { user, name, role }));
    if (this.session.sheet()?.id === sheetId) this.apply(res);
  }

  /** Save the clerk limit (blank: no limit). Rejects when the store refuses it. */
  async saveClerkLimit(clerkLimit: string): Promise<void> {
    const { user, sheetId } = this.context();
    const res = await firstValueFrom(
      this.http.put<SheetSettings>(this.base(sheetId), { user, clerkLimit: clerkLimit || null }),
    );
    if (this.session.sheet()?.id === sheetId) this.apply(res);
  }

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}/settings`;
  }

  private context(): { user: string; sheetId: string } {
    const user = this.session.user();
    const sheet = this.session.sheet();
    if (!user || !sheet) throw new Error('Load a sheet first.');
    return { user, sheetId: sheet.id };
  }
}
