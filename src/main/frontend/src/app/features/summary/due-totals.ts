import { Injectable, computed, inject } from '@angular/core';
import { Session } from '../../core/session';
import { ClaimsStore, LateTerms, claimDueCents, countsAsOf, countsLive, isBound, isOverdue, roundsHalfUp } from '../claims/claims-store';
import { PeopleStore, gradeOn } from '../people/people-store';
import { Period, PeriodsStore } from '../periods/periods-store';
import { RatesStore, fixed2 } from '../rates/rates-store';
import { SettingsStore } from '../settings/settings-store';

/** Every status a claim may be counted under. */
export const STATUSES = ['DRAFT', 'OPEN', 'PENDING', 'SETTLED', 'VOID'] as const;

/** The sum of the figures, leaving out the single highest and single lowest when there are three or more. */
export function trimmedSum(figures: readonly bigint[]): bigint {
  const sum = figures.reduce((a, b) => a + b, 0n);
  if (figures.length < 3) return sum;
  let lo = figures[0];
  let hi = figures[0];
  for (const f of figures) {
    if (f < lo) lo = f;
    if (f > hi) hi = f;
  }
  return sum - lo - hi;
}

/** The due figures the list shows, worked out once so every panel that shows them agrees. */
@Injectable({ providedIn: 'root' })
export class DueTotals {
  private readonly session = inject(Session);
  private readonly people = inject(PeopleStore);
  private readonly claims = inject(ClaimsStore);
  private readonly rates = inject(RatesStore);
  private readonly periods = inject(PeriodsStore);
  private readonly settings = inject(SettingsStore);

  /** The sheet's today and late percent: what a late charge follows; and how each claim rounds. */
  readonly late = computed<LateTerms>(() => {
    this.settings.history();
    const today = this.session.today();
    const policy = this.settings.policyDate();
    const byPerson = this.claims.byPerson();
    return {
      today,
      latePct: (date) => this.settings.lateHundredthsOn(date),
      halfUp: (c) => roundsHalfUp(c, byPerson.get(c.personId) ?? [], policy, today),
    };
  });

  /**
   * Each person's due-total in cents: the sum of the rounded figures of their claims that count, a
   * open claims dated within a hold of their person left out unless bound (a settled claim's frozen figure, else the figure a statement
   * bound it to, otherwise its live due; a claim with no figure is skipped). Absent (n/a) when the grade has no rate today, unless a
   * settled or stated claim, or one priced under another grade in force on its date, keeps a figure.
   */
  readonly dueCents = computed(() => {
    const map = new Map<number, bigint>();
    const cap = this.settings.capCents();
    for (const [id, total] of this.rawDueCents()) map.set(id, cap !== null && total > cap ? cap : total);
    return map;
  });

  /** Each person's excess in cents: how far the sum of their figures is above the cap (0 otherwise, and for n/a). */
  readonly excessCents = computed(() => {
    const map = new Map<number, bigint>();
    const capped = this.dueCents();
    for (const [id, total] of this.rawDueCents()) map.set(id, total - (capped.get(id) ?? total));
    return map;
  });

  /** Each person's due-total in cents before the cap: as dueCents, uncapped. */
  private readonly rawDueCents = computed(() => {
    const map = new Map<number, bigint>();
    const rates = this.rates.byGrade();
    const byPerson = this.claims.byPerson();
    const held = this.claims.held();
    const floor = (date: string) => this.settings.floorCentsOn(date);
    const late = this.late();
    for (const p of this.people.people()) {
      const sheetToday = this.session.today() ?? '';
      const today = gradeOn(p, sheetToday);
      let total = 0n;
      let frozen = false;
      for (const c of byPerson.get(p.id) ?? []) {
        if (!countsLive(c, held, this.session.today())) continue;
        if (c.settledDue !== null || (isBound(c) && c.statedDue !== null)) frozen = true;
        const grade = gradeOn(p, c.date);
        const due = claimDueCents(c, this.rates.rateOn(grade, c.date), floor(c.date), late);
        if (due !== null) total += due;
        // a claim priced under another grade, the one in force on its date, keeps its figure
        if (due !== null && grade !== today) frozen = true;
        // a claim priced by a rate in force on its date, on or before today, keeps its figure after that rate ends
        if (due !== null && c.date <= sheetToday) frozen = true;
      }
      if (rates.has(today) || frozen) map.set(p.id, total);
    }
    return map;
  });

