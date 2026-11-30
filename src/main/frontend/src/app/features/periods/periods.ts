import { HttpErrorResponse } from '@angular/common/http';
import { Component, WritableSignal, effect, inject, signal, untracked } from '@angular/core';
import { Session } from '../../core/session';
import { Claims } from '../claims/claims.service';
import { People } from '../people/people.service';
import { Periods } from './periods.service';

const DATE = /^\d{4}-\d{2}-\d{2}$/;

// The sheet's periods: a form that adds one (a name and its from and to dates, inclusive), and each
// period with its due-total — the figures of the claims that count whose date falls in it.
@Component({
  selector: 'app-periods',
  template: `
    <section aria-labelledby="periods-heading">
      <h2 id="periods-heading">Periods</h2>
      <form (submit)="submit($event)" aria-label="Add a period">
        <label for="period-form-name">Name</label>
        <input id="period-form-name" data-testid="period-form-name" [value]="name()" (input)="onField($event, name)" />
        <label for="period-form-from">From</label>
        <input
          id="period-form-from"
          type="date"
          data-testid="period-form-from"
          [value]="from()"
          (input)="onField($event, from)"
        />
        <label for="period-form-to">To</label>
        <input
          id="period-form-to"
          type="date"
          data-testid="period-form-to"
          [value]="to()"
          (input)="onField($event, to)"
        />
        <button type="submit" data-testid="period-form-submit" [disabled]="busy()">Add period</button>
        @if (error(); as err) {
          <p role="alert" data-testid="period-form-error">{{ err }}</p>
        }
      </form>
      <ul aria-label="Periods of the sheet">
        @for (p of periods.list(); track p.name) {
          <li [attr.data-testid]="'period-row-' + p.name">
            <span data-testid="period-name">{{ p.name }}</span>:
            <span data-testid="period-from">{{ p.from }}</span> to
            <span data-testid="period-to">{{ p.to }}</span>
            — due total
            <span data-testid="period-due-total">{{
              p.closed && p.closedTotal !== null ? p.closedTotal : claims.periodDueTotal(p.from, p.to, people.list())
            }}</span>
            — closed <span data-testid="period-closed">{{ p.closed ? 'yes' : 'no' }}</span>
            <button
              type="button"
              data-testid="period-close"
              [disabled]="p.closed || closing() === p.name"
              (click)="close(p.name)"
            >
              Close
            </button>
            <button
              type="button"
              data-testid="period-reopen"
              [disabled]="closing() === p.name"
              (click)="reopen(p.name)"
            >
              Reopen
            </button>
            @if (rowError()?.name === p.name) {
              <span role="alert" data-testid="period-error">{{ rowError()?.message }}</span>
            }
          </li>
        }
      </ul>
    </section>
  `,
})
export class PeriodsSection {
  protected readonly periods = inject(Periods);
  protected readonly claims = inject(Claims);
  protected readonly people = inject(People);
  private readonly session = inject(Session);
  protected readonly name = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly closing = signal<string | null>(null);
  protected readonly rowError = signal<{ name: string; message: string } | null>(null);

  constructor() {
    // A newly loaded sheet starts with an empty form.
    effect(() => {
      this.session.loads();
      untracked(() => this.reset());
    });
  }

  protected close(name: string): Promise<void> {
    return this.act(name, 'close');
  }

  protected reopen(name: string): Promise<void> {
    return this.act(name, 'reopen');
  }

  private async act(name: string, action: 'close' | 'reopen'): Promise<void> {
    if (this.closing()) return;
    this.rowError.set(null);
    this.closing.set(name);
    try {
      await (action === 'close' ? this.periods.close(name) : this.periods.reopen(name));
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.rowError.set({ name, message: refusal ?? (action === 'close' ? 'The period could not be closed.' : 'The period could not be reopened.') });
    } finally {
      this.closing.set(null);
    }
  }

  protected onField(e: Event, field: WritableSignal<string>): void {
    field.set((e.target as HTMLInputElement).value);
    this.error.set(null);
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return; // a second submit before the first has answered
    this.error.set(null);
    const name = this.name().trim();
    const from = this.from().trim();
    const to = this.to().trim();
    if (!name) {
      this.error.set('Type a name for the period.');
      return;
    }
    if (!DATE.test(from) || !DATE.test(to)) {
      this.error.set('Pick a from-date and a to-date (yyyy-mm-dd).');
      return;
    }
    if (to < from) {
      this.error.set('The to-date must be on or after the from-date.');
      return;
    }
    this.busy.set(true);
    try {
      await this.periods.add(name, from, to);
      this.reset();
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.error.set(refusal ?? 'The period could not be added.');
    } finally {
      this.busy.set(false);
    }
  }

  private reset(): void {
    this.name.set('');
    this.from.set('');
    this.to.set('');
    this.error.set(null);
    this.rowError.set(null);
  }
}
