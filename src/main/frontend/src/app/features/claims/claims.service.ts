import { HttpClient } from '@angular/common/http';
import { Injectable, Injector, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { Rates } from '../rates/rates.service';
import { Settings } from '../settings/settings.service';
import { GradeHistory, HoldFrom, gradeOn, heldOn } from '../people/grades';
import { dueCents, formatCents, partCents, toCents } from './money';
import { PoolCuts } from '../pools/pool-cuts';

export interface Claim {
  id: number;
  personId: number;
  /** Two decimals, e.g. "10.00". */
  amount: string;
  /** yyyy-mm-dd. */
  date: string;
  note: string;
  status: ClaimStatus;
  /** Given when the claim is opened (the sheet-wide number, or "<period>-<n>" / "X-<n>" with period numbering); null for a draft or a voided claim. */
  number: string | null;
  /** The due fixed when the claim was settled; null when not settled, or settled while its grade had no rate. */
  settledDue: string | null;
  /** The signed-in user who opened the claim; null for a claim never opened. */
  openedBy: string | null;
  /** Whether the person's last statement bound the claim to a figure. */
  stated: boolean;
  /** The figure the last statement bound the claim to; null when unbound, or when the figure was n/a. */
  statedDue: string | null;
  /** The number of the settled claim a correction (a negative amount) corrects; null for any other claim. */
  corrects: string | null;
  /** Where the claim stands in its person's list: the highest is listed first (newest, or the latest moved in). */
  listed: number;
  /** The due-by (yyyy-mm-dd), fixed when the claim was created: the terms-th business day after its date (weekends and the sheet's holidays skipped). */
  dueBy: string;
  /** The status log, oldest first: "<STATUS> by <user> on <date> due=<due>". */
  log: string[];
  /** The date (yyyy-mm-dd) an OPEN claim was deferred until; null when never deferred. */
  deferUntil: string | null;
  /** The number of proofs added to the claim. */
  proofs: number;
  /** How many of its proofs are photos; the rest are receipts. */
  photoProofs: number;
  /** Whether the claim is held by its own toggle (it still counts in every total). */
  held?: boolean;
  /** The number of the claim this one was split from; null for a claim not split off another. */
  splitFrom: string | null;
  /** The user whose open editor locks the claim for everyone else; null when no editor holds it. */
  lockedBy: string | null;
  /** Whether it was added while its period was soft-closed. */
  lateEntry?: boolean;
  /** The last day (yyyy-mm-dd) a reminder was written for the claim; null when never reminded. */
  reminded?: string | null;
  /** Whether a steward waived the claim's late charge: a waived claim bears no late charge, whatever its overdue state. */
  waived?: boolean;
  /** The claim's external reference, unique on the sheet without regard to case; null when none was given. */
  ref?: string | null;
  /** The claim's tags, sorted and comma separated ("a,b"); null when it has none. */
  tags?: string | null;
  /** The reason the claim was voided with, chosen from the sheet's list; null when none was given. */
  voidReason?: string | null;
  /** The claim's comments, oldest first: "<user> on <date>: <text>". */
  comments?: string[];
  /** The claim's lines, in the order added: "<label> <qty> x <unit>"; with lines its amount is their total. */
  lines?: string[];
  /** The number of the bulk settle batch that settled the claim; null when settled one at a time or never settled. */
  batch?: number | null;
  /** The order claims were added in, across every sheet: a forward-only rate applies only to claims added after it was saved. */
  added?: number;
  /** The people the claim is shared with, in the order they were added, each with the share percent of its due they hold. */
  shares?: ClaimShare[];
  /** The user a steward assigned the claim's review to while it was in REVIEW; null when never assigned. */
  reviewAssigned?: string | null;
}

/** A share of a claim held by another person on the sheet: the holder, their name and the share percent (two decimals). */
export interface ClaimShare {
  personId: number;
  name: string;
  share: string;
}

/** A holder's parts of shared claims (or, negated, a claim's own person's), in cents: of the due, the settled and the open. */
interface Parts {
  due: number;
  settled: number;
  open: number;
}

/** A claim's tags as a list, sorted. */
export function tagsOf(c: Claim): string[] {
  return c.tags ? c.tags.split(',') : [];
}

export type ClaimStatus = 'DRAFT' | 'OPEN' | 'PENDING' | 'SETTLED' | 'VOID' | 'DELETED' | 'REVIEW';

/** A status change a claim's buttons ask for. */
export type ClaimAction = 'open' | 'settle' | 'void' | 'approve' | 'reject' | 'delete' | 'restore' | 'review';

/** Only open (OPEN or PENDING) and settled claims count toward claimed, due-total and the totals. */
export function counts(c: Claim): boolean {
  return isOpen(c) || c.status === 'SETTLED';
}

/** An open claim: OPEN, or PENDING a steward's approval (handled like an OPEN one). */
export function isOpen(c: Claim): boolean {
  return c.status === 'OPEN' || c.status === 'PENDING';
}

/**
 * The status a claim had at the end of a day (yyyy-mm-dd), as its status log records it (each line dated the
 * sheet's today when the change was made): the last line on or before that day; null when the claim was added
 * after it. A claim with no log at all is taken at its status now.
 */
export function statusAt(c: Claim, end: string): ClaimStatus | null {
  if (c.log.length === 0) return c.status;
  let found: ClaimStatus | null = null;
  for (const line of c.log) {
    const m = / on (\d{4}-\d{2}-\d{2}) due=/.exec(line);
    if (m && m[1] <= end) found = line.split(' ')[0] as ClaimStatus;
  }
  return found;
}

/** Whether a statement's bound figure holds the claim: it is bound (a PENDING claim like any other). */
function bound(c: Claim): boolean {
  return c.stated;
}

/** A date (yyyy-mm-dd) moved on by a number of days, worked on the calendar alone (no time zone). */
export function addDays(date: string, days: number): string {
  const [y, m, d] = date.split('-').map(Number);
  const t = new Date(Date.UTC(y, m - 1, d + days));
  const pad = (n: number, w: number) => String(n).padStart(w, '0');
  return `${pad(t.getUTCFullYear(), 4)}-${pad(t.getUTCMonth() + 1, 2)}-${pad(t.getUTCDate(), 2)}`;
}

/** The whole days from one date (yyyy-mm-dd) to another, worked on the calendar alone. */
export function daysBetween(from: string, to: string): number {
  const utc = (d: string) => {
    const [y, m, day] = d.split('-').map(Number);
    return Date.UTC(y, m - 1, day);
  };
  return Math.round((utc(to) - utc(from)) / 86_400_000);
}

/** An overdue count and the due of those claims, in cents. */
interface Overdue {
  count: number;
  cents: number;
}

export interface ClaimFields {
  amount: string;
  /** Blank takes the sheet's today. */
  date: string;
  note: string;
  /** The number of the settled claim a correction corrects; blank for any other claim. */
  corrects: string;
  /** The external reference; blank for none. */
  ref: string;
  /** Comma separated tags; blank for none. */
  tags: string;
}

/** The claims on the active sheet, newest first; filled with the people when a sheet is loaded. */
@Injectable({ providedIn: 'root' })
export class Claims {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly rates = inject(Rates);
  private readonly settings = inject(Settings);
  private readonly injector = inject(Injector);

  readonly list = signal<Claim[]>([]);
  /** Every tag the store holds as ever used on the active sheet, sorted. */
  readonly storedTags = signal<readonly string[]>([]);
  /** Every tag ever used on the sheet: the stored ones and any a claim shown now carries, sorted. */
  readonly usedTags = computed(() => {
    const all = new Set(this.storedTags());
    for (const c of this.list()) for (const t of tagsOf(c)) all.add(t);
    return [...all].sort();
  });
  /** Every calendar month (yyyy-mm) that any claim on the sheet is dated in, in order. */
  /** The number of the sheet's last bulk settle batch; null when there has been none. */
  readonly lastBatch = computed(() =>
    this.list().reduce<number | null>(
      (m, c) => (c.batch != null && (m === null || c.batch > m) ? c.batch : m),
      this.session.sheet()?.lastBatch ?? null,
    ),
  );

  readonly usedMonths = computed(() => [...new Set(this.list().map((c) => c.date.slice(0, 7)))].sort());
  /** Each person's retirement as a hold over every date, by person id: once it applies, their open, unbound
   *  claims count in no live total. A person's own holds and a claim's hold count in every total. */
  readonly holds = signal<ReadonlyMap<number, readonly HoldFrom[]>>(new Map());
  /** The people whose retirement date the sheet's today has reached: their open, unbound claims leave claimed. */
  readonly retired = signal<ReadonlySet<number>>(new Set());
  /** Each person's grade history, by person id: a shared claim's due is worked at its own person's grades. */
  readonly grades = signal<ReadonlyMap<number, GradeHistory>>(new Map());

  /**
   * The parts of the shared claims that count toward the live totals, by person: each holder's part is the claim's
   * amount times their share divided by 100, times the rate of the holder's own grade in force on the claim's date
   * divided by 100, rounded like the claim (0.00 with no rate); a settled claim keeps its parts frozen (its fixed
   * due times the share divided by 100, rounded half to even). A holder gains their parts and the claim's own person
   * loses them. Split as the claim counts: settled (SETTLED) or open (OPEN or PENDING).
   */
  readonly parts = computed(() => {
    const out = new Map<number, Parts>();
    const grades = this.grades();
    const add = (personId: number, part: number, settled: boolean, open: boolean) => {
      const p = out.get(personId) ?? { due: 0, settled: 0, open: 0 };
      out.set(personId, {
        due: p.due + part,
        settled: p.settled + (settled ? part : 0),
        open: p.open + (open ? part : 0),
      });
    };
    for (const c of this.list()) {
      if (!c.shares || c.shares.length === 0) continue;
      const own = grades.get(c.personId);
      if (!own || !this.live(c)) continue;
      const frozen = Claims.frozen(c);
      const d = this.due(c, own);
      if (frozen && d === 'n/a') continue;
      for (const s of c.shares) {
        const holder = grades.get(s.personId);
        if (!holder) continue;
        // a settled claim keeps its parts frozen: of its fixed due; else of its amount at the holder's own grade's rate
        const part = frozen ? dueCents(toCents(d), s.share) : this.holderPartCents(c, holder, s.share);
        if (part === null) continue; // no rate for the holder's grade: a part of 0.00, leaving an n/a due-total n/a
        const settled = c.status === 'SETTLED';
        add(s.personId, part, settled, isOpen(c));
        add(c.personId, -part, settled, isOpen(c));
      }
    }
    return out;
  });

  /**
   * A holder's part of a shared claim: its amount times their share divided by 100, times the rate of the grade the
   * holder held on the claim's date in force on that date, divided by 100, rounded like the claim; null (a part of 0.00) when no rate.
   */
  private holderPartCents(c: Claim, holder: GradeHistory, share: string): number | null {
    const grade = gradeOn(holder, c.date);
    const rate = grade === undefined ? undefined : this.rates.rateOn(grade, c.date, c.added ?? 0);
    return rate === undefined ? null : partCents(toCents(c.amount), share, rate, this.halfUp(c));
  }

  /** Whether a claim counts toward the live totals: it counts, and is not an open claim, unbound by a
   *  statement, dated within a hold of its person. */
  private live(c: Claim): boolean {
    return counts(c) && !this.deferred(c) && !(isOpen(c) && !c.stated && (heldOn(this.holds().get(c.personId) ?? [], c.date)));
  }

  /** Whether a person is active: they have an open (OPEN or PENDING) claim that counts toward the live totals,
   *  dated within the 30 days up to and including the sheet's today. */
  isActive(personId: number): boolean {
    const today = this.session.figureToday();
    if (!today) return false;
    const from = addDays(today, -29);
    return (this.byPerson().get(personId) ?? []).some(
      (c) => isOpen(c) && this.live(c) && c.date >= from && c.date <= today,
    );
  }

  /** Whether a claim counts toward a period's due-total: by the live rules, taken at the status it had at the
   *  end of the period's last day (a claim added after then does not count); deferred as it is now. */
  private liveAt(c: Claim, end: string): boolean {
    const status = statusAt(c, end);
    if (status === null) return false;
    const then = { ...c, status };
    return counts(then) && !this.deferred(c) && !(isOpen(then) && !c.stated && (heldOn(this.holds().get(c.personId) ?? [], c.date)));
  }

  /** Each person's claims, newest first (a claim moved to a person is listed as their newest). */
  readonly byPerson = computed(() => {
    const out = new Map<number, Claim[]>();
    for (const c of [...this.list()].sort((a, b) => b.listed - a.listed)) {
      const l = out.get(c.personId);
      if (l) l.push(c);
      else out.set(c.personId, [c]);
    }
    return out;
  });

  /** A claim whose due was fixed when it was settled. */
  private static frozen(c: Claim): boolean {
    return (c.status === 'SETTLED' || c.status === 'VOID') && c.settledDue !== null;
  }

  /** A claim that keeps a figure whatever the rates: settled with a fixed due, or bound by a statement. */
  private static kept(c: Claim): boolean {
    return Claims.frozen(c) || (bound(c) && c.statedDue !== null);
  }

  /**
   * A person's live due-total for a period: the figures (as shown now) of their claims whose due-by falls in
   * it that count by the live rules at the status they had at the end of the period's last day (each already rounded, at their grade), skipping the ones that are n/a; in cents.
   */
  private personPeriodCents(personId: number, grades: GradeHistory, from: string, to: string): number {
    let sum = 0;
    for (const c of this.byPerson().get(personId) ?? []) {
      if (c.dueBy < from || c.dueBy > to) continue;
      if (!this.liveAt(c, to)) continue;
      const d = this.due(c, grades);
      if (d !== 'n/a') sum += toCents(d);
    }
    return sum;
  }

  /**
   * A person's carried figure for a period: the due (as shown now) of their claims whose due-by falls in a
   * period ending before this one starts and that count by the live rules, still open (OPEN or PENDING) by
   * their status at the end of this period's last day; n/a skipped; with two decimals. In a closed (or
   * soft-closed) period, the figure fixed when it was closed (0.00 for a person added after that). Their opening
   * balance for the period adds to it while it is open.
   */
  personPeriodCarried(
    p: {
      from: string;
      to: string;
      closed?: boolean;
      soft?: boolean;
      personCarried?: Readonly<Record<string, string>>;
      personOpening?: Readonly<Record<string, string>>;
    },
    all: readonly { from: string; to: string }[],
    person: { id: number; grades: GradeHistory },
  ): string {
    if ((p.closed || p.soft) && Object.keys(p.personCarried ?? {}).length > 0) {
      return formatCents(toCents(p.personCarried?.[String(person.id)] ?? '0.00'));
    }
    const earlier = all.filter((q) => q.to < p.from);
    let sum = toCents(p.personOpening?.[String(person.id)] ?? '0.00');
    for (const c of this.byPerson().get(person.id) ?? []) {
      const home = all.find((q) => q.from <= c.dueBy && c.dueBy <= q.to);
      if (!home || !earlier.includes(home)) continue;
      const status = statusAt(c, p.to);
      if (status !== 'OPEN' && status !== 'PENDING') continue;
      if (!this.liveAt(c, p.to)) continue;
      const d = this.due(c, person.grades);
      if (d !== 'n/a') sum += toCents(d);
    }
    return formatCents(sum);
  }

  /**
   * A person's due-total for a period as the screen shows it: the one fixed when the period was closed
   * (0.00 for a person added after that), else worked live.
   */
  shownPersonPeriodDueTotal(
    p: { from: string; to: string; closed: boolean; soft?: boolean; personTotals?: Readonly<Record<string, string>> },
    person: { id: number; grades: GradeHistory },
  ): string {
    return formatCents(this.shownPersonPeriodCents(p, person));
  }

  private shownPersonPeriodCents(
    p: { from: string; to: string; closed: boolean; soft?: boolean; personTotals?: Readonly<Record<string, string>> },
    person: { id: number; grades: GradeHistory },
  ): number {
    if (p.closed || p.soft) return toCents(p.personTotals?.[String(person.id)] ?? '0.00');
    return this.personPeriodCents(person.id, person.grades, p.from, p.to);
  }

  /** A period's due-total as the screen shows it: the sum of the people's figures for it. A period closed
   *  before people's figures were kept shows the total fixed when it was closed. */
  shownPeriodDueTotal(
    p: {
      from: string;
      to: string;
      closed: boolean;
      soft?: boolean;
      closedTotal: string | null;
      personTotals?: Readonly<Record<string, string>>;
    },
    people: readonly { id: number; grades: GradeHistory }[],
  ): string {
    if ((p.closed || p.soft) && p.closedTotal !== null && Object.keys(p.personTotals ?? {}).length === 0) return p.closedTotal;
    return formatCents(people.reduce((s, person) => s + this.shownPersonPeriodCents(p, person), 0));
  }

  /** How many of the sheet's claims belong to a period (their due-by falls in it), VOID and DELETED left out. */
  periodClaimsCount(p: { from: string; to: string }): number {
    return this.list().filter(
      (c) => c.dueBy >= p.from && c.dueBy <= p.to && c.status !== 'VOID' && c.status !== 'DELETED',
    ).length;
  }

  /**
   * A period's classic due-total: the figures (as shown now) of the claims whose due-by falls in it that
   * count by the live rules at their status now (OPEN, PENDING and SETTLED), each already rounded, skipping
   * n/a; in a closed (or soft-closed) period, the figure fixed when it closed.
   */
  classicPeriodDueTotal(
    p: {
      from: string;
      to: string;
      closed: boolean;
      soft?: boolean;
      closedTotal: string | null;
      personTotals?: Readonly<Record<string, string>>;
    },
    people: readonly { id: number; grades: GradeHistory }[],
  ): string {
    if (p.closed || p.soft) return this.shownPeriodDueTotal(p, people);
    let cents = 0;
    for (const person of people) {
      for (const c of this.byPerson().get(person.id) ?? []) {
        if (c.dueBy < p.from || c.dueBy > p.to || !this.live(c)) continue;
        const d = this.due(c, person.grades);
        if (d !== 'n/a') cents += toCents(d);
      }
    }
    return formatCents(cents);
  }

  /**
   * The claims that count toward claimed: ones that count and are not deferred, leaving out corrections. A hold
   * (the person's or the claim's own) does not take a claim out of claimed; only its due figures leave the totals.
   * Once the sheet's today reaches a person's retirement date, their open, unbound claims leave claimed too.
   */
  private readonly claimedList = computed(() => {
    const retired = this.retired();
    return this.list().filter(
      (c) => counts(c) && !this.deferred(c) && c.corrects === null && !(retired.has(c.personId) && isOpen(c) && !c.stated),
    );
  });

  /** Each person's claimed, in cents. */
  readonly claimedCents = computed(() => {
    const out = new Map<number, number>();
    for (const c of this.claimedList()) out.set(c.personId, (out.get(c.personId) ?? 0) + toCents(c.amount));
    return out;
  });

  /** Everyone's claimed added up, with two decimals. */
  readonly total = computed(() => formatCents(this.claimedList().reduce((s, c) => s + toCents(c.amount), 0)));

  /**
   * What is due on a claim: the figure fixed when it was settled, else the figure its person's last
   * statement bound it to, else its amount at the rate in force on the claim's date of the grade its
   * person held on that date raised to the floor in force on its date, with an open overdue claim's late
   * charge worked out on that floored figure on top (a correction has neither), or n/a when no rate of that grade applies then.
   */
  due(c: Claim, grades: GradeHistory): string {
    if (Claims.frozen(c)) return formatCents(toCents(c.settledDue ?? '0'));
    // a statement binds the due as shown, late charge included: it no longer follows today
    if (bound(c)) return c.statedDue === null ? 'n/a' : formatCents(toCents(c.statedDue));
    const figure = this.figureCents(c, grades);
    if (figure === null) return 'n/a';
    if (c.corrects !== null) return formatCents(figure); // a correction has neither floor nor late charge
    // the floor is applied first: the greater of the floor in force on the claim's date and the figure
    const base = Math.max(figure, toCents(this.settings.floorOn(c.date)));
    // the late charge is worked out on the floored figure; a deferred claim is not overdue, so carries none until it is due again
    return formatCents(base + (isOpen(c) && !this.deferred(c) ? this.lateCents(c, base, grades) : 0));
  }

  /**
   * The figure under a claim's due (the one a statement binds), in cents: the figure its person's last
   * statement bound it to, else its live figure (not floored); null (n/a) when there is none.
   */
  private figureCents(c: Claim, grades: GradeHistory): number | null {
    if (bound(c)) return c.statedDue === null ? null : toCents(c.statedDue);
    const grade = gradeOn(grades, c.date);
    const rate = grade === undefined ? undefined : this.rates.rateOn(grade, c.date, c.added ?? 0);
    if (rate === undefined) return null;
    return dueCents(toCents(c.amount), rate, this.halfUp(c)); // not floored: the floor is applied in due(), before the late charge
  }

  /**
   * The late charge on a claim's figure: for each full 30 days the sheet's today is past the claim's due-by,
   * the late percent in force on that boundary date (the due-by plus 30, 60, 90 ... days) of the figure
   * plus the charges of the boundaries before it (compounding), each rounded like a due, and the charges added up; a boundary whose percent is 0.00 adds nothing.
   * A bound claim's due is the one its statement bound, late charge included.
   */
  private lateCents(c: Claim, figure: number, grades: GradeHistory): number {
    const today = this.session.figureToday();
    if (!today || c.corrects !== null) return 0; // a correction carries no late charge
    if (c.waived) return 0; // a waived claim bears no late charge
    const dueBy = this.graceDueBy(c, grades);
    const days = daysBetween(dueBy, today);
    const periods = days > 0 ? Math.floor(days / 30) : 0;
    const halfUp = this.halfUp(c);
    let total = 0;
    for (let k = 1; k <= periods; k++) {
      const pct = this.settings.latePctOn(addDays(dueBy, 30 * k));
      if (toCents(pct) === 0) continue;
      total += dueCents(figure + total, pct, halfUp);
    }
    return total;
  }

  /**
   * Whether a claim's live figures round half up: it (or, for a correction, the claim it corrects) is dated
   * before the policy date — the sheet's setting, else its today. On or after it they round half to even.
   * A rounding mode in force on that date (half-up, half-even) decides instead of the policy date.
   */
  private halfUp(c: Claim): boolean {
    let date = c.date;
    if (c.corrects !== null) {
      const corrected = this.list().find((o) => o.number === c.corrects);
      if (corrected) date = corrected.date;
    }
    const mode = this.settings.roundingOn(date);
    if (mode !== null) return mode === 'half-up';
    const policy = this.settings.policyDate() || this.session.figureToday();
    if (!policy) return false;
    return date < policy;
  }

  /**
   * A person's due-total in cents: the sum of the figures of their claims that count (each already
   * rounded). Null (n/a) when the grade in force today has no rate in force today, unless a settled or
   * stated claim keeps a figure, or a claim has one at another grade the person held on its date; then it
   * is the sum of the figures there are.
   */
  private personDueCents(personId: number, grades: GradeHistory): number | null {
    const sum = this.personSumCents(personId, grades);
    const cap = this.personCapCents(personId);
    return sum === null || cap === null || sum <= cap ? sum : cap;
  }

  /** What a person's due-total is held to: the cap in force on the date of their latest claim that counts (the
   *  sheet's today when none) less their cut total, not below 0.00; null when no cap. */
  private personCapCents(personId: number): number | null {
    const cap = this.capCents(personId);
    return cap === null ? null : Math.max(0, cap - this.cutCents(personId));
  }

  /** A person's cut total in cents (resolved lazily: the cuts depend on people, which depend on claims). */
  private cutCents(personId: number): number {
    return toCents(this.injector.get(PoolCuts).personTotal(personId));
  }

  /** A person's cap in cents: the one in force on the date of their latest claim that counts toward their
   *  due-total, else on the sheet's today; null when there is none. */
  private capCents(personId: number): number | null {
    let latest: string | null = null;
    for (const c of this.byPerson().get(personId) ?? []) {
      if (this.live(c) && (latest === null || c.date > latest)) latest = c.date;
    }
    const cap = latest === null ? this.settings.cap() : this.settings.capOn(latest);
    return cap === null || cap === '' ? null : toCents(cap);
  }

  /** How much the cap holds a person's figures back: their figures over what their due-total is held to (the cap less
   *  their cut total, not below 0.00), two decimals; 0.00 when not over it or n/a. */
  excess(personId: number, grades: GradeHistory): string {
    const sum = this.personSumCents(personId, grades);
    const held = this.personCapCents(personId);
    if (sum === null || held === null) return formatCents(0);
    return formatCents(sum <= held ? 0 : sum - held);
  }

  /** The sum of a person's figures before the cap; null (n/a) as for the due-total. */
  private personSumCents(personId: number, grades: GradeHistory): number | null {
    const mine = (this.byPerson().get(personId) ?? []).filter((c) => this.live(c));
    const today = this.session.figureToday() ?? '';
    const grade = gradeOn(grades, today);
    const rescued = mine.some(
      (c) =>
        Claims.kept(c) ||
        ((gradeOn(grades, c.date) !== grade || c.date <= today) && this.figureCents(c, grades) !== null),
    );
    const parts = this.parts().get(personId);
    if ((grade === undefined || !this.rates.current().has(grade)) && !rescued && !parts) return null;
    let sum = parts?.due ?? 0;
    for (const c of mine) {
      const d = this.due(c, grades);
      if (d !== 'n/a') sum += toCents(d);
    }
    return sum;
  }

  /**
   * A person's settled and open due in cents: the figures of their claims that count toward the
   * due-total (before the cap), split into SETTLED ones (at their frozen figures) and open (OPEN or
   * PENDING) ones; n/a figures are skipped.
   */
  private personSplitCents(personId: number, grades: GradeHistory): { settled: number; open: number; scored: number } {
    const parts = this.parts().get(personId);
    let settled = parts?.settled ?? 0;
    let open = parts?.open ?? 0;
    let scored = 0;
    for (const c of this.byPerson().get(personId) ?? []) {
      if (!this.live(c)) continue;
      const d = this.due(c, grades);
      if (d === 'n/a') continue;
      if (c.status === 'SETTLED') {
        settled += toCents(d);
        // a correction does not count toward the score
        if (!c.corrects) scored += toCents(d);
      } else if (isOpen(c)) open += toCents(d);
    }
    return { settled, open, scored };
  }

  /** A person's settled-total: the due of their SETTLED claims that count. */
  settledTotal(personId: number, grades: GradeHistory): string {
    return formatCents(this.personSplitCents(personId, grades).settled);
  }

  /**
   * A person's score: their settled figures (the due of their SETTLED claims that count and correct nothing) divided by 100, minus 5
   * for every overdue claim of theirs that counts, rounded half to even to a whole number.
   */
  score(personId: number, grades: GradeHistory): string {
    // in hundredths of a cent of score units: settled cents / 10000 - 5 per overdue claim
    const scaled = this.personSplitCents(personId, grades).scored - 50000 * this.personOverdue(personId, grades).count;
    const q = Math.floor(scaled / 10000);
    const r = scaled - q * 10000;
    const n = r > 5000 || (r === 5000 && q % 2 !== 0) ? q + 1 : q;
    return n === 0 ? '0' : String(n);
  }

  /** A person's open-total: the due of their OPEN and PENDING claims that count. */
  openTotal(personId: number, grades: GradeHistory): string {
    return formatCents(this.personSplitCents(personId, grades).open);
  }

  /** A person's settled-total in cents. */
  settledCents(personId: number, grades: GradeHistory): number {
    return this.personSplitCents(personId, grades).settled;
  }

  /** A person's open-total in cents. */
  openCents(personId: number, grades: GradeHistory): number {
    return this.personSplitCents(personId, grades).open;
  }

  /** The sheet's settled-total: everyone's settled-total added up, trimmed (the single highest and lowest left
   *  out when three or more people have one). */
  sheetSettledTotal(people: readonly { id: number; grades: GradeHistory }[]): string {
    return formatCents(trimmedSum(people.map((p) => this.personSplitCents(p.id, p.grades).settled)));
  }

  /** The sheet's open-total: everyone's open-total added up, trimmed (the single highest and lowest left out
   *  when three or more people have one). */
  sheetOpenTotal(people: readonly { id: number; grades: GradeHistory }[]): string {
    return formatCents(trimmedSum(people.map((p) => this.personSplitCents(p.id, p.grades).open)));
  }

  /** A person's due-total, or n/a when their grade has no rate in force today and no settled claim keeps a figure. */
  /** A person's due-total in cents as the row shows it; null when it reads n/a. */
  dueCents(personId: number, grades: GradeHistory): number | null {
    return this.personDueCents(personId, grades);
  }

  dueTotal(personId: number, grades: GradeHistory): string {
    const cents = this.personDueCents(personId, grades);
    return cents === null ? 'n/a' : formatCents(cents);
  }

  /** A claim's due-by: fixed when it was created; it does not move with the terms or the claim's date. */
  dueBy(c: Claim): string {
    return c.dueBy;
  }

  /**
   * The date a claim's overdue and late charge count from: its due-by plus the grace days in force on its date
   * for the grade its person held on its date (the due-by itself when there is no grace).
   */
  graceDueBy(c: Claim, grades: GradeHistory): string {
    const grace = this.settings.graceOn(gradeOn(grades, c.date), c.date);
    return grace > 0 ? addDays(c.dueBy, grace) : c.dueBy;
  }

  /** The day a claim went to REVIEW (the sheet's today then), from the last REVIEW line of its status log; null when none. */
  reviewDay(c: Claim): string | null {
    let day: string | null = null;
    for (const line of c.log ?? []) {
      const m = /^REVIEW by .* on (\d{4}-\d{2}-\d{2})/.exec(line);
      if (m) day = m[1];
    }
    return day;
  }

  /** Whether a claim is review-late: it is in REVIEW and its review day plus the sheet's review SLA is before the sheet's today. */
  reviewLate(c: Claim): boolean {
    const sla = this.settings.reviewSla();
    const today = this.session.figureToday();
    if (sla === null || !today || (c.status as string) !== 'REVIEW') return false;
    const day = this.reviewDay(c);
    return day !== null && addDays(day, Number(sla)) < today;
  }

  /** The day a claim last went to PENDING (the sheet's today then), from the last PENDING line of its status log; null when none. */
  pendingDay(c: Claim): string | null {
    let day: string | null = null;
    for (const line of c.log ?? []) {
      const m = /^PENDING by .* on (\d{4}-\d{2}-\d{2})/.exec(line);
      if (m) day = m[1];
    }
    return day;
  }

  /** Whether a claim is pending-late: it is PENDING and its pending day plus the sheet's pending SLA is before the sheet's today. */
  pendingLate(c: Claim): boolean {
    const sla = this.settings.pendingSla();
    const today = this.session.figureToday();
    if (sla === null || !today || c.status !== 'PENDING') return false;
    const day = this.pendingDay(c);
    return day !== null && addDays(day, Number(sla)) < today;
  }

  /** Whether a claim is overdue: it is open, not deferred, and its due-by plus its grace is before the sheet's today. */
  overdue(c: Claim, grades: GradeHistory): boolean {
    const today = this.session.figureToday();
    return isOpen(c) && !this.deferred(c) && !!today && this.graceDueBy(c, grades) < today;
  }

  /**
   * Whether a claim is deferred now: OPEN (or voided, or settled while bound, which keep its deferral) with a
   * deferred-until date after the sheet's today, and not bound by a statement (the deferral of a bound claim
   * takes effect only once the binding ends). Until then it
   * counts in no total, is not overdue, cannot be settled and is left unbound by a statement.
   */
  deferred(c: Claim): boolean {
    const today = this.session.figureToday();
    return (c.status === 'OPEN' || c.status === 'VOID' || c.status === 'SETTLED') && !c.stated && !!c.deferUntil && !!today && c.deferUntil > today;
  }

  /** The date a claim was last deferred until (kept once the deferral has passed); blank when never deferred. */
  deferredUntil(c: Claim): string {
    return c.deferUntil ?? '';
  }

  /** A person's overdue claims that count live, and their due added up (skipping n/a). */
  private personOverdue(personId: number, grades: GradeHistory): Overdue {
    let count = 0;
    let cents = 0;
    for (const c of this.byPerson().get(personId) ?? []) {
      if (!this.live(c) || !this.overdue(c, grades)) continue;
      count++;
      const d = this.due(c, grades);
      if (d !== 'n/a') cents += toCents(d);
    }
    return { count, cents };
  }

  /**
   * The due of a person's open (OPEN or PENDING) claims that count, split by the claim's age on the sheet's
   * today (days from its date): 0 to 30, 31 to 60, 61 or more. A claim dated after today is 0 to 30; n/a is skipped.
   */
  aged(personId: number, grades: GradeHistory): { d0to30: string; d31to60: string; d61: string } {
    return agedFigures(this.agedCents(personId, grades));
  }

  /** A person's open due by age bucket, in cents (see {@link aged}). */
  private agedCents(personId: number, grades: GradeHistory): number[] {
    const today = this.session.figureToday();
    const cents = [0, 0, 0];
    for (const c of this.byPerson().get(personId) ?? []) {
      if (!isOpen(c) || !this.live(c)) continue;
      const d = this.due(c, grades);
      if (d === 'n/a') continue;
      const age = today ? daysBetween(c.date, today) : 0;
      cents[age <= 30 ? 0 : age <= 60 ? 1 : 2] += toCents(d);
    }
    return cents;
  }

  /** The sheet's open due by age: everyone's age buckets added up, not trimmed. */
  sheetAged(people: readonly { id: number; grades: GradeHistory }[]): { d0to30: string; d31to60: string; d61: string } {
    const cents = [0, 0, 0];
    for (const p of people) this.agedCents(p.id, p.grades).forEach((v, i) => (cents[i] += v));
    return agedFigures(cents);
  }

  /** How many of a person's claims that count are overdue. */
  overdueCount(personId: number, grades: GradeHistory): number {
    return this.personOverdue(personId, grades).count;
  }

  /** The due of a person's overdue claims that count. */
  overdueTotal(personId: number, grades: GradeHistory): string {
    return formatCents(this.personOverdue(personId, grades).cents);
  }

  /** How many claims that count are overdue across the sheet. */
  sheetOverdueCount(people: readonly { id: number; grades: GradeHistory }[]): number {
    return people.reduce((s, p) => s + this.personOverdue(p.id, p.grades).count, 0);
  }

  /**
   * The sheet's overdue-total: everyone's overdue-total added up, trimmed (the single highest and
   * lowest left out when three or more people have one).
   */
  sheetOverdueTotal(people: readonly { id: number; grades: GradeHistory }[]): string {
    return formatCents(trimmedSum(people.map((p) => this.personOverdue(p.id, p.grades).cents)));
  }

  /**
   * A person's backing: over the patrons, each patron's figure (their settled figures added up, over their
   * SETTLED claims dated within the 90 days up to and including the sheet's today, each at its frozen figure)
   * times their share (hundredths of a percent) divided by 100, added up exactly and rounded half to even;
   * 0.00 with none.
   */
  backing(patrons: readonly { person: { id: number }; share: number }[]): string {
    const today = this.session.figureToday();
    if (!today) return formatCents(0);
    const from = addDays(today, -89);
    let total = 0n; // ten-thousandths of a cent
    for (const p of patrons) {
      let cents = 0;
      for (const c of this.byPerson().get(p.person.id) ?? []) {
        if (c.status === 'SETTLED' && c.settledDue !== null && c.date >= from && c.date <= today) {
          cents += toCents(c.settledDue);
        }
      }
      total += BigInt(cents) * BigInt(p.share);
    }
    const neg = total < 0n;
    const abs = neg ? -total : total;
    let q = abs / 10000n;
    const r = (abs % 10000n) * 2n;
    if (r > 10000n || (r === 10000n && q % 2n === 1n)) q += 1n;
    return formatCents(Number(neg ? -q : q));
  }

  /** A tag's due-total: the due of the claims that count which carry it or whose person does (once), of the people given, skipping n/a. */
  tagDueTotal(tag: string, people: readonly { id: number; grades: GradeHistory; tags?: string | null }[]): string {
    let cents = 0;
    for (const p of people) {
      // a claim counts once for the tag when it or its person carries it
      const personHas = (p.tags ? p.tags.split(',') : []).includes(tag);
      for (const c of this.byPerson().get(p.id) ?? []) {
        if (!this.live(c) || !(personHas || tagsOf(c).includes(tag))) continue;
        const d = this.due(c, p.grades);
        if (d !== 'n/a') cents += toCents(d);
      }
    }
    return formatCents(cents);
  }

  /** A month's due-total: the due of the claims that count dated in that month (yyyy-mm), of the people given, skipping n/a. */
  monthDueTotal(month: string, people: readonly { id: number; grades: GradeHistory }[]): string {
    let cents = 0;
    for (const p of people) {
      for (const c of this.byPerson().get(p.id) ?? []) {
        if (!this.live(c) || c.date.slice(0, 7) !== month) continue;
        const d = this.due(c, p.grades);
        if (d !== 'n/a') cents += toCents(d);
      }
    }
    return formatCents(cents);
  }

  /** Everyone's due-total added up, skipping the people whose due-total is n/a. */
  sheetDueTotal(people: readonly { id: number; grades: GradeHistory }[]): string {
    return formatCents(people.reduce((s, p) => s + (this.personDueCents(p.id, p.grades) ?? 0), 0));
  }

  /**
   * The sheet's due-total: everyone's due-total added up, skipping n/a, trimmed (the single highest
   * and lowest left out when three or more people have a figure).
   */
  sheetTrimmedDueTotal(people: readonly { id: number; grades: GradeHistory }[]): string {
    const figures: number[] = [];
    for (const p of people) {
      const d = this.personDueCents(p.id, p.grades);
      if (d !== null && d !== undefined) figures.push(d);
    }
    return formatCents(trimmedSum(figures));
  }

  /** How many of a person's claims have the given status. */
  statusCount(personId: number, status: string): number {
    return (this.byPerson().get(personId) ?? []).filter((c) => (c.status as string) === status).length;
  }

  claimed(personId: number): string {
    return formatCents(this.claimedCents().get(personId) ?? 0);
  }

  set(claims: Claim[]): void {
    this.list.set(claims);
    this.selected.set(new Set());
  }

  /** The ids of the claims ticked for a bulk action. */
  readonly selected = signal<ReadonlySet<number>>(new Set());

  /** Tick or untick a claim for a bulk action. */
  select(id: number, on: boolean): void {
    this.selected.update((s) => {
      const next = new Set(s);
      if (on) next.add(id);
      else next.delete(id);
      return next;
    });
  }

  /**
   * Open every ticked claim, one at a time in list order (the people in the order given, each
   * person's claims newest first) so their numbers follow that order. A claim the store refuses to
   * open is left as it is. Answers how many were opened and how many refused; clears the ticks.
   */
  async bulkOpen(personOrder: readonly number[]): Promise<{ opened: number; refused: number }> {
    const r = await this.bulkStatus(personOrder, 'open');
    return { opened: r.done, refused: r.refused };
  }

  /**
   * Settle every ticked claim in list order, all or nothing, by the rules of settling one claim: a
   * claim that goes to PENDING counts as settled. When the store refuses any of them it settles none,
   * and every one counts as refused. Answers how many were settled and how many refused; clears the ticks.
   */
  async bulkSettle(personOrder: readonly number[]): Promise<{ settled: number; refused: number }> {
    const ordered = this.selectedInOrder(personOrder);
    this.selected.set(new Set());
    if (ordered.length === 0) return { settled: 0, refused: 0 };
    const { user, sheetId } = this.context();
    try {
      const r = await firstValueFrom(
        this.http.post<{ batch: number | null; settled: number; claims: Claim[] }>(
          `${this.base(sheetId)}/bulk-settle`,
          { user, claimIds: ordered },
        ),
      );
      if (this.session.sheet()?.id === sheetId) {
        const byId = new Map(r.claims.map((c) => [c.id, c]));
        this.list.update((l) => l.map((c) => byId.get(c.id) ?? c));
      }
      return { settled: r.settled, refused: 0 };
    } catch {
      return { settled: 0, refused: ordered.length };
    }
  }

  /**
   * Move every ticked claim to one person, one at a time in list order, by the rules of moving one
   * claim; one the store refuses is left as it is. Answers how many were moved and how many refused;
   * clears the ticks.
   */
  async bulkReassign(personOrder: readonly number[], personId: number): Promise<{ reassigned: number; refused: number }> {
    let reassigned = 0;
    let refused = 0;
    for (const id of this.selectedInOrder(personOrder)) {
      try {
        await this.reassign(id, personId, true);
        reassigned++;
      } catch {
        refused++;
      }
    }
    this.selected.set(new Set());
    return { reassigned, refused };
  }

  /**
   * Re-date every ticked claim to one date, one at a time in list order, by the rules of re-dating one
   * claim; one the store refuses is left as it is. Answers how many were re-dated and how many refused;
   * clears the ticks.
   */
  async bulkRedate(personOrder: readonly number[], date: string): Promise<{ redated: number; refused: number }> {
    let redated = 0;
    let refused = 0;
    for (const id of this.selectedInOrder(personOrder)) {
      try {
        await this.redate(id, date);
        redated++;
      } catch {
        refused++;
      }
    }
    this.selected.set(new Set());
    return { redated, refused };
  }

  /**
   * Void every ticked claim, one at a time in list order, exactly as voiding its row would (with the
   * given reason, when the sheet has void reasons); one the store refuses is left as it is. Answers
   * how many were voided and how many refused; clears the ticks.
   */
  async bulkVoid(personOrder: readonly number[], reason?: string): Promise<{ voided: number; refused: number }> {
    let voided = 0;
    let refused = 0;
    for (const id of this.selectedInOrder(personOrder)) {
      try {
        await this.changeStatus(id, 'void', reason);
        voided++;
      } catch {
        refused++;
      }
    }
    this.selected.set(new Set());
    return { voided, refused };
  }

  /** Apply one status action to every ticked claim in list order; counts those done and refused. */
  private async bulkStatus(
    personOrder: readonly number[],
    action: ClaimAction,
    batch?: string,
  ): Promise<{ done: number; refused: number }> {
    const ordered = this.selectedInOrder(personOrder);
    let done = 0;
    let refused = 0;
    for (const id of ordered) {
      try {
        await this.changeStatus(id, action, undefined, batch);
        done++;
      } catch {
        refused++;
      }
    }
    this.selected.set(new Set());
    return { done, refused };
  }

  /** The ticked claims in list order: the people in the order given, each person's claims newest first. */
  private selectedInOrder(personOrder: readonly number[]): number[] {
    const chosen = this.selected();
    const byPerson = this.byPerson();
    const ordered: number[] = [];
    for (const pid of personOrder) {
      for (const c of byPerson.get(pid) ?? []) if (chosen.has(c.id)) ordered.push(c.id);
    }
    // a ticked claim whose person is not in the order (should not happen) goes last
    for (const id of chosen) if (!ordered.includes(id)) ordered.push(id);
    return ordered;
  }

  async add(personId: number, f: ClaimFields): Promise<void> {
    const { user, sheetId } = this.context();
    const claim = await firstValueFrom(
      this.http.post<Claim>(`${this.base(sheetId)}/people/${personId}/claims`, { user, ...f }),
    );
    if (this.session.sheet()?.id === sheetId) this.list.update((l) => [claim, ...l]);
  }

  /** Add a DRAFT claim from a claim template (its amount and note as they are now). Rejects when the store refuses it. */
  async addFromTemplate(personId: number, template: string): Promise<void> {
    const { user, sheetId } = this.context();
    const claim = await firstValueFrom(
      this.http.post<Claim>(`${this.base(sheetId)}/people/${personId}/template-claims`, { user, template }),
    );
    if (this.session.sheet()?.id === sheetId) this.list.update((l) => [claim, ...l]);
  }

  /** Open a claim's editor: lock the claim for the signed-in user. Rejects when the store refuses it
   *  (a viewer, a claim that cannot be edited, or one another user's editor holds). */
  async lock(id: number): Promise<void> {
    const { user, sheetId } = this.context();
    const claim = await firstValueFrom(this.http.put<Claim>(`${this.base(sheetId)}/claims/${id}/lock`, { user }));
    if (this.session.sheet()?.id === sheetId) {
      // one editor holds one claim: the store released any other this user held
      this.list.update((l) =>
        l.map((c) => (c.id === claim.id ? claim : c.lockedBy === user ? { ...c, lockedBy: null } : c)),
      );
    }
  }

  /** Cancel a claim's editor: release the signed-in user's lock on it. */
  async unlock(id: number): Promise<void> {
    const { user, sheetId } = this.context();
    const claim = await firstValueFrom(this.http.put<Claim>(`${this.base(sheetId)}/claims/${id}/unlock`, { user }));
    if (this.session.sheet()?.id === sheetId) {
      this.list.update((l) => l.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  async edit(id: number, f: ClaimFields): Promise<void> {
    const { user, sheetId } = this.context();
    const claim = await firstValueFrom(this.http.put<Claim>(`${this.base(sheetId)}/claims/${id}`, { user, ...f }));
    if (this.session.sheet()?.id === sheetId) {
      this.list.update((l) => l.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /**
   * Open, settle, void (with a reason chosen from the sheet's list, while it has any), approve or reject (with a reason) a claim; the store refuses a change its status
   * does not allow.
   */
  async changeStatus(id: number, action: ClaimAction, reason?: string, batch?: string, on?: string): Promise<void> {
    const { user, sheetId } = this.context();
    const claim = await firstValueFrom(
      this.http.put<Claim>(`${this.base(sheetId)}/claims/${id}/status`, { user, action, reason, batch, on }),
    );
    if (this.session.sheet()?.id === sheetId) {
      this.list.update((l) => l.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /**
   * Re-settle a SETTLED claim (a steward only): it is frozen again at today's live figure. The store refuses
   * any other user, any other status, and a claim in a closed period.
   */
  async resettle(id: number): Promise<void> {
    const { user, sheetId } = this.context();
    const claim = await firstValueFrom(this.http.put<Claim>(`${this.base(sheetId)}/claims/${id}/resettle`, { user }));
    if (this.session.sheet()?.id === sheetId) {
      this.list.update((l) => l.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /**
   * Defer an OPEN claim until a date after the sheet's today; the store refuses any other status, a date
   * not after today, and a claim in a closed period.
   */
  async defer(id: number, until: string): Promise<void> {
    const { user, sheetId } = this.context();
    const claim = await firstValueFrom(this.http.put<Claim>(`${this.base(sheetId)}/claims/${id}/defer`, { user, until }));
    if (this.session.sheet()?.id === sheetId) {
      this.list.update((l) => l.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /**
   * Re-date an OPEN or PENDING claim (a steward only); the store refuses any other status or user, a date
   * after the person's retirement, and a claim in a closed period or a new date inside one.
   */
  async redate(id: number, date: string): Promise<void> {
    const { user, sheetId } = this.context();
    const claim = await firstValueFrom(this.http.put<Claim>(`${this.base(sheetId)}/claims/${id}/redate`, { user, date }));
    if (this.session.sheet()?.id === sheetId) {
      this.list.update((l) => l.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /**
   * Set a DRAFT, OPEN or PENDING claim's due-by directly (a steward only); it stays as set. The store refuses
   * anyone else, any other status, and a claim in a closed period or a new due-by inside one.
   */
  async setDueBy(id: number, dueBy: string): Promise<void> {
    const { user, sheetId } = this.context();
    const claim = await firstValueFrom(this.http.put<Claim>(`${this.base(sheetId)}/claims/${id}/due-by`, { user, dueBy }));
    if (this.session.sheet()?.id === sheetId) {
      this.list.update((l) => l.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /** Hold or release (a toggle) an OPEN or PENDING claim; the store refuses any other status. */
  async hold(id: number): Promise<void> {
    const { user, sheetId } = this.context();
    const claim = await firstValueFrom(this.http.put<Claim>(`${this.base(sheetId)}/claims/${id}/hold`, { user }));
    if (this.session.sheet()?.id === sheetId) {
      this.list.update((l) => l.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /** Assign a REVIEW claim to a user (a steward only); the store refuses anyone else, a blank user or any other status. */
  async assignReview(id: number, assignee: string): Promise<void> {
    const { user, sheetId } = this.context();
    const claim = await firstValueFrom(
      this.http.put<Claim>(`${this.base(sheetId)}/claims/${id}/review-assign`, { user, assignee }),
    );
    if (this.session.sheet()?.id === sheetId) {
      this.list.update((l) => l.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /** Waive an OPEN or PENDING claim's late charge (a steward only); the store refuses anyone else, any other status, or a claim already waived. */
  async waive(id: number): Promise<void> {
    const { user, sheetId } = this.context();
    const claim = await firstValueFrom(this.http.put<Claim>(`${this.base(sheetId)}/claims/${id}/waive`, { user }));
    if (this.session.sheet()?.id === sheetId) {
      this.list.update((l) => l.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /** Remind an OPEN or PENDING claim; the store refuses any other status, or a second reminder on the same day. */
  async remind(id: number): Promise<void> {
    const { user, sheetId } = this.context();
    const claim = await firstValueFrom(this.http.put<Claim>(`${this.base(sheetId)}/claims/${id}/remind`, { user }));
    if (this.session.sheet()?.id === sheetId) {
      this.list.update((l) => l.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /**
   * Share a claim with a person on the sheet: they hold the share percent of its due. The store refuses the claim's
   * own person, a person already holding a share, a share not above 0.00, shares adding up to more than 100.00, and a
   * SETTLED, VOID or DELETED claim.
   */
  async share(id: number, personId: number, share: string): Promise<void> {
    const { user, sheetId } = this.context();
    const claim = await firstValueFrom(
      this.http.post<Claim>(`${this.base(sheetId)}/claims/${id}/shares`, { user, personId, share }),
    );
    if (this.session.sheet()?.id === sheetId) {
      this.list.update((l) => l.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /** Comment a claim; the store refuses an empty comment. */
  async addComment(id: number, text: string): Promise<void> {
    const { user, sheetId } = this.context();
    const claim = await firstValueFrom(
      this.http.post<Claim>(`${this.base(sheetId)}/claims/${id}/comments`, { user, text }),
    );
    if (this.session.sheet()?.id === sheetId) {
      this.list.update((l) => l.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /** Add a line to a DRAFT claim; the store refuses a bad line, a claim not a DRAFT, locked or in a closed period. */
  async addLine(id: number, line: { label: string; qty: string; unit: string }): Promise<void> {
    const { user, sheetId } = this.context();
    const claim = await firstValueFrom(
      this.http.post<Claim>(`${this.base(sheetId)}/claims/${id}/lines`, { user, ...line }),
    );
    if (this.session.sheet()?.id === sheetId) {
      this.list.update((l) => l.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /**
   * Add a proof to a claim, of the kind chosen (receipt or photo; none chosen: a receipt); the store refuses a
   * SETTLED or VOID claim, and a claim in a closed period.
   */
  async addProof(id: number, kind?: string): Promise<void> {
    const { user, sheetId } = this.context();
    const body = kind ? { user, kind } : { user };
    const claim = await firstValueFrom(this.http.put<Claim>(`${this.base(sheetId)}/claims/${id}/proof`, body));
    if (this.session.sheet()?.id === sheetId) {
      this.list.update((l) => l.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /**
   * Move a DRAFT, OPEN or PENDING claim to another person (a steward only); the store refuses any other.
   * The claim keeps its date, takes the next number of its sequence when numbered, and loses any figure a statement bound it to.
   */
  async reassign(id: number, personId: number, bulk = false): Promise<void> {
    const { user, sheetId } = this.context();
    const claim = await firstValueFrom(
      this.http.put<Claim>(`${this.base(sheetId)}/claims/${id}/reassign`, { user, personId, bulk }),
    );
    if (this.session.sheet()?.id === sheetId) {
      this.list.update((l) => l.map((c) => (c.id === claim.id ? claim : c)));
    }
  }

  /**
   * Split an amount off an OPEN claim: it keeps the rest, and a new OPEN claim with the amount is listed
   * under its person. The store refuses any other status, a claim in a closed period, an amount not above
   * 0.00 and below the claim's, and a user whose role may not open a claim.
   */
  async split(id: number, amount: string): Promise<void> {
    const { user, sheetId } = this.context();
    const r = await firstValueFrom(
      this.http.put<{ original: Claim; created: Claim }>(`${this.base(sheetId)}/claims/${id}/split`, { user, amount }),
    );
    if (this.session.sheet()?.id === sheetId) {
      this.list.update((l) => [r.created, ...l.map((c) => (c.id === r.original.id ? r.original : c))]);
    }
  }

  /**
   * Part-settle an OPEN claim: the amount is split off it and the new claim is settled at once by the user
   * (PENDING when above the clerk limit). The four-eyes and proof rules are judged on the original claim; a
   * refused split or settle refuses the whole action.
   */
  async settlePart(id: number, amount: string): Promise<void> {
    const { user, sheetId } = this.context();
    const r = await firstValueFrom(
      this.http.put<{ original: Claim; created: Claim }>(`${this.base(sheetId)}/claims/${id}/settle-part`, {
        user,
        amount,
      }),
    );
    if (this.session.sheet()?.id === sheetId) {
      this.list.update((l) => [r.created, ...l.map((c) => (c.id === r.original.id ? r.original : c))]);
    }
  }

  /** Put a person's claims as the store now holds them in place of the ones shown. */
  replaceOf(personId: number, claims: Claim[]): void {
    this.list.update((l) => [...claims, ...l.filter((c) => c.personId !== personId)]);
  }

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}`;
  }

  private context(): { user: string; sheetId: string } {
    const user = this.session.user();
    const sheet = this.session.sheet();
    if (!user || !sheet) throw new Error('Load a sheet first.');
    return { user, sheetId: sheet.id };
  }
}

/** The figures added up, leaving out the single highest and lowest when there are three or more. */
export function trimmedSum(figures: readonly number[]): number {
  const sum = figures.reduce((s, f) => s + f, 0);
  return figures.length >= 3 ? sum - Math.max(...figures) - Math.min(...figures) : sum;
}

function agedFigures(cents: number[]): { d0to30: string; d31to60: string; d61: string } {
  return { d0to30: formatCents(cents[0]), d31to60: formatCents(cents[1]), d61: formatCents(cents[2]) };
}
