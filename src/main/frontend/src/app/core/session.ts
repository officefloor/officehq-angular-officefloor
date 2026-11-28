import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

interface SheetResponse {
  id: string;
  /** The sheet's today, yyyy-mm-dd. */
  today: string;
}

/** Who is signed in and which sheet is active. Everything else in the app is kept per sheet. */
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly http = inject(HttpClient);

  readonly user = signal<string | null>(null);
  readonly sheet = signal<string | null>(null);
  /** The active sheet's today (yyyy-mm-dd). Every date decision and default date uses this, never the real clock. */
  readonly today = signal<string | null>(null);
  /** Whether retired people are listed. Off when the screen is first opened; loading a sheet leaves it as it is. */
  readonly showRetired = signal(false);
  /** The active sheet's floor (two decimals): a claim's live due is at least this. Kept by the settings. */
  readonly floor = signal('1.00');
  /** The active sheet's cap (two decimals), or null when blank (no cap): a person's due-total is at most this. Kept by the settings. */
  readonly cap = signal<string | null>(null);
  /** The active sheet's terms in days: a claim's due-by is its date plus these. Kept by the settings. */
  readonly terms = signal(14);
  /** The active sheet's late percent (two decimals): an overdue claim gains it for every full 30 days overdue. Kept by the settings. */
  readonly latePct = signal('0.00');
  /** The active sheet's policy date as set (yyyy-mm-dd), or null when blank. Kept by the settings. */
  readonly policyDateSet = signal<string | null>(null);
  /** The policy date in force: as set, else the sheet's today. A claim dated before it rounds half up, on or after it half to even. */
  readonly policyDate = computed(() => this.policyDateSet() ?? this.today());
  /** What a claim's due depends on beyond its rate: the late percent, the terms, the sheet's today and the policy date. */
  readonly late = computed(() => ({ pct: this.latePct(), terms: this.terms(), today: this.today(), policy: this.policyDate() }));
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
      this.today.set(res.today);
      this.loads.update((n) => n + 1);
      return null;
    } catch (e) {
      return e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error !== ''
        ? e.error
        : 'The sheet could not be loaded.';
    }
  }

  /** Change the active sheet's today (yyyy-mm-dd). Returns an error message, or null. */
  async setToday(date: string): Promise<string | null> {
    const sheetId = this.sheet();
    const user = this.user();
    if (user === null) return 'Sign in first.';
    if (sheetId === null) return 'Load a sheet first.';
    const today = date.trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(today)) return 'Enter today as yyyy-mm-dd.';
    try {
      const res = await firstValueFrom(
        this.http.post<SheetResponse>(`/api/sheets/${encodeURIComponent(sheetId)}/today`, { by: user, today }),
      );
      // Only today changes: the people and claims on screen stay as they are (no re-read).
      if (this.sheet() === res.id) this.today.set(res.today);
      return null;
    } catch (e) {
      return e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error !== ''
        ? e.error
        : 'Today could not be changed.';
    }
  }
}
