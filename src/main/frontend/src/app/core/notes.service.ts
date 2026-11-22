import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

/** A note on a sheet: the sheet's today when it was added (yyyy-mm-dd), who added it and its text. */
export interface Note {
  id: number;
  date: string;
  user: string;
  text: string;
}

@Injectable({ providedIn: 'root' })
export class NotesService {
  private readonly http = inject(HttpClient);
  private loadSeq = 0;

  /** The loaded sheet's notes, newest first. */
  readonly notes = signal<Note[]>([]);

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}/notes`;
  }

  /** Re-read the sheet's notes from the store. Only the latest load wins. */
  async reload(sheetId: string): Promise<void> {
    const seq = ++this.loadSeq;
    this.notes.set([]);
    const list = await firstValueFrom(this.http.get<Note[]>(this.base(sheetId)));
    if (seq === this.loadSeq) this.notes.set(list);
  }

  /** Add a note; the store refuses a blank one. */
  async add(sheetId: string, user: string, text: string): Promise<Note[]> {
    const list = await firstValueFrom(this.http.post<Note[]>(this.base(sheetId), { user, text }));
    this.loadSeq++;
    this.notes.set(list);
    return list;
  }
}
