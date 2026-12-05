import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

/**
 * The sheet's list of void reasons, in the order added: while it is not empty, voiding a claim needs a reason
 * chosen from it.
 */
@Injectable({ providedIn: 'root' })
export class VoidReasons {
  private readonly http = inject(HttpClient);

  /** The reasons, in the order added. */
  readonly list = signal<string[]>([]);

  /** Reads a sheet's void reasons from the store (without showing them). */
  async fetch(sheetId: string, user: string): Promise<string[]> {
    const list = await firstValueFrom(
      this.http.get<{ reason: string }[]>(`/api/sheets/${encodeURIComponent(sheetId)}/void-reasons`, {
        headers: headers(user),
      }),
    );
    return list.map((r) => r.reason);
  }

  /** Adds a void reason; rejects (and changes nothing) when refused. */
  async add(sheetId: string, user: string, reason: string): Promise<void> {
    const added = await firstValueFrom(
      this.http.post<{ reason: string }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/void-reasons`,
        { reason },
        { headers: headers(user) },
      ),
    );
    this.list.update((l) => [...l.filter((r) => r !== added.reason), added.reason]);
  }
}

function headers(user: string): HttpHeaders {
  return new HttpHeaders({ 'X-User': user });
}
