import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { AMOUNT_PATTERN, Claims } from '../../core/claims';
import { People } from '../../core/people';
import { Session } from '../../core/session';

// The quick-add bar: a name and an amount make a DRAFT claim dated the sheet's entry date (else its today), with an empty
// note, for the named person — who is added with the sheet's default grade (A when none is set) when not on the sheet.
@Component({
  selector: 'app-quick-add-bar',
  template: `
    <form (submit)="submit($event)" aria-label="Quick add a claim">
      <label for="quick-name">Name</label>
      <input id="quick-name" data-testid="quick-name" [value]="name()" (input)="name.set(value($event)); error.set('')" />
      <label for="quick-amount">Amount</label>
      <input
        id="quick-amount"
        data-testid="quick-amount"
        inputmode="decimal"
        [value]="amount()"
        (input)="amount.set(value($event)); error.set('')"
      />
      <button type="submit" data-testid="quick-submit" [attr.aria-busy]="busy()">Quick add</button>
    </form>
    @if (error()) {
      <p role="alert" data-testid="quick-error">{{ error() }}</p>
    }
  `,
})
export class QuickAddBar {
  private readonly claims = inject(Claims);
  private readonly people = inject(People);
  private readonly session = inject(Session);
  protected readonly name = signal('');
  protected readonly amount = signal('');
  /** A submit is waiting for its answer; another submit meanwhile is ignored. */
  protected readonly busy = signal(false);
  protected readonly error = signal('');

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    if (!this.name().trim()) {
      this.error.set('A name is required.');
      return;
    }
    if (!AMOUNT_PATTERN.test(this.amount().trim())) {
      this.error.set('The amount must be a number of 0.00 or more, with up to two decimals.');
      return;
    }
    this.busy.set(true);
    try {
      const person = await this.claims.quickAdd(sheet.id, this.session.user() ?? '', {
        name: this.name(),
        amount: this.amount(),
      });
      this.people.show(person);
      this.name.set('');
      this.amount.set('');
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.error.set(reason || 'The claim could not be quick-added.');
    } finally {
      this.busy.set(false);
    }
  }
}
