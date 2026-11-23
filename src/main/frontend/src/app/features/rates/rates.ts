import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { SheetService } from '../../core/sheet.service';
import { Grade } from '../../core/people.service';
import { GradesService } from '../../core/grades.service';
import { RATE_PATTERN, RatePreview, RatesService, rateOn } from '../../core/rates.service';

// The rates for each grade on the loaded sheet: a form to set one (optionally from a date), each
// grade's rate in force on the sheet's today (n/a when none is), a calendar of each grade's rate on the first of
// each month of today's year, and every rate set. Re-reads the rates from the store whenever the sheet is (re)loaded.
@Component({
  selector: 'app-rates',
  template: `
    <section aria-labelledby="rates-heading">
      <h2 id="rates-heading">Rates</h2>
      <form (submit)="submit($event)" aria-label="Rate">
        <label for="rate-form-grade">Grade</label>
        <select
          id="rate-form-grade"
          data-testid="rate-form-grade"
          [value]="grade()"
          (change)="grade.set(asGrade($event)); error.set(null)"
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
          (input)="pct.set(value($event)); error.set(null)"
        />
        <label for="rate-form-from">From (blank: always)</label>
        <input
          id="rate-form-from"
          type="date"
          data-testid="rate-form-from"
          [value]="from()"
          (input)="from.set(value($event)); error.set(null)"
        />
        <label for="rate-form-to">To (blank: no end)</label>
        <input
          id="rate-form-to"
          type="date"
          data-testid="rate-form-to"
          [value]="to()"
          (input)="to.set(value($event)); error.set(null)"
        />
        <button type="submit" data-testid="rate-form-submit">Set rate</button>
      </form>
      @if (error(); as err) {
        <p role="alert" data-testid="rate-form-error">{{ err }}</p>
      }
      <form (submit)="importRates($event)" aria-label="Import rates">
        <label for="import-rates">Import rates (one per line: grade,rate,from,to)</label>
        <textarea
          id="import-rates"
          data-testid="import-rates"
          rows="4"
          [value]="importText()"
          (input)="importText.set(value($event)); importError.set(null)"
        ></textarea>
        <button type="submit" data-testid="import-rates-submit" [disabled]="importBusy()">Import rates</button>
        @if (importSet() !== null) {
          <span role="status">Set <strong data-testid="import-rates-set">{{ importSet() }}</strong></span>
        }
      </form>
      @if (importError(); as err) {
        <p role="alert" data-testid="import-rates-error">{{ err }}</p>
      }
      @if (listError(); as err) {
        <p role="alert" data-testid="rates-error">{{ err }}</p>
      }
      <form (submit)="runPreview($event)" aria-label="Rate preview">
        <label for="rate-preview-grade">Preview grade</label>
        <select
          id="rate-preview-grade"
          data-testid="rate-preview-grade"
          [value]="previewGrade()"
          (change)="previewGrade.set(asGrade($event)); previewError.set(null); previewResult.set(null)"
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
          (input)="previewPct.set(value($event)); previewError.set(null); previewResult.set(null)"
        />
        <button type="submit" data-testid="rate-preview">Preview</button>
      </form>
      @if (previewError(); as err) {
        <p role="alert" data-testid="rate-preview-error">{{ err }}</p>
      }
      @if (previewResult(); as res) {
        <p aria-live="polite">
          Claims that would change: <span data-testid="rate-preview-count">{{ res.count }}</span>;
          difference: <span data-testid="rate-preview-diff">{{ res.diff }}</span>
        </p>
      }
      <table data-testid="rates-current">
        <caption>In force on {{ today() }}</caption>
        <thead>
          <tr>
            <th scope="col">Grade</th>
            <th scope="col">Rate (%)</th>
          </tr>
        </thead>
        <tbody>
          @for (g of grades(); track g) {
            <tr>
              <td>{{ g }}</td>
              <td [attr.data-testid]="'rate-current-' + g">{{ current().get(g) ?? 'n/a' }}</td>
            </tr>
          }
        </tbody>
      </table>
      <table data-testid="rates-calendar">
        <caption>Rate calendar {{ year() }}: in force on the first of each month</caption>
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
                <td [attr.data-testid]="'rate-month-' + g + '-' + m">{{ calendar().get(g + '-' + m) ?? 'n/a' }}</td>
              }
            </tr>
          }
        </tbody>
      </table>
      <table data-testid="rates-list">
        <caption>All rates</caption>
        <thead>
          <tr>
            <th scope="col">Grade</th>
            <th scope="col">From</th>
            <th scope="col">To</th>
            <th scope="col">Rate (%)</th>
            <th scope="col">Versions</th>
            <th scope="col"><span class="visually-hidden">Actions</span></th>
          </tr>
        </thead>
        <tbody>
          @for (r of rates.rates(); track r.grade + '-' + (r.from ?? 'start')) {
            <tr [attr.data-testid]="'rate-row-' + r.grade + '-' + (r.from ?? 'start')">
              <td data-testid="rate-grade">{{ r.grade }}</td>
              <td data-testid="rate-from">{{ r.from ?? '' }}</td>
              <td data-testid="rate-to">{{ r.to ?? '' }}</td>
              <td data-testid="rate-pct">{{ r.rate }}</td>
              <td data-testid="rate-version">{{ r.version ?? 1 }}</td>
              <td>
                <button
                  type="button"
                  data-testid="rate-withdraw"
                  [attr.aria-label]="'Withdraw rate ' + r.grade + ' from ' + (r.from ?? 'start')"
                  (click)="withdraw(r.grade, r.from)"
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
  private readonly sheets = inject(SheetService);
  protected readonly rates = inject(RatesService);

  /** The sheet's grades, in order. */
  protected readonly grades = inject(GradesService).codes;
  protected readonly grade = signal<Grade>('A');
  protected readonly pct = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly today = computed(() => this.sheets.current()?.today ?? '');
  /** Each grade's rate in force on the sheet's today; a grade with none in force is absent. */
  protected readonly current = computed(() => {
    const today = this.today();
    const m = new Map<Grade, string>();
    for (const [g, list] of this.rates.byGrade()) {
      const r = rateOn(list, today);
      if (r !== null) m.set(g, r);
    }
    return m;
  });
  /** The calendar year (yyyy) of the sheet's today. */
  protected readonly year = computed(() => this.today().slice(0, 4));
  /** Each month (yyyy-mm) of the sheet's today's calendar year; none before a sheet is loaded. */
  protected readonly months = computed(() => {
    const y = this.year();
    if (!/^\d{4}$/.test(y)) return [];
    return Array.from({ length: 12 }, (_, i) => `${y}-${String(i + 1).padStart(2, '0')}`);
  });
  /** Each grade's rate in force on the first day of each month, keyed grade-yyyy-mm; absent when none is. */
  protected readonly calendar = computed(() => {
    const m = new Map<string, string>();
    const byGrade = this.rates.byGrade();
    for (const month of this.months()) {
      for (const g of this.grades()) {
        const r = rateOn(byGrade.get(g) ?? [], `${month}-01`);
        if (r !== null) m.set(`${g}-${month}`, r);
      }
    }
    return m;
  });
  protected readonly error = signal<string | null>(null);
  protected readonly listError = signal<string | null>(null);
  protected readonly previewGrade = signal<Grade>('A');
  protected readonly previewPct = signal('');
  protected readonly previewError = signal<string | null>(null);
  protected readonly previewResult = signal<RatePreview | null>(null);
  private previewSeq = 0;
  protected readonly importText = signal('');
  /** How many rates the last import set; null while an import runs or before one. */
  protected readonly importSet = signal<number | null>(null);
  protected readonly importError = signal<string | null>(null);
  protected readonly importBusy = signal(false);
  /** A submit is waiting for the store: a second one is ignored, so one record is stored. */
  private submitting = false;

  constructor() {
    effect(() => {
      const sheet = this.sheets.current();
      this.error.set(null);
      this.listError.set(null);
      this.previewError.set(null);
      this.previewResult.set(null);
      this.importSet.set(null);
      this.importError.set(null);
      if (sheet) {
        this.rates.reload(sheet.id).catch(() => this.listError.set('The rates could not be loaded.'));
      }
    });
  }

  protected value(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected asGrade(event: Event): Grade {
    const v = (event.target as HTMLSelectElement).value;
    return this.grades().includes(v) ? v : 'A';
  }

  /** Import rates: one per line of grade,rate,from,to; one refused line sets nothing. */
  protected async importRates(event: Event): Promise<void> {
    event.preventDefault();
    if (this.importBusy()) return;
    this.importSet.set(null);
    this.importError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.importError.set('Load a sheet first.');
      return;
    }
    this.importBusy.set(true);
    try {
      const n = await this.rates.importRates(sheet.id, user, this.importText());
      this.importSet.set(n);
      this.importText.set('');
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.importError.set(msg ?? 'The rates could not be imported.');
    } finally {
      this.importBusy.set(false);
    }
  }

  /** Preview the candidate rate for the grade: nothing is stored. The old result is cleared while it runs. */
  protected async runPreview(event: Event): Promise<void> {
    event.preventDefault();
    const seq = ++this.previewSeq;
    this.previewError.set(null);
    this.previewResult.set(null);
    const sheet = this.sheets.current();
    if (!sheet) {
      this.previewError.set('Load a sheet first.');
      return;
    }
    const pct = this.previewPct().trim();
    if (!pct) {
      this.previewError.set('Type a candidate rate.');
      return;
    }
    if (!RATE_PATTERN.test(pct)) {
      this.previewError.set('The rate must be a percent, 0.00 or more, with at most two decimals.');
      return;
    }
    try {
      const res = await this.rates.preview(sheet.id, this.previewGrade(), pct);
      if (seq === this.previewSeq) this.previewResult.set(res);
    } catch (e) {
      if (seq !== this.previewSeq) return;
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.previewError.set(msg ?? 'The preview could not be made.');
    }
  }

  /** Withdraw the rate's newest version (stewards only): a refusal shows on the rate form's error. */
  protected async withdraw(grade: Grade, from: string | null): Promise<void> {
    if (this.submitting) return;
    this.error.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.error.set('Load a sheet first.');
      return;
    }
    this.submitting = true;
    try {
      await this.rates.withdraw(sheet.id, user, grade, from);
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.error.set(msg ?? 'The rate could not be withdrawn.');
    } finally {
      this.submitting = false;
    }
  }

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    if (this.submitting) return;
    this.error.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.error.set('Load a sheet first.');
      return;
    }
    const pct = this.pct().trim();
    if (!pct) {
      this.error.set('Type a rate.');
      return;
    }
    if (!RATE_PATTERN.test(pct)) {
      this.error.set('The rate must be a percent, 0.00 or more, with at most two decimals.');
      return;
    }
    const from = this.from().trim();
    if (from && !/^\d{4}-\d{2}-\d{2}$/.test(from)) {
      this.error.set('Pick a from-date, or leave it blank for always.');
      return;
    }
    const to = this.to().trim();
    if (to && !/^\d{4}-\d{2}-\d{2}$/.test(to)) {
      this.error.set('Pick a to-date, or leave it blank for no end.');
      return;
    }
    if (to && from && to < from) {
      this.error.set('The to-date must not be before the from-date.');
      return;
    }
    this.submitting = true;
    try {
      await this.rates.set(sheet.id, user, this.grade(), pct, from, to);
      this.pct.set('');
      this.from.set('');
      this.to.set('');
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.error.set(msg ?? 'The rate could not be set.');
    } finally {
      this.submitting = false;
    }
  }
}
