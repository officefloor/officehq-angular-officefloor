import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { SheetStore } from '../../core/sheet-store';

const DATE = /^\d{4}-\d{2}-\d{2}$/;

// The sheet's periods, each with the due-total of the counting claims dated in it (fixed once it is
// closed), whether it is closed, a button that closes it, one that soft-closes it (figures fixed, claims still changeable) one that reopens it (stewards only), whether it is locked with buttons that lock and unlock it (stewards only; a locked period cannot be reopened), and a form that adds one.
@Component({
  selector: 'app-periods',
  template: `
    <section aria-label="Periods">
      <h2>Periods</h2>
      <table>
        <caption>Periods and their due-totals</caption>
        <thead>
          <tr>
            <th scope="col">Period</th>
            <th scope="col">From</th>
            <th scope="col">To</th>
            <th scope="col">Due-total</th>
            <th scope="col">Closed</th>
            <th scope="col">Fiscal year</th>
            <th scope="col">Open-claim cap</th>
            <th scope="col">Locked</th>
            <th scope="col">Claims</th>
            <th scope="col">Actions</th>
          </tr>
        </thead>
        <tbody>
          @for (p of periods(); track p.name) {
            <tr [attr.data-testid]="'period-row-' + p.name">
              <th scope="row" data-testid="period-name">{{ p.name }}</th>
              <td data-testid="period-from">{{ p.from }}</td>
              <td data-testid="period-to">{{ p.to }}</td>
              <td data-testid="period-due-total">{{ p.dueTotal }}</td>
              <td data-testid="period-closed">{{ p.closed }}</td>
              <td data-testid="period-fy">{{ p.fy }}</td>
              <td data-testid="period-cap">{{ p.cap }}</td>
              <td data-testid="period-locked">{{ p.locked }}</td>
              <td data-testid="period-claims-count">{{ p.claimsCount }}</td>
              <td>
                @if (p.closed !== 'yes') {
                  <button
                    type="button"
                    data-testid="period-close"
                    [attr.aria-label]="'Close period ' + p.name"
                    (click)="close(p.name)"
                  >
                    Close
                  </button>
                }
                <button
                  type="button"
                  data-testid="period-soft-close"
                  [attr.aria-label]="'Soft-close period ' + p.name"
                  (click)="softClose(p.name)"
                >
                  Soft-close
                </button>
                <button
                  type="button"
                  data-testid="period-reopen"
                  [attr.aria-label]="'Reopen period ' + p.name"
                  (click)="reopen(p.name)"
                >
                  Reopen
                </button>
                <button
                  type="button"
                  data-testid="period-lock"
                  [attr.aria-label]="'Lock period ' + p.name"
                  (click)="lock(p.name)"
                >
                  Lock
                </button>
                <button
                  type="button"
                  data-testid="period-unlock"
                  [attr.aria-label]="'Unlock period ' + p.name"
                  (click)="unlock(p.name)"
                >
                  Unlock
                </button>
                @if (rowErrors()[p.name]; as rowError) {
                  <p role="alert" data-testid="period-error">{{ rowError }}</p>
                }
              </td>
            </tr>
          }
        </tbody>
      </table>
      <form (submit)="submit($event)" aria-label="Add period">
        <label for="period-form-name">Name</label>
        <input
          id="period-form-name"
          data-testid="period-form-name"
          [value]="name()"
          (input)="onName($event)"
        />
        <label for="period-form-from">From</label>
        <input
          id="period-form-from"
          type="date"
          data-testid="period-form-from"
          [value]="from()"
          (input)="onFrom($event)"
        />
        <label for="period-form-to">To</label>
        <input
          id="period-form-to"
          type="date"
          data-testid="period-form-to"
          [value]="to()"
          (input)="onTo($event)"
        />
        <label for="period-form-cap">Open-claim cap per person (blank for none)</label>
        <input
          id="period-form-cap"
          inputmode="numeric"
          data-testid="period-form-cap"
          [value]="cap()"
          (input)="onCap($event)"
        />
        <button type="submit" data-testid="period-form-submit">Add period</button>
        @if (error()) {
          <p role="alert" data-testid="period-form-error">{{ error() }}</p>
        }
      </form>
      <form (submit)="generate($event)" aria-label="Generate monthly periods">
        <label for="period-generate-from">Generate from</label>
        <input
          id="period-generate-from"
          type="date"
          data-testid="period-generate-from"
          [value]="genFrom()"
          (input)="onGenFrom($event)"
        />
        <label for="period-generate-to">Generate to</label>
        <input
          id="period-generate-to"
          type="date"
          data-testid="period-generate-to"
          [value]="genTo()"
          (input)="onGenTo($event)"
        />
        <button type="submit" data-testid="period-generate">Generate monthly periods</button>
        <label for="period-generate-fy-year">Fiscal year (yyyy)</label>
        <input
          id="period-generate-fy-year"
          data-testid="period-generate-fy-year"
          inputmode="numeric"
          [value]="genYear()"
          (input)="onGenYear($event)"
        />
        <button type="button" data-testid="period-generate-fy" (click)="generateFy()">
          Generate fiscal year
        </button>
        <label for="period-generate-quarters-year">Quarters of year (yyyy)</label>
        <input
          id="period-generate-quarters-year"
          data-testid="period-generate-quarters-year"
          inputmode="numeric"
          [value]="genQuarterYear()"
          (input)="onGenQuarterYear($event)"
        />
        <button type="button" data-testid="period-generate-quarters" (click)="generateQuarters()">
          Generate quarters
        </button>
        @if (generated() !== null) {
          <p role="status">Made <span data-testid="period-generated">{{ generated() }}</span></p>
        }
        @if (genError()) {
          <p role="alert" data-testid="period-generate-error">{{ genError() }}</p>
        }
      </form>
      <form aria-label="Roll the year over" (submit)="rollover($event)">
        <label for="rollover-year">Roll over fiscal year (yyyy)</label>
        <input
          id="rollover-year"
          data-testid="rollover-year"
          inputmode="numeric"
          [value]="rollYear()"
          (input)="onRollYear($event)"
        />
        <button type="submit" data-testid="rollover">Roll the year over</button>
        <button type="button" data-testid="rollover-undo" (click)="undoRollover()">Undo the last rollover</button>
        @if (rolled() !== null) {
          <p role="status">Made <span data-testid="rollover-made">{{ rolled() }}</span></p>
        }
        @if (rollError()) {
          <p role="alert" data-testid="rollover-error">{{ rollError() }}</p>
        }
      </form>
    </section>
  `,
})
export class Periods {
  private readonly sheets = inject(SheetStore);
  protected readonly periods = computed(() => this.sheets.current()?.periods ?? []);
  protected readonly name = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly cap = signal('');
  protected readonly error = signal('');
  protected readonly genFrom = signal('');
  protected readonly genTo = signal('');
  protected readonly genYear = signal('');
  protected readonly genQuarterYear = signal('');
  /** How many periods the last generate made; null while one runs or before any. */
  protected readonly generated = signal<number | null>(null);
  protected readonly genError = signal('');
  private genBusy = false;
  protected readonly rollYear = signal('');
  /** How many periods the last rollover made; null while one runs or before any. */
  protected readonly rolled = signal<number | null>(null);
  protected readonly rollError = signal('');
  private rollBusy = false;
  /** Each period's last refused action, by name; cleared when its next action is taken. */
  protected readonly rowErrors = signal<Record<string, string>>({});
  /** A submit is waiting for its answer: another submit meanwhile is ignored. */
  private busy = false;
  private readonly sheetId = computed(() => this.sheets.current()?.id ?? '');