  /**
   * Everyone's due-total added up, skipping those that are n/a: the sheet's due-total. With three or
   * more figures the single highest and single lowest are left out.
   */
  readonly dueTotal = computed(() => fixed2(trimmedSum([...this.dueCents().values()])));

  /**
   * Each person's overdue claims that count (open and not dated within a hold unless bound, due-by before the sheet's
   * today): how many, and the sum in cents of their rounded figures (a claim with no figure adds nothing).
   */
  readonly overdue = computed(() => {
    const map = new Map<number, { count: number; cents: bigint }>();
    const byPerson = this.claims.byPerson();
    const held = this.claims.held();
    const floor = (date: string) => this.settings.floorCentsOn(date);
    const late = this.late();
    const { today } = late;
    for (const p of this.people.people()) {
      let count = 0;
      let cents = 0n;
      for (const c of byPerson.get(p.id) ?? []) {
        if (!countsLive(c, held, today) || !isOverdue(c, today)) continue;
        count++;
        const figure = claimDueCents(c, this.rates.rateOn(gradeOn(p, c.date), c.date), floor(c.date), late);
        if (figure !== null) cents += figure;
      }
      map.set(p.id, { count, cents });
    }
    return map;
  });

  /**
   * The sheet's overdue count and overdue-total, over everyone on it (the total trimmed of the single
   * highest and lowest person's figure when there are three or more people).
   */
  readonly overdueTotals = computed(() => {
    let count = 0;
    const figures: bigint[] = [];
    for (const o of this.overdue().values()) {
      count += o.count;
      figures.push(o.cents);
    }
    return { count, total: fixed2(trimmedSum(figures)) };
  });

  /** Per status: how many claims on the sheet have it. */
  readonly byStatus = computed(() => {
    const counts = new Map<string, number>(STATUSES.map((s) => [s, 0]));
    for (const c of this.claims.claims()) counts.set(c.status, (counts.get(c.status) ?? 0) + 1);
    return STATUSES.map((status) => ({ status, count: counts.get(status) ?? 0 }));
  });

  /**
   * Each period's live due-total per person in cents (period id → person id → cents): the figures of
   * the person's claims whose date falls in it that count by the status each had at the end of the
   * period's last day (at its due now; one added after then not at all), leaving out open claims dated within a hold
   * of their person (a claim with no figure is skipped).
   */
  readonly periodPersonDue = computed(() => {
    const persons = new Map(this.people.people().map((p) => [p.id, p]));
    const held = this.claims.held();
    const floor = (date: string) => this.settings.floorCentsOn(date);
    const late = this.late();
    const totals = new Map<number, Map<number, bigint>>();
    for (const c of this.claims.claims()) {
      const period = this.periods.periodOf(c.date);
      if (!period || !countsAsOf(c, period.to, held, late.today)) continue;
      const person = persons.get(c.personId);
      if (person === undefined) continue;
      const figure = claimDueCents(c, this.rates.rateOn(gradeOn(person, c.date), c.date), floor(c.date), late);
      if (figure === null) continue;
      let byPerson = totals.get(period.id);
      if (!byPerson) totals.set(period.id, (byPerson = new Map()));
      byPerson.set(c.personId, (byPerson.get(c.personId) ?? 0n) + figure);
    }
    return totals;
  });

  /** A person's due-total for a period in cents: fixed when it closed (0 for one added later), else live. */
  private personPeriodCents(period: Period, personId: number): bigint {
    if (period.closed) {
      const fixed = period.personTotals?.[String(personId)];
      return fixed ? BigInt(fixed.replace('.', '')) : 0n;
    }
    return this.periodPersonDue().get(period.id)?.get(personId) ?? 0n;
  }

  /** A person's due-total for a period with two decimals. */
  personPeriodTotal(period: Period, personId: number): string {
    return fixed2(this.personPeriodCents(period, personId));
  }

  /** A period's due-total as listed: the sum of the people's figures for it. */
  periodTotal(period: Period): string {
    let cents = 0n;
    for (const p of this.people.people()) cents += this.personPeriodCents(period, p.id);
    return fixed2(cents);
  }
}
