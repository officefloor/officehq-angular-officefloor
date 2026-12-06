import { Injectable, computed, inject } from '@angular/core';
import { Crews } from './crews';
import { Claim, Claims, cents, statusAt, dueWithCharge, figure, isOpen, keepsFigure, money, overdue, pendingLate, reviewLate, tagsOf } from './claims';
import { Grade, GradeFrom, People, Person, gradeIn, gradeOn, personTagsOf } from './people';
import { Period, Periods } from './periods';
import { Openings } from './openings';
import { PoolCuts } from './pool-cuts';
import { Rates, basisPoints, dueCents, holderPartCents } from './rates';
import { Grades } from './grades';
import { Session } from './session';
import { Settings } from './settings';

/** The claim statuses counted, in the order the summary and header list them. */
export const CLAIM_STATUSES = ['DRAFT', 'OPEN', 'PENDING', 'SETTLED', 'VOID', 'REVIEW'] as const;

/** The sum of people's figures, leaving out the single highest and the single lowest when there are three or more. */
export function trimmedSum(figures: number[]): number {
  const sum = figures.reduce((s, f) => s + f, 0);
  return figures.length < 3 ? sum : sum - Math.max(...figures) - Math.min(...figures);
}

/** n / d (d > 0) rounded half to even to a whole number, in integers. */
export function roundHalfEven(n: number, d: number): number {
  const q = Math.floor(n / d);
  const r = n - q * d;
  if (2 * r > d) return q + 1;
  if (2 * r < d) return q;
  return q % 2 === 0 ? q : q + 1;
}

/** The live figures the screen shows, worked out once so every panel agrees with the list. */
@Injectable({ providedIn: 'root' })
export class Figures {
  private readonly people = inject(People);
  private readonly grades = inject(Grades);
  private readonly claims = inject(Claims);
  private readonly periods = inject(Periods);
  private readonly openings = inject(Openings);
  private readonly rates = inject(Rates);
  private readonly settings = inject(Settings);
  private readonly session = inject(Session);
  private readonly crews = inject(Crews);
  private readonly poolCuts = inject(PoolCuts);

  /**
   * Whether a claim's live figures round half up: by the rounding mode in force on its date when there is one,
   * else by the policy date (see Claims.roundsHalfUp).
   */
  private halfUp(c: Claim, policyDate: string): boolean {
    const mode = this.settings.roundingOn(c.date);
    return mode ? mode === 'half-up' : this.claims.roundsHalfUp(c, policyDate);
  }

  /** A claim's grace days: those of its person's grade in force on its date, in force on it (0 for none). */
  private grace(p: Person, c: Claim): number {
    return this.settings.graceOn(gradeOn(p, c.date), c.date);
  }

  /**
   * The due a claim's row shows: the due fixed when it was settled; otherwise the figure bound at its
   * person's last statement; otherwise its due at its person's dated grade in force on the claim's date,
   * or n/a when none is — with its late charge on top while it is overdue.
   */
  claimDue(grades: readonly GradeFrom[], c: Claim): string {
    const grade = gradeIn(grades, c.date);
    const today = this.session.sheet()?.today ?? '';
    const halfUp = this.halfUp(c, this.settings.policyDate(today));
    const fig = figure(c, () => (grade ? this.rates.due(cents(c.amount), grade, c.date, halfUp, c.mark) : null));
    const grace = grade ? this.settings.graceOn(grade, c.date) : 0;
    const d = dueWithCharge(c, fig, today, (d: string) => this.settings.latePctBp(d), this.settings.floorCents(c.date), halfUp, grace);
    return d === null ? 'n/a' : money(d);
  }

  /**
   * The sheet's due-total in cents: everyone's due-total (retired people included) added up, skipping the ones
   * that are n/a, and leaving out the single highest and lowest when three or more people have one (see trimmedSum).
   */
  readonly dueTotal = computed(() =>
    trimmedSum(this.people.list().map((p) => this.personDue(p)).filter((d): d is number => d !== null)),
  );

