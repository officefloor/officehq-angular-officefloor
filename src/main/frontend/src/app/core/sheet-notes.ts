import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from './session';

export interface SheetNote {
  id: number;
  /** The sheet's today when the note was added (yyyy-mm-dd). */
  date: string;
  by: string;
  text: string;
}

interface SheetNotesResponse {
  notes: SheetNote[];
}

/** The active sheet's notes, newest first, re-read on every load (and under the as-of date while set). */
@Injectable({ providedIn: 'root' })
export class SheetNotes {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  readonly notes = signal<SheetNote[]>([]);
  private fetches = 0;

  constructor() {
    effect(() => {
      const sheet = this.session.sheet();
      this.session.loads();
      untracked(() => {
        this.notes.set([]);
        if (sheet !== null) void this.fetch(sheet);
      });
    });
  }

  private url(sheet: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}/notes`;
  }

  private async fetch(sheet: string): Promise<void> {
    const n = ++this.fetches;
    try {
      const res = await firstValueFrom(this.http.get<SheetNotesResponse>(this.url(sheet)));
      if (n === this.fetches && this.session.sheet() === sheet) this.notes.set(res.notes ?? []);
    } catch {
      // stays as it is; the next load re-reads it
    }
  }

  /** Add a note. Returns an error message, or null once added. */
  async add(text: string): Promise<string | null> {
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) return 'Load a sheet first.';
    try {
      const res = await firstValueFrom(this.http.post<SheetNotesResponse>(this.url(sheet), { by, text }));
      this.fetches++;
      if (this.session.sheet() === sheet) this.notes.set(res.notes ?? []);
      return null;
    } catch (err) {
      return err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
        ? err.error
        : 'The note could not be added.';
    }
  }
}
