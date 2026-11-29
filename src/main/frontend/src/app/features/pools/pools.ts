import { Component, inject, signal } from '@angular/core';
import { PoolRow } from './pool-row';
import { PoolsStore } from './pools-store';

// The sheet's pools: a form that adds one and, for each, its members and whether their shares balance.
@Component({
  selector: 'app-pools',
  imports: [PoolRow],
  template: `
    <section aria-labelledby="pools-heading">
      <h2 id="pools-heading">Pools</h2>
      <form (submit)="submit($event)" class="inline" aria-label="Add pool">
        <label for="pool-form-name">Pool name</label>
        <input
          id="pool-form-name"
          data-testid="pool-form-name"
          size="20"
          [value]="name()"
          (input)="name.set($any($event.target).value); error.set(null)"
        />
        <button type="submit" data-testid="pool-form-submit" [disabled]="busy()">Add pool</button>
        @if (error(); as err) {
          <p role="alert" class="error" data-testid="pool-form-error">{{ err }}</p>
        }
      </form>
      @for (p of store.pools(); track p.id) {
        <app-pool-row [pool]="p" />
      }
    </section>
  `,
  styles: `
    .inline { display: flex; gap: 0.5rem; align-items: center; flex-wrap: wrap; }
    .error { color: #b00020; margin: 0; }
  `,
})
export class Pools {
  protected readonly store = inject(PoolsStore);
  protected readonly name = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const name = this.name().trim();
    if (!name) {
      this.error.set('Enter a pool name.');
      return;
    }
    this.busy.set(true);
    try {
      await this.store.add(name);
      this.name.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : 'The pool could not be added.');
    } finally {
      this.busy.set(false);
    }
  }
}
