import { Component, inject, input, output, signal } from '@angular/core';
import { Session, errorText } from '../../core/session';
import { validFrom } from '../rates/rates-api';
import { Period, PeriodsApi } from './periods-api';

/** A period with the due-total of the counted claims dated in it, already formatted. */
export interface PeriodTotal {
  period: Period;
  dueTotal: string;
}

// The sheet's periods (by from-date), each with its due-total, and one form to add a period.
@Component({
  selector: 'app-periods',
  template: `
    <section aria-labelledby="periods-heading">
      <h2 id="periods-heading">Periods</h2>
      <form data-testid="period-form" (submit)="submit($event)">
        <label for="period-form-name">Name</label>
        <input
          id="period-form-name"
          data-testid="period-form-name"
          [value]="name()"
          (input)="name.set(asValue($event)); error.set(null)"
        />
        <label for="period-form-from">From (yyyy-mm-dd)</label>
        <input
          id="period-form-from"
          data-testid="period-form-from"
          placeholder="yyyy-mm-dd"
          [value]="from()"
          (input)="from.set(asValue($event)); error.set(null)"
        />
        <label for="period-form-to">To (yyyy-mm-dd)</label>
        <input
          id="period-form-to"
          data-testid="period-form-to"
          placeholder="yyyy-mm-dd"
          [value]="to()"
          (input)="to.set(asValue($event)); error.set(null)"
        />
        <button type="submit" data-testid="period-form-submit">Add period</button>
        @if (error(); as err) {
          <p role="alert" data-testid="period-form-error">{{ err }}</p>
        }
      </form>
      <table data-testid="period-list">
        <thead>
          <tr><th scope="col">Period</th><th scope="col">From</th><th scope="col">To</th><th scope="col">Due total</th><th scope="col">Closed</th><th scope="col"><span class="visually-hidden">Actions</span></th></tr>
        </thead>
        <tbody>
          @for (t of totals(); track t.period.name) {
            <tr [attr.data-testid]="'period-row-' + t.period.name">
              <th scope="row" data-testid="period-name">{{ t.period.name }}</th>
              <td data-testid="period-from">{{ t.period.from }}</td>
              <td data-testid="period-to">{{ t.period.to }}</td>
              <td data-testid="period-due-total">{{ t.dueTotal }}</td>
              <td data-testid="period-closed">{{ t.period.closed ? 'yes' : 'no' }}</td>
              <td>
                @if (!t.period.closed) {
                  <button type="button" data-testid="period-close" (click)="close(t.period)">
                    Close<span class="visually-hidden"> period {{ t.period.name }}</span>
                  </button>
                }
                <button type="button" data-testid="period-reopen" (click)="reopen(t.period)">
                  Reopen<span class="visually-hidden"> period {{ t.period.name }}</span>
                </button>
                @if (rowError()?.name === t.period.name) {
                  <p role="alert" data-testid="period-error">{{ rowError()?.text }}</p>
                }
              </td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
})
export class Periods {
  private readonly session = inject(Session);
  private readonly api = inject(PeriodsApi);

  /** The sheet's periods with their due-totals, by from-date. */
  readonly totals = input.required<readonly PeriodTotal[]>();
  /** A period the form added. */
  readonly added = output<Period>();
  /** A period that was closed. */
  readonly closed = output<Period>();
  /** A period that was reopened. */
  readonly reopened = output<Period>();
  /** The refusal of the last action taken on a period's row, shown on that row. */
  protected readonly rowError = signal<{ name: string; text: string } | null>(null);
  /** Periods whose close or reopen is waiting for its answer: a second press is ignored until it comes. */
  private readonly closing = new Set<string>();

  protected readonly name = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal<string | null>(null);
  /** A submit is waiting for its answer: a second submit is ignored until it comes. */
  private busy = false;

  protected close(period: Period): void {
    this.act(period, 'close');
  }

  protected reopen(period: Period): void {
    this.act(period, 'reopen');
  }

  private act(period: Period, action: 'close' | 'reopen'): void {
    this.rowError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.rowError.set({ name: period.name, text: 'Load a sheet first.' });
      return;
    }
    if (this.closing.has(period.name)) return;
    this.closing.add(period.name);
    const call = action === 'close' ? this.api.close(sheet, period.name) : this.api.reopen(sheet, period.name);
    call.subscribe({
      next: (changed) => {
        this.closing.delete(period.name);
        if (this.session.sheetId() !== sheet) return;
        (action === 'close' ? this.closed : this.reopened).emit(changed);
      },
      error: (e: unknown) => {
        this.closing.delete(period.name);
        if (this.session.sheetId() !== sheet) return;
        this.rowError.set({ name: period.name, text: errorText(e) });
      },
    });
  }

  protected asValue(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected submit(event: Event): void {
    event.preventDefault();
    if (this.busy) return;
    this.error.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.error.set('Load a sheet first.');
      return;
    }
    const today = this.session.today() ?? '';
    const input: Period = {
      name: this.name().trim(),
      from: this.from().trim() || today,
      to: this.to().trim(),
    };
    if (!input.name) {
      this.error.set('Enter a period name.');
      return;
    }
    if (!input.from || !validFrom(input.from)) {
      this.error.set('Enter a from-date as yyyy-mm-dd.');
      return;
    }
    if (!input.to || !validFrom(input.to)) {
      this.error.set('Enter a to-date as yyyy-mm-dd.');
      return;
    }
    if (input.to < input.from) {
      this.error.set('The to-date must be on or after the from-date.');
      return;
    }
    this.busy = true;
    this.api.add(sheet, input).subscribe({
      next: (period) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        this.added.emit(period);
        this.name.set('');
        this.from.set('');
        this.to.set('');
      },
      error: (e: unknown) => {
        this.busy = false;
        this.error.set(errorText(e));
      },
    });
  }
}