  constructor() {
    // A different sheet empties the form.
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.name.set('');
        this.from.set('');
        this.to.set('');
        this.cap.set('');
        this.error.set('');
        this.rowErrors.set({});
        this.genFrom.set('');
        this.genTo.set('');
        this.genYear.set('');
        this.genQuarterYear.set('');
        this.generated.set(null);
        this.genError.set('');
        this.rollYear.set('');
        this.rolled.set(null);
        this.rollError.set('');
      });
    });
  }

  protected onName(e: Event): void {
    this.name.set((e.target as HTMLInputElement).value);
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

  protected onCap(e: Event): void {
    this.cap.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected onGenFrom(e: Event): void {
    this.genFrom.set((e.target as HTMLInputElement).value);
    this.genError.set('');
  }

  protected onGenTo(e: Event): void {
    this.genTo.set((e.target as HTMLInputElement).value);
    this.genError.set('');
  }

  protected onGenYear(e: Event): void {
    this.genYear.set((e.target as HTMLInputElement).value);
    this.genError.set('');
  }

  protected onRollYear(e: Event): void {
    this.rollYear.set((e.target as HTMLInputElement).value);
    this.rollError.set('');
  }

  /** Roll the fiscal year over: the next year's periods are made and open figures carried into it. */
  protected async rollover(e: Event): Promise<void> {
    e.preventDefault();
    if (this.rollBusy) return;
    this.rollBusy = true;
    this.rolled.set(null);
    this.rollError.set('');
    try {
      const year = this.rollYear().trim();
      if (!/^\d{4}$/.test(year)) {
        this.rollError.set('The fiscal year must be a year (yyyy).');
        return;
      }
      const result = await this.sheets.rollover(year);
      this.rolled.set(result.made);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.rollError.set(reason || 'The year could not be rolled over.');
    } finally {
      this.rollBusy = false;
    }
  }

  /** Undo the last rollover; a refusal shows in the rollover's error. */
  protected async undoRollover(): Promise<void> {
    if (this.rollBusy) return;
    this.rollBusy = true;
    this.rolled.set(null);
    this.rollError.set('');
    try {
      await this.sheets.undoRollover();
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.rollError.set(reason || 'The rollover could not be undone.');
    } finally {
      this.rollBusy = false;
    }
  }

  protected onGenQuarterYear(e: Event): void {
    this.genQuarterYear.set((e.target as HTMLInputElement).value);
    this.genError.set('');
  }

  /** Generate the year's four calendar quarters; the count shows in the same place as a generate's. */
  protected async generateQuarters(): Promise<void> {
    if (this.genBusy) return;
    this.genBusy = true;
    this.generated.set(null);
    this.genError.set('');
    try {
      const year = this.genQuarterYear().trim();
      if (!/^\d{4}$/.test(year)) {
        this.genError.set('The year must be a year (yyyy).');
        return;
      }
      const result = await this.sheets.generateQuarters(year);
      this.generated.set(result.made);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.genError.set(reason || 'The quarters could not be generated.');
    } finally {
      this.genBusy = false;
    }
  }

  /** Generate the fiscal year's twelve monthly periods; the count shows in the same place as a generate's. */
  protected async generateFy(): Promise<void> {
    if (this.genBusy) return;
    this.genBusy = true;
    this.generated.set(null);
    this.genError.set('');
    try {
      const year = this.genYear().trim();
      if (!/^\d{4}$/.test(year)) {
        this.genError.set('The fiscal year must be a year (yyyy).');
        return;
      }
      const result = await this.sheets.generateFiscalYear(year);
      this.generated.set(result.made);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.genError.set(reason || 'The fiscal year could not be generated.');
    } finally {
      this.genBusy = false;
    }
  }

  protected async generate(e: Event): Promise<void> {
    e.preventDefault();
    if (this.genBusy) return;
    this.genBusy = true;
    // the old count goes as soon as the button is pressed, so two equal results are told apart
    this.generated.set(null);
    this.genError.set('');
    try {
      const from = this.genFrom().trim();
      const to = this.genTo().trim();
      if ((from !== '' && !DATE.test(from)) || (to !== '' && !DATE.test(to))) {
        this.genError.set('The from and to dates must be real dates (yyyy-mm-dd).');
        return;
      }
      if (from !== '' && to !== '' && to < from) {
        this.genError.set('The to-date must be on or after the from-date.');
        return;
      }
      const result = await this.sheets.generatePeriods(from, to);
      this.generated.set(result.made);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.genError.set(reason || 'The periods could not be generated.');
    } finally {
      this.genBusy = false;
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

  protected async close(name: string): Promise<void> {
    this.setRowError(name, '');
    try {
      await this.sheets.closePeriod(name);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(name, reason || 'The period could not be closed.');
    }
  }

  protected async softClose(name: string): Promise<void> {
    this.setRowError(name, '');
    try {
      await this.sheets.softClosePeriod(name);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(name, reason || 'The period could not be soft-closed.');
    }
  }

  protected async reopen(name: string): Promise<void> {
    this.setRowError(name, '');
    try {
      await this.sheets.reopenPeriod(name);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(name, reason || 'The period could not be reopened.');
    }
  }

  protected async lock(name: string): Promise<void> {
    this.setRowError(name, '');
    try {
      await this.sheets.lockPeriod(name);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(name, reason || 'The period could not be locked.');
    }
  }

  protected async unlock(name: string): Promise<void> {
    this.setRowError(name, '');
    try {
      await this.sheets.unlockPeriod(name);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(name, reason || 'The period could not be unlocked.');
    }
  }

  private setRowError(name: string, message: string): void {
    this.rowErrors.update((all) => {
      const next = { ...all };
      if (message) next[name] = message;
      else delete next[name];
      return next;
    });
  }

  private async save(): Promise<void> {
    this.error.set('');
    const name = this.name().trim();
    if (name === '') {
      this.error.set('Type a name for the period.');
      return;
    }
    const from = this.from().trim();
    const to = this.to().trim();
    if (!DATE.test(from) || !DATE.test(to)) {
      this.error.set('The from and to dates must be real dates (yyyy-mm-dd).');
      return;
    }
    if (from > to) {
      this.error.set('The from-date must be on or before the to-date.');
      return;
    }
    const cap = this.cap().trim();
    if (cap !== '' && (!/^[0-9]{1,6}$/.test(cap) || Number(cap) < 1)) {
      this.error.set('The cap must be a whole number of at least 1, or blank for none.');
      return;
    }
    try {
      await this.sheets.addPeriod({ name, from, to, cap });
      this.name.set('');
      this.from.set('');
      this.to.set('');
      this.cap.set('');
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.error.set(reason || 'The period could not be added.');
    }
  }
}
