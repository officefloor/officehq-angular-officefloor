import { Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { Session, errorText } from '../../core/session';
import { SheetGrades } from '../grades/sheet-grades';
import { Rate, RatePreview, RatesApi, inForce, rateOn, validFrom, validRate } from './rates-api';

// The sheet's rates (per grade, each from a date or from the start, and
// optionally through a to-date), the rate in force on the
// sheet's today per grade, a calendar of the rate on the first of each month
// of the sheet's today's year per grade, and one form to set a grade's rate.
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
          (input)="pct.set(asValue($event)); error.set(null)"
        />
        <label for="rate-form-from">From (yyyy-mm-dd, blank: from the start)</label>
        <input
          id="rate-form-from"
          data-testid="rate-form-from"
          placeholder="yyyy-mm-dd"
          [value]="from()"
          (input)="from.set(asValue($event)); error.set(null)"
        />
        <label for="rate-form-to">To (yyyy-mm-dd, blank: open-ended)</label>
        <input
          id="rate-form-to"
          data-testid="rate-form-to"
          placeholder="yyyy-mm-dd"
          [value]="to()"
          (input)="to.set(asValue($event)); error.set(null)"
        />
        <button type="submit" data-testid="rate-form-submit">Set rate</button>
        @if (error(); as err) {
          <p role="alert" data-testid="rate-form-error">{{ err }}</p>
        }
      </form>
      <form data-testid="rate-import-form" aria-label="Import rates" (submit)="importSubmit($event)">
        <label for="import-rates">Import rates (one per line: grade,rate,from,to; from and to may be left out)</label>
        <textarea
          id="import-rates"
          data-testid="import-rates"
          rows="4"
          [value]="importText()"
          (input)="importText.set(asValue($event)); importError.set(null)"
        ></textarea>
        <button type="submit" data-testid="import-rates-submit">Import rates</button>
        @if (importSet() !== null) {
          <span role="status">Set: <strong data-testid="import-rates-set">{{ importSet() }}</strong></span>
        }
        @if (importError(); as err) {
          <p role="alert" data-testid="import-rates-error">{{ err }}</p>
        }
      </form>
      <form data-testid="rate-preview-form" (submit)="runPreview($event)">
        <label for="rate-preview-grade">Preview grade</label>
        <select
          id="rate-preview-grade"
          data-testid="rate-preview-grade"
          [value]="previewGrade()"
          (change)="previewGrade.set(asValue($event)); previewError.set(null); preview.set(null)"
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
          (input)="previewPct.set(asValue($event)); previewError.set(null); preview.set(null)"
        />
        <button type="submit" data-testid="rate-preview">Preview</button>
        @if (previewError(); as err) {
          <p role="alert" data-testid="rate-preview-error">{{ err }}</p>
        }
        @if (preview(); as p) {
          <p aria-live="polite">
            Claims that would change: <span data-testid="rate-preview-count">{{ p.count }}</span>;
            difference: <span data-testid="rate-preview-diff">{{ p.diff }}</span>
          </p>
        }
      </form>
      <table data-testid="rate-current-list">
        <caption>Rate in force today</caption>
        <thead>
          <tr><th scope="col">Grade</th><th scope="col">Rate (%)</th></tr>
        </thead>
        <tbody>
          @for (g of grades(); track g) {
            <tr>
              <th scope="row">{{ g }}</th>
              <td [attr.data-testid]="'rate-current-' + g">{{ currentOf(g) ?? 'n/a' }}</td>
            </tr>
          }
        </tbody>
      </table>
      @if (months().length) {
        <table data-testid="rate-calendar">
          <caption>Rate on the first of each month, {{ year() }}</caption>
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
                  <td [attr.data-testid]="'rate-month-' + g + '-' + m">{{ calendar().get(g + '|' + m) ?? 'n/a' }}</td>
                }
              </tr>
            }
          </tbody>
        </table>
      }
      <table data-testid="rate-list">
        <caption>All rates</caption>
        <thead>
          <tr><th scope="col">Grade</th><th scope="col">From</th><th scope="col">To</th><th scope="col">Rate (%)</th><th scope="col">Versions</th><th scope="col">Actions</th></tr>
        </thead>
        <tbody>
          @for (r of ownRates(); track r.grade + '-' + (r.from ?? 'start')) {
            <tr [attr.data-testid]="'rate-row-' + r.grade + '-' + (r.from ?? 'start')">
              <th scope="row">{{ r.grade }}</th>
              <td data-testid="rate-from">{{ r.from ?? 'start' }}</td>
              <td data-testid="rate-to">{{ r.to ?? '' }}</td>
              <td data-testid="rate-pct">{{ r.rate }}</td>
              <td data-testid="rate-version">{{ r.version ?? 1 }}</td>
              <td>
                <button
                  type="button"
                  data-testid="rate-withdraw"
                  [attr.aria-label]="'Withdraw rate ' + r.grade + ' from ' + (r.from ?? 'start')"
                  (click)="withdraw(r)"
                >Withdraw</button>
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
  protected readonly grades = inject(SheetGrades).codes;

  /** The sheet's rates, by grade then from-date. */
  readonly rates = input.required<readonly Rate[]>();
  /** A rate the form set. */
  readonly saved = output<Rate>();
  /** The sheet's rates as read again after a withdrawal. */
  readonly reloaded = output<Rate[]>();
  /** The sheet's own rates (not those its parent sheets supply). */
  protected readonly ownRates = computed(() => this.rates().filter((r) => !r.inherited && inForce(r)));

  protected readonly grade = signal<string>('A');
  protected readonly pct = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  /** The rate in force on the sheet's today, per grade (absent: none applies). */
  private readonly current = computed(() => {
    const today = this.session.today();
    const m = new Map<string, string>();
    for (const g of this.grades()) {
      const r = rateOn(this.rates(), g, today);
      if (r !== null) m.set(g, r);
    }
    return m;
  });
  /** The calendar year of the sheet's today (null until it is known). */
  protected readonly year = computed(() => this.session.today()?.slice(0, 4) ?? null);
  /** The months (yyyy-mm) of that year. */
  protected readonly months = computed(() => {
    const y = this.year();
    if (y === null) return [];
    return Array.from({ length: 12 }, (_, i) => `${y}-${String(i + 1).padStart(2, '0')}`);
  });
  /** The rate in force on the first day of each month, per grade (key grade|yyyy-mm; absent: none). */
  protected readonly calendar = computed(() => {
    const m = new Map<string, string>();
    for (const g of this.grades()) {
      for (const month of this.months()) {
        const r = rateOn(this.rates(), g, `${month}-01`);
        if (r !== null) m.set(`${g}|${month}`, r);
      }
    }
    return m;
  });
  protected readonly error = signal<string | null>(null);
  protected readonly previewGrade = signal<string>('A');
  protected readonly previewPct = signal('');
  protected readonly preview = signal<RatePreview | null>(null);
  protected readonly previewError = signal<string | null>(null);
  private previewBusy = false;
  protected readonly importText = signal('');
  /** How many the last import set (null: none shown, e.g. while an import runs). */
  protected readonly importSet = signal<number | null>(null);
  protected readonly importError = signal<string | null>(null);
  private importBusy = false;

  constructor() {
    // a preview is of the rates and claims as they were: reloaded or changed rates clear it
    effect(() => {
      this.rates();
      this.session.sheetId();
      this.preview.set(null);
    });
  }

  /** A submit is waiting for its answer: a second submit is ignored until it comes. */
  private busy = false;

  protected asValue(event: Event): string {
    return (event.target as HTMLInputElement | HTMLSelectElement).value;
  }

  protected currentOf(grade: string): string | null {
    return this.current().get(grade) ?? null;
  }

  protected submit(event: Event): void {
    event.preventDefault();
    if (this.busy) return;
    this.error.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.error.set('Load a sheet first.');
      return;
    }
    const input = { grade: this.grade(), rate: this.pct().trim(), from: this.from().trim(), to: this.to().trim() };
    if (!input.rate) {
      this.error.set('Enter a rate.');
      return;
    }
    if (!validRate(input.rate)) {
      this.error.set('Enter a rate from 0.00 to 99999.99 with up to two decimals.');
      return;
    }
    if (!validFrom(input.from)) {
      this.error.set('Enter a from-date as yyyy-mm-dd.');
      return;
    }
    if (!validFrom(input.to)) {
      this.error.set('Enter a to-date as yyyy-mm-dd.');
      return;
    }
    if (input.to && input.from && input.to < input.from) {
      this.error.set('The to-date cannot be before the from-date.');
      return;
    }
    this.busy = true;
    this.api.set(sheet, input).subscribe({
      next: (rate) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        this.saved.emit(rate);
        this.pct.set('');
        this.from.set('');
        this.to.set('');
      },
      error: (e: unknown) => {
        this.busy = false;
        this.error.set(errorText(e));
      },
    });
  }

  /** Withdraw a rate's newest version (stewards only; a refusal shows on the rate form). */
  protected withdraw(r: Rate): void {
    if (this.busy) return;
    this.error.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.error.set('Load a sheet first.');
      return;
    }
    this.busy = true;
    this.api.withdraw(sheet, r.grade, r.from).subscribe({
      next: (rates) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        this.reloaded.emit(rates);
      },
      error: (e: unknown) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        this.error.set(errorText(e));
      },
    });
  }

  protected runPreview(event: Event): void {
    event.preventDefault();
    if (this.previewBusy) return;
    this.previewError.set(null);
    this.preview.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.previewError.set('Load a sheet first.');
      return;
    }
    const rate = this.previewPct().trim();
    if (!validRate(rate)) {
      this.previewError.set('Enter a rate from 0.00 to 99999.99 with up to two decimals.');
      return;
    }
    this.previewBusy = true;
    this.api.preview(sheet, this.previewGrade(), rate).subscribe({
      next: (p) => {
        this.previewBusy = false;
        if (this.session.sheetId() !== sheet) return;
        this.preview.set(p);
      },
      error: (e: unknown) => {
        this.previewBusy = false;
        this.previewError.set(errorText(e));
      },
    });
  }

  /** Import: a rate per line, all set in order or none (the refusal shows on the box). */
  protected importSubmit(event: Event): void {
    event.preventDefault();
    if (this.importBusy) return;
    this.importSet.set(null);
    this.importError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.importError.set('Load a sheet first.');
      return;
    }
    this.importBusy = true;
    this.api.importRates(sheet, this.importText()).subscribe({
      next: (r) => {
        this.importBusy = false;
        if (this.session.sheetId() !== sheet) return;
        for (const rate of r.rates) this.saved.emit(rate);
        this.importText.set('');
        this.importSet.set(r.set);
      },
      error: (e: unknown) => {
        this.importBusy = false;
        if (this.session.sheetId() !== sheet) return;
        this.importError.set(errorText(e));
      },
    });
  }
}
