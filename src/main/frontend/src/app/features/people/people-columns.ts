import { Injectable, computed, inject, signal } from '@angular/core';
import { Session } from '../../core/session';

const STORAGE_KEY = 'people-columns-hidden';

/** Which columns of the people list each user's screen hides. A screen setting, kept per user on
 *  this browser; it never reaches the store and changes no figure. */
@Injectable({ providedIn: 'root' })
export class PeopleColumns {
  private readonly session = inject(Session);
  private readonly byUser = signal<Record<string, string[]>>(load());

  /** The column keys the signed-in user has switched off. */
  readonly hidden = computed(() => new Set(this.byUser()[this.session.user() ?? ''] ?? []));

  set(key: string, shown: boolean): void {
    const user = this.session.user() ?? '';
    this.byUser.update((all) => {
      const off = new Set(all[user] ?? []);
      if (shown) off.delete(key);
      else off.add(key);
      return { ...all, [user]: [...off] };
    });
    save(this.byUser());
  }
}

function load(): Record<string, string[]> {
  try {
    const raw = globalThis.localStorage?.getItem(STORAGE_KEY);
    return raw ? (JSON.parse(raw) as Record<string, string[]>) : {};
  } catch {
    return {};
  }
}

function save(all: Record<string, string[]>): void {
  try {
    globalThis.localStorage?.setItem(STORAGE_KEY, JSON.stringify(all));
  } catch {
    /* storage unavailable: the choice lasts for this screen only */
  }
}
