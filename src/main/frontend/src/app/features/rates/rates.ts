import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { Rate, Session } from '../../core/session';

// The sheet's rate for each grade, and the form that sets one.
@Component({
  selector: 'app-rates',
  template: `
    <section aria-labelledby="rates-heading">
      <h2 id="rates-heading">Rates</h2>

      <form aria-label="Set rate" (submit)="submit($event)">
        <label for="rate-form-grade">Grade</label>
        <select
          id="rate-form-grade"
          data-testid="rate-form-grade"
          [value]="grade()"
          (change)="grade.set(value($event)); error.set(null)"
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
          (input)="pct.set(value($event)); error.set(null)"
        />
        <button type="submit" data-testid="rate-form-submit" [disabled]="saving()">Set rate</button>
        @if (error(); as err) {
          <p role="alert" data-testid="rate-form-error">{{ err }}</p>
        }
      </form>

      <table>
        <thead>
          <tr>
            <th scope="col">Grade</th>
            <th scope="col">Rate (%)</th>
          </tr>
        </thead>
        <tbody>
          @for (r of rows(); track r.grade) {
            <tr [attr.data-testid]="r.rate === null ? null : 'rate-row-' + r.grade + '-start'">
              <th scope="row">{{ r.grade }}</th>
              <td [attr.data-testid]="'rate-current-' + r.grade">@if (r.rate !== null) {<span data-testid="rate-pct">{{ r.rate }}</span>} @else {n/a}</td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
})
export class Rates {
  private readonly session = inject(Session);
  readonly sheetId = input.required<string>();
  readonly rates = input.required<Rate[]>();

  protected readonly grades = ['A', 'B', 'C'] as const;
  protected readonly rows = computed(() =>
    this.grades.map((g) => ({ grade: g, rate: this.rates().find((r) => r.grade === g)?.rate ?? null })),
  );
  protected readonly grade = signal<string>('A');
  protected readonly pct = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly saving = signal(false);

  constructor() {
    // a different sheet clears the form
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.grade.set('A');
        this.pct.set('');
        this.error.set(null);
      });
    });
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement | HTMLSelectElement).value;
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.saving()) return;
    this.error.set(null);
    this.saving.set(true);
    try {
      const err = await this.session.setRate(this.grade(), this.pct());
      if (err) this.error.set(err);
      else this.pct.set('');
    } finally {
      this.saving.set(false);
    }
  }
}
