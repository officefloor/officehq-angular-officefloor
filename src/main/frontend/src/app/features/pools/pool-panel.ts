import { SheetReads } from '../../core/sheet-reads';
import { Component, inject, signal } from '@angular/core';
import { csvField, downloadCsv } from '../../core/csv';
import { errorMessage } from '../../core/session';
import { PoolRow } from './pool-row';
import { Pools } from './pools';

/** The sheet's pools: a form to add one by name, and each pool's row. */
@Component({
  selector: 'app-pool-panel',
  imports: [PoolRow],
  template: `
    <section aria-labelledby="pools-heading">
      <h2 id="pools-heading">Pools</h2>
      <form (submit)="add($event)" aria-label="Add a pool">
        <label for="pool-form-name">Name</label>
        <input id="pool-form-name" data-testid="pool-form-name" [value]="name()" (input)="onName($event)" />
        <button type="submit" data-testid="pool-form-submit" [disabled]="busy()">Add pool</button>
        @if (error()) {
          <p role="alert" data-testid="pool-form-error">{{ error() }}</p>
        }
      </form>
      <button type="button" data-testid="export-pools" (click)="exportCsv()">Export pools (CSV)</button>
      <div role="list" aria-labelledby="pools-heading">
        @for (p of pools.list(); track p.name) {
          <app-pool-row [pool]="p" />
        }
      </div>
    </section>
  `,
})
export class PoolPanel {
  protected readonly pools = inject(Pools);
  private readonly reads = inject(SheetReads);
  protected readonly name = signal('');
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  protected onName(e: Event): void {
    this.name.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  /** Download the pools as CSV, re-read first so cuts are current: one line per member, pools and
   *  members in the order added, a member pool as pool:<name>, the cut as shown (empty when none);
   *  while an as-of date is set, the pools and cuts are those as of it, and while a preview date
   *  is set, the cuts are the preview ones. */
  protected async exportCsv(): Promise<void> {
    await this.reads.settled();
    await this.pools.reload();
    const lines = ['pool,member,share,cut'];
    for (const p of this.pools.list()) {
      for (const m of p.members) {
        const member = m.pool !== null ? 'pool:' + m.pool : m.name;
        lines.push([p.name, member, m.share, m.cut ?? ''].map(csvField).join(','));
      }
    }
    downloadCsv(lines, 'pools.csv');
  }

  protected async add(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const name = this.name().trim();
    if (!name) {
      this.error.set('Enter a pool name.');
      return;
    }
    this.busy.set(true);
    try {
      await this.pools.add(name);
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not add the pool.'));
    } finally {
      this.busy.set(false);
    }
  }
}
