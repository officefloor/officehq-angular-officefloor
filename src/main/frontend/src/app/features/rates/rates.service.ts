import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

export interface Rate {
  grade: string;
  /** A percent with two decimals, e.g. "12.50". */
  rate: string;
}

/** The rate of each grade on the active sheet; filled with the people when a sheet is loaded. */
@Injectable({ providedIn: 'root' })
export class Rates {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  readonly list = signal<Rate[]>([]);

  /** Each grade's rate; a grade with no rate is absent. */
  readonly byGrade = computed(() => new Map(this.list().map((r) => [r.grade, r.rate])));

  set(rates: Rate[]): void {
    this.list.set(rates);
  }

  /** Set a grade's rate. Rejects when the store refuses it. */
  async save(grade: string, rate: string): Promise<void> {
    const user = this.session.user();
    const sheet = this.session.sheet();
    if (!user || !sheet) throw new Error('Load a sheet first.');
    const saved = await firstValueFrom(
      this.http.put<Rate>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/rates/${encodeURIComponent(grade)}`,
        { user, rate },
      ),
    );
    if (this.session.sheet()?.id === sheet.id) {
      this.list.update((l) => [...l.filter((r) => r.grade !== saved.grade), saved]);
    }
  }
}
