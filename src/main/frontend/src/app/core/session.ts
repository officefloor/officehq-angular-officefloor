import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Claims } from './claims';
import { People } from './people';
import { Periods } from './periods';
import { Rates } from './rates';
import { Settings } from './settings';

export interface Sheet {
  id: string;
  /** The sheet's today (yyyy-mm-dd): every date decision and default date uses it. */
  today: string;
  /** An archived sheet shows everything and refuses every change. */
  archived: boolean;
}

/** The signed-in name and the active sheet: everything else in the app is kept per sheet. */
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly http = inject(HttpClient);
  private readonly people = inject(People);
  private readonly claims = inject(Claims);
  private readonly rates = inject(Rates);
  private readonly periods = inject(Periods);
  private readonly settings = inject(Settings);

  readonly user = signal<string | null>(null);
  readonly sheet = signal<Sheet | null>(null);

  signIn(name: string): void {
    this.user.set(name.trim());
    this.sheet.set(null);
    this.people.list.set([]);
    this.claims.list.set([]);
    this.claims.today.set('');
    this.claims.selected.set(new Set());
    this.rates.list.set([]);
    this.periods.list.set([]);
    this.settings.reset();
  }

  /** Re-reads the sheet from the store; a sheet never loaded before starts empty. */
  async loadSheet(id: string): Promise<void> {
    const headers = new HttpHeaders({ 'X-User': this.user() ?? '' });
    const sheet = await firstValueFrom(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(id.trim())}`, null, { headers }),
    );
    const [people, claims, rates, periods, settings] = await Promise.all([
      this.people.fetch(sheet.id, this.user() ?? ''),
      this.claims.fetch(sheet.id, this.user() ?? ''),
      this.rates.fetch(sheet.id, this.user() ?? ''),
      this.periods.fetch(sheet.id, this.user() ?? ''),
      this.settings.fetch(sheet.id, this.user() ?? ''),
    ]);
    this.sheet.set(sheet);
    this.claims.today.set(sheet.today);
    this.people.list.set(people);
    this.claims.list.set(claims);
    this.claims.selected.set(new Set());
    this.rates.list.set(rates);
    this.periods.list.set(periods);
    this.settings.current.set(settings);
  }

  /** Changes the active sheet's today; rejects (and changes nothing) when it is not a date. */
  async setToday(today: string): Promise<void> {
    const current = this.sheet();
    if (!current) return;
    const headers = new HttpHeaders({ 'X-User': this.user() ?? '' });
    const sheet = await firstValueFrom(
      this.http.put<Sheet>(
        `/api/sheets/${encodeURIComponent(current.id)}/today`,
        { today: today.trim() },
        { headers },
      ),
    );
    // the settings shown are the ones in force on the sheet's today: re-read them for the new today
    const settings = await this.settings.fetch(sheet.id, this.user() ?? '');
    this.sheet.set(sheet);
    this.claims.today.set(sheet.today);
    this.settings.current.set(settings);
  }

  /** Archives the active sheet; rejects (and changes nothing) for anyone but a steward, or when already archived. */
  async archive(): Promise<void> {
    const current = this.sheet();
    if (!current) return;
    const headers = new HttpHeaders({ 'X-User': this.user() ?? '' });
    const sheet = await firstValueFrom(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(current.id)}/archive`, null, { headers }),
    );
    this.sheet.set(sheet);
  }
}
