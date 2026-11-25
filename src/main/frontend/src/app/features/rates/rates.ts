import { SheetReads } from '../../core/sheet-reads';
import { HttpClient } from '@angular/common/http';
import { Injectable, computed, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { Settings } from '../settings/settings';
import { Claim, ClaimShare, bound, boundWhole, isCorrection, overdue, sharePart, toCents } from '../claims/claims';

export interface Rate {
  grade: string;
  /** A percent with two decimals, e.g. "12.50". */
  rate: string;
  /** The date it applies from (yyyy-mm-dd); null when it applies from the beginning of time. */
  from: string | null;
  /** The date it applies through (yyyy-mm-dd); null when it is open-ended. */
  to: string | null;
  /** How many versions the rate has; the one in force is the newest. Absent on a what-if. */
  version?: number;
  /** Set when it is forward-only (saved with a from-date on or after the sheet's today): it applies
   *  only to claims added after this (see Claim.added). Absent or null: it applies to every claim. */
  after?: number | null;
  /** For a forward-only rate, the older versions a claim it does not apply to goes by instead,
   *  newest first. */
  earlier?: Rate[];
}

/** The version of a rate a claim added as {@code added} goes by: the newest that applies to it;
 *  undefined when none does. */
function forClaim(r: Rate, added: number): Rate | undefined {
  const applies = (v: Rate) => v.after === undefined || v.after === null || added > v.after;
  if (applies(r)) return r;
  return (r.earlier ?? []).find(applies);
}

/** The rate (in hundredths of a percent) of a grade in force on a date: the one whose from-date is
 *  the latest on or before the date, a rate with no from-date counting as the earliest; undefined
 *  when none applies, or when the date is after that rate's to-date. */
export function rateOn(rates: readonly Rate[], grade: string, date: string): number | undefined {
  let best: Rate | undefined;
  for (const r of rates) {
    if (r.grade !== grade || (r.from !== null && r.from > date)) continue;
    if (!best || (best.from ?? '') < (r.from ?? '')) best = r;
  }
  if (!best || (best.to !== null && best.to < date)) return undefined;
  return toBasisPoints(best.rate);
}

/** The rates a sheet's figures go by: its own first, then its parent sheet's, its parent's parent's
 *  and so on (at most three levels up). */
export type RateChain = readonly (readonly Rate[])[];

/** A grade's rate (in hundredths of a percent) on a date from a chain: the first level with one in
 *  force then (see rateOn); undefined when none has. */
export function rateOnChain(chain: RateChain, grade: string, date: string): number | undefined {
  for (const level of chain) {
    const bp = rateOn(level, grade, date);
    if (bp !== undefined) return bp;
  }
  return undefined;
}

/** A grade's rate (in hundredths of a percent) on a claim's date for a claim added as {@code added}:
 *  as rateOnChain, but each rate taken as the version that applies to the claim (a forward-only rate
 *  saved after the claim was added does not apply to it). */
export function rateForClaim(chain: RateChain, grade: string, date: string, added: number): number | undefined {
  for (const level of chain) {
    const applying: Rate[] = [];
    for (const r of level) {
      const v = r.grade === grade ? forClaim(r, added) : undefined;
      if (v) applying.push(v);
    }
    const bp = rateOn(applying, grade, date);
    if (bp !== undefined) return bp;
  }
  return undefined;
}

/** A percent with two decimals ("12.50") in hundredths of a percent. */
export function toBasisPoints(rate: string): number {
  const [whole, frac = ''] = rate.split('.');
  return Number(whole) * 100 + Number((frac + '00').slice(0, 2));
}

/** Cents times a rate (in hundredths of a percent) divided by 100, in cents rounded half to even
 *  (1.025 becomes 1.02, 1.035 becomes 1.04), or half up when {@code halfUp} (1.025 becomes 1.03);
 *  negative cents round their size the same way. */
export function dueCents(cents: number, bp: number, halfUp = false): number {
  if (cents < 0) return -dueCents(-cents, bp, halfUp);
  const n = BigInt(cents) * BigInt(bp);
  const q = n / 10000n;
  const r = n % 10000n;
  if (halfUp) return Number(r >= 5000n ? q + 1n : q);
  return Number(r > 5000n || (r === 5000n && q % 2n === 1n) ? q + 1n : q);
}

/** True when the claim rounds half up: by the rounding mode in force on the date it rounds by (its
 *  own, or a correction's corrected claim's) when one is; else when that date is before the policy
 *  date in force. Otherwise it rounds half to even. */
export function roundsHalfUp(c: Claim, rounding: Pick<LateTerms, 'policy' | 'roundingOn'>): boolean {
  const on = c.roundOn ?? c.date;
  const mode = rounding.roundingOn ? rounding.roundingOn(on) : null;
  if (mode === 'half-up') return true;
  if (mode === 'half-even') return false;
  const policy = rounding.policy;
  return policy !== null && policy !== '' && on < policy;
}

/** What a late charge needs: the sheet's today, the late percent in hundredths of a percent in
 *  force on a date (a claim's date); and the policy date in force (the one set, else the sheet's
 *  today), which decides how each claim's figures round. */
export interface LateTerms {
  today: string | null;
  bpOn: (date: string) => number;
  policy: string | null;
  /** The rounding mode (half-up or half-even) in force on a date; null when none (the policy date
   *  then decides). Absent: none. */
  roundingOn?: (date: string) => string | null;
  /** A grade's grace in days in force on a date; 0 when it has none. Absent: no grace. */
  graceOn?: (grade: string, date: string) => number;
}

/** The date a claim's overdue and late rules count from: its due-by plus the grace days of its
 *  grade (its person's grade in force on the claim's date) in force on the claim's date. */
export function lateFrom(c: Claim, grade: string, late: Pick<LateTerms, 'graceOn'>): string {
  const grace = late.graceOn ? late.graceOn(grade, c.date) : 0;
  return grace > 0 ? addDays(c.dueBy, grace) : c.dueBy;
}

/** Whole days from one yyyy-mm-dd date to a later one. */
function daysBetween(from: string, to: string): number {
  const utc = (d: string) => {
    const [y, m, day] = d.split('-').map(Number);
    return Date.UTC(y, m - 1, day);
  };
  return Math.round((utc(to) - utc(from)) / 86_400_000);
}

/** The yyyy-mm-dd date some days after another. */
export function addDays(date: string, days: number): string {
  const [y, m, d] = date.split('-').map(Number);
  return new Date(Date.UTC(y, m - 1, d + days)).toISOString().slice(0, 10);
}

/** The late charge in cents on an OPEN or PENDING claim past its due-by whose figure is {@code figure}:
 *  for each full 30 days it is overdue, the late percent in force on that boundary date (the due-by
 *  plus 30, 60, 90 ... days, the due-by here being the one with the grade's grace — see lateFrom) of the figure plus the charges of the boundaries before it (compounding), each
 *  rounded as the policy date says, the charges added up; else 0.
 *  It follows the sheet's today, except on a claim bound whole by a statement, which bears none beyond
 *  its bound figure. A correction carries none. */
export function lateCents(c: Claim, grade: string, figure: number, late: LateTerms): number {
  const from = lateFrom(c, grade, late);
  if (isCorrection(c) || boundWhole(c) || !overdue(c, late.today, from) || late.today === null) return 0;
  const periods = Math.floor(daysBetween(from, late.today) / 30);
  const halfUp = roundsHalfUp(c, late);
  let sum = 0;
  for (let k = 1; k <= periods; k++) {
    const bp = late.bpOn(addDays(from, 30 * k));
    if (bp !== 0) sum += dueCents(figure + sum, bp, halfUp);
  }
  return sum;
}

/** A claim's figure in cents before its late charge and floor: a settled claim's frozen due (kept
 *  by a settled claim since voided); else
 *  the rate figure its person's latest statement bound it to; otherwise its amount times its person's
 *  grade rate in force on the claim's date (the sheet's own, else its nearest ancestor's; leaving out
 *  a forward-only rate saved after the claim was added), rounded by the rounding mode in force on its date, else as the policy date says (see roundsHalfUp);
 *  undefined when no figure applies. */
export function claimFigureCents(c: Claim, grade: string, rates: RateChain, rounding: Pick<LateTerms, 'policy' | 'roundingOn'>): number | undefined {
  if ((c.status === 'SETTLED' || c.status === 'VOID') && c.due !== null) return toCents(c.due);
  if (bound(c)) return c.statedDue === null ? undefined : toCents(c.statedDue);
  const bp = rateForClaim(rates, grade, c.date, c.added);
  if (bp === undefined) return undefined;
  return dueCents(toCents(c.amount), bp, roundsHalfUp(c, rounding));
}

/** A claim's due in cents: a settled claim's frozen due; a correction's figure (no floor, no charge);
 *  otherwise its floored figure (the greater of the floor in force on its date and its figure, see
 *  claimFigureCents) plus the late charge worked out on that floored figure; undefined when no figure applies. */
export function claimDueCents(c: Claim, grade: string, rates: RateChain, floorOn: (date: string) => number, late: LateTerms): number | undefined {
  const figure = claimFigureCents(c, grade, rates, late);
  if (figure === undefined) return undefined;
  if (((c.status === 'SETTLED' || c.status === 'VOID') && c.due !== null) || isCorrection(c) || boundWhole(c)) return figure;
  const floored = Math.max(floorOn(c.date), figure);
  return floored + lateCents(c, grade, floored, late);
}

/** A holder's part of a shared claim in cents: a settled claim keeps its parts as frozen (its frozen
 *  due times the share divided by 100, rounded half to even); otherwise the claim's amount times the
 *  share divided by 100, times the rate of the holder's grade ({@code holderGrade}: their grade on the
 *  claim's date) in force on the claim's date divided by 100, rounded like the claim; undefined (a part
 *  of 0.00 that gives the holder no figure) when that grade has no rate. */
export function holderPartCents(c: Claim, s: ClaimShare, holderGrade: string | undefined, rates: RateChain,
    rounding: Pick<LateTerms, 'policy' | 'roundingOn'>): number | undefined {
  if ((c.status === 'SETTLED' || c.status === 'VOID') && c.due !== null) return sharePart(s, toCents(c.due));
  if (holderGrade === undefined) return undefined;
  const bp = rateForClaim(rates, holderGrade, c.date, c.added);
  if (bp === undefined) return undefined;
  const cents = toCents(c.amount);
  const neg = cents < 0;
  const n = BigInt(Math.abs(cents)) * BigInt(toBasisPoints(s.share)) * BigInt(bp);
  const d = 100000000n;
  const q = n / d;
  const r = n % d;
  const half = d / 2n;
  const up = roundsHalfUp(c, rounding) ? r >= half : r > half || (r === half && q % 2n === 1n);
  const v = Number(up ? q + 1n : q);
  return neg ? -v : v;
}

/** The part of a claim's due of {@code cents} its own person holds: the due less its holders' parts
 *  (see holderPartCents; {@code gradeOf} gives a holder's grade on the claim's date). */
export function ownPartCents(c: Claim, cents: number, gradeOf: (personId: number) => string | undefined,
    rates: RateChain, rounding: Pick<LateTerms, 'policy' | 'roundingOn'>): number {
  let own = cents;
  for (const s of c.shares ?? []) own -= holderPartCents(c, s, gradeOf(s.personId), rates, rounding) ?? 0;
  return own;
}

/** The active sheet's rates (per grade, one per from-date); re-read on every sheet load. */
@Injectable({ providedIn: 'root' })
export class Rates {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly reads = inject(SheetReads);
  private readonly settings = inject(Settings);
  private seq = 0;

  readonly list = signal<Rate[]>([]);
  /** The rates of the sheet's parent, its parent's parent and so on, nearest first. */
  readonly inherited = signal<Rate[][]>([]);
  /** The rates the sheet's figures go by: its own, then its ancestors'. */
  readonly chain = computed<RateChain>(() => [this.list(), ...this.inherited()]);

  /** Each grade's rate in force on the sheet's today (its own, else its nearest ancestor's), in
   *  hundredths of a percent; a grade with no rate in force is absent. */
  readonly current = computed(() => {
    const today = this.session.today();
    const out = new Map<string, number>();
    if (!today) return out;
    const chain = this.chain();
    for (const g of new Set(chain.flat().map((r) => r.grade))) {
      const bp = rateOnChain(chain, g, today);
      if (bp !== undefined) out.set(g, bp);
    }
    return out;
  });

  /** A grade's rate in force on a date, in hundredths of a percent; undefined when none applies. */
  on(grade: string, date: string): number | undefined {
    return rateOnChain(this.chain(), grade, date);
  }

  constructor() {
    effect(() => {
      const id = this.session.sheetId();
      this.session.loads();
      void this.reads.track(this.reload(id));
    });
    // The ancestors' rates are re-read on every load and whenever the parent sheet changes.
    effect(() => {
      const id = this.session.sheetId();
      this.session.loads();
      this.session.asOf();
      if (this.settings.parent() === null) {
        // the settings are being read: the ancestors are read once they are
        ++this.inheritedSeq;
        this.inherited.set([]);
        return;
      }
      void this.reads.track(this.reloadInherited(id));
    });
  }

  private inheritedSeq = 0;

  private async reloadInherited(sheet: string | null): Promise<void> {
    const seq = ++this.inheritedSeq;
    if (!sheet) {
      this.inherited.set([]);
      return;
    }
    try {
      const levels = await firstValueFrom(this.http.get<Rate[][]>(this.url(sheet) + '/inherited'));
      if (seq === this.inheritedSeq) this.inherited.set(levels);
    } catch {
      /* stays as it was; the next load tries again */
    }
  }

  private url(sheet: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}/rates`;
  }

  private async reload(sheet: string | null): Promise<void> {
    const seq = ++this.seq;
    this.list.set([]);
    if (!sheet) return;
    try {
      const rates = await firstValueFrom(this.http.get<Rate[]>(this.url(sheet)));
      if (seq === this.seq) this.list.set(rates);
    } catch {
      /* the list stays empty; the next load tries again */
    }
  }

  async set(grade: string, rate: string, from: string, to: string): Promise<void> {
    const sheet = this.session.sheetId();
    if (!sheet) throw new Error('No sheet loaded.');
    const r = await firstValueFrom(
      this.http.put<Rate>(this.url(sheet), { grade, rate, from, to, user: this.session.user() ?? '' }),
    );
    this.applied(sheet, [r]);
  }

  /** Withdraw the newest version of a grade's rate from a from-date (null: from the start): the
   *  version before it applies again, or the rate is gone. */
  async withdraw(grade: string, from: string | null): Promise<void> {
    const sheet = this.session.sheetId();
    if (!sheet) throw new Error('Load the sheet first.');
    const res = await firstValueFrom(
      this.http.post<{ grade: string; from: string | null; restored: Rate | null }>(this.url(sheet) + '/withdraw', {
        grade,
        from: from ?? '',
        user: this.session.user() ?? '',
      }),
    );
    if (this.session.sheetId() !== sheet) return;
    if (res.restored) this.applied(sheet, [res.restored]);
    else this.list.update((l) => l.filter((x) => x.grade !== grade || x.from !== from));
  }

  /** Import lines of grade,rate,from,to: every line is checked first, then each is set in order.
   *  Resolves to how many were set. */
  async import(text: string): Promise<number> {
    const sheet = this.session.sheetId();
    if (!sheet) throw new Error('Load the sheet first.');
    const set = await firstValueFrom(
      this.http.post<Rate[]>(this.url(sheet) + '/import', { text, user: this.session.user() ?? '' }),
    );
    this.applied(sheet, set);
    return set.length;
  }

  /** Put rates just set on the sheet into the list, each replacing one with its grade and from-date. */
  private applied(sheet: string, set: readonly Rate[]): void {
    if (this.session.sheetId() !== sheet) return;
    this.list.update((l) => {
      let out = l;
      for (const r of set) out = [...out.filter((x) => x.grade !== r.grade || x.from !== r.from), r];
      return out.sort((a, b) => a.grade.localeCompare(b.grade) || (a.from ?? '').localeCompare(b.from ?? ''));
    });
  }
}
