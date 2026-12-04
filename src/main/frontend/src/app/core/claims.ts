import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

export interface Claim {
  id: string;
  personId: string;
  /** Two decimals, e.g. "10.00". */
  amount: string;
  /** yyyy-mm-dd */
  date: string;
  note: string;
}

export interface ClaimFields {
  amount: string;
  /** Blank takes the sheet's today. */
  date: string;
  note: string;
}

/** An amount of 0.00 or more with up to two decimals. */
export const AMOUNT_PATTERN = /^\d+(\.\d{1,2})?$/;

/** An amount ("12.5", "3.40") in whole cents. */
export function cents(amount: string): number {
  const [whole, frac = ''] = amount.trim().split('.');
  return Number(whole) * 100 + Number((frac + '00').slice(0, 2));
}

/** Whole cents as an amount with two decimals. */
export function money(c: number): string {
  return `${Math.floor(c / 100)}.${String(c % 100).padStart(2, '0')}`;
}

/** The claims on the active sheet, newest first. */
@Injectable({ providedIn: 'root' })
export class Claims {
  private readonly http = inject(HttpClient);

  readonly list = signal<Claim[]>([]);

  /** Each person's claimed, in cents, by person id. */
  readonly claimedByPerson = computed(() => {
    const out = new Map<string, number>();
    for (const c of this.list()) out.set(c.personId, (out.get(c.personId) ?? 0) + cents(c.amount));
    return out;
  });

  /** Everyone's claimed added up, in cents. */
  readonly total = computed(() => this.list().reduce((s, c) => s + cents(c.amount), 0));

  /** Reads a sheet's claims from the store (without showing them). */
  fetch(sheetId: string, user: string): Promise<Claim[]> {
    return firstValueFrom(
      this.http.get<Claim[]>(`/api/sheets/${encodeURIComponent(sheetId)}/claims`, {
        headers: headers(user),
      }),
    );
  }

  /** Adds a claim to a person; rejects (and changes nothing) when refused. */
  async add(sheetId: string, user: string, personId: string, f: ClaimFields): Promise<void> {
    const claim = await firstValueFrom(
      this.http.post<Claim>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${encodeURIComponent(personId)}/claims`,
        f,
        { headers: headers(user) },
      ),
    );
    this.list.update((l) => [claim, ...l]);
  }

  /** Saves a claim's amount, date and note; rejects (and changes nothing) when refused. */
  async edit(sheetId: string, user: string, id: string, f: ClaimFields): Promise<void> {
    const claim = await firstValueFrom(
      this.http.put<Claim>(
        `/api/sheets/${encodeURIComponent(sheetId)}/claims/${encodeURIComponent(id)}`,
        f,
        { headers: headers(user) },
      ),
    );
    this.list.update((l) => l.map((c) => (c.id === claim.id ? claim : c)));
  }
}

function headers(user: string): HttpHeaders {
  return new HttpHeaders({ 'X-User': user });
}
