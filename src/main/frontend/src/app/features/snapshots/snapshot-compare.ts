import { Component, computed, inject, input, signal } from '@angular/core';
import { formatFigure } from '../../core/figure.pipe';
import { Person, Session } from '../../core/session';

/** The dates a comparison was asked for: blank to-date = the due-totals as they stand. */
interface Dates {
  from: string;
  to: string;
}

/** One comparison line: the person's name, then their due-total then and now (blank = none). */
interface CompareLine {
  key: number;
  text: string;
}

// Compare two snapshot dates: per person in list order, "<name> <then> <now>". `then` is the due-total of the
// SNAPSHOT written when the today moved away from the from-date (blank when none); `now` likewise for the to-date,
// or the person's due-total as it stands when the to-date is blank. A blank figure leaves no trailing space.
@Component({
  selector: 'app-snapshot-compare',
  template: `
    <section aria-labelledby="snapshot-compare-heading">
      <h2 id="snapshot-compare-heading">Compare snapshots</h2>
      <form aria-label="Compare snapshots" (submit)="compare($event)">
        <label for="snapshot-from">From</label>
        <input id="snapshot-from" type="date" data-testid="snapshot-from" [value]="from()" (input)="from.set(value($event))" />
        <label for="snapshot-to">To</label>
        <input id="snapshot-to" type="date" data-testid="snapshot-to" [value]="to()" (input)="to.set(value($event))" />
        <button type="submit" data-testid="snapshot-compare">Compare</button>
      </form>
      @if (lines(); as ls) {
        <ul aria-label="Snapshot comparison">
          @for (l of ls; track l.key) {
            <li data-testid="snapshot-line">{{ l.text }}</li>
          }
        </ul>
      }
    </section>
  `,
})
export class SnapshotCompare {
  readonly people = input.required<Person[]>();
  protected readonly from = signal('');
  protected readonly to = signal('');
  private readonly session = inject(Session);
  private readonly asked = signal<Dates | null>(null);

  protected readonly lines = computed<CompareLine[] | null>(() => {
    const dates = this.asked();
    if (!dates) return null;
    const fig = (v: string) => String(formatFigure(v, this.session.locale()));
    return this.people().map((p) => {
      const then = snapshotOn(p, dates.from);
      const now = dates.to === '' ? (p.dueTotal ?? 'n/a') : snapshotOn(p, dates.to);
      return { key: p.id, text: [p.name, fig(then), fig(now)].join(' ').trim() };
    });
  });

  protected compare(event: Event): void {
    event.preventDefault();
    this.asked.set({ from: this.from().trim(), to: this.to().trim() });
  }

  protected value(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }
}

/** The due-total of the latest snapshot written when the today moved away from the date; blank when none. */
function snapshotOn(p: Person, date: string): string {
  let found = '';
  if (date === '') return found;
  for (const line of p.snapshots) {
    const sp = line.indexOf(' ');
    if (line.slice(0, sp) === date) found = line.slice(sp + 1);
  }
  return found;
}
