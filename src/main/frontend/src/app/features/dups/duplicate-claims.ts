import { Component, computed, inject, signal } from '@angular/core';
import { SheetStore } from '../../core/sheet-store';

// Lists the duplicate claims: for each person, date and amount with two or more claims (VOID and
// DELETED claims left out), people in list order, then by date, then by amount. Reads only.
@Component({
  selector: 'app-duplicate-claims',
  template: `
    <section aria-label="Duplicate claims">
      <h2>Duplicate claims</h2>
      <button type="button" data-testid="dups-show" (click)="shown.set(true)">Show duplicates</button>
      @if (shown()) {
        <ul>
          @for (line of lines(); track $index) {
            <li data-testid="dup-line">{{ line }}</li>
          }
        </ul>
      }
    </section>
  `,
})
export class DuplicateClaims {
  private readonly sheets = inject(SheetStore);
  protected readonly shown = signal(false);

  protected readonly lines = computed(() => {
    const sheet = this.sheets.current();
    if (!sheet) return [];
    const out: string[] = [];
    for (const person of sheet.people) {
      const groups = new Map<string, { date: string; amount: string; count: number }>();
      for (const claim of person.claims) {
        if (claim.status === 'VOID' || claim.status === 'DELETED') continue;
        const key = `${claim.date} ${claim.amount}`;
        const g = groups.get(key);
        if (g) g.count++;
        else groups.set(key, { date: claim.date, amount: claim.amount, count: 1 });
      }
      [...groups.values()]
        .filter((g) => g.count >= 2)
        .sort((a, b) => a.date.localeCompare(b.date) || Number(a.amount) - Number(b.amount))
        .forEach((g) => out.push(`${person.name} ${g.date} ${g.amount} x${g.count}`));
    }
    return out;
  });
}
