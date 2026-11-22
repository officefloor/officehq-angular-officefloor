import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Rate, dueCents, rateOn } from './rates.service';

export interface Claim {
  id: string;
  personId: string;
  /** Two decimals, e.g. "10.50". */
  amount: string;
  /** yyyy-mm-dd */
  date: string;
  note: string;
  status: ClaimStatus;
  /** The number the claim got when opened (kept when voided, never reused); '' for a claim never opened. */
  number: string;
  /** The due fixed when settled (two decimals); '' when not settled or no rate applied then. */
  settledDue: string;
  /** The user who opened the claim; '' when it was never opened. */
  openedBy: string;
  /** Whether the person's last statement bound the claim to `statedDue`. */
  stated: boolean;
  /** The figure a statement bound the claim to (two decimals); '' when not bound, or bound at n/a. */
  statedDue: string;
}

/** DRAFT when added; DRAFT -> OPEN -> SETTLED, and DRAFT or OPEN -> VOID. */
export type ClaimStatus = 'DRAFT' | 'OPEN' | 'SETTLED' | 'VOID';
export type ClaimAction = 'open' | 'settle' | 'void';

/** Only OPEN and SETTLED claims count toward claimed, due-total and every total. */
export function counts(c: Claim): boolean {
  return c.status === 'OPEN' || c.status === 'SETTLED';
}

/** Whether the claim counts in live totals: it counts, and is not OPEN while its person is on hold. */
export function countsLive(c: Claim, held: boolean): boolean {
  return counts(c) && !(held && c.status === 'OPEN');
}

export interface ClaimFields {
  amount: string;
  /** Blank takes the sheet's today. */
  date: string;
  note: string;
}

/** An amount 0.00 or more with at most two decimals. */
export const AMOUNT_PATTERN = /^(\d{1,12}(\.\d{0,2})?|\.\d{1,2})$/;

/** An amount ("12.3") in whole cents, so sums are exact. */
export function toCents(amount: string): number {
  const [whole, frac = ''] = amount.trim().split('.');
  return Number(whole || '0') * 100 + Number((frac + '00').slice(0, 2));
}

/** Whole cents shown with two decimals. */
export function formatCents(cents: number): string {
  const whole = Math.floor(cents / 100);
  const frac = String(cents % 100).padStart(2, '0');
  return `${whole}.${frac}`;
}

/**
 * A claim's due figure in whole cents: the figure fixed when it was settled, otherwise the figure
 * the person's last statement bound it to, otherwise at the rate of the person's grade (`rates`)
 * in force on the claim's date, at least the sheet's floor (`floorCents`); null (n/a) when none is.
 * A fixed figure (settled or statement-bound) is not floored again.
 */
export function claimDueCents(c: Claim, rates: readonly Rate[], floorCents: number): number | null {
  if (c.status === 'SETTLED' && c.settledDue) return toCents(c.settledDue);
  if (c.stated) return c.statedDue ? toCents(c.statedDue) : null;
  const rate = rateOn(rates, c.date);
  return rate === null ? null : Math.max(dueCents(toCents(c.amount), rate), floorCents);
}

/** A claim's due-by (yyyy-mm-dd): its date plus the terms (days). */
export function dueBy(c: Claim, terms: number): string {
  const [y, m, d] = c.date.split('-').map(Number);
  return new Date(Date.UTC(y, m - 1, d + terms)).toISOString().slice(0, 10);
}

/** Whether the claim is overdue: OPEN and its due-by is before the sheet's today. */
export function isOverdue(c: Claim, terms: number, today: string): boolean {
  return c.status === 'OPEN' && !!today && dueBy(c, terms) < today;
}

/** Whether the claim keeps a figure that does not follow the rates: fixed when settled, or bound by a statement. */
export function hasFrozenDue(c: Claim): boolean {
  return (c.status === 'SETTLED' && !!c.settledDue) || (c.stated && !!c.statedDue);
}

/** The claims on a sheet, read from and written to the store. */
@Injectable({ providedIn: 'root' })
export class ClaimsService {
  private readonly http = inject(HttpClient);

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}`;
  }

  /** Every claim on the sheet, newest first. */
  list(sheetId: string): Promise<Claim[]> {
    return firstValueFrom(this.http.get<Claim[]>(`${this.base(sheetId)}/claims`));
  }

  add(sheetId: string, personId: string, user: string, f: ClaimFields): Promise<Claim> {
    return firstValueFrom(
      this.http.post<Claim>(`${this.base(sheetId)}/people/${encodeURIComponent(personId)}/claims`, { user, ...f }),
    );
  }

  update(sheetId: string, claimId: string, user: string, f: ClaimFields): Promise<Claim> {
    return firstValueFrom(
      this.http.put<Claim>(`${this.base(sheetId)}/claims/${encodeURIComponent(claimId)}`, { user, ...f }),
    );
  }

  /** Open, settle or void a claim; refused by the store when its status does not allow it. */
  changeStatus(sheetId: string, claimId: string, user: string, action: ClaimAction): Promise<Claim> {
    return firstValueFrom(
      this.http.put<Claim>(`${this.base(sheetId)}/claims/${encodeURIComponent(claimId)}/status`, { user, action }),
    );
  }
}
