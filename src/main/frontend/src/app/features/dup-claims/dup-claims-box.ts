import { Component, computed, inject, signal } from '@angular/core';
import { Claims, cents } from '../../core/claims';
import { People } from '../../core/people';

// The duplicate claims: per person, date and amount with two or more claims (VOID and DELETED left out), one line
// "<name> <date> <amount> x<count>" — people in list order, then by date, then by amount.
@Component({
  selector: 'app-dup-claims-box',
  template: `
    <section aria-labelledby="dups-heading">
      <h2 id="dups-heading">Duplicate claims</h2>
      <button type="button" data-testid="dups-show" (click)="shown.set(true)">Show duplicate claims</button>
      @if (shown()) {
        <ul data-testid="dup-list">
          @for (l of lines(); track l) {
            <li data-testid="dup-line">{{ l }}</li>
          } @empty {
            <li>No duplicate claims.</li>
          }
        </ul>
      }
    </section>
  `,
})
export class DupClaimsBox {
  private readonly people = inject(People);
  private readonly claims = inject(Claims);
  protected readonly shown = signal(false);

  protected readonly lines = computed(() => {
    const live = this.claims.list().filter((c) => c.status !== 'VOID' && c.status !== 'DELETED');
    const out: string[] = [];
    for (const p of this.people.list()) {
      const groups = new Map<string, { date: string; amount: string; count: number }>();
      for (const c of live) {
        if (c.personId !== p.id) continue;
        const key = c.date + ' ' + cents(c.amount);
        const g = groups.get(key);
        if (g) g.count++;
        else groups.set(key, { date: c.date, amount: c.amount, count: 1 });
      }
      [...groups.values()]
        .filter((g) => g.count >= 2)
        .sort((a, b) => a.date.localeCompare(b.date) || cents(a.amount) - cents(b.amount))
        .forEach((g) => out.push(`${p.name} ${g.date} ${g.amount} x${g.count}`));
    }
    return out;
  });
}
