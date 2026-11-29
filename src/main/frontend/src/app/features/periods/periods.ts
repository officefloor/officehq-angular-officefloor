import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, inject, input, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

export interface Period {
  /** Unique on the sheet. */
  name: string;
  /** yyyy-mm-dd, inclusive. */
  from: string;
  /** yyyy-mm-dd, inclusive. */
  to: string;
  /** Closed: its due-total is fixed and claims dated inside it cannot change. */
  closed: boolean;
  /** The due-total fixed when it was closed (two decimals); null while open. */
  closedTotal: string | null;
  /** Each person's due-total fixed when it was closed (two decimals), by person id; empty while open. */
  personTotals: Record<string, string>;
  /** Each person's carried figure fixed when it was closed or soft-closed (two decimals), by person id; empty while open. */
  personCarried?: Record<string, string>;
  /** Each person's opening balance for it (two decimals), by person id: part of their live carried figure. */
  personOpening?: Record<string, string>;
  /** Soft-closed: its due-total and each person's are fixed, but claims dated inside it can still change. */
  soft: boolean;
  /** The most OPEN or PENDING claims one person may have in it; null for no cap. */
  cap?: number | null;
  /** Locked by a steward: it cannot be reopened. */
  locked?: boolean;
  /** Its place in the order the sheet's periods were added (larger is later); null or absent when not read from the store. */
  added?: number | null;
}

/** The fiscal year (FY<yyyy>, by the calendar year its first day falls in) a date (yyyy-mm-dd) falls in. */
export function fiscalYearOf(date: string, startMonth: number): string {
  const year = Number(date.slice(0, 4));
  const month = Number(date.slice(5, 7));
  return `FY${month >= startMonth ? year : year - 1}`;
}

/** The period whose dates (inclusive) contain a date (yyyy-mm-dd), or null when none does. */
export function periodOf(periods: readonly Period[], date: string): Period | null {
  return periods.find((p) => p.from <= date && date <= p.to) ?? null;
}

