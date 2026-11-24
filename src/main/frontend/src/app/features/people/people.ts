import { HttpClient } from '@angular/common/http';
import { Injectable, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

export type Grade = 'A' | 'B' | 'C';
export const GRADES: readonly Grade[] = ['A', 'B', 'C'];

export interface Person {
  id: number;
  name: string;
  grade: Grade;
}

/** The active sheet's people, in the order they were added; re-read on every sheet load. */
@Injectable({ providedIn: 'root' })
export class People {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private seq = 0;

  readonly list = signal<Person[]>([]);

  constructor() {
    effect(() => {
      const id = this.session.sheetId();
      this.session.loads();
      void this.reload(id);
    });
  }

  private url(sheet: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}/people`;
  }

  private async reload(sheet: string | null): Promise<void> {
    const seq = ++this.seq;
    this.list.set([]);
    if (!sheet) return;
    try {
      const people = await firstValueFrom(this.http.get<Person[]>(this.url(sheet)));
      if (seq === this.seq) this.list.set(people);
    } catch {
      /* the list stays empty; the next load tries again */
    }
  }

  async add(name: string, grade: string): Promise<void> {
    const sheet = this.requireSheet();
    const p = await firstValueFrom(
      this.http.post<Person>(this.url(sheet), { name, grade, user: this.session.user() ?? '' }),
    );
    if (this.session.sheetId() === sheet) {
      this.list.update((l) => (l.some((x) => x.id === p.id) ? l : [...l, p]));
    }
  }

  async edit(id: number, name: string, grade: string): Promise<void> {
    const sheet = this.requireSheet();
    const p = await firstValueFrom(
      this.http.put<Person>(`${this.url(sheet)}/${id}`, {
        name,
        grade,
        user: this.session.user() ?? '',
      }),
    );
    if (this.session.sheetId() === sheet) {
      this.list.update((l) => l.map((x) => (x.id === p.id ? p : x)));
    }
  }

  private requireSheet(): string {
    const sheet = this.session.sheetId();
    if (!sheet) throw new Error('No sheet loaded.');
    return sheet;
  }
}
