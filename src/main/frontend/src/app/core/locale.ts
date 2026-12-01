import { HttpClient } from '@angular/common/http';
import { Injectable, Pipe, PipeTransform, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from './session';

/** The locales a user may choose. */
export const LOCALES = ['en', 'de'] as const;
export type LocaleId = (typeof LOCALES)[number];

/** A figure as the store and the screen work with it: a number with two decimals, a dot and no grouping. */
const FIGURE = /^(-?)(\d+)\.(\d{2})$/;

/**
 * A figure shown under a locale: under de with a dot every three digits and a comma before the decimals
 * (1.234,56); under en as it is (1234.56). Anything that is not a figure is shown as it is.
 */
export function formatFigure(value: unknown, locale: LocaleId): string {
  if (value === null || value === undefined) return '';
  const text = String(value);
  if (locale === 'en') return text;
  const m = FIGURE.exec(text);
  if (!m) return text;
  return `${m[1]}${m[2].replace(/\B(?=(\d{3})+(?!\d))/g, '.')},${m[3]}`;
}

/** The signed-in user's locale, saved per user in the store (en until chosen). */
@Injectable({ providedIn: 'root' })
export class UserLocale {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  readonly locale = signal<LocaleId>('en');

  constructor() {
    // re-read on signing in and on each sheet load, so the screen follows what is saved for the user
    effect(() => {
      const user = this.session.user();
      this.session.loads();
      if (user) void this.load(user);
      else this.locale.set('en');
    });
  }

  private async load(user: string): Promise<void> {
    try {
      const res = await firstValueFrom(
        this.http.get<{ user: string; locale: string }>(`/api/users/${encodeURIComponent(user)}/locale`),
      );
      if (this.session.user() === user) this.locale.set(asLocale(res.locale));
    } catch {
      // keep the locale shown
    }
  }

  /** Save the user's locale. Rejects when the store refuses it. */
  async save(locale: string): Promise<void> {
    const user = this.session.user();
    if (!user) throw new Error('Sign in first.');
    const res = await firstValueFrom(
      this.http.put<{ user: string; locale: string }>(`/api/users/${encodeURIComponent(user)}/locale`, { locale }),
    );
    if (this.session.user() === user) this.locale.set(asLocale(res.locale));
  }
}

function asLocale(value: string): LocaleId {
  return (LOCALES as readonly string[]).includes(value) ? (value as LocaleId) : 'en';
}

/** Shows a figure in the signed-in user's locale (see formatFigure). */
@Pipe({ name: 'fig', pure: false })
export class FigurePipe implements PipeTransform {
  private readonly locale = inject(UserLocale).locale;

  transform(value: unknown): string {
    return formatFigure(value, this.locale());
  }
}
