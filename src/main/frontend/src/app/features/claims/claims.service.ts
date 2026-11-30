import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { formatCents, toCents } from './money';

export interface Claim {
  id: number;
  personId: number;
  /** Two decimals, e.g. "10.00". */
  amount: string;
  /** yyyy-mm-dd. */
  date: string;
  note: string;
}

export interface ClaimFields {
  amount: string;
  /** Blank takes the sheet's today. */
  date: string;
  note: string;
}

/** The claims on the active sheet, newest first; filled with the people when a sheet is loaded. */
@Injectable({ providedIn: 'root' })
export class Claims {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  readonly list = signal<Claim[]>([]);

  /** Each person's claims, newest first. */
  readonly byPerson = computed(() => {
    const out = new Map<number, Claim[]>();
    for (const c of [...this.list()].sort((a, b) => b.id - a.id)) {
      const l = out.get(c.personId);
      if (l) l.push(c);
      else out.set(c.personId, [c]);
    }
    return out;
  });

  /** Each person's claimed, in cents. */
  readonly claimedCents = computed(() => {
    const out = new Map<number, number>();
    for (const c of this.list()) out.set(c.personId, (out.get(c.personId) ?? 0) + toCents(c.amount));
    return out;
  });

  /** Everyone's claimed added up, with two decimals. */
  readonly total = computed(() => formatCents(this.list().reduce((s, c) => s + toCents(c.amount), 0)));

  claimed(personId: number): string {
    return formatCents(this.claimedCents().get(personId) ?? 0);
  }

  set(claims: Claim[]): void {
    this.list.set(claims);
  }

  async add(personId: number, f: ClaimFields): Promise<void> {
    const { user, sheetId } = this.context();
    const claim = await firstValueFrom(
      this.http.post<Claim>(`${this.base(sheetId)}/people/${personId}/claims`, { user, ...f }),
    );
    if (this.session.sheet()?.id === sheetId) this.list.update((l) => [claim, ...l]);
  }

  async edit(id: number, f: ClaimFields): Promise<void> {
    const { user, sheetId } = this.context();
    const claim = await firstValueFrom(this.http.put<Claim>(`${this.base(sheetId)}/claims/${id}`, { user, ...f }));
    if (this.session.sheet()?.id === sheetId) {
      this.list.update((l) => l.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}`;
  }

  private context(): { user: string; sheetId: string } {
    const user = this.session.user();
    const sheet = this.session.sheet();
    if (!user || !sheet) throw new Error('Load a sheet first.');
    return { user, sheetId: sheet.id };
  }
}
