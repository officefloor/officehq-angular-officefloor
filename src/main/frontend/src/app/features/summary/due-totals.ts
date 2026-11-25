import { Injectable, computed, inject } from '@angular/core';
import { Session } from '../../core/session';
import { Claim, Claims, counts, countsAsOf, isOpen, money, overdue, statusAsOf, toCents } from '../claims/claims';
import { People, gradeOn } from '../people/people';
import { Period, Periods, fixed, periodOf } from '../periods/periods';
import { Pools } from '../pools/pools';
import { Rates, addDays, claimDueCents, holderPartCents, lateFrom, ownPartCents } from '../rates/rates';
import { Settings } from '../settings/settings';

/** Every status a claim's count is summarised under. */
export const STATUSES = ['DRAFT', 'OPEN', 'PENDING', 'SETTLED', 'VOID', 'REVIEW'] as const;

/** True when the claim is in REVIEW and its review day (the sheet's today when it last went to
 *  REVIEW, from its status log) plus the review SLA in days is before {@code today}; false when
 *  there is no SLA ('' or null). */
export function reviewLate(c: Claim, sla: string | null, today: string | null): boolean {
  if (c.status !== 'REVIEW' || !sla || !today) return false;
  let day: string | null = null;
  for (const l of c.log ?? []) if (l.status === 'REVIEW') day = l.on;
  return day !== null && addDays(day, Number(sla)) < today;
}

/** True when the claim is PENDING and its pending day (the sheet's today when it last went to
 *  PENDING, from its status log) plus the pending SLA in days is before {@code today}; false when
 *  there is no SLA ('' or null). */
export function pendingLate(c: Claim, sla: string | null, today: string | null): boolean {
  if (c.status !== 'PENDING' || !sla || !today) return false;
  let day: string | null = null;
  for (const l of c.log ?? []) if (l.status === 'PENDING') day = l.on;
  return day !== null && addDays(day, Number(sla)) < today;
}

/** The due-totals the screen shows, computed once so the people list, the periods and the summary
 *  always agree. */
@Injectable({ providedIn: 'root' })
export class DueTotals {
  private readonly session = inject(Session);
  private readonly people = inject(People);
  private readonly claims = inject(Claims);
  private readonly periods = inject(Periods);
  private readonly rates = inject(Rates);
  private readonly settings = inject(Settings);
  private readonly pools = inject(Pools);

  /** The people on the sheet by id. */
  private readonly peopleById = computed(() => new Map(this.people.list().map((p) => [p.id, p])));

  /** A holder's grade on a claim's date, by the holder's id; undefined when they are not on the sheet. */
  private gradeOf(c: Claim): (personId: number) => string | undefined {
    const byId = this.peopleById();
    return (id) => {
      const p = byId.get(id);
      return p ? gradeOn(p, c.date) : undefined;
    };
  }

  /** Each person's cut total in cents: their cuts across every pool they are a member of (a pool
   *  showing no cut adds nothing). */
  readonly cutByPerson = computed(() => {
    const totals = new Map<number, number>();
    for (const pool of this.pools.list()) {
      for (const m of pool.members) {
        if (m.pool !== null || !m.cut) continue;
        totals.set(m.personId, (totals.get(m.personId) ?? 0) + toCents(m.cut));
      }
    }
    return totals;
  });

  /** Each person's room under their cap in cents: the cap in force on the date of their latest
   *  claim that counts, less their cut total, not below 0; null with no cap (or no claim that counts). */
  private readonly roomByPerson = computed(() => {
    const capOn = this.settings.capCentsOn();
    const byPerson = this.claims.byPerson();
    const today = this.session.today();
    const held = this.people.holdsById();
    const retired = this.people.retiredById();
    const out = new Map<number, number | null>();
    const cuts = this.cutByPerson();
    for (const id of this.sumByPerson().keys()) {
      let latest: string | null = null;
      for (const c of byPerson.get(id) ?? []) {
        if (!counts(c, held, today, retired)) continue;
        if (latest === null || c.date > latest) latest = c.date;
      }
      const cap = latest === null ? null : capOn(latest);
      out.set(id, cap === null ? null : Math.max(0, cap - (cuts.get(id) ?? 0)));
    }
    return out;
  });

