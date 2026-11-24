import { Injectable, computed, inject } from '@angular/core';
import { Session } from '../../core/session';
import { Claims, counts, money } from '../claims/claims';
import { People, gradeOn } from '../people/people';
import { Period, Periods, periodOf } from '../periods/periods';
import { Rates, claimDueCents } from '../rates/rates';
import { Settings } from '../settings/settings';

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

  /** Each person's due-total in cents: the sum of the due figures of their claims that count
   *  (OPEN and SETTLED), 0 with none; null (n/a) when their grade in force today has no rate
   *  and none of those claims has a figure. */
  readonly byPerson = computed(() => {
    const rates = this.rates.list();
    const floor = this.settings.floorCents();
    const late = this.settings.late();
    const current = this.rates.current();
    const byPerson = this.claims.byPerson();
    const today = this.session.today();
    const out = new Map<number, number | null>();
    const held = this.people.holdsById();
    for (const p of this.people.list()) {
      let sum = 0;
      let figured = false;
      for (const c of byPerson.get(p.id) ?? []) {
        if (!counts(c, held)) continue;
        const cents = claimDueCents(c, gradeOn(p, c.date), rates, floor, late);
        if (cents === undefined) continue;
        sum += cents;
        // a claim with a figure (its grade on its date had a rate, or the figure is fixed) shows the total
        figured = true;
      }
      out.set(p.id, current.has(gradeOn(p, today)) || figured ? sum : null);
    }
    return out;
  });

  /** Each period's live due-total in cents: the due figures of the claims that count (OPEN and
   *  SETTLED) whose date falls in it; a claim with no figure adds nothing. */
  readonly byPeriodLive = computed(() => {
    const periods = this.periods.list();
    const rates = this.rates.list();
    const floor = this.settings.floorCents();
    const late = this.settings.late();
    const people = new Map(this.people.list().map((p) => [p.id, p]));
    const out = new Map<string, number>(periods.map((p) => [p.name, 0]));
    const held = this.people.holdsById();
    for (const c of this.claims.list()) {
      if (!counts(c, held)) continue;
      const period = periodOf(periods, c.date);
      const person = people.get(c.personId);
      if (!period || person === undefined) continue;
      const cents = claimDueCents(c, gradeOn(person, c.date), rates, floor, late);
      if (cents !== undefined) out.set(period.name, (out.get(period.name) ?? 0) + cents);
    }
    return out;
  });

  /** The due-total a period shows: the total fixed when it was closed, else its live total. */
  periodShown(p: Period): string {
    return p.closed && p.closedTotal !== null ? p.closedTotal : money(this.byPeriodLive().get(p.name) ?? 0);
  }
}