  /**
   * Each person's overdue count and overdue-total in cents, by person id: their counted claims that are
   * OPEN with a due-by before the sheet's today, and those claims' figures with their late charges added up (one with no figure adds nothing).
   */
  readonly overdueByPerson = computed(() => {
    const today = this.session.sheet()?.today ?? '';
    const policy = this.settings.policyDate(today);
    const counted = this.claims.countedByPerson();
    const out = new Map<string, { count: number; total: number }>();
    for (const p of this.people.list()) {
      let count = 0;
      let total = 0;
      for (const c of counted.get(p.id) ?? []) {
        if (!overdue(c, today, this.grace(p, c))) continue;
        count++;
        const halfUp = this.halfUp(c, policy);
        const fig = figure(c, () => this.rates.due(cents(c.amount), gradeOn(p, c.date), c.date, halfUp, c.mark));
        total += dueWithCharge(c, fig, today, (d: string) => this.settings.latePctBp(d), this.settings.floorCents(c.date), halfUp, this.grace(p, c)) ?? 0;
      }
      out.set(p.id, { count, total });
    }
    return out;
  });

  /**
   * Each person's due in cents split by age, by person id: their counted OPEN and PENDING claims' figures (late
   * charge on top; a claim with no figure adds nothing) by the claim's age on the sheet's today — the days from its
   * date: 0 to 30 days (a claim dated after today included), 31 to 60, and 61 or more. Not capped.
   */
  readonly agedByPerson = computed(() => {
    const today = this.session.sheet()?.today ?? '';
    const policy = this.settings.policyDate(today);
    const counted = this.claims.countedByPerson();
    const todayMs = Date.parse(today + 'T00:00:00Z');
    const out = new Map<string, { upTo30: number; upTo60: number; over60: number }>();
    for (const p of this.people.list()) {
      const aged = { upTo30: 0, upTo60: 0, over60: 0 };
      for (const c of counted.get(p.id) ?? []) {
        if (!isOpen(c)) continue;
        const halfUp = this.halfUp(c, policy);
        const fig = figure(c, () => this.rates.due(cents(c.amount), gradeOn(p, c.date), c.date, halfUp, c.mark));
        const due =
          dueWithCharge(c, fig, today, (d: string) => this.settings.latePctBp(d), this.settings.floorCents(c.date), halfUp, this.grace(p, c)) ?? 0;
        const age = today ? Math.round((todayMs - Date.parse(c.date + 'T00:00:00Z')) / 86_400_000) : 0;
        if (age <= 30) aged.upTo30 += due;
        else if (age <= 60) aged.upTo60 += due;
        else aged.over60 += due;
      }
      out.set(p.id, aged);
    }
    return out;
  });

  /**
   * The sheet's due in cents split by age: every person's age buckets (see agedByPerson) added up. Not trimmed.
   */
  readonly sheetAged = computed(() => {
    const sum = { upTo30: 0, upTo60: 0, over60: 0 };
    for (const a of this.agedByPerson().values()) {
      sum.upTo30 += a.upTo30;
      sum.upTo60 += a.upTo60;
      sum.over60 += a.over60;
    }
    return sum;
  });

  /**
   * The sheet's overdue count and overdue-total in cents: everyone's added up, the total leaving out the single
   * highest and lowest person's when three or more people (see trimmedSum).
   */
  readonly sheetOverdue = computed(() => {
    let count = 0;
    const totals: number[] = [];
    for (const o of this.overdueByPerson().values()) {
      count += o.count;
      totals.push(o.total);
    }
    return { count, total: trimmedSum(totals) };
  });

  /**
   * The ids of the people who are active: they have a counted claim (see Claims.countedByPerson) that is OPEN or
   * PENDING and dated within the 30 days up to and including the sheet's today.
   */
  readonly activePeople = computed(() => {
    const today = this.session.sheet()?.today ?? '';
    const out = new Set<string>();
    if (!today) return out;
    const since = new Date(Date.parse(today + 'T00:00:00Z') - 29 * 86_400_000).toISOString().slice(0, 10);
    for (const [personId, list] of this.claims.countedByPerson()) {
      if (list.some((c) => isOpen(c) && since <= c.date && c.date <= today)) out.add(personId);
    }
    return out;
  });

