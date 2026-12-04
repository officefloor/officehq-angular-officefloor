import { Injectable, effect, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, tap } from 'rxjs';
import { Session } from '../../core/session';

/** A note on a sheet: the sheet's today when it was added, who added it, and its text. */
export interface Note {
  seq: number;
  on: string;
  by: string;
  text: string;
}

/** The sheet's notes (newest first), re-read on every sheet load. */
@Injectable({ providedIn: 'root' })
export class Notes {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly state = signal<readonly Note[]>([]);
  private seq = 0;

  readonly list = this.state.asReadonly();

  constructor() {
    effect(() => {
      this.session.loads();
      this.session.sheetId();
      this.state.set([]);
      this.reload();
    });
  }

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}/notes`;
  }

  /** Re-read the notes from the store. */
  reload(): void {
    const sheet = this.session.sheetId();
    const seq = ++this.seq;
    if (!sheet) return;
    this.http.get<Note[]>(this.base(sheet)).subscribe({
      next: (list) => {
        if (seq === this.seq && this.session.sheetId() === sheet) this.state.set(list);
      },
      error: () => undefined,
    });
  }

  /** Add a note; refused when blank. */
  add(sheetId: string, text: string): Observable<Note> {
    return this.http.post<Note>(this.base(sheetId), { text }).pipe(
      tap((added) => {
        if (this.session.sheetId() !== sheetId) return;
        this.seq++;
        this.state.update((l) => [added, ...l.filter((n) => n.seq !== added.seq)]);
      }),
    );
  }
}
