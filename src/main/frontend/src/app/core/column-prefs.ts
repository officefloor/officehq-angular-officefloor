import { Injectable, computed, inject, signal } from '@angular/core';
import { Session } from './session';

/** The people-list columns a user can switch off, in the order the chooser lists them. */
export const PERSON_COLUMNS = [
  'claimed',
  'due-total',
  'excess',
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
] as const;
export type PersonColumn = (typeof PERSON_COLUMNS)[number];

const STORAGE_PREFIX = 'officehq.hidden-columns.';

// Which people-list columns each user's screen hides. A screen preference only: kept per user in
// this browser, never sent to the server, and it changes no figure anywhere.
@Injectable({ providedIn: 'root' })
export class ColumnPrefs {
  private readonly session = inject(Session);
  private readonly hiddenByUser = signal<Record<string, readonly string[]>>({});

  readonly hidden = computed(() => {
    const user = this.session.user();
    return new Set(this.hiddenByUser()[user] ?? this.load(user));
  });

  isShown(column: PersonColumn): boolean {
    return !this.hidden().has(column);
  }

  setShown(column: PersonColumn, shown: boolean): void {
    const user = this.session.user();
    const next = new Set(this.hidden());
    if (shown) next.delete(column);
    else next.add(column);
    const list = PERSON_COLUMNS.filter((c) => next.has(c));
    this.hiddenByUser.update((all) => ({ ...all, [user]: list }));
    try {
      localStorage.setItem(STORAGE_PREFIX + user, JSON.stringify(list));
    } catch {
      /* storage unavailable: the choice lasts this session */
    }
  }

  private load(user: string): string[] {
    try {
      const raw = localStorage.getItem(STORAGE_PREFIX + user);
      const parsed: unknown = raw ? JSON.parse(raw) : [];
      return Array.isArray(parsed) ? parsed.filter((c): c is string => typeof c === 'string') : [];
    } catch {
      return [];
    }
  }
}
