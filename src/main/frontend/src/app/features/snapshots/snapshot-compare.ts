import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

// Compares two snapshot dates: per person, in list order, "<name> <then> <now>" — then is the due-total
// of the snapshot written when the sheet's today left the from-date, now that of the to-date (or the
// person's due-total now when the to-date is blank); an empty figure leaves no trailing space.
@Component({
  selector: 'app-snapshot-compare',
  template: `
    <section aria-labelledby="snapshot-compare-heading">
      <h2 id="snapshot-compare-heading">Compare snapshots</h2>
      <form (submit)="compare($event)" class="inline">
        <label for="snapshot-from">From</label>
        <input id="snapshot-from" type="date" data-testid="snapshot-from"
          [value]="from()" (input)="from.set($any($event.target).value)" />
        <label for="snapshot-to">To</label>
        <input id="snapshot-to" type="date" data-testid="snapshot-to"
          [value]="to()" (input)="to.set($any($event.target).value)" />
        <button type="submit" data-testid="snapshot-compare">Compare</button>
      </form>
      @if (lines(); as all) {
        <ul aria-label="Snapshot comparison">
          @for (line of all; track $index) {
            <li data-testid="snapshot-line">{{ line }}</li>
          }
        </ul>
      }
    </section>
  `,
})
export class SnapshotCompare {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly lines = signal<string[] | null>(null);
  private reads = 0;

  protected async compare(event: Event): Promise<void> {
    event.preventDefault();
    const read = ++this.reads;
    this.lines.set(null);
    const sheetId = this.session.sheetId();
    if (!sheetId) return;
    try {
      const lines = await firstValueFrom(
        this.http.get<string[]>(`/api/sheets/${encodeURIComponent(sheetId)}/snapshot-compare`, {
          params: { from: this.from().trim(), to: this.to().trim() },
        }),
      );
      if (read === this.reads) this.lines.set(lines);
    } catch {
      if (read === this.reads) this.lines.set([]);
    }
  }
}
