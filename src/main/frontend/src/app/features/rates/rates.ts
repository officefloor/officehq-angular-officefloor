import { Component, inject, input, output, signal } from '@angular/core';
import { Session, errorText } from '../../core/session';
import { GRADES } from '../people/people-api';
import { Rate, RatesApi, validRate } from './rates-api';

// The sheet's rate for each grade, with one form to set a grade's rate.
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
        <button type="submit" data-testid="rate-form-submit">Set rate</button>
        @if (error(); as err) {
          <p role="alert" data-testid="rate-form-error">{{ err }}</p>
        }
      </form>
      <table data-testid="rate-list">
        <thead>
          <tr><th scope="col">Grade</th><th scope="col">Rate (%)</th></tr>
        </thead>
        <tbody>
          @for (g of grades; track g) {
            <tr [attr.data-testid]="rateOf(g) === null ? null : 'rate-row-' + g + '-start'">
              <th scope="row">{{ g }}</th>
              <td [attr.data-testid]="'rate-current-' + g">
                @if (rateOf(g); as r) {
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
export class Rates {
  private readonly session = inject(Session);
  private readonly api = inject(RatesApi);
  protected readonly grades = GRADES;

  /** The sheet's rate per grade (a grade with no rate is absent). */
  readonly rates = input.required<ReadonlyMap<string, string>>();
  /** A rate the form set. */
  readonly saved = output<Rate>();

  protected readonly grade = signal<string>('A');
  protected readonly pct = signal('');
  protected readonly error = signal<string | null>(null);

  protected asValue(event: Event): string {
    return (event.target as HTMLInputElement | HTMLSelectElement).value;
  }

  protected rateOf(grade: string): string | null {
    return this.rates().get(grade) ?? null;
  }

  protected submit(event: Event): void {
    event.preventDefault();
    this.error.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.error.set('Load a sheet first.');
      return;
    }
    const input = { grade: this.grade(), rate: this.pct().trim() };
    if (!input.rate) {
      this.error.set('Enter a rate.');
      return;
    }
    if (!validRate(input.rate)) {
      this.error.set('Enter a rate from 0.00 to 100.00 with up to two decimals.');
      return;
    }
    this.api.set(sheet, input).subscribe({
      next: (rate) => {
        if (this.session.sheetId() !== sheet) return;
        this.saved.emit(rate);
        this.pct.set('');
      },
      error: (e: unknown) => this.error.set(errorText(e)),
    });
  }
}
