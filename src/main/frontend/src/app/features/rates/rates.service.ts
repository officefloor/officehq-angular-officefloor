import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { Grades } from '../grades/grades.service';

export interface Rate {
  grade: string;
  /** A percent with two decimals, e.g. "12.50". */
  rate: string;
  /** The date (yyyy-mm-dd) it applies from; null when it applies from the beginning of time. */
  from: string | null;
  /** The date (yyyy-mm-dd) it applies through; null when it has no end. */
  to?: string | null;
  /**
   * Its place among the sheets the sheet's rates fall back to (1: the first — its parent's); absent or 0 for the
   * sheet's own. The sheet's parents up to three levels up come first, then the sheet it was cloned from, up its
   * own parents and source.
   */
  level?: number | null;
  /** How many versions it has been kept as; the newest (this one) is in force. */
  version?: number | null;
  /** For a forward-only rate, the claim-added mark it was saved at: it applies only to claims added after (a greater added). */
  after?: number | null;
  /** For an older version replaced by a forward-only rate, the mark it is kept through: it still applies to claims added up to it. */
  through?: number | null;
}

/**
 * Whether a rate applies to a claim with the given added mark: a forward-only rate only to claims added after it
 * was saved, an older kept version only to those added before its replacement. Without a mark (the rate in force),
 * the versions in force apply, whether forward-only or not.
 */
function appliesTo(r: Rate, added: number | undefined): boolean {
  const through = r.through ?? null;
  if (added === undefined) return through === null;
  const after = r.after ?? null;
  return (after === null || added > after) && (through === null || added <= through);
}

/** Whether a rate's from-date is after another's (one from the start is before every other). */
function later(r: Rate, than: Rate): boolean {
  return r.from !== null && (than.from === null || r.from > than.from);
}

/**
 * The rate in force on a date among one sheet's rates of a grade, taking only those that apply to a claim with
 * the given added mark (none: the rate in force without regard to forward-only rates).
 */
function inForce(rates: Rate[], date: string, added?: number): string | undefined {
  let found: Rate | undefined;
  for (const r of rates) {
    if (appliesTo(r, added) && (r.from === null || r.from <= date) && (!found || later(r, found))) found = r;
  }
  if (found?.to && found.to < date) return undefined;
  return found?.rate;
}

/** Orders rates by grade, then from-date with the one from the start first. */
function byGradeThenFrom(a: Rate, b: Rate): number {
  if (a.grade !== b.grade) return a.grade < b.grade ? -1 : 1;
  if (a.from === b.from) return 0;
  if (a.from === null) return -1;
  if (b.from === null) return 1;
  return a.from < b.from ? -1 : 1;
}

/** The rates of each grade on the active sheet; filled with the people when a sheet is loaded. */
@Injectable({ providedIn: 'root' })
export class Rates {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly gradeCodes = inject(Grades).codes;

  readonly list = signal<Rate[]>([]);
  /** The rates of the sheets the sheet falls back to (its parents, then the sheet it was cloned from), each marked with its level. */
  readonly inherited = signal<Rate[]>([]);
  /** The sheet's older rate versions kept for the claims added before a forward-only rate replaced them. */
  readonly kept = signal<Rate[]>([]);

  /** Each grade's kept older versions. */
  private readonly keptByGrade = computed(() => {
    const out = new Map<string, Rate[]>();
    for (const r of this.kept()) {
      const l = out.get(r.grade);
      if (l) l.push(r);
      else out.set(r.grade, [r]);
    }
    return out;
  });

  /** The inherited rates by level, then grade, ordered as byGrade. */
  private readonly inheritedByLevel = computed(() => {
    const out = new Map<number, Map<string, Rate[]>>();
    for (const r of [...this.inherited()].sort(byGradeThenFrom)) {
      const level = r.level ?? 0;
      let grades = out.get(level);
      if (!grades) out.set(level, (grades = new Map()));
      const l = grades.get(r.grade);
      if (l) l.push(r);
      else grades.set(r.grade, [r]);
    }
    return out;
  });

  /** Each grade's rates, the one from the start first, then by from-date; a grade with none is absent. */
  readonly byGrade = computed(() => {
    const out = new Map<string, Rate[]>();
    for (const r of [...this.list()].sort(byGradeThenFrom)) {
      const l = out.get(r.grade);
      if (l) l.push(r);
      else out.set(r.grade, [r]);
    }
    return out;
  });

  /** Each grade's rate in force on the sheet's today; a grade with none in force is absent. */
  readonly current = computed(() => {
    const today = this.session.figureToday() ?? '';
    const out = new Map<string, string>();
    const grades = new Set<string>(this.byGrade().keys());
    for (const r of this.inherited()) grades.add(r.grade);
    for (const g of grades) {
      const r = this.rateOn(g, today);
      if (r !== undefined) out.set(g, r);
    }
    return out;
  });

  /** The months (yyyy-mm) of the calendar year of the sheet's today, January first. */
  readonly calendarMonths = computed(() => {
    const year = (this.session.figureToday() ?? '').slice(0, 4);
    if (!/^\d{4}$/.test(year)) return [];
    return Array.from({ length: 12 }, (_, i) => `${year}-${String(i + 1).padStart(2, '0')}`);
  });

