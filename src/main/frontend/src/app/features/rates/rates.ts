import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { FigurePipe } from '../../core/figure.pipe';
import { Rate, RateMonth, Session } from '../../core/session';
import { ImportRates } from './import-rates';

// The rate in force for each grade on the sheet's today, every rate with its from- and to-date and version count, and the form that sets one.
@Component({
  selector: 'app-rates',
  imports: [FigurePipe, ImportRates],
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
          @for (g of grades(); track g) {
            <option [value]="g" [selected]="g === grade()">{{ g | figure }}</option>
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
          <p role="alert" data-testid="rate-form-error">{{ err | figure }}</p>
        }
      </form>

      <app-import-rates [sheetId]="sheetId()" />

      <form aria-label="Preview rate" (submit)="preview($event)">
        <label for="rate-preview-grade">Preview grade</label>
        <select
          id="rate-preview-grade"
          data-testid="rate-preview-grade"
          [value]="previewGrade()"
          (change)="previewGrade.set(value($event)); clearPreview()"
        >
          @for (g of grades(); track g) {
            <option [value]="g" [selected]="g === previewGrade()">{{ g | figure }}</option>
          }
        </select>
        <label for="rate-preview-pct">Candidate rate (%)</label>
        <input
          id="rate-preview-pct"
          data-testid="rate-preview-pct"
          inputmode="decimal"
          [value]="previewPct()"
          (input)="previewPct.set(value($event)); clearPreview()"
        />
        <button type="submit" data-testid="rate-preview" [disabled]="previewing()">Preview</button>
        @if (previewError(); as err) {
          <p role="alert" data-testid="rate-preview-error">{{ err | figure }}</p>
        }
        @if (previewResult(); as res) {
          <p aria-live="polite">
            Claims changed: <span data-testid="rate-preview-count">{{ res.count | figure }}</span>;
            difference: <span data-testid="rate-preview-diff">{{ res.diff | figure }}</span>
          </p>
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
              <th scope="row">{{ r.grade | figure }}</th>
              <td [attr.data-testid]="'rate-current-' + r.grade">{{ (r.rate ?? 'n/a') | figure }}</td>
            </tr>
          }
        </tbody>
      </table>

      <table>
        <caption>Rate calendar for {{ year() }} (rate in force on the first of each month)</caption>
        <thead>
          <tr>
            <th scope="col">Grade</th>
            @for (m of months(); track m) {
              <th scope="col">{{ m }}</th>
            }
          </tr>
        </thead>
        <tbody>
          @for (row of calendarRows(); track row.grade) {
            <tr>
              <th scope="row">{{ row.grade | figure }}</th>
              @for (c of row.cells; track c.month) {
                <td [attr.data-testid]="'rate-month-' + row.grade + '-' + c.month">{{ (c.rate ?? 'n/a') | figure }}</td>
              }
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
            <th scope="col">Versions</th>
            <th scope="col"><span class="visually-hidden">Actions</span></th>
          </tr>
        </thead>
        <tbody>
          @for (r of rateList(); track r.grade + '-' + (r.from ?? 'start')) {
            <tr [attr.data-testid]="'rate-row-' + r.grade + '-' + (r.from ?? 'start')">
              <th scope="row">{{ r.grade | figure }}</th>
              <td data-testid="rate-from">{{ (r.from ?? 'start') | figure }}</td>
              <td data-testid="rate-to">{{ (r.to ?? '') | figure }}</td>
              <td><span data-testid="rate-pct">{{ r.rate | figure }}</span></td>
              <td data-testid="rate-version">{{ (r.versions ?? 1) | figure }}</td>
              <td>
                <button
                  type="button"
                  data-testid="rate-withdraw"
                  [disabled]="saving()"
                  [attr.aria-label]="'Withdraw rate ' + r.grade + ' from ' + (r.from ?? 'start')"
                  (click)="withdraw(r.grade, r.from ?? null)"
                >
                  Withdraw
                </button>
              </td>
            </tr>
          } @empty {
            <tr><td colspan="6">No rates set.</td></tr>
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
  /** Each grade's rate in force on the first of each month of the sheet's today's year. */
  readonly rateCalendar = input<RateMonth[]>([]);

  protected readonly grades = this.session.grades;
  protected readonly rows = computed(() =>
    this.grades().map((g) => ({ grade: g, rate: this.rates().find((r) => r.grade === g)?.rate ?? null })),
  );
  protected readonly year = computed(() => this.today().slice(0, 4));
  protected readonly months = computed(() =>
    Array.from({ length: 12 }, (_, i) => `${this.year()}-${String(i + 1).padStart(2, '0')}`),
  );
  protected readonly calendarRows = computed(() => {
    const byKey = new Map(this.rateCalendar().map((c) => [c.grade + '-' + c.month, c.rate]));
    return this.grades().map((g) => ({
      grade: g,
      cells: this.months().map((m) => ({ month: m, rate: byKey.get(g + '-' + m) ?? null })),
    }));
  });
  protected readonly grade = signal<string>('A');
  protected readonly pct = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly saving = signal(false);
  protected readonly previewGrade = signal<string>('A');
  protected readonly previewPct = signal('');
  protected readonly previewError = signal<string | null>(null);
  protected readonly previewResult = signal<{ count: number; diff: string } | null>(null);
  protected readonly previewing = signal(false);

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
        this.previewGrade.set('A');
        this.previewPct.set('');
        this.clearPreview();
      });
    });
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement | HTMLSelectElement).value;
  }

  protected clearPreview(): void {
    this.previewError.set(null);
    this.previewResult.set(null);
  }

  protected async preview(e: Event): Promise<void> {
    e.preventDefault();
    if (this.previewing()) return;
    this.clearPreview();
    this.previewing.set(true);
    try {
      const res = await this.session.previewRate(this.previewGrade(), this.previewPct());
      if (typeof res === 'string') this.previewError.set(res);
      else this.previewResult.set(res);
    } finally {
      this.previewing.set(false);
    }
  }

  protected async withdraw(grade: string, from: string | null): Promise<void> {
    if (this.saving()) return;
    this.error.set(null);
    this.saving.set(true);
    try {
      const err = await this.session.withdrawRate(grade, from);
      if (err) this.error.set(err);
    } finally {
      this.saving.set(false);
    }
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
