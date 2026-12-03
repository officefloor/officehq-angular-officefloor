import { HttpClient } from '@angular/common/http';
import { Injectable, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

/** A grade of the sheet and whether it is retired (no longer to be chosen for a person). */
export interface GradeState {
  grade: string;
  retired: boolean;
}

/** The grades of the active sheet, A first, each with whether it is retired. */
@Injectable({ providedIn: 'root' })
export class Grades {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private request = 0;

  readonly list = signal<GradeState[]>([]);

  constructor() {
    effect(() => {
      this.session.loads();
      untracked(() => void this.session.track(this.reload()));
    });
  }

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}/grades`;
  }

  /** Re-read the active sheet's grades from the store; empties them until they arrive. */
  async reload(): Promise<void> {
    const token = ++this.request;
    this.list.set([]);
    const sheet = this.session.sheet();
    if (!sheet) return;
    try {
      const res = await firstValueFrom(this.http.get<{ grades: GradeState[] }>(this.base(sheet.id)));
      if (token === this.request && this.session.sheet()?.id === sheet.id) this.list.set(res.grades);
    } catch {
      // the list stays empty
    }
  }

  /** Retire a grade. Rejects when the store refuses it. */
  async retire(grade: string): Promise<void> {
    const user = this.session.user();
    const sheet = this.session.sheet();
    if (!user || !sheet) throw new Error('Load a sheet first.');
    const res = await firstValueFrom(
      this.http.post<{ grades: GradeState[] }>(`${this.base(sheet.id)}/retire`, { user, grade }),
    );
    if (this.session.sheet()?.id === sheet.id) {
      this.request++;
      this.list.set(res.grades);
    }
  }
}
