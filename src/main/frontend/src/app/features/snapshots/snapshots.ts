import { Component, effect, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { SnapshotsApi } from './snapshots-api';

// Compare two snapshot dates: per person in list order, the due-total snapshotted when the sheet's today left
// the from-date, and that for the to-date (or the due-total now when the to-date is blank).
@Component({
  selector: 'app-snapshots',
  template: `
    <section aria-labelledby="snapshot-compare-heading">
      <h2 id="snapshot-compare-heading">Compare snapshots</h2>
      <label for="snapshot-from">From (yyyy-mm-dd)</label>
      <input #from id="snapshot-from" data-testid="snapshot-from" inputmode="numeric" placeholder="yyyy-mm-dd" />
      <label for="snapshot-to">To (yyyy-mm-dd, blank: now)</label>
      <input #to id="snapshot-to" data-testid="snapshot-to" inputmode="numeric" placeholder="yyyy-mm-dd" />
      <button type="button" data-testid="snapshot-compare" (click)="compare(from.value, to.value)">
        Compare snapshots
      </button>
      <ul>
        @for (line of lines(); track $index) {
          <li data-testid="snapshot-line">{{ line }}</li>
        }
      </ul>
    </section>
  `,
})
export class Snapshots {
  private readonly session = inject(Session);
  private readonly api = inject(SnapshotsApi);

  protected readonly lines = signal<string[]>([]);
  private seq = 0;

  constructor() {
    // A (re-)loaded sheet clears the lines shown for the one before.
    effect(() => {
      this.session.loads();
      this.session.sheetId();
      this.seq++;
      this.lines.set([]);
    });
  }

  protected compare(from: string, to: string): void {
    const sheet = this.session.sheetId();
    this.lines.set([]);
    const seq = ++this.seq;
    if (!sheet) return;
    this.api.compare(sheet, from.trim(), to.trim()).subscribe({
      next: (l) => {
        if (seq === this.seq && this.session.sheetId() === sheet) this.lines.set(l);
      },
      error: () => undefined,
    });
  }
}
