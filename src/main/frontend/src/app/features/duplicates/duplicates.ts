import { Component, inject, signal } from '@angular/core';
import { Session, Sheet } from '../../core/session';

/** Two-decimal amount as whole cents, for ordering. */
function cents(amount: string): number {
  return Math.round(Number(amount) * 100);
}

/**
 * The sheet's duplicate claims: per person, date and amount with two or more claims (VOID and DELETED left out), one
 * line "<name> <date> <amount> x<count>", people in list order, then by date, then by amount.
 */
export function duplicateLines(sheet: Sheet | null): string[] {
  const lines: string[] = [];
  for (const person of sheet?.people ?? []) {
    const groups = new Map<string, { date: string; amount: string; count: number }>();
    for (const claim of person.claims) {
      if (claim.status === 'VOID' || claim.status === 'DELETED') continue;
      const key = `${claim.date}|${cents(claim.amount)}`;
      const group = groups.get(key);
      if (group) group.count++;
      else groups.set(key, { date: claim.date, amount: claim.amount, count: 1 });
    }
    [...groups.values()]
      .filter((g) => g.count >= 2)
      .sort((a, b) => (a.date < b.date ? -1 : a.date > b.date ? 1 : cents(a.amount) - cents(b.amount)))
      .forEach((g) => lines.push(`${person.name} ${g.date} ${g.amount} x${g.count}`));
  }
  return lines;
}

// The duplicate claims of the loaded sheet, worked out from its people and claims when the button is pressed.
@Component({
  selector: 'app-duplicates',
  template: `
    <section aria-labelledby="dups-heading">
      <h2 id="dups-heading">Duplicate claims</h2>
      <button type="button" data-testid="dups-show" (click)="show()">Show duplicate claims</button>
      <ul aria-label="Duplicate claims">
        @for (line of lines(); track $index) {
          <li data-testid="dup-line">{{ line }}</li>
        }
      </ul>
    </section>
  `,
})
export class Duplicates {
  private readonly session = inject(Session);
  protected readonly lines = signal<readonly string[]>([]);

  protected show(): void {
    this.lines.set(duplicateLines(this.session.sheet()));
  }
}