  /**
   * A preview of a candidate rate (hundredths of a percent) for a grade, saving nothing: how many OPEN and PENDING
   * claims of people on that grade on the claim's date would show a different due were that rate the grade's on
   * every date, and the sum of the differences in cents (new due minus the one shown now). A claim bound by a
   * statement keeps its figure; a settled claim is not counted.
   */
  previewRate(grade: Grade, rateBp: number): { count: number; diff: number } {
    const today = this.session.sheet()?.today ?? '';
    const policy = this.settings.policyDate(today);
    const people = new Map(this.people.list().map((p) => [p.id, p]));
    let count = 0;
    let diff = 0;
    for (const c of this.claims.list()) {
      if (!isOpen(c)) continue;
      const p = people.get(c.personId);
      if (!p || gradeIn(p.grades ?? [], c.date) !== grade) continue;
      const halfUp = this.halfUp(c, policy);
      const grace = this.grace(p, c);
      const latePct = (d: string) => this.settings.latePctBp(d);
      const floor = this.settings.floorCents(c.date);
      const now = dueWithCharge(c, figure(c, () => this.rates.due(cents(c.amount), grade, c.date, halfUp, c.mark)), today, latePct, floor, halfUp, grace);
      const next = dueWithCharge(c, figure(c, () => dueCents(cents(c.amount), rateBp, halfUp)), today, latePct, floor, halfUp, grace);
      if (now === next) continue;
      count++;
      diff += (next ?? 0) - (now ?? 0);
    }
    return { count, diff };
  }

  /**
   * Per grade, in the summary's order: the due-totals (in cents, n/a skipped) of the people not retired whose grade
   * in force on the sheet's today is it, added up.
   */
  readonly gradeDues = computed(() => {
    const today = this.session.sheet()?.today ?? '';
    const on = this.people.list().filter((p) => !p.retired);
    return this.grades.codes().map((grade) => ({
      grade,
      due: on.filter((p) => gradeOn(p, today) === grade).reduce((s, p) => s + (this.personDue(p) ?? 0), 0),
    }));
  });

  /** Per status, in the summary's order: how many claims on the sheet have it. */
  readonly statusCounts = computed(() => {
    const list = this.claims.list();
    return CLAIM_STATUSES.map((status) => ({ status, count: list.filter((c) => c.status === status).length }));
  });

  /** How many claims on the sheet are review-late (REVIEW past the sheet's review SLA). */
  readonly reviewLateCount = computed(() => {
    const today = this.session.sheet()?.today ?? '';
    const sla = this.settings.current().reviewSla ?? '';
    return this.claims.list().filter((c) => reviewLate(c, today, sla)).length;
  });

  /** How many claims on the sheet are pending-late (PENDING past the sheet's pending SLA). */
  readonly pendingLateCount = computed(() => {
    const today = this.session.sheet()?.today ?? '';
    const sla = this.settings.current().pendingSla ?? '';
    return this.claims.list().filter((c) => pendingLate(c, today, sla)).length;
  });

  /**
   * A person's due-total in cents: the sum of their counted claims' rounded figures — a settled
   * claim's frozen due, else the figure bound at their last statement, else its live due at their
   * grade's rate in force on the claim's date, with an overdue claim's late charge on top (a claim with
   * no figure adds nothing). 0 with nothing
   * that counts. null (n/a) when their grade in force on the sheet's today has no rate, unless a settled or
   * stated claim keeps a figure, or a claim has a live figure at another grade it was in on its date or dated on or before today.
   * At most their cap (see personCap) less their cut total (not below 0), when it has one (an n/a due-total is not capped).
   */
  /** Each crew's due-total in cents, by crew name: the lead's and the members' due-totals added up, n/a skipped. */
  readonly crewDues = computed(() => {
    const byId = new Map(this.people.list().map((p) => [p.id, p]));
    const dues = new Map<string, number>();
    for (const crew of this.crews.list()) {
      let sum = 0;
      for (const who of crew.lead ? [crew.lead, ...crew.members] : crew.members) {
        const p = byId.get(who.personId);
        const d = p ? this.personDue(p) : null;
        if (d !== null) sum += d;
      }
      dues.set(crew.name, sum);
    }
    return dues;
  });

  /** The due-totals (in cents) of the crews a person leads, added up; null when they lead none. */
  crewLeadDue(p: Person): number | null {
    const led = this.crews.list().filter((c) => c.lead?.personId === p.id);
    if (!led.length) return null;
    const dues = this.crewDues();
    return led.reduce((s, c) => s + (dues.get(c.name) ?? 0), 0);
  }

