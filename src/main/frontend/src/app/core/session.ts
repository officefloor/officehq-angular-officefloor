import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

interface SheetResponse {
  id: string;
  /** The sheet's today (yyyy-mm-dd): every date decision and default date uses it, never the clock. */
  today: string;
}

/** Who is signed in and which sheet is active. Everything else in the app is kept per sheet. */
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly http = inject(HttpClient);

  readonly user = signal<string | null>(null);
  readonly sheetId = signal<string | null>(null);
  /** The active sheet's today (yyyy-mm-dd). Use this — never the real clock — for dates. */
  readonly today = signal<string | null>(null);

  signIn(name: string): boolean {
    const n = name.trim();
    if (!n) return false;
    this.user.set(n);
    return true;
  }

  /** Loads a sheet by id; a sheet never loaded before starts empty. */
  async loadSheet(id: string): Promise<void> {
    const sheetId = id.trim();
    if (!sheetId) throw new Error('Enter a sheet id.');
    const user = this.user();
    if (!user) throw new Error('Sign in first.');
    const sheet = await firstValueFrom(
      this.http.put<SheetResponse>(`/api/sheets/${encodeURIComponent(sheetId)}`, { user }),
    );
    this.sheetId.set(sheet.id);
    this.today.set(sheet.today);
  }

  /** Changes the active sheet's today. */
  async setToday(date: string): Promise<void> {
    const today = date.trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(today)) throw new Error('Enter a date as yyyy-mm-dd.');
    const sheetId = this.sheetId();
    const user = this.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    const sheet = await firstValueFrom(
      this.http.put<SheetResponse>(`/api/sheets/${encodeURIComponent(sheetId)}/today`, { user, today }),
    );
    if (this.sheetId() === sheet.id) this.today.set(sheet.today);
  }
}
