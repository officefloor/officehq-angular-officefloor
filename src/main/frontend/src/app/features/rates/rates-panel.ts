import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { Grade } from '../../core/people';
import { Grades } from '../../core/grades';
import { money } from '../../core/claims';
import { Figures } from '../../core/figures';
import { FROM_PATTERN, PCT_PATTERN, Rates, basisPoints } from '../../core/rates';
import { Session } from '../../core/session';
import { ImportRatesBox } from '../import-rates/import-rates-box';

// The sheet's rates: per grade the one in force on the sheet's today, a form that sets a rate
// (optionally from a date and through a date), and every rate with its from- and to-date and version count.
@Component({
  selector: 'app-rates-panel',
  imports: [ImportRatesBox],
  template: `
    <section aria-labelledby="rates-heading">
      <h2 id="rates-heading">Rates</h2>
      <ul data-testid="rate-current-list">
        @for (g of grades(); track g) {
          <li>
            Grade {{ g }}:
            <span [attr.data-testid]="'rate-current-' + g">{{ current(g) }}</span>
          </li>
        }
      </ul>
      <table data-testid="rate-calendar">
        <caption>Rate calendar {{ year() }} (rate in force on the first of each month)</caption>
        <thead>
          <tr>
            <th scope="col">Grade</th>
            @for (m of months(); track m) {
              <th scope="col">{{ m }}</th>
            }
          </tr>
        </thead>
        <tbody>
          @for (g of grades(); track g) {
            <tr>
              <th scope="row">{{ g }}</th>
              @for (m of months(); track m) {
                <td [attr.data-testid]="'rate-month-' + g + '-' + m">{{ rateOn(g, m + '-01') }}</td>
              }
            </tr>
          }
        </tbody>
      </table>
      <form (submit)="submit($event)">
        <label for="rate-grade">Grade</label>
        <select
          id="rate-grade"
          data-testid="rate-form-grade"
          [value]="grade()"
          (change)="grade.set(gradeOf($event)); error.set('')"
        >
          @for (g of grades(); track g) {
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
        <label for="rate-from">From (blank: from the start)</label>
        <input
          id="rate-from"
          type="date"
          data-testid="rate-form-from"
          [value]="from()"
          (input)="from.set(value($event)); error.set('')"
        />
        <label for="rate-to">To (blank: no end)</label>
        <input
          id="rate-to"
          type="date"
          data-testid="rate-form-to"
          [value]="to()"
          (input)="to.set(value($event)); error.set('')"
        />
        <button type="submit" data-testid="rate-form-submit">Set rate</button>
      </form>
      @if (error()) {
        <p role="alert" data-testid="rate-form-error">{{ error() }}</p>
      }
      <app-import-rates-box />
      <form (submit)="preview($event)">
        <label for="rate-preview-grade">Preview grade</label>
        <select
          id="rate-preview-grade"
          data-testid="rate-preview-grade"
          (change)="previewGrade.set(gradeOf($event)); clearPreview()"
        >
          @for (g of grades(); track g) {
            <option [value]="g" [selected]="g === previewGrade()">{{ g }}</option>
          }
        </select>
        <label for="rate-preview-pct">Candidate rate (%)</label>
        <input
          id="rate-preview-pct"
          inputmode="decimal"
          data-testid="rate-preview-pct"
          [value]="previewPct()"
          (input)="previewPct.set(value($event)); clearPreview()"
        />
        <button type="submit" data-testid="rate-preview">Preview</button>
      </form>
      @if (previewError()) {
        <p role="alert" data-testid="rate-preview-error">{{ previewError() }}</p>
      }
      @if (previewResult(); as r) {
        <p aria-live="polite">
          <span data-testid="rate-preview-count">{{ r.count }}</span> claims would change, by
          <span data-testid="rate-preview-diff">{{ r.diff }}</span>
        </p>
      }
      <ul data-testid="rate-list">
        @for (r of rates.sorted(); track r.grade + '-' + r.from) {
          <li [attr.data-testid]="'rate-row-' + r.grade + '-' + (r.from || 'start')">
            Grade <span data-testid="rate-grade">{{ r.grade }}</span>:
            <span data-testid="rate-pct">{{ r.pct }}</span>% from
            <span data-testid="rate-from">{{ r.from || 'the start' }}</span>
            @if (r.to) {
              through <span data-testid="rate-to">{{ r.to }}</span>
            }
            (version <span data-testid="rate-version">{{ r.version }}</span>)
            <button
              type="button"
              data-testid="rate-withdraw"
              [attr.aria-label]="'Withdraw rate for grade ' + r.grade + ' from ' + (r.from || 'the start')"
              (click)="withdraw(r.grade, r.from)"
            >
              Withdraw
            </button>
          </li>
        }
      </ul>
    </section>
  `,
})
export class RatesPanel {
  protected readonly rates = inject(Rates);
  private readonly session = inject(Session);
  protected readonly grades = inject(Grades).codes;
  protected readonly grade = signal<Grade>('A');
  protected readonly pct = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal('');
  private readonly figures = inject(Figures);
  protected readonly previewGrade = signal<Grade>('A');
  protected readonly previewPct = signal('');
  protected readonly previewError = signal('');
  protected readonly previewResult = signal<{ count: number; diff: string } | null>(null);
  /** A submit is waiting for its answer; another submit meanwhile is ignored. */
  protected readonly busy = signal(false);