  /**
   * The parts of shared claims: each holder's part is the claim's amount times their share divided by 100, times the
   * rate of the holder's own grade in force on the claim's date divided by 100, rounded like the claim (0 when their
   * grade has no rate). A settled claim keeps its parts frozen: each the settled due times the share divided by 100,
   * rounded half to even. taken: the parts handed out, by claim id (its own person keeps the rest); held: each
   * holder's parts, by person id, with the claim (kept: the part keeps the holder's due-total from being n/a).
   */
  readonly shareParts = computed(() => {
    const today = this.session.sheet()?.today ?? '';
    const policy = this.settings.policyDate(today);
    const counted = this.claims.countedByPerson();
    const taken = new Map<string, number>();
    const held = new Map<string, { claim: Claim; part: number; kept: boolean }[]>();
    const onSheet = new Map(this.people.list().map((p) => [p.id, p]));
    for (const p of this.people.list()) {
      for (const c of counted.get(p.id) ?? []) {
        if (!c.shares?.length) continue;
        const halfUp = this.halfUp(c, policy);
        const fig = figure(c, () => this.rates.due(cents(c.amount), gradeOn(p, c.date), c.date, halfUp, c.mark));
        const due = dueWithCharge(c, fig, today, (d: string) => this.settings.latePctBp(d), this.settings.floorCents(c.date), halfUp, this.grace(p, c));
        const frozen = c.status === 'SETTLED';
        if (frozen && due === null) continue;
        let out = 0;
        for (const h of c.shares) {
          const holder = onSheet.get(h.personId);
          if (!holder) continue;
          let part: number;
          let kept = true;
          if (frozen) part = roundHalfEven((due ?? 0) * cents(h.share), 10_000);
          else {
            const rate = this.rates.inForce(gradeOn(holder, c.date), c.date, c.mark);
            kept = rate !== undefined;
            part = rate === undefined ? 0 : holderPartCents(cents(c.amount), cents(h.share), basisPoints(rate.pct), halfUp);
          }
          out += part;
          const list = held.get(h.personId) ?? [];
          list.push({ claim: c, part, kept });
          held.set(h.personId, list);
        }
        taken.set(c.id, out);
      }
    }
    return { taken, held };
  });

  /**
   * A person's cap in cents: the one in force on the date of their latest claim that counts (the sheet's today
   * when none does); null when there is none.
   */
  personCap(p: Person): number | null {
    let latest = '';
    for (const c of this.claims.countedByPerson().get(p.id) ?? []) if (c.date > latest) latest = c.date;
    return this.settings.capCentsOn(latest || (this.session.sheet()?.today ?? ''));
  }

  personDue(p: Person): number | null {
    const sum = this.personSum(p);
    const cap = this.personCap(p);
    return sum === null || cap === null ? sum : Math.min(sum, Math.max(0, cap - this.personCut(p)));
  }

  /**
   * A person's excess in cents: how much of the sum of their figures the sheet's cap holds back — the sum less what
   * is left under the cap once their cut total is taken (see personDue), never more than the sum itself; 0 when
   * nothing is (or n/a, or no cap).
   */
  personExcess(p: Person): number {
    const sum = this.personSum(p);
    const cap = this.personCap(p);
    return sum === null || cap === null ? 0 : Math.max(0, sum - Math.max(0, cap - this.personCut(p)));
  }

  /** A person's cut total in cents (see PoolCuts). */
  private personCut(p: Person): number {
    return Number(this.poolCuts.byPerson().get(p.id) ?? 0n);
  }

  /** The sum of a person's figures in cents before the cap (see personDue); null when n/a. */
  personSum(p: Person): number | null {
    const today = this.session.sheet()?.today ?? '';
    const policy = this.settings.policyDate(today);
    const shares = this.shareParts();
    let total = 0;
    let frozen = false;
    for (const c of this.claims.countedByPerson().get(p.id) ?? []) {
      if (keepsFigure(c)) frozen = true;
      const grade = gradeOn(p, c.date);
      const halfUp = this.halfUp(c, policy);
      const live = this.rates.due(cents(c.amount), grade, c.date, halfUp, c.mark);
      // a live figure at a grade other than today's, or on or before today (at a rate that has since
      // ended), keeps the person's due-total from being n/a
      if (live !== null && (grade !== gradeOn(p, today) || c.date <= today)) frozen = true;
      const fig = figure(c, () => live);
      total += (dueWithCharge(c, fig, today, (d: string) => this.settings.latePctBp(d), this.settings.floorCents(c.date), halfUp, this.grace(p, c)) ?? 0)
        - (shares.taken.get(c.id) ?? 0);
    }
    // the parts this person holds of others' shared claims
    for (const h of shares.held.get(p.id) ?? []) {
      total += h.part;
      if (h.kept) frozen = true;
    }
    if (!frozen && this.rates.inForce(gradeOn(p, today), today) === undefined) return null;
    return total;
  }