  /** Each person's due-total in cents held to the sheet's cap less their cut total (not below 0):
   *  the sum, at most that; null (n/a) as in the sum, which is not capped. Everything that adds up
   *  due-totals uses this. */
  readonly byPerson = computed(() => {
    const room = this.roomByPerson();
    const out = new Map<number, number | null>();
    for (const [id, v] of this.sumByPerson()) {
      const r = room.get(id) ?? null;
      out.set(id, v !== null && r !== null && v > r ? r : v);
    }
    return out;
  });

  /** Each person's excess in cents: how far the sum of their figures is above the cap less their
   *  cut total (not below 0); 0 otherwise. */
  readonly excessByPerson = computed(() => {
    const room = this.roomByPerson();
    const out = new Map<number, number>();
    for (const [id, v] of this.sumByPerson()) {
      const r = room.get(id) ?? null;
      out.set(id, v !== null && r !== null && v > r ? v - r : 0);
    }
    return out;
  });

  /** Each person's sum of figures in cents: the sum of the due figures of their claims that count
   *  (OPEN and SETTLED), 0 with none; null (n/a) when their grade in force today has no rate
   *  and none of those claims has a figure. */
  private readonly sumByPerson = computed(() => {
    const rates = this.rates.chain();
    const floor = this.settings.floorOn();
    const late = this.settings.late();
    const current = this.rates.current();
    const byPerson = this.claims.byPerson();
    const today = this.session.today();
    const out = new Map<number, number | null>();
    const held = this.people.holdsById();
    const parts = this.sharedParts();
    for (const p of this.people.list()) {
      let sum = 0;
      let figured = false;
      const part = parts.get(p.id);
      if (part) {
        sum += part.settled + part.open;
        figured = true;
      }
      for (const c of byPerson.get(p.id) ?? []) {
        if (!counts(c, held, today, this.people.retiredById())) continue;
        const cents = claimDueCents(c, gradeOn(p, c.date), rates, floor, late);
        if (cents === undefined) continue;
        sum += ownPartCents(c, cents, this.gradeOf(c), rates, late);
        // a claim with a figure (its grade on its date had a rate, or the figure is fixed) shows the total
        figured = true;
      }
      out.set(p.id, current.has(gradeOn(p, today)) || figured ? sum : null);
    }
    return out;
  });

  /** The parts of shared claims (that count) each holder holds, in cents (see holderPartCents), split by
   *  the claim's status: settled (SETTLED) and open (OPEN and PENDING). Only holders with a part have an entry. */
  readonly sharedParts = computed(() => {
    const rates = this.rates.chain();
    const late = this.settings.late();
    const byPerson = this.claims.byPerson();
    const today = this.session.today();
    const held = this.people.holdsById();
    const retired = this.people.retiredById();
    const out = new Map<number, { settled: number; open: number }>();
    for (const p of this.people.list()) {
      for (const c of byPerson.get(p.id) ?? []) {
        if (!c.shares?.length || !counts(c, held, today, retired)) continue;
        const gradeOf = this.gradeOf(c);
        for (const s of c.shares) {
          const cents = holderPartCents(c, s, gradeOf(s.personId), rates, late);
          if (cents === undefined) continue;
          const part = out.get(s.personId) ?? { settled: 0, open: 0 };
          if (c.status === 'SETTLED') part.settled += cents;
          else part.open += cents;
          out.set(s.personId, part);
        }
      }
    }
    return out;
  });

  /** Each person's due-total before the cap split by status, in cents: settled (the frozen figures
   *  of their SETTLED claims, corrections included) and open (the figures of their OPEN and PENDING
   *  claims that count). The two add up to the person's untrimmed due-total before the cap. Also
   *  scored: the settled figures that go into the score, those of SETTLED claims that correct nothing. */
  readonly splitByPerson = computed(() => {
    const rates = this.rates.chain();
    const floor = this.settings.floorOn();
    const late = this.settings.late();
    const byPerson = this.claims.byPerson();
    const today = this.session.today();
    const held = this.people.holdsById();
    const retired = this.people.retiredById();
    const parts = this.sharedParts();
    const out = new Map<number, { settled: number; open: number; scored: number }>();
    for (const p of this.people.list()) {
      const part = parts.get(p.id);
      const split = { settled: part?.settled ?? 0, open: part?.open ?? 0, scored: 0 };
      for (const c of byPerson.get(p.id) ?? []) {
        if (!counts(c, held, today, retired)) continue;
        const cents = claimDueCents(c, gradeOn(p, c.date), rates, floor, late) ?? 0;
        const own = ownPartCents(c, cents, this.gradeOf(c), rates, late);
        if (c.status === 'SETTLED') {
          split.settled += own;
          if (c.corrects == null) split.scored += cents;
        } else split.open += own;
      }
      out.set(p.id, split);
    }
    return out;
  });

