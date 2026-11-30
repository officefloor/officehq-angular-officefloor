import { Component, computed, inject, signal } from '@angular/core';
import { ClaimsStore, cents } from '../claims/claims-store';
import { PeopleStore } from '../people/people-store';

/** One duplicate: a person's claims sharing a date and an amount. */
interface Dup {
  key: string;
  line: string;
}

// The duplicate claims: for each person, date and amount with two or more claims (VOID and DELETED
// claims left out), one line "<name> <date> <amount> x<count>", people in list order, then by date,
// then by amount.
@Component({
  selector: 'app-dups',
  template: `
    <section aria-labelledby="dups-heading">
      <h2 id="dups-heading">Duplicate claims</h2>
      <button type="button" data-testid="dups-show" (click)="shown.set(true)">Show duplicate claims</button>
      @if (shown()) {
        <ul aria-label="Duplicate claims">
          @for (d of dups(); track d.key) {
            <li data-testid="dup-line">{{ d.line }}</li>
          } @empty {
            <li>No duplicate claims.</li>
          }
        </ul>
      }
    </section>
  `,
})
export class Dups {
  private readonly people = inject(PeopleStore);
  private readonly claims = inject(ClaimsStore);
  protected readonly shown = signal(false);

  protected readonly dups = computed<Dup[]>(() => {
    const byPerson = this.claims.byPerson();
    const out: Dup[] = [];
    for (const p of this.people.people()) {
      const groups = new Map<string, { date: string; amount: string; cents: number; count: number }>();
      for (const c of byPerson.get(p.id) ?? []) {
        if (c.status === 'VOID' || c.status === 'DELETED') continue;
        const amountCents = cents(c.amount);
        const key = `${c.date} ${amountCents}`;
        const g = groups.get(key);
        if (g) g.count++;
        else groups.set(key, { date: c.date, amount: c.amount, cents: amountCents, count: 1 });
      }
      const found = [...groups.values()]
        .filter((g) => g.count >= 2)
        .sort((a, b) => (a.date < b.date ? -1 : a.date > b.date ? 1 : a.cents - b.cents));
      for (const g of found) out.push({ key: `${p.id} ${g.date} ${g.cents}`, line: `${p.name} ${g.date} ${g.amount} x${g.count}` });
    }
    return out;
  });
}
