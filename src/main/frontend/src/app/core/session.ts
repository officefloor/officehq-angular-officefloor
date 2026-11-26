import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

/** A sheet as the server returns it. Later features add their collections here. */
export interface Sheet {
  id: string;
  /** The sheet's today (yyyy-mm-dd): every date decision and default date uses it. */
  today: string;
}

/** Who is signed in and which sheet is active. Everything else in the app is kept per sheet. */
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly http = inject(HttpClient);

  readonly user = signal<string | null>(null);
  readonly sheet = signal<Sheet | null>(null);

  /** Sign in by name; there is no password. Returns an error message, or null when signed in. */
  signIn(name: string): string | null {
    const n = name.trim();
    if (!n) return 'Type a name to sign in.';
    this.user.set(n);
    return null;
  }

  /** Load a sheet by id; one never loaded before starts empty. Returns an error, or null. */
  async loadSheet(id: string): Promise<string | null> {
    const s = id.trim();
    if (!s) return 'Type a sheet id to load.';
    try {
      const sheet = await firstValueFrom(
        this.http.get<Sheet>(`/api/sheets/${encodeURIComponent(s)}`, {
          headers: { 'X-User': this.user() ?? '' },
        }),
      );
      this.sheet.set(sheet);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The sheet could not be loaded.';
    }
  }

  /** Change the active sheet's today. Returns an error, or null once the sheet shows it. */
  async setToday(date: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const d = date.trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(d)) return 'Type a date (yyyy-mm-dd).';
    try {
      const updated = await firstValueFrom(
        this.http.put<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/today`,
          { date: d },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'Today could not be changed.';
    }
  }
}
