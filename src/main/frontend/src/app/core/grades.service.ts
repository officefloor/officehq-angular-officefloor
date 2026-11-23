import { HttpClient } from '@angular/common/http';
import { Injectable, computed, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { GRADES, Grade } from './people.service';
import { SheetService } from './sheet.service';

/** A grade of the sheet and whether it is retired. */
export interface GradeRow {
  grade: Grade;
  retired: boolean;
}

/** A grade's code: one to three capital letters. */
export const GRADE_CODE_PATTERN = /^[A-Z]{1,3}$/;

/**
 * The loaded sheet's grades: A, B and C, then the ones added to it, each with whether it is retired. Re-read from the
 * store whenever the sheet is (re)loaded; every grade select, the summary, the rates and the rate calendar list these.
 */
@Injectable({ providedIn: 'root' })
export class GradesService {
  private readonly http = inject(HttpClient);
  private readonly sheets = inject(SheetService);
  private loadSeq = 0;
  private shownFor: string | null = null;

  readonly rows = signal<GradeRow[]>([]);
  /** The grades' codes, in order (the grades every sheet has until the sheet's own are read). */
  readonly codes = computed<readonly Grade[]>(() => {
    const rows = this.rows();
    return rows.length ? rows.map((r) => r.grade) : GRADES;
  });

  constructor() {
    effect(() => {
      const sheet = this.sheets.current();
      if (!sheet) return;
      if (sheet.id !== this.shownFor) {
        this.shownFor = sheet.id;
        this.rows.set([]);
      }
      void this.reload(sheet.id).catch(() => undefined);
    });
  }

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}`;
  }

  /** Re-read the sheet's grades from the store. Only the latest read wins. */
  async reload(sheetId: string): Promise<void> {
    const seq = ++this.loadSeq;
    const list = await firstValueFrom(this.http.get<GradeRow[]>(`${this.base(sheetId)}/grades`));
    if (seq === this.loadSeq && this.sheets.current()?.id === sheetId) this.rows.set(list);
  }

  /** Show the grades as a change returned them. */
  show(sheetId: string, list: GradeRow[]): void {
    ++this.loadSeq;
    if (this.sheets.current()?.id === sheetId) this.rows.set(list);
  }

  /** Add a grade to the sheet: resolves to its grades after it. */
  async add(sheetId: string, user: string, grade: string): Promise<GradeRow[]> {
    const list = await firstValueFrom(this.http.post<GradeRow[]>(`${this.base(sheetId)}/grades`, { user, grade }));
    this.show(sheetId, list);
    return list;
  }

  /** Retire a grade of the sheet: resolves to its grades after it. */
  async retire(sheetId: string, user: string, grade: string): Promise<GradeRow[]> {
    const list = await firstValueFrom(
      this.http.post<GradeRow[]>(`${this.base(sheetId)}/grade-retirements`, { user, grade }),
    );
    this.show(sheetId, list);
    return list;
  }
}
