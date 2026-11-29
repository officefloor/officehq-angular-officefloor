import { Component, inject, signal } from '@angular/core';
import { GRADES } from '../people/people-store';
import { FROM, PCT, RatesStore } from './rates-store';

// The rates for each grade: a form that sets one (optionally from a date), every rate set, and each
// grade's rate in force on the sheet's today. A rate may also carry a to-date it applies through.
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
        <label for="rate-form-from">From (yyyy-mm-dd, blank for always)</label>
        <input
          id="rate-form-from"
          data-testid="rate-form-from"
          size="10"
          placeholder="yyyy-mm-dd"
          [value]="from()"
          (input)="from.set($any($event.target).value); error.set(null)"
        />
        <label for="rate-form-to">To (yyyy-mm-dd, blank for no end)</label>
        <input
          id="rate-form-to"
          data-testid="rate-form-to"
          size="10"
          placeholder="yyyy-mm-dd"
          [value]="to()"
          (input)="to.set($any($event.target).value); error.set(null)"
        />
        <button type="submit" data-testid="rate-form-submit" [disabled]="busy()">Set rate</button>
      </form>
      @if (error(); as err) {
        <p role="alert" class="error" data-testid="rate-form-error">{{ err }}</p>
      }
      <table aria-label="Rate in force today by grade">
        <thead>
          <tr><th scope="col">Grade</th><th scope="col">Rate today (%)</th></tr>
        </thead>
        <tbody>
          @for (g of grades; track g) {
            <tr>
              <th scope="row">{{ g }}</th>
              <td class="num" [attr.data-testid]="'rate-current-' + g">{{ store.current(g) }}</td>
            </tr>
          }
        </tbody>
      </table>
      <table aria-label="All rates">
        <thead>
          <tr><th scope="col">Grade</th><th scope="col">From</th><th scope="col">To</th><th scope="col">Rate (%)</th></tr>
        </thead>
        <tbody>
          @for (r of store.rates(); track r.grade + '-' + (r.from ?? 'start')) {
            <tr [attr.data-testid]="'rate-row-' + r.grade + '-' + (r.from ?? 'start')">
              <th scope="row">{{ r.grade }}</th>
              <td data-testid="rate-from">{{ r.from ?? 'always' }}</td>
              <td data-testid="rate-to">{{ r.to ?? '' }}</td>
              <td class="num" data-testid="rate-pct">{{ r.pct }}</td>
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
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy()) return;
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
    const from = this.from().trim();
    if (from && !FROM.test(from)) {
      this.error.set('Enter a from-date as yyyy-mm-dd.');
      return;
    }
    const to = this.to().trim();
    if (to && !FROM.test(to)) {
      this.error.set('Enter a to-date as yyyy-mm-dd.');
      return;
    }
    if (to && from && to < from) {
      this.error.set('Enter a to-date on or after the from-date.');
      return;
    }
    this.busy.set(true);
    try {
      await this.store.set(this.grade(), pct, from || null, to || null);
      this.pct.set('');
      this.from.set('');
      this.to.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.busy.set(false);
    }
  }
}
