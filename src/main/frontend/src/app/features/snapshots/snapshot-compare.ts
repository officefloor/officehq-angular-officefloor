import { Component, inject, signal } from '@angular/core';
import { PersonDto, SheetStore } from '../../core/sheet-store';

/** The due-total of the person's latest snapshot written when today left {@code day}; "" when none. */
function snapshotOn(person: PersonDto, day: string): string {
  let found = '';
  for (const line of person.snapshots) {
    const [date, due = ''] = line.split(' ');
    if (date === day) {
      found = due;
    }
  }
  return found;
}

// Compare two snapshot dates: per person in list order, "<name> <then> <now>", where then is the
// due-total snapshotted when today left the from-date and now the one for the to-date (the person's
// due-total now when the to-date is blank). A line is trimmed, so an empty figure leaves no trailing space.
@Component({
  selector: 'app-snapshot-compare',
  template: `
    <section aria-label="Snapshot comparison">
      <h2>Compare snapshots</h2>
      <form (submit)="compare($event)" aria-label="Compare snapshots">
        <label for="snapshot-from">From date</label>
        <input id="snapshot-from" type="date" data-testid="snapshot-from" [value]="from()" (input)="from.set(value($event))" />
        <label for="snapshot-to">To date</label>
        <input id="snapshot-to" type="date" data-testid="snapshot-to" [value]="to()" (input)="to.set(value($event))" />
        <button type="submit" data-testid="snapshot-compare">Compare</button>
      </form>
      <ul aria-label="Snapshot comparison lines">
        @for (line of lines(); track $index) {
          <li data-testid="snapshot-line">{{ line }}</li>
        }
      </ul>
    </section>
  `,
})
export class SnapshotCompare {
  private readonly sheets = inject(SheetStore);
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly lines = signal<string[]>([]);

  protected value(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected compare(event: Event): void {
    event.preventDefault();
    const from = this.from().trim();
    const to = this.to().trim();
    const people = this.sheets.current()?.people ?? [];
    this.lines.set(
      people.map((p) => {
        const then = from ? snapshotOn(p, from) : '';
        const now = to ? snapshotOn(p, to) : p.dueTotal;
        return [p.name, then, now].join(' ').trim();
      }),
    );
  }
}
