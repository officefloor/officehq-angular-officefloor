import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { dueCents, flooredDueCents, hundredths } from '../rates/rates-store';

export interface Claim {
  id: number;
  personId: number;
  /** The amount with two decimals, as the store holds it. */
  amount: string;
  /** yyyy-mm-dd */
  date: string;
  note: string;
  status: ClaimStatus;
  /** Given when the claim is opened (1, 2, ... on the sheet; with period numbering on, <period>-1, ... or X-1, ...); null for a draft (or a draft that was voided); a voided claim keeps its number. */
  number: string | null;
  /** The due with two decimals fixed when the claim was settled; null while its due is live. */
  settledDue: string | null;
  /** The signed-in user who opened the claim; null until it is opened. They may not settle it. */
  openedBy: string | null;
  /** Whether the person's last statement binds the claim to a figure. */
  stated: boolean;
  /** The figure with two decimals a statement bound the claim to; null when not stated or bound with none (n/a). */
  statedDue: string | null;
  /** The number of the settled claim a correction (a negative amount) corrects; null for any other claim. */
  corrects: string | null;
}

/** Whether the claim is a correction: its amount is below zero. */
export function isCorrection(claim: Claim): boolean {
  return claim.amount.startsWith('-') && hundredths(claim.amount) < 0n;
}

/**
 * DRAFT when added; DRAFT -> OPEN -> SETTLED, and DRAFT, OPEN or PENDING -> VOID. A clerk settling a
 * claim above the clerk limit leaves it PENDING; a steward approves it (SETTLED) or rejects it (OPEN).
 */
export type ClaimStatus = 'DRAFT' | 'OPEN' | 'PENDING' | 'SETTLED' | 'VOID';

/** A status change asked for on the screen. */
export type ClaimAction = 'open' | 'settle' | 'void' | 'approve' | 'reject';

/** Whether a claim in this status is open or waiting on a steward: live, it goes overdue and is held. */
export function isOpenStatus(status: ClaimStatus): boolean {
  return status === 'OPEN' || status === 'PENDING';
}

/** Whether a claim in this status counts toward claimed, due and every total. */
export function counts(status: ClaimStatus): boolean {
  return isOpenStatus(status) || status === 'SETTLED';
}

/** Whether a statement binds the claim's figure now: stated, and not pending (a pending claim shows its live figure). */
export function isBound(claim: Claim): boolean {
  return claim.stated && claim.status !== 'PENDING';
}

/**
 * Whether a claim counts in the live totals (claimed, due-total, the sheet's totals, a period's
 * total) when its person is or is not on hold: a held person's open claims do not.
 */
export function countsLive(claim: Claim, held: ReadonlySet<number>): boolean {
  return claim.status === 'SETTLED' || (isOpenStatus(claim.status) && !held.has(claim.personId));
}

/**
 * A claim's figure in cents: fixed when it was settled, else the figure a statement bound it to,
 * otherwise its live due at the given rate (hundredths of a percent); null when it has none.
 */
export function figureCents(claim: Claim, rate: bigint | null, floorCents: bigint, halfUp = false): bigint | null {
  if (claim.settledDue !== null) return hundredths(claim.settledDue);
  if (isBound(claim)) return claim.statedDue === null ? null : hundredths(claim.statedDue);
  if (rate === null) return null;
  // A correction's due has no floor.
  return isCorrection(claim)
    ? dueCents(hundredths(claim.amount), rate, halfUp)
    : flooredDueCents(hundredths(claim.amount), rate, floorCents, halfUp);
}

/**
 * A claim's due-by (yyyy-mm-dd): its date plus the terms in whole days. Worked out on the calendar
 * alone (days since 1970-01-01, proleptic Gregorian), never the clock.
 */
export function dueBy(date: string, terms: number): string {
  const [y, m, d] = date.split('-').map(Number);
  return civil(daysFromCivil(y, m, d) + terms);
}

/** Whether a claim is overdue on the sheet's today: open, with its due-by before today. */
export function isOverdue(claim: Claim, terms: number, today: string | null): boolean {
  return isOpenStatus(claim.status) && today !== null && dueBy(claim.date, terms) < today;
}

/**
 * What a late charge needs: the sheet's terms, its today and its late percent in hundredths; and how
 * a claim's live figures round: half up when `halfUp` says so (see roundsHalfUp), else half to even.
 */
export interface LateTerms {
  terms: number;
  today: string | null;
  latePct: bigint;
  halfUp: (claim: Claim) => boolean;
}

/**
 * Whether the claim's live figures round half up: when the date it rounds by is before the policy
 * date (blank for the sheet's today). A correction rounds by the date of the settled claim of its
 * person it corrects (found among `ofPerson`), not its own.
 */
