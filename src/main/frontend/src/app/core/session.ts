import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

export interface Sheet {
  id: string;
  /** The sheet's own today (yyyy-MM-dd). Every date decision and default date uses it. */
  today: string;
}

// Who is signed in and which sheet is active. Signing in is by name only (no password).
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly http = inject(HttpClient);

  readonly user = signal<string | null>(null);
  readonly sheet = signal<Sheet | null>(null);
  /** The active sheet's today: use this, never the real clock, for dates and date defaults. */
  readonly today = computed(() => this.sheet()?.today ?? null);

  signIn(name: string): boolean {
    const trimmed = name.trim();
    if (!trimmed) return false;
    this.user.set(trimmed);
    return true;
  }

  /** Load a sheet by id; a sheet never loaded before starts empty. Rejects with a message. */
  async loadSheet(id: string): Promise<void> {
    const trimmed = id.trim();
    if (!trimmed) throw new Error('Enter a sheet id.');
    try {
      const sheet = await firstValueFrom(
        this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(trimmed)}`, null),
      );
      this.sheet.set(sheet);
    } catch (e) {
      throw new Error(errorMessage(e, 'The sheet could not be loaded.'));
    }
  }

  /** Change the active sheet's today. Rejects with a message and changes nothing when refused. */
  async setToday(date: string): Promise<void> {
    const sheet = this.sheet();
    if (!sheet) throw new Error('Load a sheet first.');
    const trimmed = date.trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(trimmed)) throw new Error('Enter a date as yyyy-mm-dd.');
    try {
      const updated = await firstValueFrom(
        this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/today`, { today: trimmed }),
      );
      if (this.sheet()?.id === updated.id) this.sheet.set(updated);
    } catch (e) {
      throw new Error(errorMessage(e, 'The date could not be changed.'));
    }
  }
}

function errorMessage(e: unknown, fallback: string): string {
  return e instanceof HttpErrorResponse && typeof e.error?.error === 'string' ? e.error.error : fallback;
}
