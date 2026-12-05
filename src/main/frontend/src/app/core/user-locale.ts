import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

/** The locales a user may choose. */
export const LOCALES = ['en', 'de'] as const;
export type Locale = (typeof LOCALES)[number];

/** A figure as the screen writes it: a whole text that is a number with two decimals. */
const FIGURE = /^(-?)(\d+)\.(\d{2})$/;

/**
 * A figure written for a locale: under de with a dot every three digits and a comma before the decimals
 * (1.234,56); under en as it is (1234.56). Any text that is not a figure is given back as it is.
 */
export function figureIn(locale: Locale, text: string): string {
  if (locale !== 'de') return text;
  const m = FIGURE.exec(text);
  if (!m) return text;
  return `${m[1]}${m[2].replace(/\B(?=(\d{3})+(?!\d))/g, '.')},${m[3]}`;
}

/** The signed-in user's locale, saved per user (en until chosen). It only changes how the screen shows figures. */
@Injectable({ providedIn: 'root' })
export class UserLocale {
  private readonly http = inject(HttpClient);

  readonly current = signal<Locale>('en');

  private url(user: string): string {
    return `/api/users/${encodeURIComponent(user.trim())}/locale`;
  }

  /** Re-reads the user's locale from the store. */
  async load(user: string): Promise<void> {
    if (!user.trim()) {
      this.current.set('en');
      return;
    }
    const got = await firstValueFrom(this.http.get<{ locale: string }>(this.url(user)));
    this.current.set(asLocale(got.locale));
  }

  /** Saves the user's locale; rejects (and changes nothing) when the store refuses it. */
  async save(user: string, locale: string): Promise<void> {
    const got = await firstValueFrom(this.http.put<{ locale: string }>(this.url(user), { locale }));
    this.current.set(asLocale(got.locale));
  }
}

function asLocale(text: string): Locale {
  return (LOCALES as readonly string[]).includes(text) ? (text as Locale) : 'en';
}
