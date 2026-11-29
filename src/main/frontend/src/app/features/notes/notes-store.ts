import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

export interface Note {
  id: number;
  /** The sheet's today when the note was added (yyyy-mm-dd). */
  addedOn: string;
  user: string;
  text: string;
}

/** The notes on the active sheet, newest first, as the store holds them. */
@Injectable({ providedIn: 'root' })
export class NotesStore {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  readonly notes = signal<Note[]>([]);
  private loads = 0;

  /** Re-reads the notes of a sheet from the store (as of the as-of date, while one is set). */
  async load(sheetId: string): Promise<void> {
    const load = ++this.loads;
    this.notes.set([]);
    const notes = await firstValueFrom(this.http.get<Note[]>(`/api/sheets/${encodeURIComponent(sheetId)}/notes`));
    if (load === this.loads) this.notes.set(notes);
  }

  /** Adds a note; a refusal becomes an Error carrying the server's reason. */
  async add(text: string): Promise<void> {
    const sheetId = this.session.sheetId();
    const user = this.session.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    let added: Note;
    try {
      added = await firstValueFrom(
        this.http.post<Note>(`/api/sheets/${encodeURIComponent(sheetId)}/notes`, { user, text }),
      );
    } catch (e) {
      const why = e instanceof HttpErrorResponse ? (e.error as { error?: unknown } | null)?.error : null;
      throw new Error(typeof why === 'string' ? why : 'The note could not be added.');
    }
    if (this.session.sheetId() === sheetId) {
      this.notes.update((list) => [added, ...list.filter((n) => n.id !== added.id)]);
    }
  }
}
