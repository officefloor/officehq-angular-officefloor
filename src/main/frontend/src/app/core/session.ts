import { Injectable, computed, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { Observable, map, of, catchError } from 'rxjs';
import { SheetApi, SheetInfo } from './sheet-api';
import type { LateTerms } from '../features/claims/claim-due';

/**
 * Who is signed in (a typed name, no password), which sheet is active and that sheet's today.
 * Everything else in the app is kept per sheet, so features read `sheetId()`, `user()` and
 * `today()` from here. Every date-dependent decision and every default date uses `today()` — the
 * sheet's today — never the browser's clock.
 */
/** The floor a sheet starts with. */
export const DEFAULT_FLOOR = '1.00';
/** The terms (days) a sheet starts with. */
export const DEFAULT_TERMS = '14';
/** The late percent a sheet starts with. */
export const DEFAULT_LATE_PCT = '0.00';

@Injectable({ providedIn: 'root' })
export class Session {
  private readonly api = inject(SheetApi);
  private readonly userState = signal<string | null>(null);
  private readonly sheetState = signal<string | null>(null);
  private readonly todayState = signal<string | null>(null);
  private readonly loadsState = signal(0);
  private readonly floorState = signal(DEFAULT_FLOOR);
  private readonly latePctState = signal(DEFAULT_LATE_PCT);
  private readonly policyDateState = signal<string | null>(null);
  private readonly capState = signal<string | null>(null);
  private loadSeq = 0;

  readonly user = this.userState.asReadonly();
  readonly sheetId = this.sheetState.asReadonly();
  /** The active sheet's today (yyyy-mm-dd), null until it has been read from the store. */
  readonly today = this.todayState.asReadonly();
  readonly signedIn = computed(() => this.userState() !== null);
  /** Bumped every time a sheet is (re-)loaded, so features re-read their data from the store. */
  readonly loads = this.loadsState.asReadonly();
  /** The active sheet's floor (two decimals): the least a claim's live due can be. */
  readonly floor = this.floorState.asReadonly();
  /** The active sheet's late percent (two decimals), charged per full 30 days a claim is overdue. */
  readonly latePct = this.latePctState.asReadonly();
  /** The active sheet's cap (two decimals) on a person's due-total; null: none. */
  readonly cap = this.capState.asReadonly();
  /** The cap in cents; null: none. */
  readonly capCents = computed(() => {
    const cap = this.capState();
    return cap === null ? null : Math.round(Number(cap) * 100);
  });
  /** What a late charge follows: the sheet's today and late percent. */
  readonly late = computed<LateTerms>(() => ({
    today: this.todayState(),
    pct: this.latePctState(),
    policyDate: this.policyDateState(),
  }));

  signIn(name: string): boolean {
    const trimmed = name.trim();
    if (!trimmed) return false;
    this.userState.set(trimmed);
    return true;
  }

  /** Load a sheet by id, re-reading it from the store. Emits null on success, else an error. */
  loadSheet(id: string): Observable<string | null> {
    const trimmed = id.trim();
    if (!trimmed) return of('Enter a sheet id.');
    const seq = ++this.loadSeq;
    this.todayState.set(null);
    this.floorState.set(DEFAULT_FLOOR);
    this.latePctState.set(DEFAULT_LATE_PCT);
    this.policyDateState.set(null);
    this.capState.set(null);
    return this.api.load(trimmed).pipe(
      map((sheet) => {
        if (seq === this.loadSeq) {
          this.apply(sheet);
          this.loadsState.update((n) => n + 1);
        }
        return null;
      }),
      catchError((e: unknown) => of(seq === this.loadSeq ? errorText(e) : null)),
    );
  }

  /** Change the active sheet's today. Emits null on success, else an error. */
  setToday(date: string): Observable<string | null> {
    const id = this.sheetState();
    if (!id) return of('Load a sheet first.');
    const trimmed = date.trim();
    if (!trimmed) return of('Enter a date.');
    const seq = this.loadSeq;
    return this.api.setToday(id, trimmed).pipe(
      map((sheet) => {
        if (seq === this.loadSeq) this.apply(sheet);
        return null;
      }),
      catchError((e: unknown) => of(errorText(e))),
    );
  }

  /** The floor as read from (or just saved to) the store. */
  setFloor(floor: string): void {
    this.floorState.set(floor);
  }

  /** The late percent as read from (or just saved to) the store. */
  setLatePct(pct: string): void {
    this.latePctState.set(pct);
  }

  /** The policy date as read from (or just saved to) the store; null: the sheet's today. */
  setPolicyDate(date: string | null): void {
    this.policyDateState.set(date);
  }

  /** The cap as read from (or just saved to) the store; null: none. */
  setCap(cap: string | null): void {
    this.capState.set(cap);
  }

  private apply(sheet: SheetInfo): void {
    this.sheetState.set(sheet.id);
    this.todayState.set(sheet.today);
  }
}

export function errorText(e: unknown): string {
  if (e instanceof HttpErrorResponse) {
    const body = e.error as { error?: unknown } | null;
    if (body && typeof body.error === 'string') return body.error;
  }
  return 'Something went wrong. Try again.';
}
