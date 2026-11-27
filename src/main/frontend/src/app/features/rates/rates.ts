import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { Rate, Session } from '../../core/session';

// The rate in force for each grade on the sheet's today, every rate with its from- and to-date, and the form that sets one.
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
        <label for="rate-form-from">From (yyyy-mm-dd, blank = always)</label>
        <input
          id="rate-form-from"
          data-testid="rate-form-from"
          placeholder="yyyy-mm-dd"
          [value]="from()"
          (input)="from.set(value($event)); error.set(null)"
        />
        <label for="rate-form-to">To (yyyy-mm-dd, blank = no end)</label>
        <input
          id="rate-form-to"
          data-testid="rate-form-to"
          placeholder="yyyy-mm-dd"
          [value]="to()"
          (input)="to.set(value($event)); error.set(null)"
        />
        <button type="submit" data-testid="rate-form-submit" [disabled]="saving()">Set rate</button>
        @if (error(); as err) {
          <p role="alert" data-testid="rate-form-error">{{ err }}</p>
        }
      </form>

      <table>
        <caption>In force on {{ today() }}</caption>
        <thead>
          <tr>
            <th scope="col">Grade</th>
            <th scope="col">Rate (%)</th>
          </tr>
        </thead>
        <tbody>
          @for (r of rows(); track r.grade) {
            <tr>
              <th scope="row">{{ r.grade }}</th>
              <td [attr.data-testid]="'rate-current-' + r.grade">{{ r.rate ?? 'n/a' }}</td>
            </tr>
          }
        </tbody>
      </table>

      <table>
        <caption>All rates</caption>
        <thead>
          <tr>
            <th scope="col">Grade</th>
            <th scope="col">From</th>
            <th scope="col">To</th>
            <th scope="col">Rate (%)</th>
          </tr>
        </thead>
        <tbody>
          @for (r of rateList(); track r.grade + '-' + (r.from ?? 'start')) {
            <tr [attr.data-testid]="'rate-row-' + r.grade + '-' + (r.from ?? 'start')">
              <th scope="row">{{ r.grade }}</th>
              <td data-testid="rate-from">{{ r.from ?? 'start' }}</td>
              <td data-testid="rate-to">{{ r.to ?? '' }}</td>
              <td><span data-testid="rate-pct">{{ r.rate }}</span></td>
            </tr>
          } @empty {
            <tr><td colspan="4">No rates set.</td></tr>
          }
        </tbody>
      </table>
    </section>
  `,
})
export class Rates {
  private readonly session = inject(Session);
  readonly sheetId = input.required<string>();
  /** Each grade's rate in force on the sheet's today. */
  readonly rates = input.required<Rate[]>();
  /** Every rate set, with its from-date. */
  readonly rateList = input.required<Rate[]>();
  readonly today = input.required<string>();

  protected readonly grades = ['A', 'B', 'C'] as const;
  protected readonly rows = computed(() =>
    this.grades.map((g) => ({ grade: g, rate: this.rates().find((r) => r.grade === g)?.rate ?? null })),
  );
  protected readonly grade = signal<string>('A');
  protected readonly pct = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly saving = signal(false);

  constructor() {
    // a different sheet clears the form
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.grade.set('A');
        this.pct.set('');
        this.from.set('');
        this.to.set('');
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
      const err = await this.session.setRate(this.grade(), this.pct(), this.from(), this.to());
      if (err) this.error.set(err);
      else {
        this.pct.set('');
        this.from.set('');
        this.to.set('');
      }
    } finally {
      this.saving.set(false);
    }
  }
}