  /** The sheet's settled-total and open-total in cents: everyone's figure added up, trimmed (see
   *  {@link trimmedSum}). */
  readonly sheetSplit = computed(() => {
    const settled: number[] = [];
    const open: number[] = [];
    for (const v of this.splitByPerson().values()) {
      settled.push(v.settled);
      open.push(v.open);
    }
    return { settled: trimmedSum(settled), open: trimmedSum(open) };
  });

  /** Each period's live due-total per person in cents: the due figures (as shown now) of the
   *  person's claims whose due-by falls in it and that counted (OPEN, PENDING or SETTLED, by their
   *  status log) at the end of its last day; a claim with no figure adds nothing. Every
   *  person has an entry (0 with none) for every period. */
  readonly byPeriodPersonLive = computed(() => {
    const periods = this.periods.list();
    const rates = this.rates.chain();
    const floor = this.settings.floorOn();
    const late = this.settings.late();
    const peopleList = this.people.list();
    const people = new Map(peopleList.map((p) => [p.id, p]));
    const out = new Map<string, Map<number, number>>(
      periods.map((p) => [p.name, new Map(peopleList.map((x) => [x.id, 0]))]),
    );
    const held = this.people.holdsById();
    const today = this.session.today();
    for (const c of this.claims.list()) {
      const period = periodOf(periods, c.dueBy);
      const person = people.get(c.personId);
      if (!period || person === undefined) continue;
      // counted by the status it had at the end of the period's last day, its figure as shown now
      if (!countsAsOf(c, period.to, held, today, this.people.retiredById())) continue;
      const cents = claimDueCents(c, gradeOn(person, c.date), rates, floor, late);
      const byPerson = out.get(period.name);
      if (cents !== undefined && byPerson) byPerson.set(person.id, (byPerson.get(person.id) ?? 0) + cents);
    }
    return out;
  });

  /** Each period's claim count: how many claims have their due-by in it, VOID and DELETED claims
   *  left out. Every period has an entry (0 with none). */
  readonly claimCountByPeriod = computed(() => {
    const periods = this.periods.list();
    const out = new Map<string, number>(periods.map((p) => [p.name, 0]));
    for (const c of this.claims.list()) {
      if (c.status === 'VOID' || c.status === 'DELETED') continue;
      const period = periodOf(periods, c.dueBy);
      if (period) out.set(period.name, (out.get(period.name) ?? 0) + 1);
    }
    return out;
  });

  /** Each period's carried figure per person in cents: the due figures (as shown now) of the
   *  person's claims that count, belong to a period ending before this one starts, and were OPEN or
   *  PENDING (by their status log) at the end of this period's last day, plus the person's opening
   *  balance for the period. Every person has an entry
   *  (0 with none) for every period. */
  readonly carriedByPeriodPerson = computed(() => {
    const periods = this.periods.list();
    const rates = this.rates.chain();
    const floor = this.settings.floorOn();
    const late = this.settings.late();
    const peopleList = this.people.list();
    const people = new Map(peopleList.map((p) => [p.id, p]));
    const out = new Map<string, Map<number, number>>(
      periods.map((p) => [p.name, new Map(peopleList.map((x) => [x.id, 0]))]),
    );
    const held = this.people.holdsById();
    const retired = this.people.retiredById();
    const today = this.session.today();
    for (const c of this.claims.list()) {
      const home = periodOf(periods, c.dueBy);
      const person = people.get(c.personId);
      if (!home || person === undefined) continue;
      const cents = claimDueCents(c, gradeOn(person, c.date), rates, floor, late);
      if (cents === undefined) continue;
      for (const period of periods) {
        if (home.to >= period.from) continue;
        const status = statusAsOf(c, period.to);
        if (status !== 'OPEN' && status !== 'PENDING') continue;
        if (!countsAsOf(c, period.to, held, today, retired)) continue;
        const byPerson = out.get(period.name);
        if (byPerson) byPerson.set(person.id, (byPerson.get(person.id) ?? 0) + cents);
      }
    }
    // each person's opening balance for a period adds to their carried figure for it
    for (const period of periods) {
      const byPerson = out.get(period.name);
      if (!byPerson) continue;
      for (const [id, amount] of Object.entries(period.openings ?? {})) {
        const personId = Number(id);
        if (byPerson.has(personId)) byPerson.set(personId, (byPerson.get(personId) ?? 0) + toCents(amount));
      }
    }
    return out;
  });

