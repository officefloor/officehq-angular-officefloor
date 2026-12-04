import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { GRADES, Grade } from '../../core/people';
import { PCT_PATTERN, Rates } from '../../core/rates';
import { Session } from '../../core/session';

// The sheet's rate for each grade: the current rates, and a form that sets one.
@Component({
  selector: 'app-rates-panel',
  template: `
    <section aria-labelledby="rates-heading">
      <h2 id="rates-heading">Rates</h2>
      <ul data-testid="rate-current-list">
        @for (g of grades; track g) {
          <li>
            Grade {{ g }}:
            <span [attr.data-testid]="'rate-current-' + g">{{ current(g) }}</span>
          </li>
        }
      </ul>
      <form (submit)="submit($event)">
        <label for="rate-grade">Grade</label>
        <select
          id="rate-grade"
          data-testid="rate-form-grade"
          [value]="grade()"
          (change)="grade.set(gradeOf($event)); error.set('')"
        >
          @for (g of grades; track g) {
            <option [value]="g" [selected]="g === grade()">{{ g }}</option>
          }
        </select>
        <label for="rate-pct">Rate (%)</label>
        <input
          id="rate-pct"
          inputmode="decimal"
          data-testid="rate-form-pct"
          [value]="pct()"
          (input)="pct.set(value($event)); error.set('')"
        />
        <button type="submit" data-testid="rate-form-submit">Set rate</button>
      </form>
      @if (error()) {
        <p role="alert" data-testid="rate-form-error">{{ error() }}</p>
      }
      <ul data-testid="rate-list">
        @for (r of rates.list(); track r.grade) {
          <li [attr.data-testid]="'rate-row-' + r.grade + '-start'">
            Grade <span data-testid="rate-grade">{{ r.grade }}</span>:
            <span data-testid="rate-pct">{{ r.pct }}</span>%
          </li>
        }
      </ul>
    </section>
  `,
})
export class RatesPanel {
  protected readonly rates = inject(Rates);
  private readonly session = inject(Session);
  protected readonly grades = GRADES;
  protected readonly grade = signal<Grade>('A');
  protected readonly pct = signal('');
  protected readonly error = signal('');

  protected current(g: Grade): string {
    return this.rates.list().find((r) => r.grade === g)?.pct ?? 'n/a';
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected gradeOf(e: Event): Grade {
    return (e.target as HTMLSelectElement).value as Grade;
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    this.error.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const pct = this.pct().trim();
    if (!PCT_PATTERN.test(pct)) {
      this.error.set('The rate must be a percent of 0.00 or more, with up to two decimals.');
      return;
    }
    try {
      await this.rates.set(sheet.id, this.session.user() ?? '', this.grade(), pct);
      this.pct.set('');
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.error.set(reason || 'The rate could not be set.');
    }
  }
}
