import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { BASE_GRADES, Grade, SheetStore } from '../../core/sheet-store';

const PCT = /^\d{1,5}(\.\d{1,2})?$/;
const DATE = /^\d{4}-\d{2}-\d{2}$/;
const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];

// The sheet's rates: the percent in force on the sheet's today for each grade, every rate set (each
// from its from-date through its to-date), and a form that sets one.
@Component({
  selector: 'app-rates',
  template: `
    <section aria-label="Rates">
      <h2>Rates</h2>
      <table>
        <caption>In force on {{ today() }}</caption>
        <thead>
          <tr><th scope="col">Grade</th><th scope="col">Rate (%)</th><th scope="col">Versions</th></tr>
        </thead>
        <tbody>
          @for (g of grades(); track g) {
            <tr>
              <th scope="row">{{ g }}</th>
              <td [attr.data-testid]="'rate-current-' + g">{{ rates()[g] ?? 'n/a' }}</td>
            </tr>
          }
        </tbody>
      </table>
      <table>
        <caption>Rate calendar for {{ year() }} (rate in force on the first of each month)</caption>
        <thead>
          <tr>
            <th scope="col">Grade</th>
            @for (m of months(); track m.key) {
              <th scope="col">{{ m.label }}</th>
            }
          </tr>
        </thead>
        <tbody>
          @for (g of grades(); track g) {
            <tr>
              <th scope="row">{{ g }}</th>
              @for (m of months(); track m.key) {
                <td [attr.data-testid]="'rate-month-' + g + '-' + m.key">{{ calendar()[g + '-' + m.key] || 'n/a' }}</td>
              }
            </tr>
          }
        </tbody>
      </table>
      <table>
        <caption>All rates</caption>
        <thead>
          <tr><th scope="col">Grade</th><th scope="col">From</th><th scope="col">To</th><th scope="col">Rate (%)</th><th scope="col">Version</th><th scope="col">Actions</th></tr>
        </thead>
        <tbody>
          @for (r of rateRows(); track r.grade + '-' + r.from) {
            <tr [attr.data-testid]="'rate-row-' + r.grade + '-' + (r.from || 'start')">
              <th scope="row">{{ r.grade }}</th>
              <td data-testid="rate-from">{{ r.from || 'start' }}</td>
              <td data-testid="rate-to">{{ r.to }}</td>
              <td data-testid="rate-pct">{{ r.pct }}</td>
              <td data-testid="rate-version">{{ r.version }}</td>
              <td>
                <button
                  type="button"
                  data-testid="rate-withdraw"
                  [attr.aria-label]="'Withdraw rate ' + r.grade + ' from ' + (r.from || 'start')"
                  (click)="withdraw(r.grade, r.from)"
                >
                  Withdraw
                </button>
              </td>
            </tr>
          }
        </tbody>
      </table>
      <form (submit)="submit($event)" aria-label="Set rate">
        <label for="rate-form-grade">Grade</label>
        <select id="rate-form-grade" data-testid="rate-form-grade" (change)="onGrade($event)">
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
          (input)="onPct($event)"
        />
        <label for="rate-form-from">From (blank: from the start)</label>
        <input
          id="rate-form-from"
          type="date"
          data-testid="rate-form-from"
          [value]="from()"
          (input)="onFrom($event)"
        />
        <label for="rate-form-to">To (blank: open-ended)</label>
        <input
          id="rate-form-to"
          type="date"
          data-testid="rate-form-to"
          [value]="to()"
          (input)="onTo($event)"
        />
        <button type="submit" data-testid="rate-form-submit">Set rate</button>
        @if (error()) {
          <p role="alert" data-testid="rate-form-error">{{ error() }}</p>
        }
      </form>
      <form (submit)="preview($event)" aria-label="Preview rate">
        <label for="rate-preview-grade">Grade</label>
        <select id="rate-preview-grade" data-testid="rate-preview-grade" (change)="onPreviewGrade($event)">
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
          (input)="onPreviewPct($event)"
        />
        <button type="submit" data-testid="rate-preview">Preview</button>
        @if (previewResult(); as r) {
          <p>
            Claims changed: <span data-testid="rate-preview-count">{{ r.count }}</span>;
            difference: <span data-testid="rate-preview-diff">{{ r.diff }}</span>
          </p>
        }
        @if (previewError()) {
          <p role="alert" data-testid="rate-preview-error">{{ previewError() }}</p>
        }
      </form>
    </section>
  `,
})
export class Rates {
  private readonly sheets = inject(SheetStore);
  protected readonly grades = computed(() => this.sheets.current()?.grades ?? [...BASE_GRADES]);
  protected readonly rates = computed(() => this.sheets.current()?.rates ?? {});
  protected readonly grade = signal<Grade>('A');
  protected readonly rateRows = computed(() => this.sheets.current()?.rateRows ?? []);
  protected readonly today = this.sheets.today;
  protected readonly calendar = computed(() => this.sheets.current()?.rateCalendar ?? {});
  protected readonly year = computed(() => (this.sheets.current()?.today ?? '').slice(0, 4));
  /** The twelve months of the sheet's today's calendar year: yyyy-MM and a short label. */
  protected readonly months = computed(() =>
    MONTHS.map((label, i) => ({ key: `${this.year()}-${String(i + 1).padStart(2, '0')}`, label })),
  );
  protected readonly pct = signal('');
  /** A submit is waiting for its answer: another submit meanwhile is ignored. */
  private busy = false;
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal('');
  protected readonly previewGrade = signal<Grade>('A');
  protected readonly previewPct = signal('');
  protected readonly previewResult = signal<{ count: number; diff: string } | null>(null);
  protected readonly previewError = signal('');
  private previewSeq = 0;
  private readonly sheetId = computed(() => this.sheets.current()?.id ?? '');

