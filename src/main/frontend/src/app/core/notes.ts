import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

/** A sheet note: the sheet's today when it was added, who added it, and its text. */
export interface SheetNote {
  addedOn: string;
  addedBy: string;
  text: string;
}

/** The sheet's notes, newest first. */
@Injectable({ providedIn: 'root' })
export class Notes {
  private readonly http = inject(HttpClient);

  /** The notes, newest first. */
  readonly list = signal<SheetNote[]>([]);

  /** Reads a sheet's notes from the store (without showing them). */
  async fetch(sheetId: string, user: string): Promise<SheetNote[]> {
    return firstValueFrom(
      this.http.get<SheetNote[]>(`/api/sheets/${encodeURIComponent(sheetId)}/notes`, { headers: headers(user) }),
    );
  }

  /** Adds a note; rejects (and changes nothing) when refused. */
  async add(sheetId: string, user: string, text: string): Promise<void> {
    const added = await firstValueFrom(
      this.http.post<SheetNote>(`/api/sheets/${encodeURIComponent(sheetId)}/notes`, { text }, { headers: headers(user) }),
    );
    this.list.update((l) => [added, ...l]);
  }
}

function headers(user: string): HttpHeaders {
  return new HttpHeaders({ 'X-User': user });
}
