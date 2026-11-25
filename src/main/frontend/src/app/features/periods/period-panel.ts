import { FigPipe } from '../../core/locale';
import { Component, inject, signal } from '@angular/core';
import { errorMessage } from '../../core/session';
import { DueTotals } from '../summary/due-totals';
import { Settings } from '../settings/settings';
import { Periods, fiscalYearOf } from './periods';
import { ImportOpenings } from './import-openings';
import { RolloverYear } from './rollover-year';

/** The sheet's periods with each one's due-total, and the form that adds a period. */
@Component({
  selector: 'app-period-panel',
  imports: [FigPipe, ImportOpenings, RolloverYear],
  template: `
    <section aria-labelledby="periods-heading">
      <h2 id="periods-heading">Periods</h2>
      <form (submit)="submit($event)" aria-label="Add period">
        <label for="period-form-name">Name</label>
        <input id="period-form-name" data-testid="period-form-name" [value]="name()" (input)="name.set(value($event)); error.set('')" />
        <label for="period-form-from">From</label>
        <input id="period-form-from" data-testid="period-form-from" type="date" [value]="from()" (input)="from.set(value($event)); error.set('')" />
        <label for="period-form-to">To</label>
        <input id="period-form-to" data-testid="period-form-to" type="date" [value]="to()" (input)="to.set(value($event)); error.set('')" />
        <label for="period-form-cap">Open-claim cap per person (blank for none)</label>
        <input id="period-form-cap" data-testid="period-form-cap" type="text" inputmode="numeric" [value]="cap()" (input)="cap.set(value($event)); error.set('')" />
        <button type="submit" data-testid="period-form-submit" [disabled]="busy()">Add period</button>
        @if (error()) {
          <p role="alert" data-testid="period-form-error">{{ error() }}</p>
        }
      </form>
      <form (submit)="generate($event)" aria-label="Generate monthly periods">
        <label for="period-generate-from">Generate from</label>
        <input id="period-generate-from" data-testid="period-generate-from" type="date" [value]="genFrom()" (input)="genFrom.set(value($event)); genError.set('')" />
        <label for="period-generate-to">Generate to</label>
        <input id="period-generate-to" data-testid="period-generate-to" type="date" [value]="genTo()" (input)="genTo.set(value($event)); genError.set('')" />
        <button type="submit" data-testid="period-generate" [disabled]="generating()">Generate monthly periods</button>
      </form>
      <form (submit)="generateFy($event)" aria-label="Generate a fiscal year's monthly periods">
        <label for="period-generate-fy-year">Fiscal year (yyyy)</label>
        <input id="period-generate-fy-year" data-testid="period-generate-fy-year" type="text" inputmode="numeric" [value]="fyYear()" (input)="fyYear.set(value($event)); genError.set('')" />
        <button type="submit" data-testid="period-generate-fy" [disabled]="generating()">Generate fiscal year</button>
      </form>
      <form (submit)="generateQuarters($event)" aria-label="Generate a year's quarterly periods">
        <label for="period-generate-quarters-year">Quarters of year (yyyy)</label>
        <input id="period-generate-quarters-year" data-testid="period-generate-quarters-year" type="text" inputmode="numeric" [value]="quartersYear()" (input)="quartersYear.set(value($event)); genError.set('')" />
        <button type="submit" data-testid="period-generate-quarters" [disabled]="generating()">Generate quarters</button>
      </form>
      @if (generated() !== null) {
        <p role="status">Made <span data-testid="period-generated">{{ generated() }}</span></p>
      }
      @if (genError()) {
        <p role="alert" data-testid="period-generate-error">{{ genError() }}</p>
      }
      <app-import-openings />
      <app-rollover-year />
      <table data-testid="period-list">
        <caption>Periods and the due of the claims that count in each</caption>
        <thead>
          <tr>
            <th scope="col">Period</th>
            <th scope="col">From</th>
            <th scope="col">To</th>
            <th scope="col">Due total</th>
            <th scope="col">Closed</th>
            <th scope="col">Fiscal year</th>
            <th scope="col">Cap</th>
            <th scope="col">Locked</th>
            <th scope="col">Claims</th>
            <th scope="col"><span class="visually-hidden">Actions</span></th>
          </tr>
        </thead>
        <tbody>
          @for (p of periods.list(); track p.name) {
            <tr [attr.data-testid]="'period-row-' + p.name">
              <th scope="row" data-testid="period-name">{{ p.name }}</th>
              <td data-testid="period-from">{{ p.from }}</td>
              <td data-testid="period-to">{{ p.to }}</td>
              <td data-testid="period-due-total">{{ (dueTotals.periodShown(p)) | fig }}</td>
              <td data-testid="period-closed">{{ p.closed ? 'yes' : p.soft ? 'soft' : 'no' }}</td>
              <td data-testid="period-fy">{{ fiscalYear(p.from) }}</td>
              <td data-testid="period-cap">{{ (p.cap ?? '') | fig }}</td>
              <td data-testid="period-locked">{{ p.locked ? 'yes' : 'no' }}</td>
              <td data-testid="period-claims-count">{{ dueTotals.claimCountByPeriod().get(p.name) ?? 0 }}</td>
              <td>
                @if (!p.closed) {
                  <button
                    type="button"
                    data-testid="period-close"
                    [attr.aria-label]="'Close period ' + p.name"
                    [disabled]="closing() === p.name"
                    (click)="close(p.name)"
                  >
                    Close
                  </button>
                  <button
                    type="button"
                    data-testid="period-soft-close"
                    [attr.aria-label]="'Soft-close period ' + p.name"
                    [disabled]="closing() === p.name"
                    (click)="softClose(p.name)"
                  >
                    Soft close
                  </button>
                }
                <button
                  type="button"
                  data-testid="period-reopen"
                  [attr.aria-label]="'Reopen period ' + p.name"
                  [disabled]="closing() === p.name"
                  (click)="reopen(p.name)"
                >
                  Reopen
                </button>
                <button
                  type="button"
                  data-testid="period-lock"
                  [attr.aria-label]="'Lock period ' + p.name"
                  [disabled]="closing() === p.name"
                  (click)="lock(p.name)"
                >
                  Lock
                </button>
                <button
                  type="button"
                  data-testid="period-unlock"
                  [attr.aria-label]="'Unlock period ' + p.name"
                  [disabled]="closing() === p.name"
                  (click)="unlock(p.name)"
                >
                  Unlock
                </button>
                @if (rowError()?.name === p.name) {
                  <p role="alert" data-testid="period-error">{{ rowError()?.message }}</p>
                }
              </td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
})
export class PeriodPanel {
  protected readonly periods = inject(Periods);
  protected readonly dueTotals = inject(DueTotals);
  private readonly settings = inject(Settings);
  protected readonly fyYear = signal('');
  protected readonly quartersYear = signal('');
  protected readonly name = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly cap = signal('');
  protected readonly error = signal('');
  protected readonly busy = signal(false);
  protected readonly genFrom = signal('');
  protected readonly genTo = signal('');
  protected readonly genError = signal('');
  protected readonly generating = signal(false);
  protected readonly generated = signal<number | null>(null);
  protected readonly closing = signal<string | null>(null);
  protected readonly rowError = signal<{ name: string; message: string } | null>(null);

  protected async close(name: string): Promise<void> {
    if (this.closing()) return;
    this.rowError.set(null);
    this.closing.set(name);
    try {
      await this.periods.close(name);
    } catch (err) {
      this.rowError.set({ name, message: errorMessage(err, 'Could not close the period.') });
    } finally {
      this.closing.set(null);
    }
  }

  protected async softClose(name: string): Promise<void> {
    if (this.closing()) return;
    this.rowError.set(null);
    this.closing.set(name);
    try {
      await this.periods.softClose(name);
    } catch (err) {
      this.rowError.set({ name, message: errorMessage(err, 'Could not soft-close the period.') });
    } finally {
      this.closing.set(null);
    }
  }

  protected async reopen(name: string): Promise<void> {
    if (this.closing()) return;
    this.rowError.set(null);
    this.closing.set(name);
    try {
      await this.periods.reopen(name);
    } catch (err) {
      this.rowError.set({ name, message: errorMessage(err, 'Could not reopen the period.') });
    } finally {
      this.closing.set(null);
    }
  }

  protected lock(name: string): Promise<void> {
    return this.act(name, () => this.periods.lock(name), 'Could not lock the period.');
  }

  protected unlock(name: string): Promise<void> {
    return this.act(name, () => this.periods.unlock(name), 'Could not unlock the period.');
  }

  private async act(name: string, run: () => Promise<void>, fallback: string): Promise<void> {
    if (this.closing()) return;
    this.rowError.set(null);
    this.closing.set(name);
    try {
      await run();
    } catch (err) {
      this.rowError.set({ name, message: errorMessage(err, fallback) });
    } finally {
      this.closing.set(null);
    }
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async generate(e: Event): Promise<void> {
    e.preventDefault();
    if (this.generating()) return;
    this.genError.set('');
    this.generated.set(null);
    const from = this.genFrom().trim();
    const to = this.genTo().trim();
    if (from && to && to < from) {
      this.genError.set('The to-date must be on or after the from-date.');
      return;
    }
    this.generating.set(true);
    try {
      this.generated.set(await this.periods.generate(from, to));
    } catch (err) {
      this.genError.set(errorMessage(err, 'Could not generate the periods.'));
    } finally {
      this.generating.set(false);
    }
  }

  /** The fiscal year a from-date falls in; blank until the fiscal start month is read. */
  protected fiscalYear(from: string): string {
    const start = this.settings.fiscalStartMonth();
    return start === null ? '' : fiscalYearOf(from, start);
  }

  protected async generateFy(e: Event): Promise<void> {
    e.preventDefault();
    if (this.generating()) return;
    this.genError.set('');
    this.generated.set(null);
    const year = this.fyYear().trim();
    if (!/^\d{4}$/.test(year)) {
      this.genError.set('Enter a fiscal year as yyyy.');
      return;
    }
    this.generating.set(true);
    try {
      this.generated.set(await this.periods.generateFiscalYear(year));
    } catch (err) {
      this.genError.set(errorMessage(err, 'Could not generate the fiscal year.'));
    } finally {
      this.generating.set(false);
    }
  }

  protected async generateQuarters(e: Event): Promise<void> {
    e.preventDefault();
    if (this.generating()) return;
    this.genError.set('');
    this.generated.set(null);
    const year = this.quartersYear().trim();
    if (!/^\d{4}$/.test(year)) {
      this.genError.set('Enter a year as yyyy.');
      return;
    }
    this.generating.set(true);
    try {
      this.generated.set(await this.periods.generateQuarters(year));
    } catch (err) {
      this.genError.set(errorMessage(err, 'Could not generate the quarters.'));
    } finally {
      this.generating.set(false);
    }
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const name = this.name().trim();
    const from = this.from().trim();
    const to = this.to().trim();
    if (!name) {
      this.error.set('Enter a name.');
      return;
    }
    if (!from || !to) {
      this.error.set('Enter a from-date and a to-date.');
      return;
    }
    if (from > to) {
      this.error.set('The from-date must be on or before the to-date.');
      return;
    }
    const cap = this.cap().trim();
    if (cap && (!/^\d+$/.test(cap) || Number(cap) < 1)) {
      this.error.set('Enter a cap as a whole number of at least 1, or leave it blank.');
      return;
    }
    this.busy.set(true);
    try {
      await this.periods.add(name, from, to, cap);
      this.name.set('');
      this.cap.set('');
      this.from.set('');
      this.to.set('');
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not add the period.'));
    } finally {
      this.busy.set(false);
    }
  }
}