  constructor() {
    // A different sheet empties the form.
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.grade.set('A');
        this.pct.set('');
        this.from.set('');
        this.to.set('');
        this.error.set('');
        this.previewGrade.set('A');
        this.previewPct.set('');
        this.previewResult.set(null);
        this.previewError.set('');
        this.previewSeq++;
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

  protected onFrom(e: Event): void {
    this.from.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected onTo(e: Event): void {
    this.to.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected onPreviewGrade(e: Event): void {
    this.previewGrade.set((e.target as HTMLSelectElement).value as Grade);
    this.previewError.set('');
    this.previewResult.set(null); // a result for another candidate is stale
    this.previewSeq++;
  }

  protected onPreviewPct(e: Event): void {
    this.previewPct.set((e.target as HTMLInputElement).value);
    this.previewError.set('');
    this.previewResult.set(null); // a result for another candidate is stale
    this.previewSeq++;
  }

  /** Show how a candidate rate would change the grade's open dues; the old result is gone meanwhile. */
  protected async preview(e: Event): Promise<void> {
    e.preventDefault();
    const mine = ++this.previewSeq;
    this.previewResult.set(null);
    this.previewError.set('');
    const pct = this.previewPct().trim();
    if (!PCT.test(pct)) {
      this.previewError.set('The rate must be a percent of 0.00 or more, with up to two decimals.');
      return;
    }
    try {
      const result = await this.sheets.previewRate(this.previewGrade(), pct);
      if (mine === this.previewSeq) this.previewResult.set(result);
    } catch (err) {
      if (mine !== this.previewSeq) return;
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.previewError.set(reason || 'The preview could not be worked out.');
    }
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy) return;
    this.busy = true;
    try {
      await this.save();
    } finally {
      this.busy = false;
    }
  }

  /** Withdraw the newest version of a rate; a refusal shows in the rate form's error. */
  protected async withdraw(grade: Grade, from: string): Promise<void> {
    if (this.busy) return;
    this.busy = true;
    this.error.set('');
    try {
      await this.sheets.withdrawRate(grade, from);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.error.set(reason || 'The rate could not be withdrawn.');
    } finally {
      this.busy = false;
    }
  }

  private async save(): Promise<void> {
    this.error.set('');
    const pct = this.pct().trim();
    if (!PCT.test(pct)) {
      this.error.set('The rate must be a percent of 0.00 or more, with up to two decimals.');
      return;
    }
    const from = this.from().trim();
    if (from !== '' && !DATE.test(from)) {
      this.error.set('The from-date must be a real date (yyyy-mm-dd).');
      return;
    }
    const to = this.to().trim();
    if (to !== '' && !DATE.test(to)) {
      this.error.set('The to-date must be a real date (yyyy-mm-dd).');
      return;
    }
    if (from !== '' && to !== '' && to < from) {
      this.error.set('The to-date must not be before the from-date.');
      return;
    }
    try {
      await this.sheets.setRate(this.grade(), pct, from, to);
      this.pct.set('');
      this.from.set('');
      this.to.set('');
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.error.set(reason || 'The rate could not be set.');
    }
  }
}