  /**
   * Each person's settled-total and open-total in cents, by person id: the dues (as in personSum, before the cap)
   * of their counted SETTLED claims (at their frozen figures, corrections included), and of their counted OPEN and
   * PENDING claims (late charge on top). A claim with no figure adds nothing; together they make the untrimmed sum.
   * scored is the settled-total less corrections: the dues of their counted SETTLED claims that correct nothing.
   */
  readonly splitByPerson = computed(() => {
    const today = this.session.sheet()?.today ?? '';
    const policy = this.settings.policyDate(today);
    const counted = this.claims.countedByPerson();
    const shares = this.shareParts();
    const out = new Map<string, { settled: number; open: number; scored: number }>();
    for (const p of this.people.list()) {
      const split = { settled: 0, open: 0, scored: 0 };
      // the parts this person holds of others' shared claims count like their own
      for (const h of shares.held.get(p.id) ?? []) {
        if (h.claim.status === 'SETTLED') {
          split.settled += h.part;
          if (!h.claim.corrects) split.scored += h.part;
        } else split.open += h.part;
      }
      for (const c of counted.get(p.id) ?? []) {
        const halfUp = this.halfUp(c, policy);
        const fig = figure(c, () => this.rates.due(cents(c.amount), gradeOn(p, c.date), c.date, halfUp, c.mark));
        const due =
          (dueWithCharge(c, fig, today, (d: string) => this.settings.latePctBp(d), this.settings.floorCents(c.date), halfUp, this.grace(p, c)) ?? 0)
          - (shares.taken.get(c.id) ?? 0);
        if (c.status === 'SETTLED') {
          split.settled += due;
          if (!c.corrects) split.scored += due;
        } else split.open += due;
      }
      out.set(p.id, split);
    }
    return out;
  });

  /**
   * Each person's score, by person id: their settled figures, corrections left out (the scored total of
   * splitByPerson, in currency units) divided by 100, minus 5 for every overdue claim of theirs that counts (see overdueByPerson), rounded
   * half to even to a whole number. Worked in integers (cents) so no floating-point error creeps in.
   */
  readonly scoreByPerson = computed(() => {
    const overdue = this.overdueByPerson();
    const out = new Map<string, number>();
    for (const [id, split] of this.splitByPerson()) {
      // score × 10000 = settled cents (corrections left out) − 50000 per overdue claim
      out.set(id, roundHalfEven(split.scored - 50_000 * (overdue.get(id)?.count ?? 0), 10_000));
    }
    return out;
  });

  /**
   * For every tag ever used on the sheet, sorted: its due-total in cents — the dues (as in personSum, before the cap,
   * not trimmed) of the counted claims that carry it, or whose person carries it (once either way); a claim with two
   * tags counts in both.
   */
  readonly tagDues = computed(() => {
    const today = this.session.sheet()?.today ?? '';
    const policy = this.settings.policyDate(today);
    const counted = this.claims.countedByPerson();
    const people = this.people.list();
    const all = new Set(this.claims.usedTags());
    for (const p of people) for (const t of personTagsOf(p)) all.add(t);
    const totals = new Map<string, number>([...all].sort().map((t) => [t, 0]));
    for (const p of people) {
      const own = personTagsOf(p);
      for (const c of counted.get(p.id) ?? []) {
        const tags = [...new Set([...tagsOf(c), ...own])];
        if (tags.length === 0) continue;
        const halfUp = this.halfUp(c, policy);
        const fig = figure(c, () => this.rates.due(cents(c.amount), gradeOn(p, c.date), c.date, halfUp, c.mark));
        const due =
          dueWithCharge(c, fig, today, (d: string) => this.settings.latePctBp(d), this.settings.floorCents(c.date), halfUp, this.grace(p, c)) ?? 0;
        for (const t of tags) totals.set(t, (totals.get(t) ?? 0) + due);
      }
    }
    return [...totals].map(([tag, due]) => ({ tag, due }));
  });

