import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

export interface Sheet {
  id: string;
  /** The sheet's today (yyyy-mm-dd): every date-dependent decision and default date uses it. */
  today: string;
  /** An archived sheet: everything stays visible and every change is refused. */
  archived: boolean;
}

/** Who is signed in and which sheet is active. Everything else in the app is kept per sheet. */
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly http = inject(HttpClient);

  readonly user = signal<string | null>(null);
  readonly sheet = signal<Sheet | null>(null);
  /** Counts sheet loads, so what is kept per sheet is re-read each time a sheet is (re-)loaded. */
  readonly loads = signal(0);

  signIn(name: string): void {
    this.user.set(name);
    this.sheet.set(null);
    this.loads.update((n) => n + 1);
  }

  /** Load a sheet by id, re-read from the store. A never-used id starts an empty sheet. */
  async loadSheet(id: string): Promise<void> {
    const user = this.user();
    if (!user) throw new Error('Sign in first.');
    const sheet = await firstValueFrom(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(id)}/load`, { user }),
    );
    this.sheet.set(sheet);
    this.loads.update((n) => n + 1);
  }

  /** Change the active sheet's today. Rejects when the store refuses the date. */
  async setToday(today: string): Promise<void> {
    const user = this.user();
    const current = this.sheet();
    if (!user || !current) throw new Error('Load a sheet first.');
    const sheet = await firstValueFrom(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(current.id)}/today`, { user, today }),
    );
    if (this.sheet()?.id === sheet.id) this.sheet.set(sheet);
  }

  /** Archive the active sheet. Rejects when the store refuses (not a steward, already archived). */
  async archive(): Promise<void> {
    const user = this.user();
    const current = this.sheet();
    if (!user || !current) throw new Error('Load a sheet first.');
    const sheet = await firstValueFrom(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(current.id)}/archive`, { user }),
    );
    if (this.sheet()?.id === sheet.id) this.sheet.set(sheet);
  }
}
