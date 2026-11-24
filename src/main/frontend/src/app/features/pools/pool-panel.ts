import { Component, inject, signal } from '@angular/core';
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
  protected readonly name = signal('');
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  protected onName(e: Event): void {
    this.name.set((e.target as HTMLInputElement).value);
    this.error.set('');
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
