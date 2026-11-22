import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

/** The people-list columns a user may switch off, with the label each checkbox shows. */
export const PEOPLE_COLUMNS: readonly { key: string; label: string }[] = [
  { key: 'claimed', label: 'Claimed' },
  { key: 'due-total', label: 'Due' },
  { key: 'statement-count', label: 'Statements' },
  { key: 'stated-total', label: 'Last stated' },
  { key: 'statement-date', label: 'Stated on' },
  { key: 'overdue-count', label: 'Overdue' },
  { key: 'overdue-total', label: 'Overdue due' },
  { key: 'patrons', label: 'Patrons' },
  { key: 'backing', label: 'Backing' },
  { key: 'excess', label: 'Excess' },
  { key: 'hold', label: 'On hold' },
  { key: 'retired', label: 'Retired' },
  { key: 'terms', label: 'Terms' },
  { key: 'contact', label: 'Contact' },
  { key: 'aliases', label: 'Aliases' },
];

/**
 * The people-list columns the signed-in user's screen hides (none unless chosen, saved per user).
 * Requests to the store go one after another, so a re-read never overtakes a choice still being saved.
 */
@Injectable({ providedIn: 'root' })
export class ColumnsService {
  private readonly http = inject(HttpClient);
  private queue: Promise<unknown> = Promise.resolve();
  /** Bumped on every local choice: a re-read started before it does not overwrite it. */
  private choiceSeq = 0;

  readonly hidden = signal<ReadonlySet<string>>(new Set());
  readonly error = signal<string | null>(null);

  shown(key: string): boolean {
    return !this.hidden().has(key);
  }

  /** Re-read the user's hidden columns from the store. */
  load(user: string): Promise<void> {
    const seq = this.choiceSeq;
    return this.enqueue(async () => {
      const res = await firstValueFrom(
        this.http.get<{ hidden: string[] }>(`/api/users/${encodeURIComponent(user)}/columns`),
      );
      if (seq === this.choiceSeq) this.hidden.set(new Set(res.hidden ?? []));
    });
  }

  /** Show or hide one column on this user's screen, and save the choice. */
  set(user: string, key: string, show: boolean): Promise<void> {
    const next = new Set(this.hidden());
    if (show) next.delete(key);
    else next.add(key);
    this.hidden.set(next);
    this.error.set(null);
    ++this.choiceSeq;
    const hidden = PEOPLE_COLUMNS.map((c) => c.key).filter((k) => next.has(k));
    return this.enqueue(async () => {
      try {
        await firstValueFrom(this.http.put(`/api/users/${encodeURIComponent(user)}/columns`, { hidden }));
      } catch {
        this.error.set('The column choice could not be saved.');
      }
    });
  }

  private enqueue(step: () => Promise<void>): Promise<void> {
    const run = this.queue.then(step, step);
    this.queue = run.catch(() => undefined);
    return run;
  }
}
