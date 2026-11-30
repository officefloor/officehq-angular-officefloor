import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { GRADES } from '../people/people-store';

export interface Grade {
  grade: string;
  /** Whether the grade is retired: it cannot be chosen for a new person or in an edit. */
  retired: boolean;
}

/** The grades of the active sheet and which are retired, as the store holds them. */
@Injectable({ providedIn: 'root' })
export class GradesStore {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  /** The sheet's grades (A, B and C, then those added, in the order added), each with whether it is retired. */
  readonly grades = signal<Grade[]>([]);
  /** The sheet's grade codes, in order: A, B and C until the sheet's grades are read. */
  readonly codes = computed(() => {
    const read = this.grades().map((g) => g.grade);
    return read.length > 0 ? read : [...GRADES];
  });
  /** The grades retired on the sheet. */
  readonly retired = computed(() => new Set(this.grades().filter((g) => g.retired).map((g) => g.grade)));
  private loads = 0;

  /** Re-reads the grades of a sheet from the store. */
  async load(sheetId: string): Promise<void> {
    const load = ++this.loads;
    this.grades.set([]);
    const grades = await firstValueFrom(
      this.http.get<Grade[]>(`/api/sheets/${encodeURIComponent(sheetId)}/grades`),
    );
    if (load === this.loads) this.grades.set(grades);
  }

  /** Adds a grade; a refusal becomes an Error carrying the server's reason. */
  async add(grade: string): Promise<void> {
    const sheetId = this.session.sheetId();
    const user = this.session.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    let grades: Grade[];
    try {
      grades = await firstValueFrom(
        this.http.post<Grade[]>(`/api/sheets/${encodeURIComponent(sheetId)}/grades`, { user, grade }),
      );
    } catch (e) {
      const why = e instanceof HttpErrorResponse ? (e.error as { error?: unknown } | null)?.error : null;
      throw new Error(typeof why === 'string' ? why : 'The grade could not be added.');
    }
    if (this.session.sheetId() === sheetId) {
      ++this.loads;
      this.grades.set(grades);
    }
  }

  /** Retires a grade; a refusal becomes an Error carrying the server's reason. */
  async retire(grade: string): Promise<void> {
    const sheetId = this.session.sheetId();
    const user = this.session.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    let grades: Grade[];
    try {
      grades = await firstValueFrom(
        this.http.post<Grade[]>(`/api/sheets/${encodeURIComponent(sheetId)}/grade-retirements`, { user, grade }),
      );
    } catch (e) {
      const why = e instanceof HttpErrorResponse ? (e.error as { error?: unknown } | null)?.error : null;
      throw new Error(typeof why === 'string' ? why : 'The grade could not be retired.');
    }
    if (this.session.sheetId() === sheetId) {
      ++this.loads;
      this.grades.set(grades);
    }
  }
}