  /** Each grade's rate in force on the first day of each calendar month, keyed by grade then month; absent when none. */
  readonly calendar = computed(() => {
    const out = new Map<string, Map<string, string>>();
    for (const g of this.gradeCodes()) {
      const months = new Map<string, string>();
      for (const m of this.calendarMonths()) {
        const r = this.rateOn(g, `${m}-01`);
        if (r !== undefined) months.set(m, r);
      }
      out.set(g, months);
    }
    return out;
  });

  /**
   * The grade's rate in force on a date (yyyy-mm-dd): the one whose from-date is the latest on or
   * before it, else the one from the start; undefined when none applies, or when that one's
   * to-date is before the date. When the sheet has none in force, its parent's, then the parent's
   * parent, up to three levels up, then the sheet it was cloned from (and so on up its parents and source). Given a claim's added mark, only the rates that apply to that claim are
   * taken: a forward-only rate applies only to claims added after it was saved, and the older version it
   * replaced keeps applying to those added before.
   */
  rateOn(grade: string, date: string, added?: number): string | undefined {
    const mine = this.byGrade().get(grade) ?? [];
    const own = inForce(added === undefined ? mine : [...mine, ...(this.keptByGrade().get(grade) ?? [])], date, added);
    if (own !== undefined) return own;
    const byLevel = this.inheritedByLevel();
    for (const level of [...byLevel.keys()].sort((a, b) => a - b)) {
      const r = inForce(byLevel.get(level)?.get(grade) ?? [], date, added);
      if (r !== undefined) return r;
    }
    return undefined;
  }

  set(rates: Rate[]): void {
    this.list.set(rates);
  }

  setInherited(rates: Rate[]): void {
    this.inherited.set(rates);
  }

  setKept(rates: Rate[]): void {
    this.kept.set(rates);
  }

  /** Take a saved rate into the list in place of the one of its grade and from-date, keeping that one as needed. */
  private take(saved: Rate): void {
    const same = (r: Rate) => r.grade === saved.grade && r.from === saved.from;
    const replaced = this.list().find(same);
    const after = saved.after ?? null;
    // a forward-only rate keeps the version it replaces for the claims added before; any other keeps none
    this.kept.update((k) =>
      after === null
        ? k.filter((r) => !same(r))
        : replaced
          ? [...k, { ...replaced, through: after }]
          : k,
    );
    this.list.update((l) => [...l.filter((r) => !same(r)), saved]);
  }

  /** Set a grade's rate from a date (blank: from the start) through a date (blank: no end). Rejects when the store refuses it. */
  async save(grade: string, rate: string, from: string, to = ''): Promise<void> {
    const user = this.session.user();
    const sheet = this.session.sheet();
    if (!user || !sheet) throw new Error('Load a sheet first.');
    const saved = await firstValueFrom(
      this.http.put<Rate>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/rates/${encodeURIComponent(grade)}`,
        { user, rate, from: from || null, to: to || null },
      ),
    );
    if (this.session.sheet()?.id === sheet.id) {
      this.take(saved);
    }
  }

  /**
   * Withdraw the newest version of a grade's rate for a from-date (null: from the start): the version before it,
   * when there is one, applies again. Rejects when the store refuses it.
   */
  async withdraw(grade: string, from: string | null): Promise<void> {
    const user = this.session.user();
    const sheet = this.session.sheet();
    if (!user || !sheet) throw new Error('Load a sheet first.');
    const res = await firstValueFrom(
      this.http.post<{ rates: Rate[]; kept: Rate[] }>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/rate-withdraw`,
        { user, grade, from },
      ),
    );
    if (this.session.sheet()?.id === sheet.id) {
      this.list.set(res.rates);
      this.kept.set(res.kept);
    }
  }

  /**
   * Import pasted lines of grade,rate[,from[,to]]: all are checked first, then each is set in order.
   * Resolves to how many were set; rejects when the store refuses any line (nothing is set).
   */
  async importRates(text: string): Promise<number> {
    const user = this.session.user();
    const sheet = this.session.sheet();
    if (!user || !sheet) throw new Error('Load a sheet first.');
    const res = await firstValueFrom(
      this.http.post<{ set: number; rates: Rate[] }>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/rate-import`,
        { user, text },
      ),
    );
    if (this.session.sheet()?.id === sheet.id) {
      for (const saved of res.rates) {
        this.take(saved);
      }
    }
    return res.set;
  }

  /**
   * Preview a candidate rate for a grade, saving nothing: how many OPEN and PENDING claims would show a
   * different due and the sum of the differences. Rejects when the store refuses it.
   */
  async preview(grade: string, rate: string): Promise<{ count: number; diff: string }> {
    const user = this.session.user();
    const sheet = this.session.sheet();
    if (!user || !sheet) throw new Error('Load a sheet first.');
    return firstValueFrom(
      this.http.post<{ count: number; diff: string }>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/rate-preview`,
        { user, grade, rate },
      ),
    );
  }
}
