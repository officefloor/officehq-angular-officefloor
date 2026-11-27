import { Component, computed, input, signal } from '@angular/core';
import { FigurePipe } from '../../core/figure.pipe';
import { Person } from '../../core/session';

/** One group of duplicate claims: a person's claims with the same date and amount. */
interface DupLine {
  key: string;
  name: string;
  date: string;
  amount: string;
  count: number;
}

// The duplicate claims: for each person, date and amount with two or more claims (VOID and DELETED left out),
// people in list order, then by date, then by amount.
@Component({
  imports: [FigurePipe],
  selector: 'app-duplicates',
  template: `
    <section aria-labelledby="dups-heading">
      <h2 id="dups-heading">Duplicate claims</h2>
      <button type="button" data-testid="dups-show" (click)="shown.set(true)">Show duplicate claims</button>
      @if (shown()) {
        <ul aria-label="Duplicate claims">
          @for (d of lines(); track d.key) {
            <li data-testid="dup-line">{{ d.name | figure }} {{ d.date | figure }} {{ d.amount | figure }} x{{ d.count }}</li>
          } @empty {
            <li>No duplicate claims.</li>
          }
        </ul>
      }
    </section>
  `,
})
export class Duplicates {
  readonly people = input.required<Person[]>();
  protected readonly shown = signal(false);

  protected readonly lines = computed<DupLine[]>(() => {
    const out: DupLine[] = [];
    for (const p of this.people()) {
      const groups = new Map<string, DupLine>();
      for (const c of p.claims) {
        if (c.status === 'VOID' || c.status === 'DELETED') continue;
        const key = `${p.id}|${c.date}|${c.amount}`;
        const g = groups.get(key);
        if (g) g.count++;
        else groups.set(key, { key, name: p.name, date: c.date, amount: c.amount, count: 1 });
      }
      const dups = [...groups.values()].filter((g) => g.count >= 2);
      dups.sort((a, b) => a.date.localeCompare(b.date) || Number(a.amount) - Number(b.amount));
      out.push(...dups);
    }
    return out;
  });
}
