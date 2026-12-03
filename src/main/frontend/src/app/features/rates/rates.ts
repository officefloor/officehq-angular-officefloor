import { Component, computed, inject, input, output, signal } from '@angular/core';
import { Session, errorText } from '../../core/session';
import { GRADES } from '../people/people-api';
import { Rate, RatesApi, rateOn, validFrom, validRate } from './rates-api';

// The sheet's rates (per grade, each from a date or from the start, and
// optionally through a to-date), the rate in force on the
// sheet's today per grade, and one form to set a grade's rate.
@Component({
  selector: 'app-rates',
  template: `
    <section aria-labelledby="rates-heading">
      <h2 id="rates-heading">Rates</h2>
      <form data-testid="rate-form" (submit)="submit($event)">
        <label for="rate-form-grade">Grade</label>
        <select
          id="rate-form-grade"
          data-testid="rate-form-grade"
          [value]="grade()"
          (change)="grade.set(asValue($event)); error.set(null)"
        >
          @for (g of grades; track g) {
            <option [value]="g" [selected]="g === grade()">{{ g }}</option>
          }
        </select>
        <label for="rate-form-pct">Rate (%)</label>
        <input
          id="rate-form-pct"
          data-testid="rate-form-pct"
          inputmode="decimal"
          [value]="pct()"
          (input)="pct.set(asValue($event)); error.set(null)"
        />
        <label for="rate-form-from">From (yyyy-mm-dd, blank: from the start)</label>
        <input
          id="rate-form-from"
          data-testid="rate-form-from"
          placeholder="yyyy-mm-dd"
          [value]="from()"
          (input)="from.set(asValue($event)); error.set(null)"
        />
        <label for="rate-form-to">To (yyyy-mm-dd, blank: open-ended)</label>
        <input
          id="rate-form-to"
          data-testid="rate-form-to"
          placeholder="yyyy-mm-dd"
          [value]="to()"
          (input)="to.set(asValue($event)); error.set(null)"
        />
        <button type="submit" data-testid="rate-form-submit">Set rate</button>
        @if (error(); as err) {
          <p role="alert" data-testid="rate-form-error">{{ err }}</p>
        }
      </form>
      <table data-testid="rate-current-list">
        <caption>Rate in force today</caption>
        <thead>
          <tr><th scope="col">Grade</th><th scope="col">Rate (%)</th></tr>
        </thead>
        <tbody>
          @for (g of grades; track g) {
            <tr>
              <th scope="row">{{ g }}</th>
              <td [attr.data-testid]="'rate-current-' + g">{{ currentOf(g) ?? 'n/a' }}</td>
            </tr>
          }
        </tbody>
      </table>
      <table data-testid="rate-list">
        <caption>All rates</caption>
        <thead>
          <tr><th scope="col">Grade</th><th scope="col">From</th><th scope="col">To</th><th scope="col">Rate (%)</th></tr>
        </thead>
        <tbody>
          @for (r of rates(); track r.grade + '-' + (r.from ?? 'start')) {
            <tr [attr.data-testid]="'rate-row-' + r.grade + '-' + (r.from ?? 'start')">
              <th scope="row">{{ r.grade }}</th>
              <td data-testid="rate-from">{{ r.from ?? 'start' }}</td>
              <td data-testid="rate-to">{{ r.to ?? '' }}</td>
              <td data-testid="rate-pct">{{ r.rate }}</td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
})
export class Rates {
  private readonly session = inject(Session);
  private readonly api = inject(RatesApi);
  protected readonly grades = GRADES;

  /** The sheet's rates, by grade then from-date. */
  readonly rates = input.required<readonly Rate[]>();
  /** A rate the form set. */
  readonly saved = output<Rate>();

  protected readonly grade = signal<string>('A');
  protected readonly pct = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  /** The rate in force on the sheet's today, per grade (absent: none applies). */
  private readonly current = computed(() => {
    const today = this.session.today();
    const m = new Map<string, string>();
    for (const g of this.grades) {
      const r = rateOn(this.rates(), g, today);
      if (r !== null) m.set(g, r);
    }
    return m;
  });
  protected readonly error = signal<string | null>(null);
  /** A submit is waiting for its answer: a second submit is ignored until it comes. */
  private busy = false;

  protected asValue(event: Event): string {
    return (event.target as HTMLInputElement | HTMLSelectElement).value;
  }

  protected currentOf(grade: string): string | null {
    return this.current().get(grade) ?? null;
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
    const input = { grade: this.grade(), rate: this.pct().trim(), from: this.from().trim(), to: this.to().trim() };
    if (!input.rate) {
      this.error.set('Enter a rate.');
      return;
    }
    if (!validRate(input.rate)) {
      this.error.set('Enter a rate from 0.00 to 100.00 with up to two decimals.');
      return;
    }
    if (!validFrom(input.from)) {
      this.error.set('Enter a from-date as yyyy-mm-dd.');
      return;
    }
    if (!validFrom(input.to)) {
      this.error.set('Enter a to-date as yyyy-mm-dd.');
      return;
    }
    if (input.to && input.from && input.to < input.from) {
      this.error.set('The to-date cannot be before the from-date.');
      return;
    }
    this.busy = true;
    this.api.set(sheet, input).subscribe({
      next: (rate) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        this.saved.emit(rate);
        this.pct.set('');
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
