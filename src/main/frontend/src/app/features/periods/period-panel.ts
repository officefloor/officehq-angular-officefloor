import { Component, computed, inject, signal } from '@angular/core';
import { errorMessage } from '../../core/session';
import { Claims, counts, money } from '../claims/claims';
import { People, gradeOn } from '../people/people';
import { Rates, claimDueCents } from '../rates/rates';
import { Settings } from '../settings/settings';
import { Periods, periodOf } from './periods';

/** The sheet's periods with each one's due-total, and the form that adds a period. */
@Component({
  selector: 'app-period-panel',
  template: `
    <section aria-labelledby="periods-heading">
      <h2 id="periods-heading">Periods</h2>
      <form (submit)="submit($event)" aria-label="Add period">
        <label for="period-form-name">Name</label>
        <input id="period-form-name" data-testid="period-form-name" [value]="name()" (input)="name.set(value($event)); error.set('')" />
        <label for="period-form-from">From</label>
        <input id="period-form-from" data-testid="period-form-from" type="date" [value]="from()" (input)="from.set(value($event)); error.set('')" />
        <label for="period-form-to">To</label>
        <input id="period-form-to" data-testid="period-form-to" type="date" [value]="to()" (input)="to.set(value($event)); error.set('')" />
        <button type="submit" data-testid="period-form-submit" [disabled]="busy()">Add period</button>
        @if (error()) {
          <p role="alert" data-testid="period-form-error">{{ error() }}</p>
        }
      </form>
      <table data-testid="period-list">
        <caption>Periods and the due of the claims that count in each</caption>
        <thead>
          <tr>
            <th scope="col">Period</th>
            <th scope="col">From</th>
            <th scope="col">To</th>
            <th scope="col">Due total</th>
            <th scope="col">Closed</th>
            <th scope="col"><span class="visually-hidden">Actions</span></th>
          </tr>
        </thead>
        <tbody>
          @for (p of periods.list(); track p.name) {
            <tr [attr.data-testid]="'period-row-' + p.name">
              <th scope="row" data-testid="period-name">{{ p.name }}</th>
              <td data-testid="period-from">{{ p.from }}</td>
              <td data-testid="period-to">{{ p.to }}</td>
              <td data-testid="period-due-total">{{ p.closed && p.closedTotal !== null ? p.closedTotal : dueTotal(p.name) }}</td>
              <td data-testid="period-closed">{{ p.closed ? 'yes' : 'no' }}</td>
              <td>
                @if (!p.closed) {
                  <button
                    type="button"
                    data-testid="period-close"
                    [attr.aria-label]="'Close period ' + p.name"
                    [disabled]="closing() === p.name"
                    (click)="close(p.name)"
                  >
                    Close
                  </button>
                }
                <button
                  type="button"
                  data-testid="period-reopen"
                  [attr.aria-label]="'Reopen period ' + p.name"
                  [disabled]="closing() === p.name"
                  (click)="reopen(p.name)"
                >
                  Reopen
                </button>
                @if (rowError()?.name === p.name) {
                  <p role="alert" data-testid="period-error">{{ rowError()?.message }}</p>
                }
              </td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
})
export class PeriodPanel {
  protected readonly periods = inject(Periods);
  private readonly claims = inject(Claims);
  private readonly people = inject(People);
  private readonly rates = inject(Rates);
  private readonly settings = inject(Settings);
  protected readonly name = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal('');
  protected readonly busy = signal(false);
  protected readonly closing = signal<string | null>(null);
  protected readonly rowError = signal<{ name: string; message: string } | null>(null);

  /** Each period's due-total in cents: the due figures of the claims that count (OPEN and SETTLED)
   *  whose date falls in it; a claim with no figure adds nothing. */
  private readonly dueTotals = computed(() => {
    const periods = this.periods.list();
    const rates = this.rates.list();
    const floor = this.settings.floorCents();
    const late = this.settings.late();
    const people = new Map(this.people.list().map((p) => [p.id, p]));
    const out = new Map<string, number>(periods.map((p) => [p.name, 0]));
    const held = this.people.heldIds();
    for (const c of this.claims.list()) {
      if (!counts(c, held)) continue;
      const period = periodOf(periods, c.date);
      const person = people.get(c.personId);
      if (!period || person === undefined) continue;
      const cents = claimDueCents(c, gradeOn(person, c.date), rates, floor, late);
      if (cents !== undefined) out.set(period.name, (out.get(period.name) ?? 0) + cents);
    }
    return out;
  });

  protected dueTotal(name: string): string {
    return money(this.dueTotals().get(name) ?? 0);
  }

  protected async close(name: string): Promise<void> {
    if (this.closing()) return;
    this.rowError.set(null);
    this.closing.set(name);
    try {
      await this.periods.close(name);
    } catch (err) {
      this.rowError.set({ name, message: errorMessage(err, 'Could not close the period.') });
    } finally {
      this.closing.set(null);
    }
  }

  protected async reopen(name: string): Promise<void> {
    if (this.closing()) return;
    this.rowError.set(null);
    this.closing.set(name);
    try {
      await this.periods.reopen(name);
    } catch (err) {
      this.rowError.set({ name, message: errorMessage(err, 'Could not reopen the period.') });
    } finally {
      this.closing.set(null);
    }
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const name = this.name().trim();
    const from = this.from().trim();
    const to = this.to().trim();
    if (!name) {
      this.error.set('Enter a name.');
      return;
    }
    if (!from || !to) {
      this.error.set('Enter a from-date and a to-date.');
      return;
    }
    if (from > to) {
      this.error.set('The from-date must be on or before the to-date.');
      return;
    }
    this.busy.set(true);
    try {
      await this.periods.add(name, from, to);
      this.name.set('');
      this.from.set('');
      this.to.set('');
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not add the period.'));
    } finally {
      this.busy.set(false);
    }
  }
}