// The sheet's periods: a form to add one, and each period with the due-total of its claims that count.
@Component({
  selector: 'app-periods',
  template: `
    <section aria-labelledby="periods-heading">
      <h2 id="periods-heading">Periods</h2>
      <form aria-label="Period" (submit)="submit($event)">
        <label for="period-form-name">Name</label>
        <input
          id="period-form-name"
          data-testid="period-form-name"
          [value]="name()"
          (input)="name.set(inputValue($event)); error.set(null)"
        />
        <label for="period-form-from">From</label>
        <input
          id="period-form-from"
          type="date"
          data-testid="period-form-from"
          [value]="from()"
          (input)="from.set(inputValue($event)); error.set(null)"
        />
        <label for="period-form-to">To</label>
        <input
          id="period-form-to"
          type="date"
          data-testid="period-form-to"
          [value]="to()"
          (input)="to.set(inputValue($event)); error.set(null)"
        />
        <label for="period-form-cap">Open claims cap per person</label>
        <input
          id="period-form-cap"
          data-testid="period-form-cap"
          inputmode="numeric"
          [value]="cap()"
          (input)="cap.set(inputValue($event)); error.set(null)"
        />
        <button type="submit" data-testid="period-form-submit" [disabled]="busy()">Add period</button>
        @if (error(); as err) {
          <p role="alert" data-testid="period-form-error">{{ err }}</p>
        }
      </form>
      <form aria-label="Generate monthly periods" (submit)="generate($event)">
        <label for="period-generate-from">Generate from</label>
        <input
          id="period-generate-from"
          type="date"
          data-testid="period-generate-from"
          [value]="genFrom()"
          (input)="genFrom.set(inputValue($event)); genError.set(null)"
        />
        <label for="period-generate-to">to</label>
        <input
          id="period-generate-to"
          type="date"
          data-testid="period-generate-to"
          [value]="genTo()"
          (input)="genTo.set(inputValue($event)); genError.set(null)"
        />
        <button type="submit" data-testid="period-generate" [disabled]="generating()">Generate monthly periods</button>
        @if (generated() !== null) {
          <p role="status">Made <span data-testid="period-generated">{{ generated() }}</span></p>
        }
      </form>
      <form aria-label="Generate a fiscal year's monthly periods" (submit)="generateFy($event)">
        <label for="period-generate-fy-year">Fiscal year (yyyy)</label>
        <input
          id="period-generate-fy-year"
          data-testid="period-generate-fy-year"
          inputmode="numeric"
          [value]="fyYear()"
          (input)="fyYear.set(inputValue($event)); genError.set(null)"
        />
        <button type="submit" data-testid="period-generate-fy" [disabled]="generating()">Generate fiscal year</button>
      </form>
      <form aria-label="Generate a year's calendar quarters" (submit)="generateQuarters($event)">
        <label for="period-generate-quarters-year">Quarters of year (yyyy)</label>
        <input
          id="period-generate-quarters-year"
          data-testid="period-generate-quarters-year"
          inputmode="numeric"
          [value]="quartersYear()"
          (input)="quartersYear.set(inputValue($event)); genError.set(null)"
        />
        <button type="submit" data-testid="period-generate-quarters" [disabled]="generating()">Generate quarters</button>
        @if (genError(); as err) {
          <p role="alert" data-testid="period-generate-error">{{ err }}</p>
        }
      </form>
      <form aria-label="Roll the year over" (submit)="rollover($event)">
        <label for="rollover-year">Roll over fiscal year (yyyy)</label>
        <input
          id="rollover-year"
          data-testid="rollover-year"
          inputmode="numeric"
          [value]="rollYear()"
          (input)="rollYear.set(inputValue($event)); rollError.set(null)"
        />
        <button type="submit" data-testid="rollover" [disabled]="rolling()">Roll year over</button>
        <button type="button" data-testid="rollover-undo" [disabled]="rolling()" (click)="undoRollover()">
          Undo last rollover
        </button>
        @if (rolled() !== null) {
          <p role="status">Made <span data-testid="rollover-made">{{ rolled() }}</span></p>
        }
        @if (rollError(); as err) {
          <p role="alert" data-testid="rollover-error">{{ err }}</p>
        }
      </form>
      <ul data-testid="periods-list">
        @for (p of periods(); track p.name) {
          <li [attr.data-testid]="'period-row-' + p.name">
            <span data-testid="period-name">{{ p.name }}</span>:
            <span data-testid="period-from">{{ p.from }}</span> to
            <span data-testid="period-to">{{ p.to }}</span>
            (<span data-testid="period-fy">{{ fiscalYearOf(p.from, session.fiscalStartMonth()) }}</span>)
            — due
            <span data-testid="period-due-total">{{ dueTotals().get(p.name) ?? '0.00' }}</span>
            — claims <span data-testid="period-claims-count">{{ claimCounts().get(p.name) ?? 0 }}</span>
            — cap <span data-testid="period-cap">{{ p.cap ?? '' }}</span>
            — closed <span data-testid="period-closed">{{ p.closed ? 'yes' : p.soft ? 'soft' : 'no' }}</span>
            @if (!p.closed) {
              <button
                type="button"
                data-testid="period-close"
                [disabled]="closing() !== null"
                [attr.aria-label]="'Close period ' + p.name"
                (click)="close(p)"
              >
                Close
              </button>
            }
            <button
              type="button"
              data-testid="period-soft-close"
              [disabled]="closing() !== null"
              [attr.aria-label]="'Soft-close period ' + p.name"
              (click)="softClose(p)"
            >
              Soft-close
            </button>
            <button
              type="button"
              data-testid="period-reopen"
              [disabled]="closing() !== null"
              [attr.aria-label]="'Reopen period ' + p.name"
              (click)="reopen(p)"
            >
              Reopen
            </button>
            — locked <span data-testid="period-locked">{{ p.locked ? 'yes' : 'no' }}</span>
            <button
              type="button"
              data-testid="period-lock"
              [disabled]="closing() !== null"
              [attr.aria-label]="'Lock period ' + p.name"
              (click)="lock(p)"
            >
              Lock
            </button>
            <button
              type="button"
              data-testid="period-unlock"
              [disabled]="closing() !== null"
              [attr.aria-label]="'Unlock period ' + p.name"
              (click)="unlock(p)"
            >
              Unlock
            </button>
            @if (rowError()?.name === p.name) {
              <p role="alert" data-testid="period-error">{{ rowError()?.message }}</p>
            }
          </li>
        }
      </ul>
    </section>
  `,
})
export class Periods {
  private readonly http = inject(HttpClient);
  protected readonly session = inject(Session);
  protected readonly fiscalYearOf = fiscalYearOf;
  /** The sheet's periods, earliest first. */
  readonly periods = input.required<Period[]>();
  /** Each period's due-total (two decimals), by name: the sum of the people's figures for it. */
  readonly dueTotals = input.required<Map<string, string>>();
  /** Each period's count of claims belonging to it (VOID and DELETED left out), by period name. */
  readonly claimCounts = input.required<Map<string, number>>();
  /** A period was added or changed. */
  readonly saved = output<Period>();
  /** The whole period list changed (periods were removed): the sheet's periods now. */
  readonly replaced = output<Period[]>();

