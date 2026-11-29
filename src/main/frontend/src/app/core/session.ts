import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

interface SheetResponse {
  id: string;
  /** The sheet's today, yyyy-mm-dd. */
  today: string;
  /** Whether the sheet is archived: everything stays visible and every change is refused. */
  archived: boolean;
}

/** One recorded value of a dated setting: from a date (yyyy-mm-dd); null when blank. */
export interface DatedValue {
  from: string;
  value: string | null;
}

/** A dated setting's value in force on a date: the latest from-date on or before it; null when none (or no date). */
export function valueIn(dated: Record<string, DatedValue[]>, key: string, date: string | null): string | null {
  if (date === null) return null;
  let found: DatedValue | null = null;
  for (const v of dated[key] ?? []) if (v.from <= date && (found === null || v.from > found.from)) found = v;
  return found === null ? null : found.value;
}

function blankToNull(v: string | null): string | null {
  return v === null || v === '' ? null : v;
}

/** Who is signed in and which sheet is active. Everything else in the app is kept per sheet. */
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly http = inject(HttpClient);

  readonly user = signal<string | null>(null);

  /** The sheet reads in flight (the sheet load and each view's re-read), so an export can wait for them. */
  private readonly reads = new Set<Promise<unknown>>();

  /** Register a sheet read in flight; returns it. */
  track<T>(read: Promise<T>): Promise<T> {
    this.reads.add(read);
    read.then(
      () => this.reads.delete(read),
      () => this.reads.delete(read),
    );
    return read;
  }

  /**
   * Resolves once no sheet read is in flight, including reads that the finished ones set off (a view
   * re-reading when another view's data arrives), so what is built next uses the figures now in force
   * (the as-of figures while an as-of date is set, else the preview figures while a preview date is set).
   */
  async settled(): Promise<void> {
    for (let rounds = 0; rounds < 20; rounds++) {
      if (this.reads.size === 0) {
        // Give the views a turn to react to what just arrived before deciding nothing more is coming.
        await new Promise((r) => setTimeout(r, 20));
        if (this.reads.size === 0) return;
      }
      await Promise.allSettled([...this.reads]);
    }
  }
  readonly sheet = signal<string | null>(null);
  /** The active sheet's today as stored (yyyy-mm-dd). */
  readonly sheetToday = signal<string | null>(null);
  /**
   * This user's as-of date (yyyy-mm-dd), or null when not set. While set, every read is of the sheet as it
   * stood at the end of that date, the date stands in for the sheet's today, and every change is refused.
   * It belongs to this screen only; loading a sheet leaves it as it is.
   */
  readonly asOf = signal<string | null>(null);
  /**
   * The today every figure on screen uses (yyyy-mm-dd): the as-of date while set, else the sheet's today.
   * Every date decision and default date uses this, never the real clock.
   */
  readonly today = computed(() => this.asOf() ?? this.preview() ?? this.sheetToday());
  /**
   * This user's preview date (yyyy-mm-dd), or null when not set. While set (and no as-of date), every figure on
   * screen is shown as if the sheet's today were that date, over the sheet's current records; every change still
   * uses the sheet's real today. It belongs to this screen only; loading a sheet leaves it as it is.
   */
  readonly preview = signal<string | null>(null);
  /** The today a change uses (yyyy-mm-dd): the as-of date while set, else the sheet's real today (never the preview). */
  readonly changeToday = computed(() => this.asOf() ?? this.sheetToday());
  /** Whether the active sheet is archived. */
  readonly archived = signal(false);
  /** Whether retired people are listed. Off when the screen is first opened; loading a sheet leaves it as it is. */
  readonly showRetired = signal(false);
  /** The people-list columns this user has switched off on this screen. */
  readonly hiddenColumns = signal<ReadonlySet<string>>(new Set());
  /** How this user's screen sorts the people list ('added': list order). Belongs to the screen, not the sheet. */
  readonly sortBy = signal<'added' | 'name' | 'grade' | 'due-total'>('added');
  /** The active sheet's dated settings: each key's recorded values by from-date, earliest first. Kept by the settings. */
  readonly dated = signal<Record<string, DatedValue[]>>({});
  /** The floor (two decimals) in force on a date: a claim's rate figure is held to at least the one in force on its date, before its late charge. */
  readonly floorOn = computed(() => {
    const d = this.dated();
    return (date: string | null) => valueIn(d, 'floor', date) ?? '1.00';
  });
  /** The late percent (two decimals) in force on a date: an overdue claim's late charge is at the one in force on its date. */
  readonly latePctOn = computed(() => {
    const d = this.dated();
    return (date: string | null) => valueIn(d, 'late-pct', date) ?? '0.00';
  });
  /** The active sheet's floor in force on its today. */
  readonly floor = computed(() => this.floorOn()(this.today()));
  /**
   * The active sheet's policy versions: each one's from-date (yyyy-mm-dd; null: none, in force always),
   * in version order. Every change to the rounding mode, the floor, the cap, the terms, the late percent
   * or the clerk limit is a new version. Kept by the settings.
   */
  readonly policyVersions = signal<(string | null)[]>([]);
  /** The current policy version number: how many versions have been made (0: none). */
  readonly policyVersion = computed(() => this.policyVersions().length);
  /** The policy version in force on a date: how many versions have a from-date on or before it (or none). */
  readonly policyOn = computed(() => {
    const froms = this.policyVersions();
    return (date: string) => froms.filter((f) => f === null || f <= date).length;
  });
  /** The cap (two decimals) in force on a date, or null when blank (no cap). */
  readonly capOn = computed(() => {
    const d = this.dated();
    return (date: string | null) => blankToNull(valueIn(d, 'cap', date));
  });
  /** The active sheet's cap (two decimals) in force on its today, or null when blank (no cap): a person's due-total is at most this. */
  readonly cap = computed(() => blankToNull(valueIn(this.dated(), 'cap', this.today())));
  /** The active sheet's clerk limit (two decimals) in force on its today, or null when blank (no limit). */
  readonly clerkLimit = computed(() => blankToNull(valueIn(this.dated(), 'clerk-limit', this.today())));
  /** The active sheet's terms in days in force on its today: a claim's due-by is its date plus the terms in force on the day it was created. */
  readonly terms = computed(() => Number(valueIn(this.dated(), 'terms', this.today()) ?? '14'));
  /** Each grade's own terms in days in force on the sheet's today, by grade; a grade without its own is absent. */
  readonly gradeTerms = computed(() => {
    const out: Record<string, number> = {};
    for (const key of Object.keys(this.dated())) {
      if (!key.startsWith('terms-')) continue;
      const v = blankToNull(valueIn(this.dated(), key, this.today()));
      if (v !== null) out[key.slice('terms-'.length)] = Number(v);
    }
    return out;
  });
  /** The active sheet's late percent in force on its today. */
  readonly latePct = computed(() => this.latePctOn()(this.today()));
  /** The active sheet's policy date as set (yyyy-mm-dd), or null when blank. Kept by the settings. */
  readonly policyDateSet = signal<string | null>(null);
  /** The active sheet's pot as set (two decimals), or null when blank (none). Kept by the settings. */
  readonly pot = signal<string | null>(null);
  /** The month (1 to 12) the active sheet's fiscal year starts in; 1 unless set. Kept by the settings. */
  readonly fiscalStartMonth = signal(1);
  /** The active sheet's parent sheet id, or null when none. Kept by the settings. */
  readonly parent = signal<string | null>(null);
  /** The active sheet's review SLA in days, or null when blank (none). Kept by the settings. */
  readonly reviewSla = signal<number | null>(null);
  /** The pending SLA in days; null when blank (none). */
  readonly pendingSla = signal<number | null>(null);
  /** The active sheet's score-mid threshold (a whole number), or null when blank. Kept by the settings. */
  readonly scoreMid = signal<number | null>(null);
  /** The active sheet's score-high threshold (a whole number), or null when blank. Kept by the settings. */
  readonly scoreHigh = signal<number | null>(null);
  /** The policy date in force: as set, else the sheet's today. A claim dated before it rounds half up, on or after it half to even. */
  readonly policyDate = computed(() => this.policyDateSet() ?? this.today());
  /** What a claim's due depends on beyond its rate: the late percents, the terms, the sheet's today and the policy date. */
  readonly late = computed(() => ({ pct: this.latePctOn(), terms: this.terms(), today: this.today(), policy: this.policyDate(), rounding: this.roundingOn(), grace: this.graceOn() }));
  /** The rounding mode ('half-up' or 'half-even') in force on a date; null when none (the policy date decides). */
  readonly roundingOn = computed(() => {
    const d = this.dated();
    return (date: string | null) => blankToNull(valueIn(d, 'rounding', date));
  });
  /** The active sheet's rounding mode in force on its today; '' when none. */
  readonly rounding = computed(() => this.roundingOn()(this.today()) ?? '');
  /** A grade's grace days (grace-<grade>) in force on a date; 0 when blank or none. */
  readonly graceOn = computed(() => {
    const d = this.dated();
    return (grade: string | null, date: string) => {
      const v = grade === null ? null : blankToNull(valueIn(d, `grace-${grade}`, date));
      return v === null ? 0 : Number(v);
    };
  });
  /** Each grade's grace days in force on the sheet's today, by grade; a grade without one is absent. */
  readonly gradeGrace = computed(() => {
    const out: Record<string, number> = {};
    for (const key of Object.keys(this.dated())) {
      if (!/^grace-[A-Z]$/.test(key)) continue;
      const v = blankToNull(valueIn(this.dated(), key, this.today()));
      if (v !== null) out[key.slice('grace-'.length)] = Number(v);
    }
    return out;
  });
  /** The active sheet's grades: A, B and C, then those added, in the order they were added. */
  readonly grades = signal<readonly string[]>(['A', 'B', 'C']);
  /** Bumped on every completed load, so per-sheet views re-read even when the id is unchanged. */
  readonly loads = signal(0);

  /** Sign in by name; no password. Returns an error message, or null when signed in. */
  signIn(name: string): string | null {
    const n = name.trim();
    if (n === '') return 'Enter your name.';
    if (this.user() !== n) this.hiddenColumns.set(new Set());
    this.user.set(n);
    return null;
  }

  /** Load a sheet by id (a never-used id starts empty). Returns an error message, or null. */
  async loadSheet(id: string): Promise<string | null> {
    const sheetId = id.trim();
    const user = this.user();
    if (user === null) return 'Sign in first.';
    if (sheetId === '') return 'Enter a sheet id.';
    try {
      const res = await firstValueFrom(
        this.http.post<SheetResponse>(`/api/sheets/${encodeURIComponent(sheetId)}/load`, { by: user }),
      );
      const grades = await this.readGrades(res.id);
      this.sheet.set(res.id);
      this.sheetToday.set(res.today);
      this.archived.set(res.archived);
      this.grades.set(grades);
      this.loads.update((n) => n + 1);
      return null;
    } catch (e) {
      return e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error !== ''
        ? e.error
        : 'The sheet could not be loaded.';
    }
  }

  /** A sheet's grades (as of the as-of date while one is set); the built-in ones when they cannot be read. */
  private async readGrades(sheetId: string): Promise<readonly string[]> {
    try {
      const res = await firstValueFrom(
        this.http.get<{ grades?: string[] }>(`/api/sheets/${encodeURIComponent(sheetId)}/grades`),
      );
      return res.grades && res.grades.length > 0 ? res.grades : ['A', 'B', 'C'];
    } catch {
      return ['A', 'B', 'C'];
    }
  }

  /** Show the sheet as of a date (yyyy-mm-dd), or live again (null), and re-read it. Returns an error message, or null. */
  async setAsOf(date: string | null): Promise<string | null> {
    const sheetId = this.sheet();
    if (this.user() === null) return 'Sign in first.';
    if (sheetId === null) return 'Load a sheet first.';
    const asOf = date === null ? null : date.trim();
    if (asOf !== null && !/^\d{4}-\d{2}-\d{2}$/.test(asOf)) return 'Enter the as-of date as yyyy-mm-dd.';
    this.asOf.set(asOf);
    return this.track(this.loadSheet(sheetId));
  }

  /** Preview the sheet as if its today were a date (yyyy-mm-dd), or stop (null), and re-read it. Returns an error message, or null. */
  async setPreview(date: string | null): Promise<string | null> {
    const sheetId = this.sheet();
    if (this.user() === null) return 'Sign in first.';
    if (sheetId === null) return 'Load a sheet first.';
    const preview = date === null ? null : date.trim();
    if (preview !== null && !/^\d{4}-\d{2}-\d{2}$/.test(preview)) return 'Enter the preview date as yyyy-mm-dd.';
    this.preview.set(preview);
    return this.track(this.loadSheet(sheetId));
  }

  /** Change the active sheet's today (yyyy-mm-dd). Returns an error message, or null. */
  async setToday(date: string): Promise<string | null> {
    const sheetId = this.sheet();
    const user = this.user();
    if (user === null) return 'Sign in first.';
    if (sheetId === null) return 'Load a sheet first.';
    const today = date.trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(today)) return 'Enter today as yyyy-mm-dd.';
    try {
      const res = await firstValueFrom(
        this.http.post<SheetResponse>(`/api/sheets/${encodeURIComponent(sheetId)}/today`, { by: user, today }),
      );
      // Only today changes: the people and claims on screen stay as they are (no re-read).
      if (this.sheet() === res.id) this.sheetToday.set(res.today);
      return null;
    } catch (e) {
      return e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error !== ''
        ? e.error
        : 'Today could not be changed.';
    }
  }

  /** Archive the active sheet (a steward only). Returns an error message, or null. */
  async archive(): Promise<string | null> {
    const sheetId = this.sheet();
    const user = this.user();
    if (user === null) return 'Sign in first.';
    if (sheetId === null) return 'Load a sheet first.';
    try {
      const res = await firstValueFrom(
        this.http.post<SheetResponse>(`/api/sheets/${encodeURIComponent(sheetId)}/archive`, { by: user }),
      );
      if (this.sheet() === res.id) this.archived.set(res.archived);
      return null;
    } catch (e) {
      return e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error !== ''
        ? e.error
        : 'The sheet could not be archived.';
    }
  }

  /** Clone the active sheet to a never-used id (a steward only). Returns an error message, or null. */
  async cloneTo(to: string): Promise<string | null> {
    const sheetId = this.sheet();
    const user = this.user();
    if (user === null) return 'Sign in first.';
    if (sheetId === null) return 'Load a sheet first.';
    const target = to.trim();
    if (target === '') return 'Enter the sheet id to clone to.';
    try {
      await firstValueFrom(
        this.http.post<{ id: string; to: string }>(`/api/sheets/${encodeURIComponent(sheetId)}/clone`, { by: user, to: target }),
      );
      return null;
    } catch (e) {
      return e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error !== ''
        ? e.error
        : 'The sheet could not be cloned.';
    }
  }
}
