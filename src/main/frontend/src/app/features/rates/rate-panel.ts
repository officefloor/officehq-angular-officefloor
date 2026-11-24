import { Component, computed, inject, signal } from '@angular/core';
import { errorMessage } from '../../core/session';
import { GRADES } from '../people/people';
import { Rates } from './rates';

const RATE = /^\d+(\.\d{1,2})?$/;

/** The sheet's rate for each grade, and the form that sets one. */
@Component({
  selector: 'app-rate-panel',
  template: `
    <section aria-labelledby="rates-heading">
      <h2 id="rates-heading">Rates</h2>
      <form (submit)="submit($event)" aria-label="Set rate">
        <label for="rate-form-grade">Grade</label>
        <select id="rate-form-grade" data-testid="rate-form-grade" (change)="onGrade($event)">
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
          (input)="onPct($event)"
        />
        <button type="submit" data-testid="rate-form-submit" [disabled]="busy()">Set rate</button>
        @if (error()) {
          <p role="alert" data-testid="rate-form-error">{{ error() }}</p>
        }
      </form>
      <table data-testid="rate-list">
        <thead>
          <tr>
            <th scope="col">Grade</th>
            <th scope="col">Rate (%)</th>
          </tr>
        </thead>
        <tbody>
          @for (g of grades; track g) {
            <tr [attr.data-testid]="current().has(g) ? 'rate-row-' + g + '-start' : null">
              <th scope="row">{{ g }}</th>
              <td [attr.data-testid]="'rate-current-' + g">
                @if (current().get(g); as r) {
                  <span data-testid="rate-pct">{{ r }}</span>
                } @else {
                  n/a
                }
              </td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
})
export class RatePanel {
  private readonly rates = inject(Rates);
  protected readonly grades = GRADES;
  protected readonly grade = signal<string>('A');
  protected readonly pct = signal('');
  protected readonly error = signal('');
  protected readonly busy = signal(false);
  protected readonly current = computed(() => new Map(this.rates.list().map((r) => [r.grade, r.rate])));

  protected onGrade(e: Event): void {
    this.grade.set((e.target as HTMLSelectElement).value);
    this.error.set('');
  }

  protected onPct(e: Event): void {
    this.pct.set((e.target as HTMLInputElement).value);
    this.error.set('');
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
    this.busy.set(true);
    try {
      await this.rates.set(this.grade(), pct);
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not set the rate.'));
    } finally {
      this.busy.set(false);
    }
  }
}
