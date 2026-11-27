import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

interface SheetResponse {
  id: string;
}

/** Who is signed in and which sheet is active. Everything else in the app is kept per sheet. */
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly http = inject(HttpClient);

  readonly user = signal<string | null>(null);
  readonly sheet = signal<string | null>(null);
  /** Bumped on every completed load, so per-sheet views re-read even when the id is unchanged. */
  readonly loads = signal(0);

  /** Sign in by name; no password. Returns an error message, or null when signed in. */
  signIn(name: string): string | null {
    const n = name.trim();
    if (n === '') return 'Enter your name.';
    this.user.set(n);
    return null;
  }

  /** Load a sheet by id (a never-used id starts empty). Returns an error message, or null. */
  async loadSheet(id: string): Promise<string | null> {
    const sheetId = id.trim();
    const user = this.user();
    if (user === null) return 'Sign in first.';
    if (sheetId === '') return 'Enter a sheet id.';
    try {
      const res = await firstValueFrom(
        this.http.post<SheetResponse>(`/api/sheets/${encodeURIComponent(sheetId)}/load`, { by: user }),
      );
      this.sheet.set(res.id);
      this.loads.update((n) => n + 1);
      return null;
    } catch (e) {
      return e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error !== ''
        ? e.error
        : 'The sheet could not be loaded.';
    }
  }
}
