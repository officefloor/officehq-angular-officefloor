import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { Grade, SheetStore } from '../../core/sheet-store';

const PCT = /^\d{1,5}(\.\d{1,2})?$/;

// The sheet's rates: a percent for each grade, and a form that sets one.
@Component({
  selector: 'app-rates',
  template: `
    <section aria-label="Rates">
      <h2>Rates</h2>
      <table>
        <thead>
          <tr><th scope="col">Grade</th><th scope="col">Rate (%)</th></tr>
        </thead>
        <tbody>
          @for (g of grades; track g) {
            <tr [attr.data-testid]="rates()[g] === undefined ? null : 'rate-row-' + g + '-start'">
              <th scope="row">{{ g }}</th>
              <td [attr.data-testid]="'rate-current-' + g">
                <span [attr.data-testid]="rates()[g] === undefined ? null : 'rate-pct'">{{ rates()[g] ?? 'n/a' }}</span>
              </td>
            </tr>
          }
        </tbody>
      </table>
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
        <button type="submit" data-testid="rate-form-submit">Set rate</button>
        @if (error()) {
          <p role="alert" data-testid="rate-form-error">{{ error() }}</p>
        }
      </form>
    </section>
  `,
})
export class Rates {
  private readonly sheets = inject(SheetStore);
  protected readonly grades: Grade[] = ['A', 'B', 'C'];
  protected readonly rates = computed(() => this.sheets.current()?.rates ?? {});
  protected readonly grade = signal<Grade>('A');
  protected readonly pct = signal('');
  protected readonly error = signal('');
  private readonly sheetId = computed(() => this.sheets.current()?.id ?? '');

  constructor() {
    // A different sheet empties the form.
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.grade.set('A');
        this.pct.set('');
        this.error.set('');
      });
    });
  }

  protected onGrade(e: Event): void {
    this.grade.set((e.target as HTMLSelectElement).value as Grade);
    this.error.set('');
  }

  protected onPct(e: Event): void {
    this.pct.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    this.error.set('');
    const pct = this.pct().trim();
    if (!PCT.test(pct)) {
      this.error.set('The rate must be a percent of 0.00 or more, with up to two decimals.');
      return;
    }
    try {
      await this.sheets.setRate(this.grade(), pct);
      this.pct.set('');
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.error.set(reason || 'The rate could not be set.');
    }
  }
}
