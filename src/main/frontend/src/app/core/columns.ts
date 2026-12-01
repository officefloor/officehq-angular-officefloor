import { HttpClient } from '@angular/common/http';
import { Injectable, computed, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from './session';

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
  'hold',
  'retired',
  'terms',
  'contact',
  'aliases',
  'excess',
] as const;
export type ColumnId = (typeof COLUMNS)[number];

interface ColumnsBody {
  user: string;
  hidden: string[];
}

/** The signed-in user's choice of people-list columns, saved per user in the store (all shown until chosen). */
@Injectable({ providedIn: 'root' })
export class UserColumns {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  /** The columns switched off on this user's screen. */
  readonly hidden = signal<ReadonlySet<string>>(new Set());
  /** Counts changes made on this screen, so a read started before one does not undo it. */
  private changes = 0;
  /** Saves run one after another, so the store ends with the last choice. */
  private saving: Promise<unknown> = Promise.resolve();

  readonly shown = computed(() => {
    const hidden = this.hidden();
    return (column: ColumnId) => !hidden.has(column);
  });

  constructor() {
    // re-read on signing in and on each sheet load, so the screen follows what is saved for the user
    effect(() => {
      const user = this.session.user();
      this.session.loads();
      if (user) void this.load(user);
      else this.hidden.set(new Set());
    });
  }

  private async load(user: string): Promise<void> {
    const at = this.changes;
    try {
      await this.saving;
      const res = await firstValueFrom(this.http.get<ColumnsBody>(`/api/users/${encodeURIComponent(user)}/columns`));
      if (this.session.user() === user && this.changes === at) this.hidden.set(new Set(res.hidden ?? []));
    } catch {
      // keep the columns shown
    }
  }

  /** Switch a column on or off on this user's screen, and save the choice. */
  set(column: ColumnId, show: boolean): Promise<void> {
    const user = this.session.user();
    if (!user) return Promise.reject(new Error('Sign in first.'));
    const next = new Set(this.hidden());
    if (show) next.delete(column);
    else next.add(column);
    this.hidden.set(next);
    this.changes++;
    const hidden = COLUMNS.filter((c) => next.has(c));
    const save = this.saving
      .catch(() => undefined)
      .then(() =>
        firstValueFrom(this.http.put<ColumnsBody>(`/api/users/${encodeURIComponent(user)}/columns`, { hidden })),
      );
    this.saving = save.catch(() => undefined);
    return save.then(() => undefined);
  }
}
