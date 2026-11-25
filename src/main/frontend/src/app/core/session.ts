import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

/** Who is signed in and which sheet is active. Everything else in the app is kept per sheet. */
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly http = inject(HttpClient);

  readonly user = signal<string | null>(null);
  readonly sheetId = signal<string | null>(null);
  /** The active sheet's today as the store holds it (yyyy-mm-dd). */
  readonly sheetToday = signal<string | null>(null);
  /** The as-of date this user's screen shows the sheet as of (yyyy-mm-dd); null for the sheet as it is. */
  readonly asOf = signal<string | null>(null);
  /** The preview date this user's screen works every figure out as of (yyyy-mm-dd), over the sheet's
   *  current records; null for none. Changes still go by the sheet's real today. */
  readonly preview = signal<string | null>(null);
  /** The date every figure goes by (yyyy-mm-dd): the as-of date while one is set, else the preview
   *  date while one is set, else the sheet's today — never the real clock. */
  readonly today = computed(() => this.asOf() ?? this.preview() ?? this.sheetToday());
  /** The sheet's today as changes go by it (the as-of date while one is set): never the preview date. */
  readonly realToday = computed(() => this.asOf() ?? this.sheetToday());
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
    this.sheetToday.set(res.today);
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
      this.sheetToday.set(res.today);
      this.archived.set(res.archived);
    }
  }

  /** Show the active sheet as of a date (null: as it is now); every panel re-reads it. */
  async setAsOf(date: string | null): Promise<void> {
    const id = this.sheetId();
    const was = this.asOf();
    this.asOf.set(date);
    if (!id) return;
    try {
      await this.loadSheet(id);
    } catch (e) {
      this.asOf.set(was);
      throw e;
    }
  }

  /** Preview every figure as if the sheet's today were a date (null: clear it); every panel re-reads. */
  async setPreview(date: string | null): Promise<void> {
    const id = this.sheetId();
    const was = this.preview();
    this.preview.set(date);
    if (!id) return;
    try {
      await this.loadSheet(id);
    } catch (e) {
      this.preview.set(was);
      throw e;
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

  /** Clone the active sheet to a sheet id never used (a steward only); returns the clone's id. */
  async cloneSheet(to: string): Promise<string> {
    const id = this.sheetId();
    if (!id) throw new Error('No sheet loaded.');
    const res = await firstValueFrom(
      this.http.post<{ from: string; to: string }>(`/api/sheets/${encodeURIComponent(id)}/clone`, {
        user: this.user() ?? '',
        to,
      }),
    );
    return res.to;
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
