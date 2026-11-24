import { HttpClient } from '@angular/common/http';
import { Injectable, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

/** A user name's role on the sheet. A name with no role set is a clerk. */
export interface Role {
  user: string;
  role: string;
}

export interface SheetSettings {
  /** The clerk limit with two decimals; null when there is no limit. */
  clerkLimit: string | null;
  roles: Role[];
}

/** The active sheet's settings (the clerk limit) and roles; re-read on every sheet load. */
@Injectable({ providedIn: 'root' })
export class Settings {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private seq = 0;

  readonly clerkLimit = signal<string | null>(null);
  readonly roles = signal<Role[]>([]);
  /** True while the settings are being read or saved. */
  readonly pending = signal(false);

  constructor() {
    effect(() => {
      const id = this.session.sheetId();
      this.session.loads();
      void this.reload(id);
    });
  }

  private url(sheet: string, path: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}/${path}`;
  }

  private apply(s: SheetSettings): void {
    this.clerkLimit.set(s.clerkLimit);
    this.roles.set(s.roles);
  }

  private async reload(sheet: string | null): Promise<void> {
    const seq = ++this.seq;
    this.clerkLimit.set(null);
    this.roles.set([]);
    if (!sheet) return;
    this.pending.set(true);
    try {
      const s = await firstValueFrom(this.http.get<SheetSettings>(this.url(sheet, 'settings')));
      if (seq === this.seq) this.apply(s);
    } catch {
      /* stays empty; the next load tries again */
    } finally {
      if (seq === this.seq) this.pending.set(false);
    }
  }

  async setSetting(key: string, value: string): Promise<void> {
    await this.save('settings', { key, value, user: this.session.user() ?? '' });
  }

  async setRole(name: string, role: string): Promise<void> {
    await this.save('roles', { name, role, user: this.session.user() ?? '' });
  }

  private async save(path: string, body: object): Promise<void> {
    const sheet = this.session.sheetId();
    if (!sheet) throw new Error('No sheet loaded.');
    const seq = ++this.seq;
    this.pending.set(true);
    try {
      const s = await firstValueFrom(this.http.put<SheetSettings>(this.url(sheet, path), body));
      if (seq === this.seq && this.session.sheetId() === sheet) this.apply(s);
    } finally {
      if (seq === this.seq) this.pending.set(false);
    }
  }
}
