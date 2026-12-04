import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

/** The locales a user may see figures in. */
export const LOCALES = ['en', 'de'] as const;
export type Locale = (typeof LOCALES)[number];
/** The locale a user has until they choose another. */
export const DEFAULT_LOCALE: Locale = 'en';

/** The signed-in user's locale on a sheet, as the server returns it. */
export interface UserLocale {
  locale: Locale;
}

/** The signed-in user's locale endpoints, kept per sheet and per user. */
@Injectable({ providedIn: 'root' })
export class LocaleApi {
  private readonly http = inject(HttpClient);

  load(sheetId: string): Observable<UserLocale> {
    return this.http.get<UserLocale>(`/api/user-locale/${encodeURIComponent(sheetId)}`);
  }

  save(sheetId: string, locale: string): Observable<UserLocale> {
    return this.http.put<UserLocale>(`/api/user-locale/${encodeURIComponent(sheetId)}`, { locale });
  }
}
