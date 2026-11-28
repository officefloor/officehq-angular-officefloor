import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from './session';

export type LocaleId = 'en' | 'de';
export const LOCALES: LocaleId[] = ['en', 'de'];

interface LocaleResponse {
  user: string;
  locale: LocaleId;
}

/** A figure as the screen shows it: a whole text that is a number with two decimals. */
const FIGURE = /^(\s*)(-?)(\d+)\.(\d{2})(\s*)$/;

/**
 * A text shown under a locale: under 'de' a text that is wholly a two-decimal number is shown as
 * 1.234,56; anything else (and everything under 'en') is shown as it is.
 */
export function localized(text: string, locale: LocaleId): string {
  if (locale !== 'de') return text;
  const m = FIGURE.exec(text);
  if (m === null) return text;
  const whole = m[3].replace(/\B(?=(\d{3})+(?!\d))/g, '.');
  return `${m[1]}${m[2]}${whole},${m[4]}${m[5]}`;
}

/**
 * The signed-in user's locale ('en' unless chosen), saved per user on the server and re-read on
 * sign-in and on every sheet load. It changes only how figures are shown: entries, exports and audit
 * lines keep the dot.
 */
@Injectable({ providedIn: 'root' })
export class Locale {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  readonly locale = signal<LocaleId>('en');
  private fetches = 0;

  constructor() {
    effect(() => {
      const user = this.session.user();
      this.session.loads();
      untracked(() => {
        if (user !== null) void this.fetch(user);
      });
    });
  }

  private url(user: string): string {
    return `/api/users/${encodeURIComponent(user)}/locale`;
  }

  private async fetch(user: string): Promise<void> {
    const n = ++this.fetches;
    try {
      const res = await firstValueFrom(this.http.get<LocaleResponse>(this.url(user)));
      if (n === this.fetches && this.session.user() === user) this.locale.set(res.locale);
    } catch {
      // stays as it is; the next load re-reads it
    }
  }

  /** Save this user's locale. Returns an error message, or null once saved. */
  async save(locale: string): Promise<string | null> {
    const user = this.session.user();
    if (user === null) return 'Sign in first.';
    try {
      const res = await firstValueFrom(this.http.post<LocaleResponse>(this.url(user), { locale }));
      this.fetches++;
      if (this.session.user() === user) this.locale.set(res.locale);
      return null;
    } catch (e) {
      return e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error !== ''
        ? e.error
        : 'The locale could not be saved.';
    }
  }
}
