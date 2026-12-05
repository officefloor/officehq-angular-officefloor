import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Claim, Claims } from './claims';

/** A claim template: a name, an amount (money with two decimals) and a note. */
export interface ClaimTemplate {
  name: string;
  amount: string;
  note: string;
}

/**
 * The sheet's claim templates, by name: each person's row adds a DRAFT claim with a template's amount and note
 * as they are at that moment.
 */
@Injectable({ providedIn: 'root' })
export class Templates {
  private readonly http = inject(HttpClient);
  private readonly claims = inject(Claims);

  /** The templates, by name. */
  readonly list = signal<ClaimTemplate[]>([]);

  /** Reads a sheet's templates from the store (without showing them). */
  async fetch(sheetId: string, user: string): Promise<ClaimTemplate[]> {
    return firstValueFrom(
      this.http.get<ClaimTemplate[]>(`/api/sheets/${encodeURIComponent(sheetId)}/templates`, {
        headers: headers(user),
      }),
    );
  }

  /** Saves a template, replacing one of the same name; rejects (and changes nothing) when refused. */
  async save(sheetId: string, user: string, t: ClaimTemplate): Promise<void> {
    const saved = await firstValueFrom(
      this.http.post<ClaimTemplate>(`/api/sheets/${encodeURIComponent(sheetId)}/templates`, t, {
        headers: headers(user),
      }),
    );
    this.list.update((l) =>
      [...l.filter((x) => x.name !== saved.name), saved].sort((a, b) => (a.name < b.name ? -1 : a.name > b.name ? 1 : 0)),
    );
  }

  /** Adds a DRAFT claim to a person from the named template; rejects (and changes nothing) when refused. */
  async addClaim(sheetId: string, user: string, personId: string, template: string): Promise<void> {
    const claim = await firstValueFrom(
      this.http.post<Claim>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${encodeURIComponent(personId)}/template-claims`,
        { template },
        { headers: headers(user) },
      ),
    );
    this.claims.list.update((l) => [claim, ...l]);
  }
}

function headers(user: string): HttpHeaders {
  return new HttpHeaders({ 'X-User': user });
}