export function roundsHalfUp(claim: Claim, ofPerson: readonly Claim[], policyDate: string, today: string | null): boolean {
  const policy = policyDate || today;
  if (!policy) return false;
  let date = claim.date;
  if (isCorrection(claim) && claim.corrects !== null) {
    const corrected = ofPerson.find((c) => c.number === claim.corrects && c.status === 'SETTLED');
    if (corrected) date = corrected.date;
  }
  return date < policy;
}

/**
 * The late charge on a claim in cents: for an overdue claim, the late percent of its figure for every
 * full 30 days it is overdue, rounded half to even like a due; 0 otherwise. A settled claim's figure
 * already holds the charge frozen in when it was settled. Never bound by a statement.
 */
export function lateCents(claim: Claim, figure: bigint | null, late: LateTerms): bigint {
  if (figure === null || claim.settledDue !== null || late.today === null || !isOpenStatus(claim.status)) return 0n;
  if (isCorrection(claim)) return 0n; // a correction never takes a late charge
  const [y, m, d] = claim.date.split('-').map(Number);
  const [ty, tm, td] = late.today.split('-').map(Number);
  const overdueDays = daysFromCivil(ty, tm, td) - (daysFromCivil(y, m, d) + late.terms);
  if (overdueDays <= 0) return 0n;
  const periods = BigInt(Math.floor(overdueDays / 30));
  return dueCents(figure * periods, late.latePct, late.halfUp(claim));
}

/** What the claim is due in cents: its figure plus its late charge; null when it has no figure. */
export function claimDueCents(claim: Claim, rate: bigint | null, floorCents: bigint, late: LateTerms): bigint | null {
  const figure = figureCents(claim, rate, floorCents, late.halfUp(claim));
  return figure === null ? null : figure + lateCents(claim, figure, late);
}

function daysFromCivil(y: number, m: number, d: number): number {
  const yy = m <= 2 ? y - 1 : y;
  const era = Math.floor(yy / 400);
  const yoe = yy - era * 400;
  const doy = Math.floor((153 * (m + (m > 2 ? -3 : 9)) + 2) / 5) + d - 1;
  const doe = yoe * 365 + Math.floor(yoe / 4) - Math.floor(yoe / 100) + doy;
  return era * 146097 + doe - 719468;
}

function civil(days: number): string {
  const z = days + 719468;
  const era = Math.floor(z / 146097);
  const doe = z - era * 146097;
  const yoe = Math.floor((doe - Math.floor(doe / 1460) + Math.floor(doe / 36524) - Math.floor(doe / 146096)) / 365);
  const doy = doe - (365 * yoe + Math.floor(yoe / 4) - Math.floor(yoe / 100));
  const mp = Math.floor((5 * doy + 2) / 153);
  const d = doy - Math.floor((153 * mp + 2) / 5) + 1;
  const m = mp < 10 ? mp + 3 : mp - 9;
  const y = yoe + era * 400 + (m <= 2 ? 1 : 0);
  return `${String(y).padStart(4, '0')}-${String(m).padStart(2, '0')}-${String(d).padStart(2, '0')}`;
}

export interface ClaimValues {
  amount: string;
  /** Blank for the sheet's today. */
  date: string;
  note: string;
  /** The number of the settled claim a correction corrects; blank for none. */
  corrects: string;
}

/** An amount with at most two decimals; a negative one is a correction. */
export const AMOUNT = /^-?\d+(\.\d{1,2})?$/;

/** A claim number: digits only. */
export const NUMBER = /^(\d+|\S.*-\d+)$/;

/** An amount in whole cents, so sums never pick up floating-point error. */
function cents(amount: string): number {
  const negative = amount.startsWith('-');
  const [whole, frac = ''] = (negative ? amount.slice(1) : amount).split('.');
  const abs = Number(whole) * 100 + Number((frac + '00').slice(0, 2));
  return negative ? -abs : abs;
}

/** Whole cents as an amount with two decimals. */
export function money(total: number): string {
  const abs = Math.abs(total);
  return `${total < 0 ? '-' : ''}${Math.floor(abs / 100)}.${String(abs % 100).padStart(2, '0')}`;
}

/** The claims on the active sheet, newest first, as the store holds them. */
@Injectable({ providedIn: 'root' })
export class ClaimsStore {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  readonly claims = signal<Claim[]>([]);
  /** The ids of the claims selected for a bulk action. */
  readonly selected = signal<ReadonlySet<number>>(new Set());
  /** Counts loads, so a slow answer for a sheet loaded before never overwrites a newer one. */
  private loads = 0;

  /** Each person's claims, newest first. */
  readonly byPerson = computed(() => {
    const map = new Map<number, Claim[]>();
    for (const c of this.claims()) {
      const list = map.get(c.personId);
      if (list) list.push(c);
      else map.set(c.personId, [c]);
    }
    return map;
  });

  /** The people on hold; the people store keeps it in step with the people it holds. */
  readonly held = signal<ReadonlySet<number>>(new Set());

