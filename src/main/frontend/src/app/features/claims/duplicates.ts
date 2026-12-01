import { Component, computed, inject, signal } from '@angular/core';
import { People } from '../people/people.service';
import { Claims } from './claims.service';
import { toCents } from './money';

/** One group of duplicate claims: a person, a date and an amount shared by two or more claims. */
interface DuplicateGroup {
  key: string;
  name: string;
  date: string;
  amount: string;
  cents: number;
  count: number;
}

// The duplicate claims: per person, date and amount with two or more claims (VOID and DELETED left
// out), one line "<name> <date> <amount> x<count>"; people in list order, then by date, then by amount.
@Component({
  selector: 'app-duplicates',
  template: `
    <section aria-labelledby="dups-heading">
      <h2 id="dups-heading">Duplicate claims</h2>
      <button type="button" data-testid="dups-show" (click)="shown.set(true)">Show duplicate claims</button>
      @if (shown()) {
        <ul>
          @for (d of groups(); track d.key) {
            <li data-testid="dup-line">{{ d.name }} {{ d.date }} {{ d.amount }} x{{ d.count }}</li>
          } @empty {
            <li>No duplicate claims.</li>
          }
        </ul>
      }
    </section>
  `,
})
export class DuplicatesSection {
  private readonly people = inject(People);
  private readonly claims = inject(Claims);
  protected readonly shown = signal(false);

  protected readonly groups = computed(() => {
    const byPerson = new Map<number, Map<string, DuplicateGroup>>();
    for (const c of this.claims.list()) {
      if (c.status === 'VOID' || c.status === 'DELETED') continue;
      const cents = toCents(c.amount);
      const key = `${c.personId}|${c.date}|${cents}`;
      let groups = byPerson.get(c.personId);
      if (!groups) byPerson.set(c.personId, (groups = new Map()));
      const g = groups.get(key);
      if (g) g.count++;
      else groups.set(key, { key, name: '', date: c.date, amount: c.amount, cents, count: 1 });
    }
    const out: DuplicateGroup[] = [];
    for (const p of this.people.list()) {
      const groups = [...(byPerson.get(p.id)?.values() ?? [])]
        .filter((g) => g.count >= 2)
        .sort((a, b) => a.date.localeCompare(b.date) || a.cents - b.cents);
      for (const g of groups) out.push({ ...g, name: p.name });
    }
    return out;
  });
}