  protected readonly name = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly cap = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  /** The refusal of the last action on a period's row, shown on that row. */
  protected readonly rowError = signal<{ name: string; message: string } | null>(null);
  /** The period being closed. */
  protected readonly closing = signal<string | null>(null);

  protected readonly genFrom = signal('');
  protected readonly genTo = signal('');
  protected readonly genError = signal<string | null>(null);
  protected readonly fyYear = signal('');
  protected readonly quartersYear = signal('');
  protected readonly generating = signal(false);
  /** How many periods the last generate made; null while one runs or before any. */
  protected readonly generated = signal<number | null>(null);

  protected readonly rollYear = signal('');
  protected readonly rollError = signal<string | null>(null);
  protected readonly rolling = signal(false);
  /** How many periods the last rollover made; null while one runs or before any. */
  protected readonly rolled = signal<number | null>(null);

  protected inputValue(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  /** Close the period: its due-total now is fixed, and claims dated inside it can no longer change. */
  protected close(p: Period): Promise<void> {
    return this.act(p, 'close', 'The period could not be closed.');
  }

  /** Soft-close the period: its figures now are fixed, but claims dated inside it can still change. */
  protected softClose(p: Period): Promise<void> {
    return this.act(p, 'soft-close', 'The period could not be soft-closed.');
  }

  /** Reopen a closed period (a steward only): its due-total is live again. */
  protected reopen(p: Period): Promise<void> {
    return this.act(p, 'reopen', 'The period could not be reopened.');
  }

  /** Lock the period (a steward only): it cannot be reopened while locked. */
  protected lock(p: Period): Promise<void> {
    return this.act(p, 'lock', 'The period could not be locked.');
  }

  /** Unlock the period (a steward only). */
  protected unlock(p: Period): Promise<void> {
    return this.act(p, 'unlock', 'The period could not be unlocked.');
  }

  private async act(p: Period, action: 'close' | 'soft-close' | 'reopen' | 'lock' | 'unlock', failure: string): Promise<void> {
    if (this.closing() !== null) return;
    this.rowError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ name: p.name, message: 'Load a sheet first.' });
      return;
    }
    this.closing.set(p.name);
    try {
      const changed = await firstValueFrom(
        this.http.post<Period>(`/api/sheets/${encodeURIComponent(sheet)}/periods/${action}`, { by, name: p.name }),
      );
      if (this.session.sheet() === sheet) this.saved.emit(changed);
    } catch (err) {
      this.rowError.set({
        name: p.name,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : failure,
      });
    } finally {
      this.closing.set(null);
    }
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    // A second submit while the first is unanswered is dropped, so it never stores a second record.
    if (this.busy()) return;
    this.error.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.error.set('Load a sheet first.');
      return;
    }
    const name = this.name().trim();
    if (name === '') {
      this.error.set('Enter a period name.');
      return;
    }
    const today = this.session.changeToday() ?? '';
    const from = this.from().trim() || today;
    const to = this.to().trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(from) || !/^\d{4}-\d{2}-\d{2}$/.test(to)) {
      this.error.set('Enter the from and to dates as yyyy-mm-dd.');
      return;
    }
    if (from > to) {
      this.error.set('The from-date must be on or before the to-date.');
      return;
    }
    const cap = this.cap().trim();
    if (cap !== '' && (!/^\d+$/.test(cap) || Number(cap) < 1)) {
      this.error.set('Enter the cap as a whole number of at least 1, or leave it blank.');
      return;
    }
    this.busy.set(true);
    try {
      const p = await firstValueFrom(
        this.http.post<Period>(`/api/sheets/${encodeURIComponent(sheet)}/periods`, { by, name, from, to, cap }),
      );
      this.name.set('');
      this.from.set('');
      this.to.set('');
      this.cap.set('');
      this.saved.emit(p);
    } catch (err) {
      this.error.set(
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
          ? err.error
          : 'The period could not be added.',
      );
    } finally {
      this.busy.set(false);
    }
  }

  /** Generate one period per calendar month from the from-date's month to the to-date's month. */
  protected async generate(e: Event): Promise<void> {
    e.preventDefault();
    if (this.generating()) return;
    this.genError.set(null);
    this.generated.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.genError.set('Load a sheet first.');
      return;
    }
    const today = this.session.changeToday() ?? '';
    const from = this.genFrom().trim() || today;
    const to = this.genTo().trim() || today;
    if (!/^\d{4}-\d{2}-\d{2}$/.test(from) || !/^\d{4}-\d{2}-\d{2}$/.test(to)) {
      this.genError.set('Enter the from and to dates as yyyy-mm-dd.');
      return;
    }
    if (to < from) {
      this.genError.set('The to-date must be on or after the from-date.');
      return;
    }
    await this.runGenerate(sheet, 'generate', { by, from, to });
  }

  /** Generate the twelve monthly periods of a fiscal year, from the sheet's fiscal start month of that year. */
  protected async generateFy(e: Event): Promise<void> {
    e.preventDefault();
    if (this.generating()) return;
    this.genError.set(null);
    this.generated.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.genError.set('Load a sheet first.');
      return;
    }
    const year = this.fyYear().trim();
    if (!/^\d{4}$/.test(year)) {
      this.genError.set('Enter the fiscal year as yyyy.');
      return;
    }
    await this.runGenerate(sheet, 'generate-fy', { by, year });
  }

  /**
   * Roll a fiscal year over (a steward only): generate the next fiscal year's periods and carry each
   * person's open figure at the old year's end into the new year's first period as an opening balance.
   */
  protected async rollover(e: Event): Promise<void> {
    e.preventDefault();
    if (this.rolling()) return;
    this.rollError.set(null);
    this.rolled.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rollError.set('Load a sheet first.');
      return;
    }
    const year = this.rollYear().trim();
    if (!/^\d{4}$/.test(year)) {
      this.rollError.set('Enter the fiscal year as yyyy.');
      return;
    }
    this.rolling.set(true);
    try {
      const res = await firstValueFrom(
        this.http.post<{ made: number; periods: Period[] }>(
          `/api/sheets/${encodeURIComponent(sheet)}/periods/rollover`,
          { by, year },
        ),
      );
      if (this.session.sheet() === sheet) for (const p of res.periods) this.saved.emit(p);
      this.rolled.set(res.made);
    } catch (err) {
      this.rollError.set(
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
          ? err.error
          : 'The year could not be rolled over.',
      );
    } finally {
      this.rolling.set(false);
    }
  }

  /**
   * Undo the sheet's last rollover (only the steward who made it, on the sheet-today it was made): its
   * generated periods are removed and the opening balances it set are taken back.
   */
  protected async undoRollover(): Promise<void> {
    if (this.rolling()) return;
    this.rollError.set(null);
    this.rolled.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rollError.set('Load a sheet first.');
      return;
    }
    this.rolling.set(true);
    try {
      const res = await firstValueFrom(
        this.http.post<{ made: number; periods: Period[] }>(
          `/api/sheets/${encodeURIComponent(sheet)}/periods/rollover/undo`,
          { by },
        ),
      );
      if (this.session.sheet() === sheet) this.replaced.emit(res.periods);
    } catch (err) {
      this.rollError.set(
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
          ? err.error
          : 'The rollover could not be undone.',
      );
    } finally {
      this.rolling.set(false);
    }
  }

  /** Generate the four calendar quarters of a year as periods named yyyy-Q1 to yyyy-Q4. */
  protected async generateQuarters(e: Event): Promise<void> {
    e.preventDefault();
    if (this.generating()) return;
    this.genError.set(null);
    this.generated.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.genError.set('Load a sheet first.');
      return;
    }
    const year = this.quartersYear().trim();
    if (!/^\d{4}$/.test(year)) {
      this.genError.set('Enter the year as yyyy.');
      return;
    }
    await this.runGenerate(sheet, 'generate-quarters', { by, year });
  }

  private async runGenerate(sheet: string, path: string, body: Record<string, string>): Promise<void> {
    this.generating.set(true);
    try {
      const res = await firstValueFrom(
        this.http.post<{ made: number; periods: Period[] }>(
          `/api/sheets/${encodeURIComponent(sheet)}/periods/${path}`,
          body,
        ),
      );
      if (this.session.sheet() === sheet) for (const p of res.periods) this.saved.emit(p);
      this.generated.set(res.made);
    } catch (err) {
      this.genError.set(
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
          ? err.error
          : 'The periods could not be generated.',
      );
    } finally {
      this.generating.set(false);
    }
  }
}
