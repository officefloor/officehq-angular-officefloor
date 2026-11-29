import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

export interface Holiday {
  /** yyyy-mm-dd. */
  date: string;
}

/** The holidays on the active sheet, as the store holds them. */
@Injectable({ providedIn: 'root' })
export class HolidaysStore {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  /** Every holiday on the sheet, earliest first. */
  readonly holidays = signal<Holiday[]>([]);
  private loads = 0;

  /** Re-reads the holidays of a sheet from the store. */
  async load(sheetId: string): Promise<void> {
    const load = ++this.loads;
    this.holidays.set([]);
    const holidays = await firstValueFrom(
      this.http.get<Holiday[]>(`/api/sheets/${encodeURIComponent(sheetId)}/holidays`),
    );
    if (load === this.loads) this.holidays.set(holidays);
  }

  /** Adds a holiday; a refusal becomes an Error carrying the server's reason. */
  async add(date: string): Promise<void> {
    const sheetId = this.session.sheetId();
    const user = this.session.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    let added: Holiday;
    try {
      added = await firstValueFrom(
        this.http.post<Holiday>(`/api/sheets/${encodeURIComponent(sheetId)}/holidays`, { user, date }),
      );
    } catch (e) {
      const reason = e instanceof HttpErrorResponse ? (e.error as { error?: unknown } | null)?.error : null;
      throw new Error(typeof reason === 'string' ? reason : 'The holiday could not be added.');
    }
    if (this.session.sheetId() === sheetId) {
      this.holidays.update((list) =>
        [...list.filter((h) => h.date !== added.date), added].sort((a, b) => a.date.localeCompare(b.date)),
      );
    }
  }
}
