import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

/** The people-list columns a user may switch off, in the order the chooser lists them. */
export const COLUMNS = [
  'claimed',
  'due-total',
  'statement-count',
  'stated-total',
  'statement-date',
  'overdue-count',
  'overdue-total',
  'patrons',
  'backing',
  'excess',
  'hold',
  'retired',
  'terms',
  'contact',
  'aliases',
] as const;
export type Column = (typeof COLUMNS)[number];

/**
 * The people-list columns the signed-in user has switched off, saved per user (none until chosen). It only
 * changes which cells the people list shows; every figure stays as it is.
 */
@Injectable({ providedIn: 'root' })
export class UserColumns {
  private readonly http = inject(HttpClient);

  readonly hidden = signal<readonly string[]>([]);
  readonly hiddenSet = computed(() => new Set(this.hidden()));
  /** The last save, so a re-read waits for it rather than reading the store before it is written. */
  private saving: Promise<unknown> = Promise.resolve();

  private url(user: string): string {
    return `/api/users/${encodeURIComponent(user.trim())}/columns`;
  }

  shows(column: Column): boolean {
    return !this.hiddenSet().has(column);
  }

  /** Re-reads the user's column choice from the store. */
  async load(user: string): Promise<void> {
    await this.saving.catch(() => undefined);
    if (!user.trim()) {
      this.hidden.set([]);
      return;
    }
    const got = await firstValueFrom(this.http.get<{ hidden: string[] }>(this.url(user)));
    this.hidden.set(got.hidden ?? []);
  }

  /** Switches a column on or off for the user, shown at once and saved to the store. */
  set(user: string, column: Column, shown: boolean): Promise<void> {
    const next = COLUMNS.filter((c) => (c === column ? !shown : this.hiddenSet().has(c)));
    this.hidden.set(next);
    if (!user.trim()) return Promise.resolve();
    const save = this.saving
      .catch(() => undefined)
      .then(() => firstValueFrom(this.http.put<{ hidden: string[] }>(this.url(user), { hidden: next })));
    this.saving = save;
    return save.then(() => undefined);
  }
}
