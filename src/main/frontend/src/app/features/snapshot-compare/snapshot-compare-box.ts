import { Component, computed, inject, signal } from '@angular/core';
import { money } from '../../core/claims';
import { People, Person } from '../../core/people';
import { Figures } from '../../core/figures';

// Compares two snapshot dates: per person, in list order, "<name> <then> <now>" — then the due-total of the
// snapshot taken as the sheet's today left the from-date, now that of the to-date (or the due-total now when the
// to-date is blank). A figure with no snapshot is empty; each line is trimmed.
@Component({
  selector: 'app-snapshot-compare-box',
  template: `
    <form (submit)="compare($event)" aria-label="Compare snapshots">
      <label for="snapshot-from">Snapshot from</label>
      <input id="snapshot-from" type="date" data-testid="snapshot-from" [value]="from()" (input)="from.set(value($event))" />
      <label for="snapshot-to">to</label>
      <input id="snapshot-to" type="date" data-testid="snapshot-to" [value]="to()" (input)="to.set(value($event))" />
      <button type="submit" data-testid="snapshot-compare">Compare</button>
    </form>
    @if (lines(); as ls) {
      <ul aria-label="Snapshot comparison">
        @for (l of ls; track $index) {
          <li data-testid="snapshot-line">{{ l }}</li>
        }
      </ul>
    }
  `,
})
export class SnapshotCompareBox {
  private readonly people = inject(People);
  private readonly figures = inject(Figures);
  protected readonly from = signal('');
  protected readonly to = signal('');
  /** The dates last compared; null before any comparison. */
  private readonly compared = signal<{ from: string; to: string } | null>(null);

  protected readonly lines = computed(() => {
    const c = this.compared();
    if (!c) return null;
    return this.people.list().map((p) => {
      const then = this.snapshotOn(p, c.from);
      const now = c.to ? this.snapshotOn(p, c.to) : this.dueNow(p);
      return [p.name, then, now].join(' ').trim().replace(/\s+/g, ' ');
    });
  });

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected compare(e: Event): void {
    e.preventDefault();
    this.compared.set({ from: this.from().trim(), to: this.to().trim() });
  }

  /** The due-total of the person's latest snapshot taken as the sheet's today left the day; "" when none. */
  private snapshotOn(p: Person, day: string): string {
    if (!day) return '';
    let found = '';
    for (const s of p.snapshots ?? []) {
      const i = s.indexOf(' ');
      if (i > 0 && s.substring(0, i) === day) found = s.substring(i + 1);
    }
    return found;
  }

  private dueNow(p: Person): string {
    const d = this.figures.personDue(p);
    return d === null ? 'n/a' : money(d);
  }
}
