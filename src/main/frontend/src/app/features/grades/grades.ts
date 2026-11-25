import { HttpClient } from '@angular/common/http';
import { Injectable, computed, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

/** A grade of the sheet and whether it is retired. */
export interface GradeRow {
  grade: string;
  retired: boolean;
}

/** The grades every sheet starts with. */
export const BASE_GRADES: readonly string[] = ['A', 'B', 'C'];

/** The loaded sheet's grades: A, B and C, then those added on the sheet in the order they were added.
 *  Re-read from the store each time the sheet is loaded. */
@Injectable({ providedIn: 'root' })
export class Grades {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private seq = 0;

  /** The sheet's grades, each with whether it is retired. */
  readonly list = signal<GradeRow[]>([]);
  /** The sheet's grade codes, in order; A, B and C until the sheet's grades are read. */
  readonly codes = computed<readonly string[]>(() => {
    const l = this.list();
    return l.length ? l.map((g) => g.grade) : BASE_GRADES;
  });

  constructor() {
    effect(() => {
      const id = this.session.sheetId();
      this.session.loads();
      this.list.set([]);
      void this.reload(id);
    });
  }

  url(sheet: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}/grades`;
  }

  async reload(sheet: string | null = this.session.sheetId()): Promise<void> {
    const seq = ++this.seq;
    if (!sheet) return;
    try {
      const list = await firstValueFrom(this.http.get<GradeRow[]>(this.url(sheet)));
      if (seq === this.seq && this.session.sheetId() === sheet) this.list.set(list);
    } catch {
      /* stays as it was; the next load tries again */
    }
  }

  /** Show the grades the server returned after a change on the sheet. */
  set(sheet: string, list: GradeRow[]): void {
    ++this.seq;
    if (this.session.sheetId() === sheet) this.list.set(list);
  }

  /** Add a grade to the sheet; throws when the server refuses it. */
  async add(code: string): Promise<void> {
    const sheet = this.session.sheetId();
    if (!sheet) throw new Error('Load the sheet first.');
    const list = await firstValueFrom(
      this.http.post<GradeRow[]>(this.url(sheet), { grade: code, user: this.session.user() ?? '' }),
    );
    this.set(sheet, list);
  }
}
