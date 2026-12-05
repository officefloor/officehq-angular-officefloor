import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

/** The sheet's holidays (yyyy-mm-dd each): a claim's due-by is moved past them when it is created, and again when one is added. */
@Injectable({ providedIn: 'root' })
export class Holidays {
  private readonly http = inject(HttpClient);

  /** The holidays, by date. */
  readonly list = signal<string[]>([]);

  /** Reads a sheet's holidays from the store (without showing them). */
  async fetch(sheetId: string, user: string): Promise<string[]> {
    const list = await firstValueFrom(
      this.http.get<{ date: string }[]>(`/api/sheets/${encodeURIComponent(sheetId)}/holidays`, {
        headers: headers(user),
      }),
    );
    return list.map((h) => h.date);
  }

  /** Adds a holiday; rejects (and changes nothing) when refused. */
  async add(sheetId: string, user: string, date: string): Promise<void> {
    const holiday = await firstValueFrom(
      this.http.post<{ date: string }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/holidays`,
        { date },
        { headers: headers(user) },
      ),
    );
    this.list.update((l) => [...l.filter((d) => d !== holiday.date), holiday.date].sort());
  }
}

function headers(user: string): HttpHeaders {
  return new HttpHeaders({ 'X-User': user });
}
