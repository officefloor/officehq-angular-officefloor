import { FigurePipe } from '../../shared/figure.pipe';
import { Component, computed, inject, signal } from '@angular/core';
import { Session } from '../../core/session';

// The sheet's rates: each grade's rate in force on the sheet's today, every rate set (by grade and from-date, with its to-date),
// and the form that sets one.
@Component({
  selector: 'app-rates',
  imports: [FigurePipe],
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
          @for (g of grades(); track g) {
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
        <label for="rate-form-from">From (blank: always)</label>
        <input
          id="rate-form-from"
          type="date"
          data-testid="rate-form-from"
          [value]="from()"
          (input)="from.set($any($event.target).value); error.set(null)"
        />
        <label for="rate-form-to">To (blank: no end)</label>
        <input
          id="rate-form-to"
          type="date"
          data-testid="rate-form-to"
          [value]="to()"
          (input)="to.set($any($event.target).value); error.set(null)"
        />
        <button type="submit" data-testid="rate-form-submit">Set rate</button>
        @if (error(); as err) {
          <p role="alert" data-testid="rate-form-error">{{ err }}</p>
        }
      </form>
      <form (submit)="preview($event)" aria-label="Preview rate">
        <label for="rate-preview-grade">Preview grade</label>
        <select
          id="rate-preview-grade"
          data-testid="rate-preview-grade"
          [value]="previewGrade()"
          (change)="previewGrade.set($any($event.target).value); clearPreview()"
        >
          @for (g of grades(); track g) {
            <option [value]="g" [selected]="g === previewGrade()">{{ g }}</option>
          }
        </select>
        <label for="rate-preview-pct">Candidate rate (%)</label>
        <input
          id="rate-preview-pct"
          data-testid="rate-preview-pct"
          inputmode="decimal"
          [value]="previewPct()"
          (input)="previewPct.set($any($event.target).value); clearPreview()"
        />
        <button type="submit" data-testid="rate-preview">Preview</button>
        @if (previewError(); as err) {
          <p role="alert" data-testid="rate-preview-error">{{ err }}</p>
        }
        @if (previewResult(); as r) {
          <p aria-live="polite">
            Claims changing: <span data-testid="rate-preview-count">{{ r.count }}</span>;
            difference: <span data-testid="rate-preview-diff">{{ r.diff | figure }}</span>
          </p>
        }
      </form>
      <form (submit)="importRates($event)" aria-label="Import rates">
        <label for="import-rates">Import rates (one per line: grade,rate,from,to — from and to optional)</label>
        <textarea
          id="import-rates"
          data-testid="import-rates"
          rows="4"
          [value]="importText()"
          (input)="importText.set($any($event.target).value); importError.set(null)"
        ></textarea>
        <button type="submit" data-testid="import-rates-submit">Import rates</button>
        @if (importSet() !== null) {
          <span role="status">Set <span data-testid="import-rates-set">{{ importSet() }}</span></span>
        }
        @if (importError(); as err) {
          <p role="alert" data-testid="import-rates-error">{{ err }}</p>
        }
      </form>
      <table>
        <caption>In force today</caption>
        <thead>
          <tr><th scope="col">Grade</th><th scope="col">Rate (%)</th></tr>
        </thead>
        <tbody>
          @for (r of current(); track r.grade) {
            <tr>
              <th scope="row">{{ r.grade }}</th>
              <td [attr.data-testid]="'rate-current-' + r.grade">{{ r.rate ?? 'n/a' | figure }}</td>
            </tr>
          }
        </tbody>
      </table>
      <table>
        <caption>Rate calendar (rate in force on the first of each month)</caption>
        <thead>
          <tr>
            <th scope="col">Grade</th>
            @for (m of calendarMonths(); track m) {
              <th scope="col">{{ m }}</th>
            }
          </tr>
        </thead>
        <tbody>
          @for (row of calendar(); track row.grade) {
            <tr>
              <th scope="row">{{ row.grade }}</th>
              @for (c of row.months; track c.month) {
                <td [attr.data-testid]="'rate-month-' + row.grade + '-' + c.month">{{ c.rate ?? 'n/a' | figure }}</td>
              }
            </tr>
          }
        </tbody>
      </table>
      <table>
        <caption>All rates</caption>
        <thead>
          <tr><th scope="col">Grade</th><th scope="col">From</th><th scope="col">To</th><th scope="col">Rate (%)</th><th scope="col">Versions</th><th scope="col"><span class="visually-hidden">Actions</span></th></tr>
        </thead>
        <tbody>
          @for (r of history(); track r.grade + '-' + (r.from ?? 'start')) {
            <tr [attr.data-testid]="'rate-row-' + r.grade + '-' + (r.from ?? 'start')">
              <th scope="row">{{ r.grade }}</th>
              <td data-testid="rate-from">{{ r.from ?? 'always' }}</td>
              <td data-testid="rate-to">{{ r.to ?? '' }}</td>
              <td data-testid="rate-pct">{{ r.rate | figure }}</td>
              <td data-testid="rate-version">{{ r.version }}</td>
              <td>
                <button
                  type="button"
                  data-testid="rate-withdraw"
                  [attr.aria-label]="'Withdraw newest version of grade ' + r.grade + ' rate from ' + (r.from ?? 'always')"
                  (click)="withdraw(r.grade, r.from ?? null)"
                >
                  Withdraw
                </button>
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
  protected readonly grades = this.session.grades;
  /** Each grade with its rate in force on the sheet's today, or null when none is. */
  protected readonly current = computed(() => {
    const rates = this.session.sheet()?.rates ?? [];
    return this.grades().map((grade) => ({ grade, rate: rates.find((r) => r.grade === grade)?.rate ?? null }));
  });
  /** The months (yyyy-mm) of the sheet's today's calendar year, in order. */
  protected readonly calendarMonths = computed(() => Object.keys(this.session.sheet()?.rateCalendar ?? {}).sort());
  /** Each grade with, for every month of the calendar, its rate in force on that month's first day (null: none). */
  protected readonly calendar = computed(() => {
    const cal = this.session.sheet()?.rateCalendar ?? {};
    return this.grades().map((grade) => ({
      grade,
      months: this.calendarMonths().map((month) => ({ month, rate: cal[month]?.[grade] ?? null })),
    }));
  });
  /** Every rate set on the sheet, by grade then from-date. */
  protected readonly history = computed(() => this.session.sheet()?.rateHistory ?? []);
  protected readonly grade = signal<string>('A');
  protected readonly pct = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly previewGrade = signal<string>('A');
  protected readonly previewPct = signal('');
  protected readonly previewResult = signal<{ count: number; diff: string } | null>(null);
  protected readonly previewError = signal<string | null>(null);
  private previewing = false;

  protected clearPreview(): void {
    this.previewResult.set(null);
    this.previewError.set(null);
  }

  /** Preview the candidate rate for the grade: nothing is saved. */
  protected async preview(event: Event): Promise<void> {
    event.preventDefault();
    if (this.previewing) return;
    this.previewing = true;
    this.clearPreview();
    try {
      this.previewResult.set(await this.session.previewRate(this.previewGrade(), this.previewPct()));
    } catch (e) {
      this.previewError.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.previewing = false;
    }
  }

  protected readonly importText = signal('');
  /** How many rates the last import set; cleared while the next one runs. */
  protected readonly importSet = signal<number | null>(null);
  protected readonly importError = signal<string | null>(null);
  private importBusy = false;

  protected async importRates(event: Event): Promise<void> {
    event.preventDefault();
    if (this.importBusy) return;
    this.importBusy = true;
    this.importSet.set(null);
    this.importError.set(null);
    try {
      this.importSet.set(await this.session.importRates(this.importText()));
      this.importText.set('');
    } catch (e) {
      this.importError.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.importBusy = false;
    }
  }

  /** Withdraw the newest version of a rate; a refusal shows on the rate form's error. */
  protected async withdraw(grade: string, from: string | null): Promise<void> {
    if (this.busy) return;
    this.busy = true;
    this.error.set(null);
    try {
      await this.session.withdrawRate(grade, from);
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.busy = false;
    }
  }

  /** A submit is waiting for its answer; a second submit meanwhile is ignored. */
  private busy = false;

  protected async save(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.busy = true;
    this.error.set(null);
    try {
      await this.session.setRate(this.grade(), this.pct(), this.from(), this.to());
      this.pct.set('');
      this.from.set('');
      this.to.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.busy = false;
    }
  }
}
