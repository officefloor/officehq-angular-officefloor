import { HttpClient, HttpParams } from '@angular/common/http';
import { Component, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

interface SnapshotCompareLines {
  lines: string[];
}

/** Compare two snapshot dates: per person in list order, `<name> <then> <now>` — the due-total of the SNAPSHOT
 *  written on leaving the from-date, and of the one written on leaving the to-date (or the due-total now when the
 *  to-date is blank). An empty figure leaves no trailing space. */
@Component({
  selector: 'app-snapshot-compare',
  template: `
    <section aria-labelledby="snapshot-compare-heading">
      <h2 id="snapshot-compare-heading">Compare snapshots</h2>
      <form (submit)="compare($event)" aria-label="Compare snapshot dates">
        <label for="snapshot-from">From</label>
        <input id="snapshot-from" type="date" data-testid="snapshot-from" [value]="from()"
          (input)="from.set($any($event.target).value)" />
        <label for="snapshot-to">To</label>
        <input id="snapshot-to" type="date" data-testid="snapshot-to" [value]="to()"
          (input)="to.set($any($event.target).value)" />
        <button type="submit" data-testid="snapshot-compare" [disabled]="busy()">Compare</button>
      </form>
      @if (error(); as err) {
        <p role="alert" data-testid="snapshot-compare-error">{{ err }}</p>
      }
      <ul aria-label="Snapshot comparison by person">
        @for (line of lines(); track $index) {
          <li data-testid="snapshot-line">{{ line }}</li>
        }
      </ul>
    </section>
  `,
})
export class SnapshotCompareSection {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly lines = signal<string[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  constructor() {
    // A newly loaded sheet starts with no comparison shown.
    effect(() => {
      this.session.loads();
      untracked(() => {
        this.lines.set([]);
        this.error.set(null);
      });
    });
  }

  protected async compare(event: Event): Promise<void> {
    event.preventDefault();
    const sheet = this.session.sheet();
    if (!sheet || this.busy()) return;
    this.error.set(null);
    this.lines.set([]);
    this.busy.set(true);
    try {
      const params = new HttpParams().set('from', this.from().trim()).set('to', this.to().trim());
      const res = await firstValueFrom(
        this.http.get<SnapshotCompareLines>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/snapshot-compare`,
          { params },
        ),
      );
      this.lines.set(res.lines);
    } catch {
      this.error.set('The snapshots could not be compared.');
    } finally {
      this.busy.set(false);
    }
  }
}
