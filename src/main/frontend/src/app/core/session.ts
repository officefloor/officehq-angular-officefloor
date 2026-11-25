import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, firstValueFrom } from 'rxjs';

export type Grade = 'A' | 'B' | 'C';

export const GRADES: readonly Grade[] = ['A', 'B', 'C'];

export interface Person {
  id: number;
  name: string;
  grade: Grade;
}

export interface Sheet {
  id: string;
  /** The sheet's own today (yyyy-MM-dd). Every date decision and default date uses it. */
  today: string;
  /** The people kept on the sheet, in the order they were added. */
  people: Person[];
}

// Who is signed in and which sheet is active. Signing in is by name only (no password).
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly http = inject(HttpClient);

  readonly user = signal<string | null>(null);
  readonly sheet = signal<Sheet | null>(null);
  /** The active sheet's today: use this, never the real clock, for dates and date defaults. */
  readonly today = computed(() => this.sheet()?.today ?? null);

  signIn(name: string): boolean {
    const trimmed = name.trim();
    if (!trimmed) return false;
    this.user.set(trimmed);
    return true;
  }

  /** Load a sheet by id; a sheet never loaded before starts empty. Rejects with a message. */
  async loadSheet(id: string): Promise<void> {
    const trimmed = id.trim();
    if (!trimmed) throw new Error('Enter a sheet id.');
    try {
      const sheet = await firstValueFrom(
        this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(trimmed)}`, null),
      );
      this.sheet.set(sheet);
    } catch (e) {
      throw new Error(errorMessage(e, 'The sheet could not be loaded.'));
    }
  }

  /** Change the active sheet's today. Rejects with a message and changes nothing when refused. */
  async setToday(date: string): Promise<void> {
    const sheet = this.sheet();
    if (!sheet) throw new Error('Load a sheet first.');
    const trimmed = date.trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(trimmed)) throw new Error('Enter a date as yyyy-mm-dd.');
    try {
      const updated = await firstValueFrom(
        this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/today`, { today: trimmed }),
      );
      if (this.sheet()?.id === updated.id) this.sheet.set(updated);
    } catch (e) {
      throw new Error(errorMessage(e, 'The date could not be changed.'));
    }
  }

  /** Add a person to the active sheet. Rejects with a message and changes nothing when refused. */
  async addPerson(name: string, grade: string): Promise<void> {
    const sheet = this.requireSheet();
    checkPerson(name, grade);
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/people`, { name, grade }),
      'The person could not be added.',
    );
  }

  /** Change a person of the active sheet. Rejects with a message and changes nothing when refused. */
  async updatePerson(id: number, name: string, grade: string): Promise<void> {
    const sheet = this.requireSheet();
    checkPerson(name, grade);
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/people/${id}`, { name, grade }),
      'The person could not be saved.',
    );
  }

  private requireSheet(): Sheet {
    const sheet = this.sheet();
    if (!sheet) throw new Error('Load a sheet first.');
    return sheet;
  }

  private async putSheet(request: Observable<Sheet>, fallback: string): Promise<void> {
    try {
      const updated = await firstValueFrom(request);
      if (this.sheet()?.id === updated.id) this.sheet.set(updated);
    } catch (e) {
      throw new Error(errorMessage(e, fallback));
    }
  }
}

function checkPerson(name: string, grade: string): void {
  if (!name.trim()) throw new Error('Enter a name.');
  if (!(GRADES as readonly string[]).includes(grade)) throw new Error('Choose a grade of A, B or C.');
}

function errorMessage(e: unknown, fallback: string): string {
  return e instanceof HttpErrorResponse && typeof e.error?.error === 'string' ? e.error.error : fallback;
}
