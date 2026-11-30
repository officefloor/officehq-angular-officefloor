import { HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject, signal, untracked } from '@angular/core';
import { Session } from '../../core/session';
import { RATE_PATTERN } from '../claims/money';
import { GRADES, Grade } from '../people/people.service';
import { Rates } from './rates.service';

// The sheet's rate for each grade: a form that sets one, and each grade's current rate.
@Component({
  selector: 'app-rates',
  template: `
    <section aria-labelledby="rates-heading">
      <h2 id="rates-heading">Rates</h2>
      <form (submit)="submit($event)" aria-label="Set a rate">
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
        @if (error(); as err) {
          <p role="alert" data-testid="rate-form-error">{{ err }}</p>
        }
      </form>
      <ul aria-label="Rate of each grade">
        @for (g of grades; track g) {
          <li>
            Grade {{ g }}: <span [attr.data-testid]="'rate-current-' + g">{{ rates.byGrade().get(g) ?? 'n/a' }}</span>
            @if (rates.byGrade().get(g); as r) {
              <span [attr.data-testid]="'rate-row-' + g + '-start'">
                (from the start: <span data-testid="rate-pct">{{ r }}</span>%)
              </span>
            }
          </li>
        }
      </ul>
    </section>
  `,
})
export class RatesSection {
  protected readonly rates = inject(Rates);
  private readonly session = inject(Session);
  protected readonly grades = GRADES;
  protected readonly grade = signal<Grade>('A');
  protected readonly pct = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  constructor() {
    // A newly loaded sheet starts with an empty form.
    effect(() => {
      this.session.loads();
      untracked(() => {
        this.pct.set('');
        this.error.set(null);
      });
    });
  }

  protected onGrade(e: Event): void {
    this.grade.set((e.target as HTMLSelectElement).value as Grade);
    this.error.set(null);
  }

  protected onPct(e: Event): void {
    this.pct.set((e.target as HTMLInputElement).value);
    this.error.set(null);
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    this.error.set(null);
    const grade = this.grade();
    const pct = this.pct().trim();
    if (!GRADES.includes(grade)) {
      this.error.set('Pick a grade: A, B or C.');
      return;
    }
    if (!pct) {
      this.error.set('Type a rate (a percent) for the grade.');
      return;
    }
    if (!RATE_PATTERN.test(pct) || Number(pct) > 100) {
      this.error.set('The rate must be a percent from 0.00 to 100.00 with up to two decimals.');
      return;
    }
    this.busy.set(true);
    try {
      await this.rates.save(grade, pct);
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.error.set(refusal ?? 'The rate could not be set.');
    } finally {
      this.busy.set(false);
    }
  }
}