  /**
   * For every calendar month (yyyy-mm) any claim on the sheet is dated in, sorted: its due-total in cents — the dues
   * (as in personSum, before the cap, not trimmed) of the counted claims dated in it.
   */
  readonly monthDues = computed(() => {
    const today = this.session.sheet()?.today ?? '';
    const policy = this.settings.policyDate(today);
    const counted = this.claims.countedByPerson();
    const totals = new Map<string, number>([...new Set(this.claims.list().map((c) => c.date.slice(0, 7)))].sort().map((m) => [m, 0]));
    for (const p of this.people.list()) {
      for (const c of counted.get(p.id) ?? []) {
        const month = c.date.slice(0, 7);
        const halfUp = this.halfUp(c, policy);
        const fig = figure(c, () => this.rates.due(cents(c.amount), gradeOn(p, c.date), c.date, halfUp, c.mark));
        const due =
          dueWithCharge(c, fig, today, (d: string) => this.settings.latePctBp(d), this.settings.floorCents(c.date), halfUp, this.grace(p, c)) ?? 0;
        totals.set(month, (totals.get(month) ?? 0) + due);
      }
    }
    return [...totals].sort(([a], [b]) => a.localeCompare(b)).map(([month, due]) => ({ month, due }));
  });

  /**
   * The sheet's settled-total and open-total in cents: everyone's added up, each leaving out the single highest and
   * lowest person's when three or more people (see trimmedSum).
   */
  readonly sheetSplit = computed(() => {
    const splits = [...this.splitByPerson().values()];
    return { settled: trimmedSum(splits.map((s) => s.settled)), open: trimmedSum(splits.map((s) => s.open)) };
  });

  /**
   * Each person's live due-total for each period in cents, by person id then period id: their claims due by in
   * it that count by the status each had at the end of the period's last day (see Claims.countsAtEnd), each
   * adding its due as shown now — a settled claim's frozen due, else the figure bound at their last statement,
   * else its live due at their grade's rate in force on its date (a claim with no figure adds nothing) — with
   * an overdue claim's late charge on the sheet's today on top.
   */
  readonly personPeriodDues = computed(() => {
    const today = this.session.sheet()?.today ?? '';
    const policy = this.settings.policyDate(today);
    const byPerson = new Map<string, Person>(this.people.list().map((p) => [p.id, p]));
    const out = new Map<string, Map<string, number>>();
    for (const person of this.people.list()) out.set(person.id, new Map());
    for (const c of this.claims.list()) {
      const person = byPerson.get(c.personId);
      const period: Period | undefined = this.periods.containing(c.dueBy);
      if (!person || !period || !this.claims.countsAtEnd(c, period.to)) continue;
      const halfUp = this.halfUp(c, policy);
      const due = c.settledDue
        ? cents(c.settledDue)
        : (dueWithCharge(
            c,
            figure(c, () => this.rates.due(cents(c.amount), gradeOn(person, c.date), c.date, halfUp, c.mark)),
            today,
            (d: string) => this.settings.latePctBp(d),
            this.settings.floorCents(c.date),
            halfUp,
            this.grace(person, c),
          ) ?? 0);
      const dues = out.get(person.id)!;
      dues.set(period.id, (dues.get(period.id) ?? 0) + due);
    }
    return out;
  });

  /**
   * A person's due-total for a period, two decimals: fixed when the period was closed (0.00 for a person
   * added after), else live (see personPeriodDues).
   */
  personPeriodDue(person: Person, period: Period): string {
    if (period.closed) return period.personTotals?.[person.id] ?? money(0);
    return money(this.personPeriodDues().get(person.id)?.get(period.id) ?? 0);
  }