  protected current(g: Grade): string {
    return this.rateOn(g, this.session.sheet()?.today ?? '');
  }

  /** The calendar year of the sheet's today. */
  protected readonly year = computed(() => (this.session.sheet()?.today ?? '').slice(0, 4));

  /** Each month (yyyy-mm) of the sheet's today's calendar year. */
  protected readonly months = computed(() => {
    const y = this.year();
    return y ? Array.from({ length: 12 }, (_, i) => `${y}-${String(i + 1).padStart(2, '0')}`) : [];
  });

  /** The rate of a grade in force on a date, or n/a when none. */
  protected rateOn(g: Grade, date: string): string {
    return this.rates.inForce(g, date)?.pct ?? 'n/a';
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected gradeOf(e: Event): Grade {
    return (e.target as HTMLSelectElement).value as Grade;
  }

  protected clearPreview(): void {
    this.previewError.set('');
    this.previewResult.set(null);
  }

  /** Shows what the candidate rate would change; saves nothing. */
  protected preview(e: Event): void {
    e.preventDefault();
    this.clearPreview();
    const pct = this.previewPct().trim();
    if (!PCT_PATTERN.test(pct)) {
      this.previewError.set('The rate must be a percent of 0.00 or more, with up to two decimals.');
      return;
    }
    const r = this.figures.previewRate(this.previewGrade(), basisPoints(pct));
    // Shown on the next tick so a repeated press with the same result is told apart.
    setTimeout(() => this.previewResult.set({ count: r.count, diff: money(r.diff) }));
  }

  /** Withdraws the newest version of a rate (steward only); a refusal shows the rate form's error. */
  protected async withdraw(grade: Grade, from: string): Promise<void> {
    if (this.busy()) return;
    this.error.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    this.busy.set(true);
    try {
      await this.rates.withdraw(sheet.id, this.session.user() ?? '', grade, from);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.error.set(reason || 'The rate could not be withdrawn.');
    } finally {
      this.busy.set(false);
    }
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const pct = this.pct().trim();
    if (!PCT_PATTERN.test(pct)) {
      this.error.set('The rate must be a percent of 0.00 or more, with up to two decimals.');
      return;
    }
    const from = this.from().trim();
    if (!FROM_PATTERN.test(from)) {
      this.error.set('The from-date must be a date (yyyy-mm-dd), or blank.');
      return;
    }
    const to = this.to().trim();
    if (!FROM_PATTERN.test(to)) {
      this.error.set('The to-date must be a date (yyyy-mm-dd), or blank.');
      return;
    }
    if (to && from && to < from) {
      this.error.set('The to-date must not be before the from-date.');
      return;
    }
    this.busy.set(true);
    try {
      await this.rates.set(sheet.id, this.session.user() ?? '', this.grade(), pct, from, to);
      this.pct.set('');
      this.from.set('');
      this.to.set('');
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.error.set(reason || 'The rate could not be set.');
    } finally {
      this.busy.set(false);
    }
  }
}
