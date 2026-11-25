import { HttpClient } from '@angular/common/http';
import { Injectable, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { SheetReads } from '../../core/sheet-reads';

/** A note on the sheet: the sheet's today when it was added, who added it and its text. */
export interface Note {
  id: number;
  date: string;
  user: string;
  text: string;
}

/** The sheet's notes, newest first; re-read on every sheet load (as of the date shown, if any). */
@Injectable({ providedIn: 'root' })
export class Notes {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly reads = inject(SheetReads);
  private seq = 0;

  readonly list = signal<Note[]>([]);

  constructor() {
    effect(() => {
      const id = this.session.sheetId();
      this.session.loads();
      this.list.set([]);
      void this.reads.track(this.reload(id));
    });
  }

  private url(sheet: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}/notes`;
  }

  async reload(sheet: string | null = this.session.sheetId()): Promise<void> {
    const seq = ++this.seq;
    if (!sheet) return;
    try {
      const list = await firstValueFrom(this.http.get<Note[]>(this.url(sheet)));
      if (seq === this.seq && this.session.sheetId() === sheet) this.list.set(list);
    } catch {
      /* stays as it was; the next load tries again */
    }
  }

  /** Add a note; throws with the refusal. */
  async add(text: string): Promise<void> {
    const sheet = this.session.sheetId();
    if (!sheet) throw new Error('No sheet loaded.');
    const seq = ++this.seq;
    const list = await firstValueFrom(
      this.http.post<Note[]>(this.url(sheet), { text, user: this.session.user() ?? '' }),
    );
    if (seq === this.seq && this.session.sheetId() === sheet) this.list.set(list);
  }
}
