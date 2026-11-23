import { HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject, input, signal } from '@angular/core';
import { Session } from '../../core/session';
import { SheetService } from '../../core/sheet.service';
import { PeriodsService, fiscalYearOf } from '../../core/periods.service';
import { SettingsService } from '../../core/settings.service';

const DATE = /^\d{4}-\d{2}-\d{2}$/;

// The periods on the loaded sheet: a form to add one and the list by from-date, each with the
// due-total of the claims that count dated in it. Re-reads the periods whenever the sheet is (re)loaded.
@Component({
  selector: 'app-periods',
  template: `
    <section aria-labelledby="periods-heading">
      <h2 id="periods-heading">Periods</h2>
      <form (submit)="submit($event)" aria-label="Period">
        <label for="period-form-name">Name</label>
        <input
          id="period-form-name"
          data-testid="period-form-name"
          [value]="name()"
          (input)="name.set(value($event)); error.set(null)"
        />
        <label for="period-form-from">From</label>
        <input
          id="period-form-from"
          type="date"
          data-testid="period-form-from"
          [value]="from()"
          (input)="from.set(value($event)); error.set(null)"
        />
        <label for="period-form-to">To</label>
        <input
          id="period-form-to"
          type="date"
          data-testid="period-form-to"
          [value]="to()"
          (input)="to.set(value($event)); error.set(null)"
        />
        <label for="period-form-cap">Open-claim cap</label>
        <input
          id="period-form-cap"
          data-testid="period-form-cap"
          inputmode="numeric"
          [value]="cap()"
          (input)="cap.set(value($event)); error.set(null)"
        />
        <button type="submit" data-testid="period-form-submit">Add period</button>
      </form>
      @if (error(); as err) {
        <p role="alert" data-testid="period-form-error">{{ err }}</p>
      }
      <form (submit)="generate($event)" aria-label="Generate monthly periods">
        <label for="period-generate-from">Generate from</label>
        <input
          id="period-generate-from"
          type="date"
          data-testid="period-generate-from"
          [value]="genFrom()"
          (input)="genFrom.set(value($event)); genError.set(null)"
        />
        <label for="period-generate-to">Generate to</label>
        <input
          id="period-generate-to"
          type="date"
          data-testid="period-generate-to"
          [value]="genTo()"
          (input)="genTo.set(value($event)); genError.set(null)"
        />
        <button type="submit" data-testid="period-generate">Generate monthly periods</button>
        @if (generated() !== null) {
          <span role="status">Made <span data-testid="period-generated">{{ generated() }}</span></span>
        }
      </form>
      <form (submit)="generateFy($event)" aria-label="Generate a fiscal year's periods">
        <label for="period-generate-fy-year">Fiscal year</label>
        <input
          id="period-generate-fy-year"
          data-testid="period-generate-fy-year"
          inputmode="numeric"
          [value]="fyYear()"
          (input)="fyYear.set(value($event)); genError.set(null)"
        />
        <button type="submit" data-testid="period-generate-fy">Generate fiscal year</button>
      </form>
      <form (submit)="generateQuarters($event)" aria-label="Generate a year's quarterly periods">
        <label for="period-generate-quarters-year">Quarters of year</label>
        <input
          id="period-generate-quarters-year"
          data-testid="period-generate-quarters-year"
          inputmode="numeric"
          [value]="quartersYear()"
          (input)="quartersYear.set(value($event)); genError.set(null)"
        />
        <button type="submit" data-testid="period-generate-quarters">Generate quarters</button>
      </form>
      @if (genError(); as err) {
        <p role="alert" data-testid="period-generate-error">{{ err }}</p>
      }
      <form (submit)="rollover($event)" aria-label="Roll a fiscal year over">
        <label for="rollover-year">Roll over fiscal year</label>
        <input
          id="rollover-year"
          data-testid="rollover-year"
          inputmode="numeric"
          [value]="rolloverYear()"
          (input)="rolloverYear.set(value($event)); rolloverError.set(null)"
        />
        <button type="submit" data-testid="rollover" [disabled]="rolloverBusy()">Roll over</button>
        <button type="button" data-testid="rollover-undo" [disabled]="rolloverBusy()" (click)="rolloverUndo()">
          Undo last rollover
        </button>
        @if (rolloverMade() !== null) {
          <span role="status">Made <span data-testid="rollover-made">{{ rolloverMade() }}</span></span>
        }
      </form>
      @if (rolloverError(); as err) {
        <p role="alert" data-testid="rollover-error">{{ err }}</p>
      }
      <form (submit)="importOpenings($event)" aria-label="Paste opening balances">
        <label for="opening-import">Opening balances (one per line: name,period,amount)</label>
        <textarea
          id="opening-import"
          data-testid="opening-import"
          rows="3"
          [value]="openingText()"
          (input)="openingText.set(value($event)); openingError.set(null)"
        ></textarea>
        <button type="submit" data-testid="opening-import-submit" [disabled]="openingBusy()">Paste opening balances</button>
        @if (openingDone() !== null) {
          <span role="status">Went through <strong data-testid="opening-import-done">{{ openingDone() }}</strong></span>
        }
      </form>
      @if (openingError(); as err) {
        <p role="alert" data-testid="opening-error">{{ err }}</p>
      }
      @if (listError(); as err) {
        <p role="alert" data-testid="periods-error">{{ err }}</p>
      }
      <table data-testid="periods-list">
        <thead>
          <tr>
            <th scope="col">Name</th>
            <th scope="col">From</th>
            <th scope="col">To</th>
            <th scope="col">Due</th>
            <th scope="col">Closed</th>
            <th scope="col">Fiscal year</th>
            <th scope="col">Cap</th>
            <th scope="col">Locked</th>
            <th scope="col">Claims</th>
            <th scope="col">Actions</th>
          </tr>
        </thead>
        <tbody>
          @for (p of periods.periods(); track p.name) {
            <tr [attr.data-testid]="'period-row-' + p.name">
              <td data-testid="period-name">{{ p.name }}</td>
              <td data-testid="period-from">{{ p.from }}</td>
              <td data-testid="period-to">{{ p.to }}</td>
              <td data-testid="period-due-total">
                {{ dueTotals().get(p.name) ?? '0.00' }}
              </td>
              <td data-testid="period-closed">{{ p.closed ? 'yes' : p.soft ? 'soft' : 'no' }}</td>
              <td data-testid="period-fy">{{ fy(p.from) }}</td>
              <td data-testid="period-cap">{{ p.cap ?? '' }}</td>
              <td data-testid="period-locked">{{ p.locked ? 'yes' : 'no' }}</td>
              <td data-testid="period-claims-count">{{ claimCounts().get(p.name) ?? 0 }}</td>
              <td>
                @if (!p.closed) {
                  <button
                    type="button"
                    data-testid="period-close"
                    [attr.aria-label]="'Close period ' + p.name"
                    (click)="close(p.name)"
                  >
                    Close
                  </button>
                  <button
                    type="button"
                    data-testid="period-soft-close"
                    [attr.aria-label]="'Soft-close period ' + p.name"
                    (click)="softClose(p.name)"
                  >
                    Soft close
                  </button>
                }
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
                  (click)="setLocked(p.name, true)"
                >
                  Lock
                </button>
                <button
                  type="button"
                  data-testid="period-unlock"
                  [attr.aria-label]="'Unlock period ' + p.name"
                  (click)="setLocked(p.name, false)"
                >
                  Unlock
                </button>
                @if (rowError()?.name === p.name) {
                  <span role="alert" data-testid="period-error">{{ rowError()?.message }}</span>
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
  private readonly sheets = inject(SheetService);
  protected readonly periods = inject(PeriodsService);
  private readonly settings = inject(SettingsService);

  /** Each period's due-total (two decimals), by name: the sum of the people's figures for it. */
  readonly dueTotals = input<ReadonlyMap<string, string>>(new Map());
  /** Each period's claim count, by name: its claims, VOID and DELETED left out. */
  readonly claimCounts = input<ReadonlyMap<string, number>>(new Map());

  protected readonly name = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly cap = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly listError = signal<string | null>(null);
  /** The error of the last action taken on a period's row, shown on that row. */
  protected readonly rowError = signal<{ name: string; message: string } | null>(null);
  protected readonly genFrom = signal('');
  protected readonly genTo = signal('');
  protected readonly fyYear = signal('');
  protected readonly quartersYear = signal('');
  protected readonly genError = signal<string | null>(null);
  /** How many periods the last generate made; null while one runs or before any. */
  protected readonly generated = signal<number | null>(null);
  private generating = false;
  protected readonly openingText = signal('');
  /** How many lines the last opening-balance paste took; null while one runs or before any. */
  protected readonly openingDone = signal<number | null>(null);
  protected readonly openingError = signal<string | null>(null);
  protected readonly openingBusy = signal(false);
  protected readonly rolloverYear = signal('');
  /** How many periods the last rollover made; null while one runs or before any. */
  protected readonly rolloverMade = signal<number | null>(null);
  protected readonly rolloverError = signal<string | null>(null);
  protected readonly rolloverBusy = signal(false);
  private closing = false;
  /** A submit is waiting for the store: a second one is ignored, so one record is stored. */
  private submitting = false;

  constructor() {
    effect(() => {
      const sheet = this.sheets.current();
      this.error.set(null);
      this.listError.set(null);
      this.rowError.set(null);
      this.genError.set(null);
      this.generated.set(null);
      this.openingDone.set(null);
      this.openingError.set(null);
      this.rolloverMade.set(null);
      this.rolloverError.set(null);
      if (sheet) {
        this.periods.reload(sheet.id).catch(() => this.listError.set('The periods could not be loaded.'));
      }
    });
  }

  /** Paste opening balances: one per line of name,period,amount; one refused line changes nothing. */
  protected async importOpenings(event: Event): Promise<void> {
    event.preventDefault();
    if (this.openingBusy()) return;
    this.openingDone.set(null);
    this.openingError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.openingError.set('Load a sheet first.');
      return;
    }
    this.openingBusy.set(true);
    try {
      const n = await this.periods.importOpenings(sheet.id, user, this.openingText());
      this.openingDone.set(n);
      this.openingText.set('');
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.openingError.set(msg ?? 'The opening balances could not be pasted.');
    } finally {
      this.openingBusy.set(false);
    }
  }

  /** Roll a fiscal year over: the next year's periods are made and each person's open figure carried into it. */
  protected async rollover(event: Event): Promise<void> {
    event.preventDefault();
    if (this.rolloverBusy()) return;
    this.rolloverMade.set(null);
    this.rolloverError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rolloverError.set('Load a sheet first.');
      return;
    }
    const year = this.rolloverYear().trim();
    if (!/^\d{4}$/.test(year)) {
      this.rolloverError.set('Type a fiscal year (yyyy).');
      return;
    }
    this.rolloverBusy.set(true);
    try {
      this.rolloverMade.set(await this.periods.rollover(sheet.id, user, year));
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rolloverError.set(msg ?? 'The year could not be rolled over.');
    } finally {
      this.rolloverBusy.set(false);
    }
  }

  /** Undo the last rollover: the periods it made are removed and the openings it set taken back. */
  protected async rolloverUndo(): Promise<void> {
    if (this.rolloverBusy()) return;
    this.rolloverError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rolloverError.set('Load a sheet first.');
      return;
    }
    this.rolloverBusy.set(true);
    try {
      await this.periods.rolloverUndo(sheet.id, user);
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rolloverError.set(msg ?? 'The rollover could not be undone.');
    } finally {
      this.rolloverBusy.set(false);
    }
  }

  /** Close a period: its due-total is fixed as it stands now. */
  protected async close(name: string): Promise<void> {
    if (this.closing) return;
    this.rowError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ name, message: 'Load a sheet first.' });
      return;
    }
    this.closing = true;
    try {
      await this.periods.close(sheet.id, user, name);
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ name, message: msg ?? 'The period could not be closed.' });
    } finally {
      this.closing = false;
    }
  }

  /** Soft-close a period: its figures are fixed as they stand now, but its claims can still change. */
  protected async softClose(name: string): Promise<void> {
    if (this.closing) return;
    this.rowError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ name, message: 'Load a sheet first.' });
      return;
    }
    this.closing = true;
    try {
      await this.periods.softClose(sheet.id, user, name);
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ name, message: msg ?? 'The period could not be soft-closed.' });
    } finally {
      this.closing = false;
    }
  }

  /** Reopen a closed period (steward only): its due-total is live again. */
  protected async reopen(name: string): Promise<void> {
    if (this.closing) return;
    this.rowError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ name, message: 'Load a sheet first.' });
      return;
    }
    this.closing = true;
    try {
      await this.periods.reopen(sheet.id, user, name);
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ name, message: msg ?? 'The period could not be reopened.' });
    } finally {
      this.closing = false;
    }
  }

  /** Lock (or unlock) a period (steward only): a locked period cannot be reopened. */
  protected async setLocked(name: string, lock: boolean): Promise<void> {
    if (this.closing) return;
    this.rowError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ name, message: 'Load a sheet first.' });
      return;
    }
    this.closing = true;
    try {
      await (lock ? this.periods.lock(sheet.id, user, name) : this.periods.unlock(sheet.id, user, name));
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ name, message: msg ?? `The period could not be ${lock ? 'locked' : 'unlocked'}.` });
    } finally {
      this.closing = false;
    }
  }

  /** Generate one yyyy-mm period per calendar month between the two dates, showing how many were made. */
  protected async generate(event: Event): Promise<void> {
    event.preventDefault();
    if (this.generating) return;
    this.genError.set(null);
    this.generated.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.genError.set('Load a sheet first.');
      return;
    }
    const from = this.genFrom().trim() || sheet.realToday;
    const to = this.genTo().trim() || sheet.realToday;
    if (!DATE.test(from) || !DATE.test(to)) {
      this.genError.set('Pick a from-date and a to-date.');
      return;
    }
    if (to < from) {
      this.genError.set('The to-date must not be before the from-date.');
      return;
    }
    this.generating = true;
    try {
      this.generated.set(await this.periods.generate(sheet.id, user, from, to));
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.genError.set(msg ?? 'The periods could not be generated.');
    } finally {
      this.generating = false;
    }
  }

  /** The fiscal year a from-date falls in, by the sheet's fiscal start month. */
  protected fy(from: string): string {
    return fiscalYearOf(from, this.settings.fiscalStartMonth());
  }

  /** Generate the four calendar quarters of a year, showing how many were made. */
  protected async generateQuarters(event: Event): Promise<void> {
    event.preventDefault();
    if (this.generating) return;
    this.genError.set(null);
    this.generated.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.genError.set('Load a sheet first.');
      return;
    }
    const year = this.quartersYear().trim();
    if (!/^\d{4}$/.test(year)) {
      this.genError.set('Type a year (yyyy).');
      return;
    }
    this.generating = true;
    try {
      this.generated.set(await this.periods.generateQuarters(sheet.id, user, year));
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.genError.set(msg ?? 'The quarters could not be generated.');
    } finally {
      this.generating = false;
    }
  }

  /** Generate the fiscal year's twelve monthly periods, showing how many were made. */
  protected async generateFy(event: Event): Promise<void> {
    event.preventDefault();
    if (this.generating) return;
    this.genError.set(null);
    this.generated.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.genError.set('Load a sheet first.');
      return;
    }
    const year = this.fyYear().trim();
    if (!/^\d{4}$/.test(year)) {
      this.genError.set('Type a fiscal year (yyyy).');
      return;
    }
    this.generating = true;
    try {
      this.generated.set(await this.periods.generateFy(sheet.id, user, year));
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.genError.set(msg ?? 'The fiscal year could not be generated.');
    } finally {
      this.generating = false;
    }
  }

  protected value(event: Event): string {
    return (event.target as HTMLInputElement).value;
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
    const name = this.name().trim();
    if (!name) {
      this.error.set('Type a name.');
      return;
    }
    const from = this.from().trim() || sheet.realToday;
    const to = this.to().trim();
    if (!DATE.test(from) || !DATE.test(to)) {
      this.error.set('Pick a from-date and a to-date.');
      return;
    }
    if (from > to) {
      this.error.set('The from-date must be on or before the to-date.');
      return;
    }
    const cap = this.cap().trim();
    if (cap && (!/^\d{1,9}$/.test(cap) || Number(cap) < 1)) {
      this.error.set('The cap must be a whole number of 1 or more, or blank.');
      return;
    }
    const others = this.periods.periods();
    if (others.some((p) => p.name === name)) {
      this.error.set(`A period named ${name} is already on the sheet.`);
      return;
    }
    if (others.some((p) => p.from <= to && from <= p.to)) {
      this.error.set('The period overlaps another period.');
      return;
    }
    this.submitting = true;
    try {
      await this.periods.add(sheet.id, user, name, from, to, cap);
      this.name.set('');
      this.cap.set('');
      this.from.set('');
      this.to.set('');
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.error.set(msg ?? 'The period could not be added.');
    } finally {
      this.submitting = false;
    }
  }
}
