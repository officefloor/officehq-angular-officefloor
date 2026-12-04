import { Injectable, computed, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { Observable, forkJoin, map, of, catchError, defer, from, switchMap, firstValueFrom } from 'rxjs';
import { ColumnsApi } from './columns-api';
import { SheetApi, SheetInfo } from './sheet-api';
import { DEFAULT_LOCALE, Locale, LocaleApi } from './locale-api';
import type { FloorOn, LateTerms } from '../features/claims/claim-due';
import { DatedValue, valueOn } from '../features/settings/settings-api';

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
  private readonly localeApi = inject(LocaleApi);
  private readonly localeState = signal<Locale>(DEFAULT_LOCALE);
  private readonly columnsApi = inject(ColumnsApi);
  private readonly hiddenColumnsState = signal<ReadonlySet<string>>(new Set());
  /** The column saves not yet answered, in order: a load of the sheet waits for them. */
  private columnSaves: Promise<unknown> = Promise.resolve();
  private readonly userState = signal<string | null>(null);
  private readonly sheetState = signal<string | null>(null);
  private readonly todayState = signal<string | null>(null);
  private readonly archivedState = signal(false);
  private readonly lastBatchState = signal<number | null>(null);
  private readonly loadsState = signal(0);
  private readonly floorState = signal(DEFAULT_FLOOR);
  private readonly latePctState = signal(DEFAULT_LATE_PCT);
  private readonly policyDateState = signal<string | null>(null);
  private readonly capState = signal<string | null>(null);
  private readonly potState = signal<string | null>(null);
  private readonly reviewSlaState = signal<string | null>(null);
  private readonly pendingSlaState = signal<string | null>(null);
  private readonly scoreMidState = signal<string | null>(null);
  private readonly scoreHighState = signal<string | null>(null);
  private readonly fiscalStartMonthState = signal(1);
  private readonly parentState = signal<string | null>(null);
  private readonly inheritedChangesState = signal(0);
  private readonly datedState = signal<Record<string, DatedValue[]>>({});
  private readonly policyVersionsState = signal<readonly (string | null)[]>([]);
  private readonly asOfState = signal<string | null>(null);
  private readonly previewState = signal<string | null>(null);
  private loadSeq = 0;
  /** Whether a load of the sheet is in flight. */
  private loading = false;
  /** For each feature's read, the load (`loads()`) it last came back for. */
  private readonly reads = new Map<string, number>();
  private waiters: { keys: readonly string[]; run: () => void }[] = [];

  readonly user = this.userState.asReadonly();
  readonly sheetId = this.sheetState.asReadonly();
  /**
   * The date every figure on this screen is worked out on (yyyy-mm-dd): the preview date while one is set,
   * else the active sheet's today; null until the sheet has been read from the store.
   */
  readonly today = computed(() => (this.todayState() === null ? null : (this.previewState() ?? this.todayState())));
  /** The active sheet's real today (yyyy-mm-dd), null until read: every change and every default date uses it. */
  readonly realToday = this.todayState.asReadonly();
  /**
   * The date this user's screen previews the sheet as if it were its today (yyyy-mm-dd), null: none. While set,
   * every figure is shown as of that date over the sheet's current records; changes still use the real today.
   */
  readonly preview = this.previewState.asReadonly();
  /** Whether the active sheet is archived: it stays visible and every change to it is refused. */
  readonly archived = this.archivedState.asReadonly();
  /** The number of the active sheet's last settle batch (bulk settle that settled any); null when none. */
  readonly lastBatch = this.lastBatchState.asReadonly();
  /**
   * The date this user's screen shows the sheet as of (yyyy-mm-dd), null: as it is now. While set, every
   * read is of the sheet as it stood at the end of that date (its today standing in as the sheet's today),
   * and the server refuses every change.
   */
  readonly asOf = this.asOfState.asReadonly();
  /** The signed-in user's locale on the active sheet: the figures the screen shows are in it. */
  readonly locale = this.localeState.asReadonly();
  /** The people-list columns the signed-in user has switched off on the active sheet. */
  readonly hiddenColumns = this.hiddenColumnsState.asReadonly();
  readonly signedIn = computed(() => this.userState() !== null);
  /** Bumped every time a sheet is (re-)loaded, so features re-read their data from the store. */
  readonly loads = this.loadsState.asReadonly();
  /** The active sheet's floor (two decimals): the least a claim's live due can be. */
  readonly floor = this.floorState.asReadonly();
  /** The active sheet's late percent (two decimals), charged per full 30 days a claim is overdue. */
  readonly latePct = this.latePctState.asReadonly();
  /** The active sheet's cap (two decimals) on a person's due-total in force on its today; null: none. */
  readonly cap = computed(() => {
    const dated = valueOn(this.datedState()['cap'], this.today());
    return dated === undefined ? this.capState() : dated;
  });
  /** The cap in cents; null: none. */
  readonly capCents = computed(() => {
    const cap = this.cap();
    return cap === null ? null : Math.round(Number(cap) * 100);
  });
  /**
   * The cap in cents in force on a date (a person's cap is the one on the date of their latest claim that
   * counts); null: none. With no dated caps read, the cap as read.
   */
  readonly capCentsOn = computed(() => {
    const caps = this.datedState()['cap'];
    const fallback = this.capState();
    return (date: string | null): number | null => {
      const v = caps ? valueOn(caps, date) ?? null : fallback;
      return v === null || v === '' ? null : Math.round(Number(v) * 100);
    };
  });
  /** The current policy version: the number of policy versions made (0: none yet). */
  readonly policyVersion = computed(() => this.policyVersionsState().length);
  /** The policy version in force on a date: the versions from on or before it (one with no from-date counts always). */
  readonly policyOn = computed(() => {
    const versions = this.policyVersionsState();
    return (date: string | null): number => versions.filter((f) => f === null || (date !== null && f <= date)).length;
  });
  /** The floor in cents in force on a claim's date: the latest recorded on or before it, else the sheet's starting floor. */
  readonly floorOn = computed<FloorOn>(() => {
    const floors = this.datedState()['floor'];
    return (date: string) => Math.round(Number(valueOn(floors, date) ?? DEFAULT_FLOOR) * 100);
  });
  /** What a late charge follows: the sheet's today and the late percent in force on a claim's date. */
  readonly late = computed<LateTerms>(() => {
    const pcts = this.datedState()['late-pct'];
    const dated = this.datedState();
    return {
      today: this.today(),
      pctOn: (date: string) => valueOn(pcts, date) ?? DEFAULT_LATE_PCT,
      policyDate: this.policyDateState(),
      graceOn: (grade: string, date: string) => Number(valueOn(dated[`grace-${grade}`], date) || 0),
      roundingOn: (date: string) => valueOn(dated['rounding'], date) || null,
    };
  });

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
    this.loading = true;
    this.todayState.set(null);
    this.archivedState.set(false);
    this.lastBatchState.set(null);
    this.floorState.set(DEFAULT_FLOOR);
    this.latePctState.set(DEFAULT_LATE_PCT);
    this.policyDateState.set(null);
    this.capState.set(null);
    this.potState.set(null);
    this.reviewSlaState.set(null);
    this.pendingSlaState.set(null);
    this.scoreMidState.set(null);
    this.scoreHighState.set(null);
    this.fiscalStartMonthState.set(1);
    this.parentState.set(null);
    this.datedState.set({});
    this.policyVersionsState.set([]);
    const columns = defer(() => from(this.columnSaves)).pipe(switchMap(() => this.columnsApi.load(trimmed)));
    return forkJoin([this.api.load(trimmed), this.localeApi.load(trimmed), columns]).pipe(
      map(([sheet, mine, cols]) => {
        if (seq === this.loadSeq) {
          this.localeState.set(mine.locale);
          this.hiddenColumnsState.set(new Set(cols.hidden));
          this.apply(sheet);
          this.loading = false;
          this.loadsState.update((n) => n + 1);
        }
        return null;
      }),
      catchError((e: unknown) => {
        if (seq !== this.loadSeq) return of(null);
        this.loading = false;
        this.flushWaiters();
        return of(errorText(e));
      }),
    );
  }

  /** Note that a feature's read of the sheet has come back for the given load (`loads()` when it started). */
  markRead(key: string, load: number): void {
    this.reads.set(key, load);
    this.flushWaiters();
  }

  /**
   * Run once the sheet's load, and each named feature's read for it, have come back — so what runs (an export)
   * works on the sheet as the screen now shows it (as of its as-of date while one is set), not on a stale read.
   */
  whenRead(keys: readonly string[], run: () => void): void {
    if (this.readsDone(keys)) run();
    else this.waiters.push({ keys, run });
  }

  private readsDone(keys: readonly string[]): boolean {
    if (!this.sheetState()) return true;
    if (this.loading) return false;
    const load = this.loadsState();
    return keys.every((k) => this.reads.get(k) === load);
  }

  private flushWaiters(): void {
    const ready = this.waiters.filter((w) => this.readsDone(w.keys));
    if (!ready.length) return;
    this.waiters = this.waiters.filter((w) => !ready.includes(w));
    ready.forEach((w) => w.run());
  }

  /** Show the sheet as of a date (null: as it is now), re-reading it. Emits null on success, else an error. */
  setAsOf(date: string | null): Observable<string | null> {
    const trimmed = date === null ? null : date.trim();
    if (trimmed !== null && !isDate(trimmed)) return of('Enter the as-of date as yyyy-mm-dd.');
    this.asOfState.set(trimmed);
    const id = this.sheetState();
    return id ? this.loadSheet(id) : of(null);
  }

  /** Preview the sheet as if its today were a date (null: clear), re-reading it. Emits null on success, else an error. */
  setPreview(date: string | null): Observable<string | null> {
    const trimmed = date === null ? null : date.trim();
    if (trimmed !== null && !isDate(trimmed)) return of('Enter the preview date as yyyy-mm-dd.');
    this.previewState.set(trimmed);
    const id = this.sheetState();
    return id ? this.loadSheet(id) : of(null);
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

  /** Save the signed-in user's locale on the active sheet. Emits null on success, else an error. */
  saveLocale(locale: string): Observable<string | null> {
    const id = this.sheetState();
    if (!id) return of('Load a sheet first.');
    const seq = this.loadSeq;
    return this.localeApi.save(id, locale).pipe(
      map((mine) => {
        if (seq === this.loadSeq) this.localeState.set(mine.locale);
        return null;
      }),
      catchError((e: unknown) => of(errorText(e))),
    );
  }

  /**
   * Switch a people-list column on or off on the signed-in user's screen for the active sheet. The screen
   * follows at once; the choice is saved (in order) for the next load. Emits null on success, else an error.
   */
  setColumnShown(column: string, shown: boolean): Observable<string | null> {
    const id = this.sheetState();
    if (!id) return of('Load a sheet first.');
    const next = new Set(this.hiddenColumnsState());
    if (shown) next.delete(column);
    else next.add(column);
    this.hiddenColumnsState.set(next);
    const save = this.columnSaves.then(() => firstValueFrom(this.columnsApi.save(id, [...next])));
    this.columnSaves = save.catch(() => undefined);
    return from(save).pipe(
      map(() => null),
      catchError((e: unknown) => of(errorText(e))),
    );
  }

  /** Archive the active sheet (a steward only). Emits null on success, else an error. */
  archive(): Observable<string | null> {
    const id = this.sheetState();
    if (!id) return of('Load a sheet first.');
    const seq = this.loadSeq;
    return this.api.archive(id).pipe(
      map((sheet) => {
        if (seq === this.loadSeq) this.apply(sheet);
        return null;
      }),
      catchError((e: unknown) => of(errorText(e))),
    );
  }

  /** Clone the active sheet to another, never used, id (a steward only). Emits null on success, else an error. */
  cloneTo(to: string): Observable<string | null> {
    const id = this.sheetState();
    if (!id) return of('Load a sheet first.');
    const trimmed = to.trim();
    if (!trimmed) return of('Enter the sheet id to clone to.');
    return this.api.clone(id, trimmed).pipe(
      map(() => null),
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

  /** The active sheet's pot (two decimals; not dated); null: none. */
  readonly pot = computed(() => this.potState());

  /** The pot as read from (or just saved to) the store; null: none. */
  setPot(pot: string | null): void {
    this.potState.set(pot);
  }

  /** The active sheet's review SLA (whole days; not dated); null: none. */
  readonly reviewSla = this.reviewSlaState.asReadonly();

  /** The review SLA as read from (or just saved to) the store; null: none. */
  setReviewSla(days: string | null): void {
    this.reviewSlaState.set(days);
  }

  /** The active sheet's pending SLA (whole days; not dated); null: none. */
  readonly pendingSla = this.pendingSlaState.asReadonly();

  /** The pending SLA as read from (or just saved to) the store; null: none. */
  setPendingSla(days: string | null): void {
    this.pendingSlaState.set(days);
  }

  /** The active sheet's score thresholds, mid and high (whole numbers; not dated); null: none. */
  readonly scoreMid = this.scoreMidState.asReadonly();
  readonly scoreHigh = this.scoreHighState.asReadonly();

  /** The score thresholds as read from (or just saved to) the store; null: none. */
  setScoreThresholds(mid: string | null, high: string | null): void {
    this.scoreMidState.set(mid);
    this.scoreHighState.set(high);
  }

  /** The month (1 to 12; not dated) each of the active sheet's fiscal years starts on. */
  readonly fiscalStartMonth = this.fiscalStartMonthState.asReadonly();

  /** The fiscal start month as read from (or just saved to) the store. */
  setFiscalStartMonth(month: number): void {
    this.fiscalStartMonthState.set(month);
  }

  /** The active sheet's parent sheet id (not dated); null: none. */
  readonly parent = this.parentState.asReadonly();

  /** The parent as read from (or just saved to) the store; null: none. */
  setParent(parent: string | null): void {
    this.parentState.set(parent);
  }

  /** Counts the saves that changed the parent: the rates the parent sheets supply are read again. */
  readonly inheritedChanges = this.inheritedChangesState.asReadonly();

  /** The parent was saved: the rates it supplies may have changed. */
  parentSaved(): void {
    this.inheritedChangesState.update((n) => n + 1);
  }

  /** The cap as read from (or just saved to) the store; null: none. */
  setCap(cap: string | null): void {
    this.capState.set(cap);
  }

  /** The from-date of each policy version in the order made (null: none), as read from (or just saved to) the store. */
  setPolicyVersions(versions: readonly (string | null)[]): void {
    this.policyVersionsState.set(versions);
  }

  /** Every value recorded for each dated setting, as read from (or just saved to) the store. */
  setDated(dated: Record<string, DatedValue[]>): void {
    this.datedState.set(dated);
  }

  private apply(sheet: SheetInfo): void {
    this.sheetState.set(sheet.id);
    this.todayState.set(sheet.today);
    this.archivedState.set(sheet.archived === true);
    this.lastBatchState.set(sheet.lastBatch ?? null);
    this.parentState.set(sheet.parent ?? null);
  }

  /** A bulk settle just made the batch numbered batch. */
  setLastBatch(batch: number): void {
    this.lastBatchState.set(batch);
  }
}

function isDate(text: string): boolean {
  const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(text);
  if (!m) return false;
  const d = new Date(Date.UTC(Number(m[1]), Number(m[2]) - 1, Number(m[3])));
  return d.getUTCFullYear() === Number(m[1]) && d.getUTCMonth() === Number(m[2]) - 1 && d.getUTCDate() === Number(m[3]);
}

export function errorText(e: unknown): string {
  if (e instanceof HttpErrorResponse) {
    const body = e.error as { error?: unknown } | null;
    if (body && typeof body.error === 'string') return body.error;
  }
  return 'Something went wrong. Try again.';
}
