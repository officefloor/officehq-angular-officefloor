import { Component, inject, signal } from '@angular/core';
import { Person, Session, Sheet } from '../../core/session';

/** The due-total of the person's last snapshot taken on leaving {@code day}; empty when there is none. */
function snapshotOn(person: Person, day: string): string {
  let found = '';
  for (const line of person.snapshots ?? []) {
    const space = line.indexOf(' ');
    if (space > 0 && line.slice(0, space) === day) found = line.slice(space + 1);
  }
  return found;
}

/**
 * One line per person, in list order, "<name> <then> <now>": then is the snapshot for the from-date, now the snapshot
 * for the to-date (the person's due-total now when the to-date is blank); an empty figure leaves no trailing space.
 */
export function snapshotCompareLines(sheet: Sheet | null, from: string, to: string): string[] {
  return (sheet?.people ?? []).map((p) => {
    const then = snapshotOn(p, from || sheet?.today || '');
    const now = to ? snapshotOn(p, to) : p.dueTotal;
    return [p.name, then, now].join(' ').trimEnd();
  });
}

// Compares the people's due-totals between two snapshot dates of the loaded sheet.
@Component({
  selector: 'app-snapshot-compare',
  template: `
    <section aria-labelledby="snapshot-compare-heading">
      <h2 id="snapshot-compare-heading">Compare snapshots</h2>
      <form (submit)="compare($event)" aria-label="Compare snapshots">
        <label for="snapshot-from">From date (blank: today)</label>
        <input id="snapshot-from" type="date" data-testid="snapshot-from" [value]="from()"
          (input)="from.set($any($event.target).value)" />
        <label for="snapshot-to">To date (blank: now)</label>
        <input id="snapshot-to" type="date" data-testid="snapshot-to" [value]="to()"
          (input)="to.set($any($event.target).value)" />
        <button type="submit" data-testid="snapshot-compare">Compare</button>
      </form>
      <ul aria-label="Snapshot comparison">
        @for (line of lines(); track $index) {
          <li data-testid="snapshot-line">{{ line }}</li>
        }
      </ul>
    </section>
  `,
})
export class SnapshotCompare {
  private readonly session = inject(Session);
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly lines = signal<readonly string[]>([]);

  protected compare(event: Event): void {
    event.preventDefault();
    this.lines.set(snapshotCompareLines(this.session.sheet(), this.from(), this.to()));
  }
}
