import { Grades } from '../grades/grades';
import { FigPipe } from '../../core/locale';
import { Component, computed, inject, signal } from '@angular/core';
import { Session, errorMessage } from '../../core/session';
import { money } from '../claims/claims';
import { Rates } from './rates';
import { RatePreview } from './rate-preview';
import { ImportRates } from './import-rates';

const RATE = /^\d+(\.\d{1,2})?$/;

/** Each grade's rate in force on the sheet's today, every rate with its from-date, to-date and version count, and the form
 *  that sets one. */
@Component({
  selector: 'app-rate-panel',
  imports: [FigPipe, RatePreview, ImportRates],
  template: `
    <section aria-labelledby="rates-heading">
      <h2 id="rates-heading">Rates</h2>
      <form (submit)="submit($event)" aria-label="Set rate">
        <label for="rate-form-grade">Grade</label>
        <select id="rate-form-grade" data-testid="rate-form-grade" (change)="onGrade($event)">
          @for (g of grades(); track g) {
            <option [value]="g" [selected]="g === grade()">{{ g }}</option>
          }
        </select>
        <label for="rate-form-pct">Rate (%)</label>
        <input
          id="rate-form-pct"
          data-testid="rate-form-pct"
          inputmode="decimal"
          [value]="pct()"
          (input)="onPct($event)"
        />
        <label for="rate-form-from">From (optional)</label>
        <input
          id="rate-form-from"
          data-testid="rate-form-from"
          type="date"
          [value]="from()"
          (input)="onFrom($event)"
        />
        <label for="rate-form-to">To (optional)</label>
        <input
          id="rate-form-to"
          data-testid="rate-form-to"
          type="date"
          [value]="to()"
          (input)="onTo($event)"
        />
        <button type="submit" data-testid="rate-form-submit" [disabled]="busy()">Set rate</button>
        @if (error()) {
          <p role="alert" data-testid="rate-form-error">{{ error() }}</p>
        }
      </form>
      <app-import-rates />
      <table data-testid="rate-current-list">
        <caption>In force on {{ today() ?? 'today' }}</caption>
        <thead>
          <tr>
            <th scope="col">Grade</th>
            <th scope="col">Rate (%)</th>
          </tr>
        </thead>
        <tbody>
          @for (g of grades(); track g) {
            <tr>
              <th scope="row">{{ g }}</th>
              <td [attr.data-testid]="'rate-current-' + g">{{ (current(g)) | fig }}</td>
            </tr>
          }
        </tbody>
      </table>
      @if (calendarYear(); as year) {
        <table data-testid="rate-calendar">
          <caption>Rate on the first of each month of {{ year }}</caption>
          <thead>
            <tr>
              <th scope="col">Grade</th>
              @for (m of months(); track m) {
                <th scope="col">{{ m.slice(5) }}</th>
              }
            </tr>
          </thead>
          <tbody>
            @for (g of grades(); track g) {
              <tr>
                <th scope="row">{{ g }}</th>
                @for (m of months(); track m) {
                  <td [attr.data-testid]="'rate-month-' + g + '-' + m">{{ (onFirst(g, m)) | fig }}</td>
                }
              </tr>
            }
          </tbody>
        </table>
      }
      <app-rate-preview />
      <table data-testid="rate-list">
        <caption>All rates</caption>
        <thead>
          <tr>
            <th scope="col">Grade</th>
            <th scope="col">From</th>
            <th scope="col">To</th>
            <th scope="col">Rate (%)</th>
            <th scope="col">Versions</th>
            <th scope="col"><span class="visually-hidden">Actions</span></th>
          </tr>
        </thead>
        <tbody>
          @for (r of rates.list(); track r.grade + '-' + (r.from ?? 'start')) {
            <tr [attr.data-testid]="'rate-row-' + r.grade + '-' + (r.from ?? 'start')">
              <th scope="row">{{ r.grade }}</th>
              <td data-testid="rate-from">{{ r.from ?? 'start' }}</td>
              <td data-testid="rate-to">{{ r.to ?? 'open' }}</td>
              <td data-testid="rate-pct">{{ (r.rate) | fig }}</td>
              <td data-testid="rate-version">{{ r.version ?? 1 }}</td>
              <td>
                <button
                  type="button"
                  data-testid="rate-withdraw"
                  [disabled]="busy()"
                  [attr.aria-label]="'Withdraw rate ' + r.grade + ' from ' + (r.from ?? 'start')"
                  (click)="withdraw(r.grade, r.from)"
                >
                  Withdraw
                </button>
              </td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
})
export class RatePanel {
  protected readonly rates = inject(Rates);
  protected readonly today = inject(Session).today;
  protected readonly grades = inject(Grades).codes;
  protected readonly grade = signal<string>('A');
  protected readonly pct = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  /** The calendar year of the sheet's today; null before it is known. */
  protected readonly calendarYear = computed(() => this.today()?.slice(0, 4) ?? null);
  /** The months (yyyy-mm) of that year. */
  protected readonly months = computed(() => {
    const y = this.calendarYear();
    return y ? Array.from({ length: 12 }, (_, i) => `${y}-${String(i + 1).padStart(2, '0')}`) : [];
  });

  /** The grade's rate in force on the first day of a month (yyyy-mm), as a percent; n/a when none is. */
  protected onFirst(grade: string, month: string): string {
    const bp = this.rates.on(grade, month + '-01');
    return bp === undefined ? 'n/a' : money(bp);
  }

  /** The grade's rate in force on the sheet's today, as a percent; n/a when none is. */
  protected current(grade: string): string {
    const bp = this.rates.current().get(grade);
    return bp === undefined ? 'n/a' : money(bp);
  }

  protected onGrade(e: Event): void {
    this.grade.set((e.target as HTMLSelectElement).value);
    this.error.set('');
  }

  protected onPct(e: Event): void {
    this.pct.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected onFrom(e: Event): void {
    this.from.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected onTo(e: Event): void {
    this.to.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async withdraw(grade: string, from: string | null): Promise<void> {
    if (this.busy()) return;
    this.error.set('');
    this.busy.set(true);
    try {
      await this.rates.withdraw(grade, from);
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not withdraw the rate.'));
    } finally {
      this.busy.set(false);
    }
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const pct = this.pct().trim();
    if (!pct) {
      this.error.set('Enter a rate.');
      return;
    }
    if (!RATE.test(pct)) {
      this.error.set('Enter a rate of 0.00 or more, with up to two decimals.');
      return;
    }
    const from = this.from().trim();
    const to = this.to().trim();
    if (from && to && to < from) {
      this.error.set('The to-date cannot be before the from-date.');
      return;
    }
    this.busy.set(true);
    try {
      await this.rates.set(this.grade(), pct, from, to);
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not set the rate.'));
    } finally {
      this.busy.set(false);
    }
  }
}
