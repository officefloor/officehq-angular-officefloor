import { HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject, signal, untracked } from '@angular/core';
import { Session } from '../../core/session';
import { Settings } from './settings.service';

/** Whether a text is a real calendar date written yyyy-mm-dd. */
function validDate(text: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(text)) return false;
  const [y, m, d] = text.split('-').map(Number);
  const t = new Date(Date.UTC(y, m - 1, d));
  return t.getUTCFullYear() === y && t.getUTCMonth() === m - 1 && t.getUTCDate() === d;
}

type Field = 'user' | 'from' | 'to';

/** A steward delegates the steward role to a user for a from-date to a to-date, inclusive, by the sheet's today. */
@Component({
  selector: 'app-delegation',
  template: `
    <section aria-labelledby="delegation-heading">
      <h2 id="delegation-heading">Delegate the steward role</h2>
      <form (submit)="submit($event)" aria-label="Delegate the steward role">
        <label for="delegate-user">User name</label>
        <input id="delegate-user" data-testid="delegate-user" [value]="user()" (input)="onInput('user', $event)" />
        <label for="delegate-from">From (yyyy-mm-dd; blank: the sheet's today)</label>
        <input id="delegate-from" data-testid="delegate-from" [value]="from()" (input)="onInput('from', $event)" />
        <label for="delegate-to">To (yyyy-mm-dd, inclusive; blank: the from-date)</label>
        <input id="delegate-to" data-testid="delegate-to" [value]="to()" (input)="onInput('to', $event)" />
        <button type="submit" data-testid="delegate-submit" [disabled]="busy()">Delegate</button>
        @if (error(); as err) {
          <p role="alert" data-testid="delegate-error">{{ err }}</p>
        }
      </form>
      <ul aria-label="Delegations of the steward role">
        @for (d of settings.delegations(); track $index) {
          <li data-testid="delegate-line">
            <span data-testid="delegate-line-user">{{ d.user }}</span> acts as a steward for
            <span data-testid="delegate-line-by">{{ d.by }}</span> from
            <span data-testid="delegate-line-from">{{ d.from }}</span> to
            <span data-testid="delegate-line-to">{{ d.to }}</span>
          </li>
        }
      </ul>
    </section>
  `,
})
export class DelegationSection {
  protected readonly settings = inject(Settings);
  private readonly session = inject(Session);
  protected readonly user = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  constructor() {
    // A newly loaded sheet starts with an empty form.
    effect(() => {
      this.session.loads();
      untracked(() => {
        this.user.set('');
        this.from.set('');
        this.to.set('');
        this.error.set(null);
      });
    });
  }

  protected onInput(field: Field, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    ({ user: this.user, from: this.from, to: this.to })[field].set(value);
    this.error.set(null);
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const name = this.user().trim();
    const from = this.from().trim();
    const to = this.to().trim();
    if (!name) {
      this.error.set('Type the user name to delegate the steward role to.');
      return;
    }
    if ((from && !validDate(from)) || (to && !validDate(to))) {
      this.error.set('The dates must be written yyyy-mm-dd.');
      return;
    }
    if (from && to && to < from) {
      this.error.set('The to-date must not be before the from-date.');
      return;
    }
    this.busy.set(true);
    try {
      await this.settings.delegate(name, from, to);
    } catch (err: unknown) {
      this.error.set(
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : 'The steward role could not be delegated.',
      );
    } finally {
      this.busy.set(false);
    }
  }
}
