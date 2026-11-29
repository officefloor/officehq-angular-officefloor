import { Component, inject, signal } from '@angular/core';
import { AMOUNT } from '../claims/claims-store';
import { PeopleStore } from './people-store';

// The quick-add bar: a name and an amount make a draft claim dated the sheet's today, adding the
// person with grade A when the name is not on the sheet yet.
@Component({
  selector: 'app-quick-add',
  template: `
    <form (submit)="submit($event)" class="inline" aria-label="Quick-add a claim">
      <label for="quick-name">Name</label>
      <input id="quick-name" data-testid="quick-name" [value]="name()"
        (input)="name.set($any($event.target).value); error.set(null)" />
      <label for="quick-amount">Amount</label>
      <input id="quick-amount" data-testid="quick-amount" inputmode="decimal" [value]="amount()"
        (input)="amount.set($any($event.target).value); error.set(null)" />
      <button type="submit" data-testid="quick-submit" [disabled]="busy()">Quick add</button>
    </form>
    @if (error(); as err) {
      <p role="alert" class="error" data-testid="quick-error">{{ err }}</p>
    }
  `,
  styles: `
    .inline { display: flex; gap: 0.5rem; align-items: center; flex-wrap: wrap; margin-top: 0.75rem; }
    .error { color: #b00020; }
  `,
})
export class QuickAdd {
  private readonly store = inject(PeopleStore);
  protected readonly name = signal('');
  protected readonly amount = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const values = { name: this.name().trim(), amount: this.amount().trim() };
    if (!values.name) {
      this.error.set('Enter a name.');
      return;
    }
    if (!values.amount) {
      this.error.set('Enter an amount.');
      return;
    }
    if (!AMOUNT.test(values.amount)) {
      this.error.set('Enter an amount of 0.00 or more, with at most two decimals.');
      return;
    }
    this.busy.set(true);
    try {
      await this.store.quickAdd(values);
      this.name.set('');
      this.amount.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : 'The claim could not be added.');
    } finally {
      this.busy.set(false);
    }
  }
}