  /** A person's carried figure for a period, as money: fixed at closing while it is closed or
   *  soft-closed (0.00 for a person added after), else live. */
  personPeriodCarried(p: Period, personId: number): string {
    if (fixed(p)) return p.closedCarried?.[String(personId)] ?? '0.00';
    return money(this.carriedByPeriodPerson().get(p.name)?.get(personId) ?? 0);
  }

  /** Each period's live due-total in cents: the sum of the people's live figures for it. */
  readonly byPeriodLive = computed(() => {
    const out = new Map<string, number>();
    for (const [name, byPerson] of this.byPeriodPersonLive()) {
      let sum = 0;
      for (const v of byPerson.values()) sum += v;
      out.set(name, sum);
    }
    return out;
  });

  /** The due-total a period shows: the total fixed when it was closed or soft-closed, else its live total. */
  periodShown(p: Period): string {
    return fixed(p) && p.closedTotal !== null ? p.closedTotal : money(this.byPeriodLive().get(p.name) ?? 0);
  }

  /** A person's due-total for a period: fixed at closing while it is closed or soft-closed (0.00
   *  for a person added after), else live. */
  personPeriodShown(p: Period, personId: number): string {
    if (fixed(p)) return p.closedPeople?.[String(personId)] ?? '0.00';
    return money(this.byPeriodPersonLive().get(p.name)?.get(personId) ?? 0);
  }

  /** Each period's classic due-total in cents: the due figures (as shown now) of the claims whose
   *  due-by falls in it and that count by their status now (OPEN, PENDING or SETTLED); a claim with
   *  no figure adds nothing. Every period has an entry (0 with none). */
  readonly byPeriodClassic = computed(() => {
    const periods = this.periods.list();
    const rates = this.rates.chain();
    const floor = this.settings.floorOn();
    const late = this.settings.late();
    const people = new Map(this.people.list().map((p) => [p.id, p]));
    const held = this.people.holdsById();
    const retired = this.people.retiredById();
    const today = this.session.today();
    const out = new Map<string, number>(periods.map((p) => [p.name, 0]));
    for (const c of this.claims.list()) {
      const period = periodOf(periods, c.dueBy);
      const person = people.get(c.personId);
      if (!period || person === undefined) continue;
      if (!counts(c, held, today, retired)) continue;
      const cents = claimDueCents(c, gradeOn(person, c.date), rates, floor, late);
      if (cents !== undefined) out.set(period.name, (out.get(period.name) ?? 0) + cents);
    }
    return out;
  });

  /** The classic due-total a period shows: the total fixed when it was closed or soft-closed, else
   *  its classic live total. */
  periodClassicShown(p: Period): string {
    return fixed(p) && p.closedTotal !== null ? p.closedTotal : money(this.byPeriodClassic().get(p.name) ?? 0);
  }

  /** The sheet's classic due-total in cents: everyone's due-total added up, skipping those shown as
   *  n/a, with no trimming. */
  readonly sheetClassicCents = computed(() => {
    let sum = 0;
    for (const v of this.byPerson().values()) if (v !== null) sum += v;
    return sum;
  });

  /** The sheet's due-total in cents: everyone's due-total added up, skipping those shown as n/a,
   *  trimmed (see {@link trimmedSum}). */
  readonly sheetDueCents = computed(() => {
    const figures: number[] = [];
    for (const v of this.byPerson().values()) if (v !== null) figures.push(v);
    return trimmedSum(figures);
  });

