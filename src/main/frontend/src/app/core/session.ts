import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

/** Who is signed in and which sheet is active. Everything else in the app is kept per sheet. */
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly http = inject(HttpClient);

  readonly user = signal<string | null>(null);
  readonly sheetId = signal<string | null>(null);
  /** The active sheet's today (yyyy-mm-dd): the only date the app uses, never the real clock. */
  readonly today = signal<string | null>(null);
  /** Whether the active sheet is archived: everything stays visible and every change is refused. */
  readonly archived = signal(false);
  /** Bumped on every sheet load, so per-sheet data is re-read even when the same id is loaded. */
  readonly loads = signal(0);

  async signIn(name: string): Promise<void> {
    const res = await firstValueFrom(this.http.post<{ name: string }>('/api/signin', { name }));
    this.user.set(res.name);
  }

  async loadSheet(id: string): Promise<void> {
    const res = await firstValueFrom(
      this.http.put<SheetResponse>(`/api/sheets/${encodeURIComponent(id)}`, null, {
        params: { user: this.user() ?? '' },
      }),
    );
    this.sheetId.set(res.id);
    this.today.set(res.today);
    this.archived.set(res.archived);
    this.loads.update((n) => n + 1);
  }

  async setToday(date: string): Promise<void> {
    const id = this.sheetId();
    if (!id) throw new Error('No sheet loaded.');
    const res = await firstValueFrom(
      this.http.put<SheetResponse>(`/api/sheets/${encodeURIComponent(id)}/today`, {
        date,
        user: this.user() ?? '',
      }),
    );
    if (this.sheetId() === res.id) {
      this.today.set(res.today);
      this.archived.set(res.archived);
    }
  }

  /** Archive the active sheet (a steward only). */
  async archive(): Promise<void> {
    const id = this.sheetId();
    if (!id) throw new Error('No sheet loaded.');
    const res = await firstValueFrom(
      this.http.put<SheetResponse>(`/api/sheets/${encodeURIComponent(id)}/archive`, {
        user: this.user() ?? '',
      }),
    );
    if (this.sheetId() === res.id) this.archived.set(res.archived);
  }
}

interface SheetResponse {
  id: string;
  today: string;
  archived: boolean;
}

/** The message to show for a failed request. */
export function errorMessage(e: unknown, fallback: string): string {
  if (e instanceof HttpErrorResponse) {
    const body = e.error as { error?: unknown } | null;
    if (body && typeof body.error === 'string') return body.error;
  }
  return fallback;
}
