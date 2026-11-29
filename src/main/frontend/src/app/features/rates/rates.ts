import { Component, inject, signal } from '@angular/core';
import { GRADES } from '../people/people-store';
import { PCT, RatesStore } from './rates-store';

// The rate for each grade: a form that sets one, and each grade's current rate.
@Component({
  selector: 'app-rates',
  template: `
    <section aria-labelledby="rates-heading">
      <h2 id="rates-heading">Rates</h2>
      <form (submit)="submit($event)" class="inline" aria-label="Set rate">
        <label for="rate-form-grade">Grade</label>
        <select
          id="rate-form-grade"
          data-testid="rate-form-grade"
          [value]="grade()"
          (change)="grade.set($any($event.target).value); error.set(null)"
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
          size="8"
          [value]="pct()"
          (input)="pct.set($any($event.target).value); error.set(null)"
        />
        <button type="submit" data-testid="rate-form-submit" [disabled]="busy()">Set rate</button>
      </form>
      @if (error(); as err) {
        <p role="alert" class="error" data-testid="rate-form-error">{{ err }}</p>
      }
      <table aria-label="Rates by grade">
        <thead>
          <tr><th scope="col">Grade</th><th scope="col">Rate (%)</th></tr>
        </thead>
        <tbody>
          @for (g of grades; track g) {
            <tr [attr.data-testid]="store.current(g) === 'n/a' ? null : 'rate-row-' + g + '-start'">
              <th scope="row">{{ g }}</th>
              <td class="num" [attr.data-testid]="'rate-current-' + g">
                <span [attr.data-testid]="store.current(g) === 'n/a' ? null : 'rate-pct'">{{ store.current(g) }}</span>
              </td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
  styles: `
    .inline { display: flex; gap: 0.5rem; align-items: center; flex-wrap: wrap; }
    .error { color: #b00020; }
    table { border-collapse: collapse; margin-top: 0.5rem; }
    th, td { text-align: left; padding: 0.15rem 0.75rem; border-bottom: 1px solid #ccc; }
    td.num { text-align: right; }
  `,
})
export class Rates {
  protected readonly store = inject(RatesStore);
  protected readonly grades = GRADES;
  protected readonly grade = signal<string>('A');
  protected readonly pct = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    this.error.set(null);
    const pct = this.pct().trim();
    if (!pct) {
      this.error.set('Enter a rate.');
      return;
    }
    if (!PCT.test(pct)) {
      this.error.set('Enter a rate of 0.00 or more, with at most two decimals.');
      return;
    }
    this.busy.set(true);
    try {
      await this.store.set(this.grade(), pct);
      this.pct.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.busy.set(false);
    }
  }
}
