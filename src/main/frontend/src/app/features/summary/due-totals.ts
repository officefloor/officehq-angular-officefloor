import { Injectable, computed, inject } from '@angular/core';
import { Session } from '../../core/session';
import { ClaimsStore, LateTerms, claimDueCents, countsLive, isBound, roundsHalfUp } from '../claims/claims-store';
import { PeopleStore, gradeOn } from '../people/people-store';
import { PeriodsStore } from '../periods/periods-store';
import { RatesStore, fixed2 } from '../rates/rates-store';
import { SettingsStore } from '../settings/settings-store';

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
    const today = this.session.today();
    const policy = this.settings.policyDate();
    const byPerson = this.claims.byPerson();
    return {
      today,
      latePct: this.settings.lateHundredths(),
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
    const rates = this.rates.byGrade();
    const byPerson = this.claims.byPerson();
    const held = this.claims.held();
    const floor = this.settings.floorCents();
    const late = this.late();
    for (const p of this.people.people()) {
      const today = gradeOn(p, this.session.today() ?? '');
      let total = 0n;
      let frozen = false;
      for (const c of byPerson.get(p.id) ?? []) {
        if (!countsLive(c, held)) continue;
        if (c.settledDue !== null || (isBound(c) && c.statedDue !== null)) frozen = true;
        const grade = gradeOn(p, c.date);
        const due = claimDueCents(c, this.rates.rateOn(grade, c.date), floor, late);
        if (due !== null) total += due;
        // a claim priced under another grade, the one in force on its date, keeps its figure
        if (due !== null && grade !== today) frozen = true;
      }
      if (rates.has(today) || frozen) map.set(p.id, total);
    }
    return map;
  });

  /**
   * Each open period's live due-total with two decimals: the figures of the claims that count whose
   * date falls in it, leaving out open claims dated within a hold of their person (a claim with no figure is skipped).
   */
  readonly periodDue = computed(() => {
    const persons = new Map(this.people.people().map((p) => [p.id, p]));
    const held = this.claims.held();
    const floor = this.settings.floorCents();
    const late = this.late();
    const totals = new Map<number, bigint>();
    for (const c of this.claims.claims()) {
      if (!countsLive(c, held)) continue;
      const period = this.periods.periodOf(c.date);
      const person = persons.get(c.personId);
      if (!period || person === undefined) continue;
      const figure = claimDueCents(c, this.rates.rateOn(gradeOn(person, c.date), c.date), floor, late);
      if (figure !== null) totals.set(period.id, (totals.get(period.id) ?? 0n) + figure);
    }
    return new Map([...totals].map(([id, cents]) => [id, fixed2(cents)]));
  });

  /** A period's due-total as listed: fixed when closed, else live. */
  periodTotal(period: { id: number; closed: boolean; closedTotal: string | null }): string {
    return period.closed ? (period.closedTotal ?? '0.00') : (this.periodDue().get(period.id) ?? '0.00');
  }
}