  /** Each person's overdue claims that count (OPEN, not held, past their due-by): how many, and
   *  their due figures added up in cents (a claim with no figure adds nothing). */
  readonly overdueByPerson = computed(() => {
    const rates = this.rates.chain();
    const floor = this.settings.floorOn();
    const late = this.settings.late();
    const today = this.session.today();
    const byPerson = this.claims.byPerson();
    const held = this.people.holdsById();
    const out = new Map<number, { count: number; cents: number }>();
    for (const p of this.people.list()) {
      let count = 0;
      let sum = 0;
      for (const c of byPerson.get(p.id) ?? []) {
        if (!counts(c, held, today, this.people.retiredById()) || !overdue(c, today, lateFrom(c, gradeOn(p, c.date), late))) continue;
        count++;
        sum += claimDueCents(c, gradeOn(p, c.date), rates, floor, late) ?? 0;
      }
      out.set(p.id, { count, cents: sum });
    }
    return out;
  });

  /** Each person's due figures in cents of their OPEN and PENDING claims that count, split by the
   *  claim's age on the sheet's today (days from its date): 0 to 30 (a claim dated after today
   *  included), 31 to 60, and 61 or more. A claim with no figure adds nothing. */
  readonly agedByPerson = computed(() => {
    const rates = this.rates.chain();
    const floor = this.settings.floorOn();
    const late = this.settings.late();
    const today = this.session.today();
    const byPerson = this.claims.byPerson();
    const held = this.people.holdsById();
    const retired = this.people.retiredById();
    const from30 = today ? addDays(today, -30) : null;
    const from60 = today ? addDays(today, -60) : null;
    const out = new Map<number, { d30: number; d60: number; d61: number }>();
    for (const p of this.people.list()) {
      const aged = { d30: 0, d60: 0, d61: 0 };
      for (const c of byPerson.get(p.id) ?? []) {
        if (!isOpen(c) || !counts(c, held, today, retired)) continue;
        const cents = claimDueCents(c, gradeOn(p, c.date), rates, floor, late) ?? 0;
        if (from30 === null || from60 === null || c.date >= from30) aged.d30 += cents;
        else if (c.date >= from60) aged.d60 += cents;
        else aged.d61 += cents;
      }
      out.set(p.id, aged);
    }
    return out;
  });

  /** The sheet's due figures in cents by age: everyone's age buckets added up, not trimmed. */
  readonly sheetAged = computed(() => {
    const aged = { d30: 0, d60: 0, d61: 0 };
    for (const v of this.agedByPerson().values()) {
      aged.d30 += v.d30;
      aged.d60 += v.d60;
      aged.d61 += v.d61;
    }
    return aged;
  });

  /** The sheet's overdue count (everyone's added up) and overdue-total in cents (everyone's
   *  figure added up, trimmed — see {@link trimmedSum}). */
  readonly sheetOverdue = computed(() => {
    let count = 0;
    const figures: number[] = [];
    for (const v of this.overdueByPerson().values()) {
      count += v.count;
      figures.push(v.cents);
    }
    return { count, cents: trimmedSum(figures) };
  });

  /** The ids of the people who are active: they have an OPEN or PENDING claim that counts dated
   *  within the 30 days up to and including the sheet's today. */
  readonly activeIds = computed(() => {
    const today = this.session.today();
    const out = new Set<number>();
    if (!today) return out;
    const from = addDays(today, -29);
    const held = this.people.holdsById();
    for (const c of this.claims.list()) {
      if (isOpen(c) && c.date >= from && c.date <= today && counts(c, held, today, this.people.retiredById())) out.add(c.personId);
    }
    return out;
  });

