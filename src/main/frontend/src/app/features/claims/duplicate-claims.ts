import { Component, computed, inject, signal } from '@angular/core';
import { People } from '../people/people';
import { Claims, toCents } from './claims';

/** One group of duplicate claims: a person's claims of one date and amount, two or more. */
export interface DuplicateGroup {
  name: string;
  date: string;
  amount: string;
  count: number;
}

/** The duplicate claims: for each person, date and amount with two or more claims (VOID and
 *  DELETED claims left out), people in list order, then by date, then by amount. */
@Component({
  selector: 'app-duplicate-claims',
  template: `
    <section aria-labelledby="dups-heading">
      <h2 id="dups-heading">Duplicate claims</h2>
      <button type="button" data-testid="dups-show" (click)="shown.set(true)">Show duplicates</button>
      @if (shown()) {
        @if (groups().length === 0) {
          <p>No duplicate claims.</p>
        } @else {
          <ul aria-labelledby="dups-heading">
            @for (g of groups(); track $index) {
              <li data-testid="dup-line">{{ g.name }} {{ g.date }} {{ g.amount }} x{{ g.count }}</li>
            }
          </ul>
        }
      }
    </section>
  `,
})
export class DuplicateClaims {
  private readonly people = inject(People);
  private readonly claims = inject(Claims);
  protected readonly shown = signal(false);

  protected readonly groups = computed<DuplicateGroup[]>(() => {
    const byPerson = this.claims.byPerson();
    const out: DuplicateGroup[] = [];
    for (const p of this.people.list()) {
      const counts = new Map<string, { date: string; amount: string; cents: number; count: number }>();
      for (const c of byPerson.get(p.id) ?? []) {
        if (c.status === 'VOID' || c.status === 'DELETED') continue;
        const cents = toCents(c.amount);
        const key = `${c.date}|${cents}`;
        const g = counts.get(key);
        if (g) g.count++;
        else counts.set(key, { date: c.date, amount: c.amount, cents, count: 1 });
      }
      const dups = [...counts.values()]
        .filter((g) => g.count >= 2)
        .sort((a, b) => (a.date < b.date ? -1 : a.date > b.date ? 1 : a.cents - b.cents));
      for (const g of dups) out.push({ name: p.name, date: g.date, amount: g.amount, count: g.count });
    }
    return out;
  });
}
