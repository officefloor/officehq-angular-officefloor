import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, inject, input, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

export interface Period {
  /** Unique on the sheet. */
  name: string;
  /** yyyy-mm-dd, inclusive. */
  from: string;
  /** yyyy-mm-dd, inclusive. */
  to: string;
}

/** The period whose dates (inclusive) contain a date (yyyy-mm-dd), or null when none does. */
export function periodOf(periods: readonly Period[], date: string): Period | null {
  return periods.find((p) => p.from <= date && date <= p.to) ?? null;
}

// The sheet's periods: a form to add one, and each period with the due-total of its claims that count.
@Component({
  selector: 'app-periods',
  template: `
    <section aria-labelledby="periods-heading">
      <h2 id="periods-heading">Periods</h2>
      <form aria-label="Period" (submit)="submit($event)">
        <label for="period-form-name">Name</label>
        <input
          id="period-form-name"
          data-testid="period-form-name"
          [value]="name()"
          (input)="name.set(inputValue($event)); error.set(null)"
        />
        <label for="period-form-from">From</label>
        <input
          id="period-form-from"
          type="date"
          data-testid="period-form-from"
          [value]="from()"
          (input)="from.set(inputValue($event)); error.set(null)"
        />
        <label for="period-form-to">To</label>
        <input
          id="period-form-to"
          type="date"
          data-testid="period-form-to"
          [value]="to()"
          (input)="to.set(inputValue($event)); error.set(null)"
        />
        <button type="submit" data-testid="period-form-submit" [disabled]="busy()">Add period</button>
        @if (error(); as err) {
          <p role="alert" data-testid="period-form-error">{{ err }}</p>
        }
      </form>
      <ul data-testid="periods-list">
        @for (p of periods(); track p.name) {
          <li [attr.data-testid]="'period-row-' + p.name">
            <span data-testid="period-name">{{ p.name }}</span>:
            <span data-testid="period-from">{{ p.from }}</span> to
            <span data-testid="period-to">{{ p.to }}</span>
            — due <span data-testid="period-due-total">{{ dueTotals().get(p.name) ?? '0.00' }}</span>
          </li>
        }
      </ul>
    </section>
  `,
})
export class Periods {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  /** The sheet's periods, earliest first. */
  readonly periods = input.required<Period[]>();
  /** Each period's due-total (two decimals), by name. */
  readonly dueTotals = input.required<Map<string, string>>();
  /** A period was added. */
  readonly saved = output<Period>();

  protected readonly name = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected inputValue(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    // A second submit while the first is unanswered is dropped, so it never stores a second record.
    if (this.busy()) return;
    this.error.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.error.set('Load a sheet first.');
      return;
    }
    const name = this.name().trim();
    if (name === '') {
      this.error.set('Enter a period name.');
      return;
    }
    const today = this.session.today() ?? '';
    const from = this.from().trim() || today;
    const to = this.to().trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(from) || !/^\d{4}-\d{2}-\d{2}$/.test(to)) {
      this.error.set('Enter the from and to dates as yyyy-mm-dd.');
      return;
    }
    if (from > to) {
      this.error.set('The from-date must be on or before the to-date.');
      return;
    }
    this.busy.set(true);
    try {
      const p = await firstValueFrom(
        this.http.post<Period>(`/api/sheets/${encodeURIComponent(sheet)}/periods`, { by, name, from, to }),
      );
      this.name.set('');
      this.from.set('');
      this.to.set('');
      this.saved.emit(p);
    } catch (err) {
      this.error.set(
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
          ? err.error
          : 'The period could not be added.',
      );
    } finally {
      this.busy.set(false);
    }
  }
}
