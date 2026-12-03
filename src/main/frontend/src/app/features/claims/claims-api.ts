import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

/** A claim as the server returns it: amount with two decimals, date as yyyy-mm-dd. */
export interface Claim {
  id: number;
  personId: number;
  amount: string;
  date: string;
  note: string;
}

/** A claim as entered: a blank date takes the sheet's today. */
export interface ClaimInput {
  amount: string;
  date: string;
  note: string;
}

/** The claims endpoints of a sheet. */
@Injectable({ providedIn: 'root' })
export class ClaimsApi {
  private readonly http = inject(HttpClient);

  private sheet(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}`;
  }

  /** Every claim on the sheet, newest first. */
  list(sheetId: string): Observable<Claim[]> {
    return this.http.get<Claim[]>(`${this.sheet(sheetId)}/claims`);
  }

  add(sheetId: string, personId: number, claim: ClaimInput): Observable<Claim> {
    return this.http.post<Claim>(`${this.sheet(sheetId)}/people/${personId}/claims`, claim);
  }

  update(sheetId: string, id: number, claim: ClaimInput): Observable<Claim> {
    return this.http.put<Claim>(`${this.sheet(sheetId)}/claims/${id}`, claim);
  }
}

const AMOUNT = /^\d{1,12}(\.\d{1,2})?$/;

/** Whether an entered amount is 0.00 or more with up to two decimals. */
export function validAmount(amount: string): boolean {
  return AMOUNT.test(amount.trim());
}

/** An amount ("12.5", "3.40") in whole cents, so sums stay exact. */
export function toCents(amount: string): number {
  const [whole, frac = ''] = amount.trim().split('.');
  return Number(whole) * 100 + Number((frac + '00').slice(0, 2));
}

/** Whole cents shown with two decimals. */
export function formatCents(cents: number): string {
  const whole = Math.floor(cents / 100);
  const frac = String(cents % 100).padStart(2, '0');
  return `${whole}.${frac}`;
}