  /** Each person's recent settled figure in cents: the sum of the frozen figures of their SETTLED
   *  claims dated within the 90 days up to and including the sheet's today; 0 with none. */
  readonly recentSettledByPerson = computed(() => {
    const out = new Map<number, number>();
    const today = this.session.today();
    if (!today) return out;
    const from = addDays(today, -89);
    const rates = this.rates.chain();
    const floor = this.settings.floorOn();
    const late = this.settings.late();
    const byPerson = this.claims.byPerson();
    for (const p of this.people.list()) {
      let sum = 0;
      for (const c of byPerson.get(p.id) ?? []) {
        if (c.status !== 'SETTLED' || c.date < from || c.date > today) continue;
        sum += claimDueCents(c, gradeOn(p, c.date), rates, floor, late) ?? 0;
      }
      out.set(p.id, sum);
    }
    return out;
  });

  /** For every tag ever used on the sheet (sorted), the due figures in cents of the claims that
   *  count and carry it, or whose person carries it (counted once); a claim with two tags counts in
   *  both, one with no figure adds nothing. */
  readonly byTag = computed(() => {
    const rates = this.rates.chain();
    const floor = this.settings.floorOn();
    const late = this.settings.late();
    const today = this.session.today();
    const held = this.people.holdsById();
    const retired = this.people.retiredById();
    const people = new Map(this.people.list().map((p) => [p.id, p]));
    const sums = new Map<string, number>(this.claims.tagsUsed().map((t) => [t, 0]));
    for (const p of people.values()) for (const t of p.tags ?? []) if (!sums.has(t)) sums.set(t, 0);
    for (const c of this.claims.list()) {
      const p = people.get(c.personId);
      if (!p) continue;
      const tags = new Set([...(c.tags ?? []), ...(p.tags ?? [])]);
      if (!tags.size || !counts(c, held, today, retired)) continue;
      const cents = claimDueCents(c, gradeOn(p, c.date), rates, floor, late) ?? 0;
      for (const t of tags) sums.set(t, (sums.get(t) ?? 0) + cents);
    }
    return [...sums.entries()].sort(([a], [b]) => (a < b ? -1 : a > b ? 1 : 0)).map(([tag, cents]) => ({ tag, cents }));
  });

  /** For every calendar month (yyyy-mm, sorted) that any claim on the sheet is dated in, the due
   *  figures in cents of the claims dated in it that count; one with no figure adds nothing. */
  readonly byMonth = computed(() => {
    const rates = this.rates.chain();
    const floor = this.settings.floorOn();
    const late = this.settings.late();
    const today = this.session.today();
    const held = this.people.holdsById();
    const retired = this.people.retiredById();
    const people = new Map(this.people.list().map((p) => [p.id, p]));
    const sums = new Map<string, number>();
    for (const c of this.claims.list()) {
      if (!c.date) continue;
      const month = c.date.slice(0, 7);
      if (!sums.has(month)) sums.set(month, 0);
      const p = people.get(c.personId);
      if (!p || !counts(c, held, today, retired)) continue;
      const cents = claimDueCents(c, gradeOn(p, c.date), rates, floor, late) ?? 0;
      sums.set(month, (sums.get(month) ?? 0) + cents);
    }
    return [...sums.entries()].sort(([a], [b]) => (a < b ? -1 : a > b ? 1 : 0)).map(([month, cents]) => ({ month, cents }));
  });

  /** How many of the sheet's claims have each status. */
  /** How many claims are review-late on the sheet's today (see reviewLate). */
  readonly reviewLateCount = computed(() => {
    const sla = this.settings.reviewSla();
    const today = this.session.today();
    return this.claims.list().filter((c) => reviewLate(c, sla, today)).length;
  });

  /** How many claims are pending-late on the sheet's today (see pendingLate). */
  readonly pendingLateCount = computed(() => {
    const sla = this.settings.pendingSla();
    const today = this.session.today();
    return this.claims.list().filter((c) => pendingLate(c, sla, today)).length;
  });

  readonly byStatus = computed(() => {
    const n = new Map<string, number>();
    for (const c of this.claims.list()) n.set(c.status, (n.get(c.status) ?? 0) + 1);
    return STATUSES.map((status) => ({ status, count: n.get(status) ?? 0 }));
  });
}

/** A sheet total of per-person figures: their sum, leaving out the single highest and the single
 *  lowest figure when there are three or more. */
export function trimmedSum(figures: readonly number[]): number {
  let sum = 0;
  for (const v of figures) sum += v;
  if (figures.length < 3) return sum;
  return sum - Math.max(...figures) - Math.min(...figures);
}
