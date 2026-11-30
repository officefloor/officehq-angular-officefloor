import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { Claim, Claims } from '../claims/claims.service';
import { Rate, Rates } from '../rates/rates.service';

export type Grade = 'A' | 'B' | 'C';
export const GRADES: readonly Grade[] = ['A', 'B', 'C'];

export interface Person {
  id: number;
  name: string;
  grade: Grade;
}

/** The people on the active sheet, in the order they were added. */
@Injectable({ providedIn: 'root' })
export class People {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly claims = inject(Claims);
  private readonly rates = inject(Rates);
  private request = 0;

  readonly list = signal<Person[]>([]);

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}/people`;
  }

  /** Re-read the active sheet's people, their claims and its rates from the store; empties them until they arrive. */
  async reload(): Promise<void> {
    const token = ++this.request;
    this.list.set([]);
    this.claims.set([]);
    this.rates.set([]);
    const sheet = this.session.sheet();
    if (!sheet) return;
    const res = await firstValueFrom(this.http.get<{ people: Person[]; claims: Claim[]; rates: Rate[] }>(this.base(sheet.id)));
    if (token === this.request && this.session.sheet()?.id === sheet.id) {
      this.claims.set(res.claims);
      this.rates.set(res.rates);
      this.list.set(res.people);
    }
  }

  async add(name: string, grade: Grade): Promise<void> {
    const { user, sheetId } = this.context();
    const person = await firstValueFrom(this.http.post<Person>(this.base(sheetId), { user, name, grade }));
    if (this.session.sheet()?.id === sheetId) this.list.update((l) => [...l, person]);
  }

  async edit(id: number, name: string, grade: Grade): Promise<void> {
    const { user, sheetId } = this.context();
    const person = await firstValueFrom(
      this.http.put<Person>(`${this.base(sheetId)}/${id}`, { user, name, grade }),
    );
    if (this.session.sheet()?.id === sheetId) {
      this.list.update((l) => l.map((p) => (p.id === person.id ? person : p)));
    }
  }

  private context(): { user: string; sheetId: string } {
    const user = this.session.user();
    const sheet = this.session.sheet();
    if (!user || !sheet) throw new Error('Load a sheet first.');
    return { user, sheetId: sheet.id };
  }
}