  /**
   * Each person's carried figure for each period in cents, by person id then period id: the dues as shown now (as in
   * personPeriodDues) of their claims that count at the end of the period (see Claims.countsAtEnd), due by in a
   * period ending before this one starts, and still OPEN or PENDING at the end of this period by the status log;
   * plus their opening balances pasted for the period.
   */
  readonly personPeriodCarried = computed(() => {
    const today = this.session.sheet()?.today ?? '';
    const policy = this.settings.policyDate(today);
    const byPerson = new Map<string, Person>(this.people.list().map((p) => [p.id, p]));
    const periods = this.periods.sorted();
    const out = new Map<string, Map<string, number>>();
    for (const person of this.people.list()) out.set(person.id, new Map());
    for (const c of this.claims.list()) {
      const person = byPerson.get(c.personId);
      const own: Period | undefined = this.periods.containing(c.dueBy);
      if (!person || !own) continue;
      let due: number | null = null;
      for (const period of periods) {
        if (!(own.to < period.from)) continue;
        const status = statusAt(c, period.to);
        if (status !== 'OPEN' && status !== 'PENDING') continue;
        if (!this.claims.countsAtEnd(c, period.to)) continue;
        if (due === null) {
          const halfUp = this.halfUp(c, policy);
          due = c.settledDue
            ? cents(c.settledDue)
            : (dueWithCharge(
                c,
                figure(c, () => this.rates.due(cents(c.amount), gradeOn(person, c.date), c.date, halfUp, c.mark)),
                today,
                (d: string) => this.settings.latePctBp(d),
                this.settings.floorCents(c.date),
                halfUp,
                this.grace(person, c),
              ) ?? 0);
        }
        const carried = out.get(person.id)!;
        carried.set(period.id, (carried.get(period.id) ?? 0) + due);
      }
    }
    // opening balances pasted for a period add to the person's carried figure for it
    for (const [personId, openings] of this.openings.byPerson()) {
      const carried = out.get(personId);
      if (!carried) continue;
      for (const [periodId, amount] of openings) carried.set(periodId, (carried.get(periodId) ?? 0) + amount);
    }
    return out;
  });

  /**
   * A person's carried figure for a period, two decimals: fixed when the period was closed or soft-closed (0.00 for
   * a person added after), else live (see personPeriodCarried); 0.00 with nothing carried.
   */
  personPeriodCarry(person: Person, period: Period): string {
    if (period.closed) return period.personCarried?.[person.id] ?? money(0);
    return money(this.personPeriodCarried().get(person.id)?.get(period.id) ?? 0);
  }

  /**
   * Each period's live due-total in cents, by period id: the sum of the people's live due-totals for it
   * (see personPeriodDues): the dues as shown now of the claims due by in it that count by the status each
   * had at the end of the period's last day.
   */
  readonly periodDues = computed(() => {
    const out = new Map<string, number>();
    for (const dues of this.personPeriodDues().values()) {
      for (const [id, due] of dues) out.set(id, (out.get(id) ?? 0) + due);
    }
    return out;
  });

  /**
   * Each period's classic live due-total in cents, by period id: the dues as shown now (as in personPeriodDues) of
   * the claims due by in it that count by their status now — OPEN, PENDING or SETTLED, not deferred past the
   * sheet's today nor left out as held or retired (see Claims.countedByPerson).
   */
  readonly classicPeriodDues = computed(() => {
    const today = this.session.sheet()?.today ?? '';
    const policy = this.settings.policyDate(today);
    const counted = this.claims.countedByPerson();
    const out = new Map<string, number>();
    for (const person of this.people.list()) {
      for (const c of counted.get(person.id) ?? []) {
        const period: Period | undefined = this.periods.containing(c.dueBy);
        if (!period) continue;
        const halfUp = this.halfUp(c, policy);
        const due = c.settledDue
          ? cents(c.settledDue)
          : (dueWithCharge(
              c,
              figure(c, () => this.rates.due(cents(c.amount), gradeOn(person, c.date), c.date, halfUp, c.mark)),
              today,
              (d: string) => this.settings.latePctBp(d),
              this.settings.floorCents(c.date),
              halfUp,
              this.grace(person, c),
            ) ?? 0);
        out.set(period.id, (out.get(period.id) ?? 0) + due);
      }
    }
    return out;
  });

  /** The sheet's classic due-total in cents: everyone's due-total (n/a skipped) added up, with no trimming. */
  readonly classicDueTotal = computed(() =>
    this.people.list().reduce((s, p) => s + (this.personDue(p) ?? 0), 0),
  );
}
