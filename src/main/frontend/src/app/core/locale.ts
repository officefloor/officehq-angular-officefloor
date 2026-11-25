import { HttpClient } from '@angular/common/http';
import { Injectable, Pipe, PipeTransform, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from './session';

/** The locales a user can choose. */
export const LOCALES = ['en', 'de'] as const;
export type UserLocaleCode = (typeof LOCALES)[number];

/** A figure as the app computes it: a number with two decimals and a dot before them. */
const FIGURE = /^(-?)(\d+)\.(\d{2})$/;

/** Show a figure for a locale: under de with a dot every three digits and a comma before the
 *  decimals (1.234,56); under en (and for anything that is not a figure) unchanged. */
export function showFigure(value: unknown, locale: string): string {
  const text = value === null || value === undefined ? '' : String(value);
  if (locale !== 'de') return text;
  const m = FIGURE.exec(text);
  if (!m) return text;
  return `${m[1]}${m[2].replace(/\B(?=(\d{3})+(?!\d))/g, '.')},${m[3]}`;
}

/** The signed-in user's display locale, saved per user (en unless chosen). */
@Injectable({ providedIn: 'root' })
export class UserLocale {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  readonly locale = signal<string>('en');
  /** Bumped on every load and save, so an older answer never overwrites a newer one. */
  private seq = 0;

  constructor() {
    effect(() => {
      const user = this.session.user();
      this.session.loads();
      if (!user) {
        this.locale.set('en');
        return;
      }
      void this.load(user);
    });
  }

  private async load(user: string): Promise<void> {
    const mine = ++this.seq;
    try {
      const res = await firstValueFrom(
        this.http.get<{ user: string; locale: string }>('/api/locale', { params: { user } }),
      );
      if (mine === this.seq && this.session.user() === user) this.locale.set(res.locale);
    } catch {
      // Keep the locale shown.
    }
  }

  async save(locale: string): Promise<void> {
    const res = await firstValueFrom(
      this.http.put<{ user: string; locale: string }>('/api/locale', { user: this.session.user() ?? '', locale }),
    );
    this.seq++; // a load still in flight may predate the save: ignore it
    this.locale.set(res.locale);
  }
}

/** Shows a two-decimal figure in the signed-in user's locale. */
@Pipe({ name: 'fig', pure: false })
export class FigPipe implements PipeTransform {
  private readonly userLocale = inject(UserLocale);

  transform(value: unknown): string {
    return showFigure(value, this.userLocale.locale());
  }
}
