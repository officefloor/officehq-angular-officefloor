import { HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject, signal, untracked } from '@angular/core';
import { Session } from '../../core/session';
import { FigurePipe } from '../../core/locale';
import { GRADE_RATE_PATTERN } from '../claims/money';
import { Grade } from '../people/people.service';
import { Grades } from '../grades/grades.service';
import { Rates } from './rates.service';

// The sheet's rates for each grade: a form that sets one (optionally from a date), each grade's
// rate in force on the sheet's today, and each of its rates by from-date.
@Component({
  selector: 'app-rates',
  imports: [FigurePipe],
  template: `
    <section aria-labelledby="rates-heading">
      <h2 id="rates-heading">Rates</h2>
      <form (submit)="submit($event)" aria-label="Set a rate">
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
          data-testid="rate-form-from"
          type="date"
          [value]="from()"
          (input)="onFrom($event)"
        />
        <label for="rate-form-to">To (blank: no end)</label>
        <input
          id="rate-form-to"
          data-testid="rate-form-to"
          type="date"
          [value]="to()"
          (input)="onTo($event)"
        />
        <button type="submit" data-testid="rate-form-submit" [disabled]="busy()">Set rate</button>
        @if (error(); as err) {
          <p role="alert" data-testid="rate-form-error">{{ err }}</p>
        }
      </form>
      <form (submit)="runPreview($event)" aria-label="Preview a rate">
        <label for="rate-preview-grade">Preview grade</label>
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
        <button type="submit" data-testid="rate-preview" [disabled]="previewBusy()">Preview</button>
        @if (previewResult(); as res) {
          <p aria-live="polite">
            Claims whose due would change: <span data-testid="rate-preview-count">{{ res.count }}</span>;
            difference: <span data-testid="rate-preview-diff">{{ res.diff | fig }}</span>
          </p>
        }
        @if (previewError(); as err) {
          <p role="alert" data-testid="rate-preview-error">{{ err }}</p>
        }
      </form>
      <form (submit)="runImport($event)" aria-label="Import rates">
        <label for="import-rates">Rates to import, one per line: grade,rate,from,to (from and to optional)</label>
        <textarea
          id="import-rates"
          data-testid="import-rates"
          rows="4"
          [value]="importText()"
          (input)="onImportText($event)"
        ></textarea>
        <button type="submit" data-testid="import-rates-submit" [disabled]="importBusy()">Import rates</button>
        @if (importSet() !== null) {
          <p aria-live="polite">Rates set: <span data-testid="import-rates-set">{{ importSet() }}</span></p>
        }
        @if (importError(); as err) {
          <p role="alert" data-testid="import-rates-error">{{ err }}</p>
        }
      </form>
      <table aria-label="Rate calendar: each grade's rate in force on the first day of each month">
        <caption>Rate calendar (rate in force on the 1st of each month)</caption>
        <thead>
          <tr>
            <th scope="col">Grade</th>
            @for (m of rates.calendarMonths(); track m) {
              <th scope="col">{{ m }}</th>
            }
          </tr>
        </thead>
        <tbody>
          @for (g of grades(); track g) {
            <tr>
              <th scope="row">{{ g }}</th>
              @for (m of rates.calendarMonths(); track m) {
                <td [attr.data-testid]="'rate-month-' + g + '-' + m">{{ rates.calendar().get(g)?.get(m) ?? 'n/a' | fig }}</td>
              }
            </tr>
          }
        </tbody>
      </table>
      <ul aria-label="Rate of each grade">
        @for (g of grades(); track g) {
          <li>
            Grade {{ g }}, in force today:
            <span [attr.data-testid]="'rate-current-' + g">{{ rates.current().get(g) ?? 'n/a' | fig }}</span>
            @if (rates.byGrade().get(g); as list) {
              <ul [attr.aria-label]="'Rates of grade ' + g">
                @for (r of list; track r.from) {
                  <li [attr.data-testid]="'rate-row-' + g + '-' + (r.from ?? 'start')">
                    {{ r.from === null ? 'From the start' : 'From ' + r.from }}:
                    <span data-testid="rate-pct">{{ r.rate | fig }}</span>%
                    @if (r.to) {
                      through <span data-testid="rate-to">{{ r.to }}</span>
                    }
                    (version <span data-testid="rate-version">{{ r.version ?? 1 }}</span>)
                    <button
                      type="button"
                      data-testid="rate-withdraw"
                      [disabled]="busy()"
                      [attr.aria-label]="'Withdraw the newest version of grade ' + g + ' rate ' + (r.from === null ? 'from the start' : 'from ' + r.from)"
                      (click)="withdraw(g, r.from)"
                    >
                      Withdraw
                    </button>
                  </li>
                }
              </ul>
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
  protected readonly grades = inject(Grades).codes;
  protected readonly grade = signal<Grade>('A');
  protected readonly pct = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly previewGrade = signal<Grade>('A');
  protected readonly previewPct = signal('');
  protected readonly previewResult = signal<{ count: number; diff: string } | null>(null);
  protected readonly previewError = signal<string | null>(null);
  protected readonly previewBusy = signal(false);
  protected readonly importText = signal('');
  protected readonly importSet = signal<number | null>(null);
  protected readonly importError = signal<string | null>(null);
  protected readonly importBusy = signal(false);

  constructor() {
    // A newly loaded sheet starts with an empty form.
    effect(() => {
      this.session.loads();
      untracked(() => {
        this.pct.set('');
        this.from.set('');
        this.to.set('');
        this.error.set(null);
        this.previewPct.set('');
        this.previewResult.set(null);
        this.previewError.set(null);
        this.importText.set('');
        this.importSet.set(null);
        this.importError.set(null);
      });
    });
  }

  protected onGrade(e: Event): void {
    this.grade.set((e.target as HTMLSelectElement).value as Grade);
    this.error.set(null);
  }

  protected onPreviewGrade(e: Event): void {
    this.previewGrade.set((e.target as HTMLSelectElement).value as Grade);
    this.previewResult.set(null);
    this.previewError.set(null);
  }

  protected onPreviewPct(e: Event): void {
    this.previewPct.set((e.target as HTMLInputElement).value);
    this.previewResult.set(null);
    this.previewError.set(null);
  }

  /** Show how a candidate rate would change the open claims' dues of the grade; saves nothing. */
  protected async runPreview(e: Event): Promise<void> {
    e.preventDefault();
    if (this.previewBusy()) return;
    this.previewError.set(null);
    this.previewResult.set(null);
    const grade = this.previewGrade();
    const pct = this.previewPct().trim();
    if (!this.grades().includes(grade)) {
      this.previewError.set('Pick one of the sheet\'s grades.');
      return;
    }
    if (!pct) {
      this.previewError.set('Type a candidate rate (a percent) to preview.');
      return;
    }
    if (!GRADE_RATE_PATTERN.test(pct)) {
      this.previewError.set('The rate must be a percent from 0.00 to 99999.99 with up to two decimals.');
      return;
    }
    this.previewBusy.set(true);
    try {
      this.previewResult.set(await this.rates.preview(grade, pct));
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.previewError.set(refusal ?? 'The rate could not be previewed.');
    } finally {
      this.previewBusy.set(false);
    }
  }

  protected onImportText(e: Event): void {
    this.importText.set((e.target as HTMLTextAreaElement).value);
    this.importError.set(null);
  }

  /** Import pasted rate lines: all are checked by the store first; nothing is set if any fails. */
  protected async runImport(e: Event): Promise<void> {
    e.preventDefault();
    if (this.importBusy()) return;
    this.importError.set(null);
    this.importSet.set(null);
    if (!this.importText().trim()) {
      this.importError.set('Paste at least one line of grade,rate[,from[,to]].');
      return;
    }
    this.importBusy.set(true);
    try {
      this.importSet.set(await this.rates.importRates(this.importText()));
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.importError.set(refusal ?? 'The rates could not be imported.');
    } finally {
      this.importBusy.set(false);
    }
  }

  protected onPct(e: Event): void {
    this.pct.set((e.target as HTMLInputElement).value);
    this.error.set(null);
  }

  protected onFrom(e: Event): void {
    this.from.set((e.target as HTMLInputElement).value);
    this.error.set(null);
  }

  protected onTo(e: Event): void {
    this.to.set((e.target as HTMLInputElement).value);
    this.error.set(null);
  }

  /** Withdraw a rate's newest version; a refusal shows on the rate form's error. */
  protected async withdraw(grade: string, from: string | null): Promise<void> {
    if (this.busy()) return;
    this.error.set(null);
    this.busy.set(true);
    try {
      await this.rates.withdraw(grade, from);
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.error.set(refusal ?? 'The rate could not be withdrawn.');
    } finally {
      this.busy.set(false);
    }
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return; // a second submit before the first has answered
    this.error.set(null);
    const grade = this.grade();
    const pct = this.pct().trim();
    const from = this.from().trim();
    const to = this.to().trim();
    if (!this.grades().includes(grade)) {
      this.error.set('Pick one of the sheet\'s grades.');
      return;
    }
    if (!pct) {
      this.error.set('Type a rate (a percent) for the grade.');
      return;
    }
    if (!GRADE_RATE_PATTERN.test(pct)) {
      this.error.set('The rate must be a percent from 0.00 to 99999.99 with up to two decimals.');
      return;
    }
    if (from && !/^\d{4}-\d{2}-\d{2}$/.test(from)) {
      this.error.set('The from-date must be a date (yyyy-mm-dd), or blank for from the start.');
      return;
    }
    if (to && !/^\d{4}-\d{2}-\d{2}$/.test(to)) {
      this.error.set('The to-date must be a date (yyyy-mm-dd), or blank for no end.');
      return;
    }
    if (from && to && to < from) {
      this.error.set('The to-date must not be before the from-date.');
      return;
    }
    this.busy.set(true);
    try {
      await this.rates.save(grade, pct, from, to);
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
