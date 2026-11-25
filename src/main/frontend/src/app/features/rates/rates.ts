import { Component, computed, inject, signal } from '@angular/core';
import { GRADES, Session } from '../../core/session';

// The sheet's rate for each grade (a percent with two decimals) and the form that sets one.
@Component({
  selector: 'app-rates',
  template: `
    <section aria-labelledby="rates-heading">
      <h2 id="rates-heading">Rates</h2>
      <form (submit)="save($event)" aria-label="Set rate">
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
          [value]="pct()"
          (input)="pct.set($any($event.target).value); error.set(null)"
        />
        <button type="submit" data-testid="rate-form-submit">Set rate</button>
        @if (error(); as err) {
          <p role="alert" data-testid="rate-form-error">{{ err }}</p>
        }
      </form>
      <table>
        <thead>
          <tr><th scope="col">Grade</th><th scope="col">Rate (%)</th></tr>
        </thead>
        <tbody>
          @for (r of current(); track r.grade) {
            <tr [attr.data-testid]="r.rate === null ? null : 'rate-row-' + r.grade + '-start'">
              <th scope="row">{{ r.grade }}</th>
              <td [attr.data-testid]="'rate-current-' + r.grade">
                @if (r.rate === null) {n/a} @else {<span data-testid="rate-pct">{{ r.rate }}</span>}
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
  protected readonly grades = GRADES;
  /** Each grade with its rate, or null when the sheet has none for it. */
  protected readonly current = computed(() => {
    const rates = this.session.sheet()?.rates ?? [];
    return GRADES.map((grade) => ({ grade, rate: rates.find((r) => r.grade === grade)?.rate ?? null }));
  });
  protected readonly grade = signal<string>('A');
  protected readonly pct = signal('');
  protected readonly error = signal<string | null>(null);

  protected async save(event: Event): Promise<void> {
    event.preventDefault();
    this.error.set(null);
    try {
      await this.session.setRate(this.grade(), this.pct());
      this.pct.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : String(e));
    }
  }
}
