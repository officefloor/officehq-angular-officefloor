import { Component, effect, inject, input, output, signal } from '@angular/core';
import { Session, errorText } from '../../core/session';
import { validFrom } from '../rates/rates-api';
import { Period, PeriodInput, PeriodsApi, fiscalYearOf } from './periods-api';

/** A period with the due-total of the counted claims due in it (by due-by), already formatted. */
export interface PeriodTotal {
  period: Period;
  dueTotal: string;
  /** How many claims are due in it (by due-by), VOID and DELETED ones left out. */
  claimsCount: number;
}

// The sheet's periods (by from-date), each with its due-total, and one form to add a period.
@Component({
  selector: 'app-periods',
  template: `
    <section aria-labelledby="periods-heading">
      <h2 id="periods-heading">Periods</h2>
      <form data-testid="period-form" (submit)="submit($event)">
        <label for="period-form-name">Name</label>
        <input
          id="period-form-name"
          data-testid="period-form-name"
          [value]="name()"
          (input)="name.set(asValue($event)); error.set(null)"
        />
        <label for="period-form-from">From (yyyy-mm-dd)</label>
        <input
          id="period-form-from"
          data-testid="period-form-from"
          placeholder="yyyy-mm-dd"
          [value]="from()"
          (input)="from.set(asValue($event)); error.set(null)"
        />
        <label for="period-form-to">To (yyyy-mm-dd)</label>
        <input
          id="period-form-to"
          data-testid="period-form-to"
          placeholder="yyyy-mm-dd"
          [value]="to()"
          (input)="to.set(asValue($event)); error.set(null)"
        />
        <label for="period-form-cap">Open claims cap per person (blank for none)</label>
        <input
          id="period-form-cap"
          data-testid="period-form-cap"
          inputmode="numeric"
          [value]="cap()"
          (input)="cap.set(asValue($event)); error.set(null)"
        />
        <button type="submit" data-testid="period-form-submit">Add period</button>
        @if (error(); as err) {
          <p role="alert" data-testid="period-form-error">{{ err }}</p>
        }
      </form>
      <form data-testid="period-generate-form" aria-label="Generate monthly periods" (submit)="generate($event)">
        <label for="period-generate-from">Generate from (yyyy-mm-dd)</label>
        <input
          id="period-generate-from"
          data-testid="period-generate-from"
          placeholder="yyyy-mm-dd"
          [value]="genFrom()"
          (input)="genFrom.set(asValue($event)); genError.set(null)"
        />
        <label for="period-generate-to">Generate to (yyyy-mm-dd)</label>
        <input
          id="period-generate-to"
          data-testid="period-generate-to"
          placeholder="yyyy-mm-dd"
          [value]="genTo()"
          (input)="genTo.set(asValue($event)); genError.set(null)"
        />
        <button type="submit" data-testid="period-generate">Generate monthly periods</button>
        <label for="period-generate-fy-year">Fiscal year (yyyy)</label>
        <input
          id="period-generate-fy-year"
          data-testid="period-generate-fy-year"
          inputmode="numeric"
          placeholder="yyyy"
          [value]="fyYear()"
          (input)="fyYear.set(asValue($event)); genError.set(null)"
        />
        <button type="button" data-testid="period-generate-fy" (click)="generateFy()">Generate fiscal year</button>
        <label for="period-generate-quarters-year">Quarters of year (yyyy)</label>
        <input
          id="period-generate-quarters-year"
          data-testid="period-generate-quarters-year"
          inputmode="numeric"
          placeholder="yyyy"
          [value]="quarterYear()"
          (input)="quarterYear.set(asValue($event)); genError.set(null)"
        />
        <button type="button" data-testid="period-generate-quarters" (click)="generateQuarters()">Generate quarters</button>
        @if (generated() !== null) {
          <span role="status">Made: <strong data-testid="period-generated">{{ generated() }}</strong></span>
        }
        @if (genError(); as err) {
          <p role="alert" data-testid="period-generate-error">{{ err }}</p>
        }
      </form>
      <table data-testid="period-list">
        <thead>
          <tr><th scope="col">Period</th><th scope="col">From</th><th scope="col">To</th><th scope="col">Due total</th><th scope="col">Closed</th><th scope="col">Fiscal year</th><th scope="col">Cap</th><th scope="col">Locked</th><th scope="col">Claims</th><th scope="col"><span class="visually-hidden">Actions</span></th></tr>
        </thead>
        <tbody>
          @for (t of totals(); track t.period.name) {
            <tr [attr.data-testid]="'period-row-' + t.period.name">
              <th scope="row" data-testid="period-name">{{ t.period.name }}</th>
              <td data-testid="period-from">{{ t.period.from }}</td>
              <td data-testid="period-to">{{ t.period.to }}</td>
              <td data-testid="period-due-total">{{ t.dueTotal }}</td>
              <td data-testid="period-closed">{{ t.period.soft ? 'soft' : t.period.closed ? 'yes' : 'no' }}</td>
              <td data-testid="period-fy">{{ fyOf(t.period) }}</td>
              <td data-testid="period-cap">{{ t.period.cap ?? '' }}</td>
              <td data-testid="period-locked">{{ t.period.locked ? 'yes' : 'no' }}</td>
              <td data-testid="period-claims-count">{{ t.claimsCount }}</td>
              <td>
                @if (!t.period.closed || t.period.soft) {
                  <button type="button" data-testid="period-close" (click)="close(t.period)">
                    Close<span class="visually-hidden"> period {{ t.period.name }}</span>
                  </button>
                }
                <button type="button" data-testid="period-soft-close" (click)="softClose(t.period)">
                  Soft close<span class="visually-hidden"> period {{ t.period.name }}</span>
                </button>
                <button type="button" data-testid="period-reopen" (click)="reopen(t.period)">
                  Reopen<span class="visually-hidden"> period {{ t.period.name }}</span>
                </button>
                <button type="button" data-testid="period-lock" (click)="lock(t.period)">
                  Lock<span class="visually-hidden"> period {{ t.period.name }}</span>
                </button>
                <button type="button" data-testid="period-unlock" (click)="unlock(t.period)">
                  Unlock<span class="visually-hidden"> period {{ t.period.name }}</span>
                </button>
                @if (rowError()?.name === t.period.name) {
                  <p role="alert" data-testid="period-error">{{ rowError()?.text }}</p>
                }
              </td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
})
export class Periods {
  private readonly session = inject(Session);
  private readonly api = inject(PeriodsApi);

  /** The sheet's periods with their due-totals, by from-date. */
  readonly totals = input.required<readonly PeriodTotal[]>();
  /** A period the form added. */
  readonly added = output<Period>();
  /** A period that was closed. */
  readonly closed = output<Period>();
  /** A period that was reopened. */
  readonly reopened = output<Period>();
  /** The refusal of the last action taken on a period's row, shown on that row. */
  protected readonly rowError = signal<{ name: string; text: string } | null>(null);
  /** Periods whose close or reopen is waiting for its answer: a second press is ignored until it comes. */
  private readonly closing = new Set<string>();

  protected readonly name = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly cap = signal('');
  protected readonly error = signal<string | null>(null);
  /** A submit is waiting for its answer: a second submit is ignored until it comes. */
  private busy = false;

  protected readonly genFrom = signal('');
  protected readonly genTo = signal('');
  /** How many periods the last generate made; gone while the next one runs. */
  protected readonly generated = signal<number | null>(null);
  protected readonly genError = signal<string | null>(null);
  protected readonly fyYear = signal('');
  protected readonly quarterYear = signal('');
  private genBusy = false;

  constructor() {
    // A sheet loaded afresh starts with no generate result or refusal showing.
    effect(() => {
      this.session.sheetId();
      this.generated.set(null);
      this.genError.set(null);
    });
  }

  /** Generate one period per calendar month between the two dates; months that clash are left out. */
  protected generate(event: Event): void {
    event.preventDefault();
    if (this.genBusy) return;
    this.generated.set(null);
    this.genError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.genError.set('Load a sheet first.');
      return;
    }
    const from = this.genFrom().trim() || (this.session.realToday() ?? '');
    const to = this.genTo().trim();
    if (!from || !validFrom(from)) {
      this.genError.set('Enter a from-date as yyyy-mm-dd.');
      return;
    }
    if (!to || !validFrom(to)) {
      this.genError.set('Enter a to-date as yyyy-mm-dd.');
      return;
    }
    if (to < from) {
      this.genError.set('The to-date must be on or after the from-date.');
      return;
    }
    this.genBusy = true;
    this.api.generate(sheet, from, to).subscribe({
      next: (r) => {
        this.genBusy = false;
        if (this.session.sheetId() !== sheet) return;
        for (const p of r.periods) this.added.emit(p);
        this.generated.set(r.made);
      },
      error: (e: unknown) => {
        this.genBusy = false;
        if (this.session.sheetId() !== sheet) return;
        this.genError.set(errorText(e));
      },
    });
  }

  /** The fiscal year the period's from-date falls in. */
  protected fyOf(period: Period): string {
    return fiscalYearOf(period.from, this.session.fiscalStartMonth());
  }

  /** Generate the twelve monthly periods of a fiscal year; months that clash are left out. */
  protected generateFy(): void {
    if (this.genBusy) return;
    this.generated.set(null);
    this.genError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.genError.set('Load a sheet first.');
      return;
    }
    const year = this.fyYear().trim();
    if (!/^\d{4}$/.test(year)) {
      this.genError.set('Enter a fiscal year as yyyy.');
      return;
    }
    this.genBusy = true;
    this.api.generateFy(sheet, year).subscribe({
      next: (r) => {
        this.genBusy = false;
        if (this.session.sheetId() !== sheet) return;
        for (const p of r.periods) this.added.emit(p);
        this.generated.set(r.made);
      },
      error: (e: unknown) => {
        this.genBusy = false;
        if (this.session.sheetId() !== sheet) return;
        this.genError.set(errorText(e));
      },
    });
  }

  /** Generate the four calendar quarters of a year; quarters that clash are left out. */
  protected generateQuarters(): void {
    if (this.genBusy) return;
    this.generated.set(null);
    this.genError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.genError.set('Load a sheet first.');
      return;
    }
    const year = this.quarterYear().trim();
    if (!/^\d{4}$/.test(year)) {
      this.genError.set('Enter a year as yyyy.');
      return;
    }
    this.genBusy = true;
    this.api.generateQuarters(sheet, year).subscribe({
      next: (r) => {
        this.genBusy = false;
        if (this.session.sheetId() !== sheet) return;
        for (const p of r.periods) this.added.emit(p);
        this.generated.set(r.made);
      },
      error: (e: unknown) => {
        this.genBusy = false;
        if (this.session.sheetId() !== sheet) return;
        this.genError.set(errorText(e));
      },
    });
  }

  protected close(period: Period): void {
    this.act(period, 'close');
  }

  protected softClose(period: Period): void {
    this.act(period, 'soft-close');
  }

  protected reopen(period: Period): void {
    this.act(period, 'reopen');
  }

  protected lock(period: Period): void {
    this.act(period, 'lock');
  }

  protected unlock(period: Period): void {
    this.act(period, 'unlock');
  }

  private act(period: Period, action: 'close' | 'soft-close' | 'reopen' | 'lock' | 'unlock'): void {
    this.rowError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.rowError.set({ name: period.name, text: 'Load a sheet first.' });
      return;
    }
    if (this.closing.has(period.name)) return;
    this.closing.add(period.name);
    const call =
      action === 'close'
        ? this.api.close(sheet, period.name)
        : action === 'soft-close'
          ? this.api.softClose(sheet, period.name)
          : action === 'lock'
            ? this.api.lock(sheet, period.name)
            : action === 'unlock'
              ? this.api.unlock(sheet, period.name)
              : this.api.reopen(sheet, period.name);
    call.subscribe({
      next: (changed) => {
        this.closing.delete(period.name);
        if (this.session.sheetId() !== sheet) return;
        (action === 'reopen' ? this.reopened : this.closed).emit(changed);
      },
      error: (e: unknown) => {
        this.closing.delete(period.name);
        if (this.session.sheetId() !== sheet) return;
        this.rowError.set({ name: period.name, text: errorText(e) });
      },
    });
  }

  protected asValue(event: Event): string {
    return (event.target as HTMLInputElement).value;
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
    const today = this.session.realToday() ?? '';
    const input: PeriodInput = {
      name: this.name().trim(),
      from: this.from().trim() || today,
      to: this.to().trim(),
      cap: this.cap().trim(),
    };
    if (!input.name) {
      this.error.set('Enter a period name.');
      return;
    }
    if (!input.from || !validFrom(input.from)) {
      this.error.set('Enter a from-date as yyyy-mm-dd.');
      return;
    }
    if (!input.to || !validFrom(input.to)) {
      this.error.set('Enter a to-date as yyyy-mm-dd.');
      return;
    }
    if (input.to < input.from) {
      this.error.set('The to-date must be on or after the from-date.');
      return;
    }
    if (input.cap && (!/^[0-9]{1,6}$/.test(input.cap) || Number(input.cap) < 1)) {
      this.error.set('Enter a cap as a whole number of at least 1, or leave it blank.');
      return;
    }
    this.busy = true;
    this.api.add(sheet, input).subscribe({
      next: (period) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        this.added.emit(period);
        this.name.set('');
        this.from.set('');
        this.to.set('');
        this.cap.set('');
      },
      error: (e: unknown) => {
        this.busy = false;
        this.error.set(errorText(e));
      },
    });
  }
}
