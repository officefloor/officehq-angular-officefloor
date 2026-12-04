import { Injectable, computed, effect, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { GRADES } from '../people/people-api';
import { Grade, GradesApi } from './grades-api';

/**
 * The grades of the loaded sheet, re-read every time a sheet is (re-)loaded: A, B and C, then
 * any added to the sheet, in the order added. Every grade select, the summary and the rates list
 * them from here.
 */
@Injectable({ providedIn: 'root' })
export class SheetGrades {
  private readonly session = inject(Session);
  private readonly api = inject(GradesApi);
  private seq = 0;

  /** Every grade of the sheet and whether it is retired (empty until read). */
  readonly list = signal<readonly Grade[]>([]);
  /** The codes of every grade of the sheet, in order (A, B and C until the sheet's are read). */
  readonly codes = computed<readonly string[]>(() => {
    const list = this.list();
    return list.length ? list.map((g) => g.grade) : GRADES;
  });

  constructor() {
    effect(() => {
      this.session.loads();
      const sheet = this.session.sheetId();
      this.list.set([]);
      const seq = ++this.seq;
      if (!sheet) return;
      this.api.list(sheet).subscribe({
        next: (list) => {
          if (seq === this.seq && this.session.sheetId() === sheet) this.list.set(list);
        },
        error: () => undefined,
      });
    });
  }

  /** Put a grade (newly added or retired) in the list, in place or at the end. */
  put(grade: Grade): void {
    this.list.update((list) => {
      const base = list.length ? list : GRADES.map((g) => ({ grade: g, retired: false }));
      return base.some((g) => g.grade === grade.grade)
        ? base.map((g) => (g.grade === grade.grade ? grade : g))
        : [...base, grade];
    });
  }
}