  /** Each person's claimed, in cents: only open and settled claims count, and a held person's open claims do not. */
  readonly claimedCents = computed(() => {
    const map = new Map<number, number>();
    const held = this.held();
    for (const c of this.claims()) {
      if (countsLive(c, held)) map.set(c.personId, (map.get(c.personId) ?? 0) + cents(c.amount));
    }
    return map;
  });

  /** Everyone's claimed added up, with two decimals. */
  readonly total = computed(() => money([...this.claimedCents().values()].reduce((a, b) => a + b, 0)));

  claimed(personId: number): string {
    return money(this.claimedCents().get(personId) ?? 0);
  }

  /** Re-reads the claims of a sheet from the store. */
  async load(sheetId: string): Promise<void> {
    const load = ++this.loads;
    this.claims.set([]);
    this.selected.set(new Set());
    const claims = await firstValueFrom(
      this.http.get<Claim[]>(`/api/sheets/${encodeURIComponent(sheetId)}/claims`),
    );
    if (load === this.loads) this.claims.set(claims);
  }

  async add(personId: number, values: ClaimValues): Promise<void> {
    const { sheetId, user } = this.context();
    const claim = await this.send(
      this.http.post<Claim>(
        `/api/sheets/${encodeURIComponent(sheetId)}/people/${personId}/claims`,
        { user, ...values },
      ),
    );
    if (this.session.sheetId() === sheetId) this.claims.update((list) => [claim, ...list]);
  }

  async edit(id: number, values: ClaimValues): Promise<void> {
    const { sheetId, user } = this.context();
    const claim = await this.send(
      this.http.put<Claim>(`/api/sheets/${encodeURIComponent(sheetId)}/claims/${id}`, { user, ...values }),
    );
    if (this.session.sheetId() === sheetId) {
      this.claims.update((list) => list.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /**
   * Opens, settles, voids, approves or rejects (with a reason) a claim; the store refuses a change its
   * status, or the user's role, does not allow.
   */
  async changeStatus(id: number, action: ClaimAction, reason?: string): Promise<void> {
    const { sheetId, user } = this.context();
    const claim = await this.send(
      this.http.put<Claim>(`/api/sheets/${encodeURIComponent(sheetId)}/claims/${id}/status`, { user, action, reason }),
    );
    if (this.session.sheetId() === sheetId) {
      this.claims.update((list) => list.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /**
   * Moves a draft, open or pending claim to another person (a steward only): it keeps its number and
   * date, loses any figure a statement bound it to, and is listed as its new person's newest claim.
   */
  async reassign(id: number, personId: number): Promise<void> {
    const { sheetId, user } = this.context();
    const claim = await this.send(
      this.http.put<Claim>(`/api/sheets/${encodeURIComponent(sheetId)}/claims/${id}/person`, { user, personId }),
    );
    if (this.session.sheetId() === sheetId) {
      this.claims.update((list) => [claim, ...list.filter((c) => c.id !== claim.id)]);
    }
  }

  /** Selects or unselects a claim for a bulk action. */
  select(id: number, on: boolean): void {
    this.selected.update((set) => {
      const next = new Set(set);
      if (on) next.add(id);
      else next.delete(id);
      return next;
    });
  }

  /**
   * Opens the selected claims together: each that can be opened is opened and numbered in list
   * order; each that cannot is left as it is. The selection is cleared once the store has answered.
   */
  async bulkOpen(): Promise<{ opened: number; refused: number }> {
    const { sheetId, user } = this.context();
    const claimIds = [...this.selected()];
    if (!claimIds.length) throw new Error('Select the claims to open.');
    const result = await this.send(
      this.http.post<{ opened: number; refused: number; claims: Claim[] }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/bulk-open`,
        { user, claimIds },
      ),
    );
    if (this.session.sheetId() === sheetId) {
      const byId = new Map(result.claims.map((c) => [c.id, c]));
      this.claims.update((list) => list.map((c) => byId.get(c.id) ?? c));
      this.selected.set(new Set());
    }
    return { opened: result.opened, refused: result.refused };
  }

  /** Takes in a claim the store has just added (by a quick-add), newest first. */
  added(claim: Claim): void {
    this.claims.update((list) => [claim, ...list]);
  }

  /** Takes in a person's claims as the store holds them now (after a statement rebound them). */
  replacePerson(personId: number, claims: Claim[]): void {
    const byId = new Map(claims.map((c) => [c.id, c]));
    this.claims.update((list) => list.map((c) => (c.personId === personId ? (byId.get(c.id) ?? c) : c)));
  }

  private context(): { sheetId: string; user: string } {
    const sheetId = this.session.sheetId();
    const user = this.session.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    return { sheetId, user };
  }

  /** Sends a change; a refusal becomes an Error carrying the server's reason. */
  private async send<T>(request: Observable<T>): Promise<T> {
    try {
      return await firstValueFrom(request);
    } catch (e) {
      const reason = e instanceof HttpErrorResponse ? (e.error as { error?: unknown } | null)?.error : null;
      throw new Error(typeof reason === 'string' ? reason : 'The change could not be saved.');
    }
  }
}
