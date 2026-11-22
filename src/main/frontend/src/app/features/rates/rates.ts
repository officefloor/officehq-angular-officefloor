import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { SheetService } from '../../core/sheet.service';
import { GRADES, Grade } from '../../core/people.service';
import { RATE_PATTERN, RatesService, rateOn } from '../../core/rates.service';

// The rates for each grade on the loaded sheet: a form to set one (optionally from a date), each
// grade's rate in force on the sheet's today (n/a when none is), and every rate set. Re-reads the rates from the store whenever the sheet is (re)loaded.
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
      @if (listError(); as err) {
        <p role="alert" data-testid="rates-error">{{ err }}</p>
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
          @for (g of grades; track g) {
            <tr>
              <td>{{ g }}</td>
              <td [attr.data-testid]="'rate-current-' + g">{{ current().get(g) ?? 'n/a' }}</td>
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
          </tr>
        </thead>
        <tbody>
          @for (r of rates.rates(); track r.grade + '-' + (r.from ?? 'start')) {
            <tr [attr.data-testid]="'rate-row-' + r.grade + '-' + (r.from ?? 'start')">
              <td data-testid="rate-grade">{{ r.grade }}</td>
              <td data-testid="rate-from">{{ r.from ?? '' }}</td>
              <td data-testid="rate-to">{{ r.to ?? '' }}</td>
              <td data-testid="rate-pct">{{ r.rate }}</td>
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

  protected readonly grades = GRADES;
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
  protected readonly error = signal<string | null>(null);
  protected readonly listError = signal<string | null>(null);
  /** A submit is waiting for the store: a second one is ignored, so one record is stored. */
  private submitting = false;

  constructor() {
    effect(() => {
      const sheet = this.sheets.current();
      this.error.set(null);
      this.listError.set(null);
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
    return (GRADES as readonly string[]).includes(v) ? (v as Grade) : 'A';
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
