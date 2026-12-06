import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

/** A grade and whether it is retired on the sheet: a retired grade cannot be chosen for anyone. */
export interface GradeState {
  grade: string;
  retired: boolean;
}

/** The sheet's grades and which are retired. */
@Injectable({ providedIn: 'root' })
export class Grades {
  private readonly http = inject(HttpClient);

  /** Every grade, in order. */
  readonly list = signal<GradeState[]>([]);

  /** Every grade code the sheet has, in order (A, B and C until the sheet's grades are read). */
  readonly codes = computed<readonly string[]>(() => {
    const list = this.list();
    return list.length ? list.map((g) => g.grade) : BASE_GRADES;
  });

  /** Adds a grade to the sheet; rejects (and changes nothing) when refused. */
  async add(sheetId: string, user: string, grade: string): Promise<void> {
    const list = await firstValueFrom(
      this.http.post<GradeState[]>(
        `/api/sheets/${encodeURIComponent(sheetId)}/grades/add`,
        { grade },
        { headers: headers(user) },
      ),
    );
    this.list.set(list);
  }

  /** Reads a sheet's grades from the store (without showing them). */
  async fetch(sheetId: string, user: string): Promise<GradeState[]> {
    return firstValueFrom(
      this.http.get<GradeState[]>(`/api/sheets/${encodeURIComponent(sheetId)}/grades`, { headers: headers(user) }),
    );
  }

  /** Retires a grade; rejects (and changes nothing) when refused. */
  async retire(sheetId: string, user: string, grade: string): Promise<void> {
    const list = await firstValueFrom(
      this.http.post<GradeState[]>(
        `/api/sheets/${encodeURIComponent(sheetId)}/grades/retire`,
        { grade },
        { headers: headers(user) },
      ),
    );
    this.list.set(list);
  }

  /** Merges a grade into another; gives back how many people it changed. Rejects (changing nothing) when refused. */
  async merge(sheetId: string, user: string, from: string, into: string): Promise<number> {
    const result = await firstValueFrom(
      this.http.post<{ merged: number }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/grades/merge`,
        { from, into },
        { headers: headers(user) },
      ),
    );
    return result.merged;
  }
}

const BASE_GRADES: readonly string[] = ['A', 'B', 'C'];

function headers(user: string): HttpHeaders {
  return new HttpHeaders({ 'X-User': user });
}
