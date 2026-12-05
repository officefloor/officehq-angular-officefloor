import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { cents } from './claims';

/** A person's opening balance for a period: what pastes have added to their carried figure for it. */
export interface Opening {
  personId: string;
  periodId: string;
  /** Two decimals, 0.00 or more. */
  amount: string;
}

/** The sheet's opening balances: amounts pasted onto people's carried figures, by period. */
@Injectable({ providedIn: 'root' })
export class Openings {
  private readonly http = inject(HttpClient);

  readonly list = signal<Opening[]>([]);

  /** Each person's opening in cents, by person id then period id. */
  readonly byPerson = computed(() => {
    const out = new Map<string, Map<string, number>>();
    for (const o of this.list()) {
      const periods = out.get(o.personId) ?? new Map<string, number>();
      periods.set(o.periodId, (periods.get(o.periodId) ?? 0) + cents(o.amount));
      out.set(o.personId, periods);
    }
    return out;
  });

  /** Reads a sheet's opening balances from the store (without showing them). */
  fetch(sheetId: string, user: string): Promise<Opening[]> {
    return firstValueFrom(
      this.http.get<Opening[]>(`/api/sheets/${encodeURIComponent(sheetId)}/openings`, { headers: headers(user) }),
    );
  }

  /** Pastes lines of name,period,amount; resolves to how many went through; rejects (and changes nothing) when refused. */
  async importOpenings(sheetId: string, user: string, text: string): Promise<number> {
    const result = await firstValueFrom(
      this.http.post<{ done: number }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/openings/import`,
        { text },
        { headers: headers(user) },
      ),
    );
    this.list.set(await this.fetch(sheetId, user));
    return result.done;
  }
}

function headers(user: string): HttpHeaders {
  return new HttpHeaders({ 'X-User': user });
}
