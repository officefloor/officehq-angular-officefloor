import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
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
}

function headers(user: string): HttpHeaders {
  return new HttpHeaders({ 'X-User': user });
}
