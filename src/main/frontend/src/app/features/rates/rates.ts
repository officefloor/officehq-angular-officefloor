import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, input, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

export interface Rate {
  grade: string;
  /** Percent with two decimals, e.g. "12.50". */
  pct: string;
  /** yyyy-mm-dd it applies from; null when it applies from the beginning of time. */
  from: string | null;
  /** yyyy-mm-dd it applies through (inclusive); null when open-ended. */
  to?: string | null;
  /** 0 (or absent) for the sheet's own rate; 1 for its parent's, 2 for the parent's parent, 3 above that; above 3, the rates of the sheet it was cloned from (and so on up its source). */
  level?: number;
  /** How many versions the rate has; its pct is always the newest one's. */
  version?: number;
  /** Ids of the claims the newest version does not apply to (it was saved forward-only after they were added). */
  excluded?: number[];
  /** Older versions, newest first: a claim the newest does not apply to takes the first that applies to it. */
  older?: { pct: string; to: string | null; excluded?: number[] }[];
}

/** The pct and to-date of a rate's version that applies to a claim (undefined: any claim, the newest); null when none does. */
function versionFor(r: Rate, claimId: number | undefined): { pct: string; to: string | null } | null {
  if (claimId === undefined || !(r.excluded ?? []).includes(claimId)) return { pct: r.pct, to: r.to ?? null };
  for (const o of r.older ?? []) if (!(o.excluded ?? []).includes(claimId)) return { pct: o.pct, to: o.to ?? null };
  return null;
}

/** What a candidate rate would change: how many claims would show a different due, and the sum of the differences (cents). */
export interface RatePreview {
  count: number;
  diff: number;
}

/** Cents shown with two decimals ("-0.30" when negative). */
function money(c: number): string {
  const a = Math.abs(c);
  return `${c < 0 ? '-' : ''}${Math.floor(a / 100)}.${String(a % 100).padStart(2, '0')}`;
}

/** The grades every sheet has; a sheet may add more (see Session.grades). */
export const GRADES = ['A', 'B', 'C'] as const;

/**
 * The percent of a grade's rate in force on a date (yyyy-mm-dd): the one whose from-date is the
 * latest on or before it (no from-date: from the beginning of time); none applies when there is no
 * such rate, or when that rate's to-date is before the date. The sheet's own rates are looked at
 * first; when none applies, its parent's, then the parent's parent, up to three levels up; then, for a cloned sheet, those of the sheet it was cloned from (levels
 * above three, and so on up its source). Null
 * when no level has one. Given a claim's id, a rate version saved forward-only after the claim was added
 * does not apply to it (the rate in force, without a claim, takes no account of that).
 */
export function rateAt(rates: readonly Rate[], grade: string, date: string | null, claimId?: number): string | null {
  const levels = [...new Set(rates.map((r) => r.level ?? 0))].sort((a, b) => a - b);
  for (const level of levels) {
    let best: Rate | null = null;
    let bestValue: { pct: string; to: string | null } | null = null;
    for (const r of rates) {
      if ((r.level ?? 0) !== level || r.grade !== grade) continue;
      if (r.from !== null && (date === null || r.from > date)) continue;
      const value = versionFor(r, claimId);
      if (value === null) continue;
      if (best === null || (best.from ?? '') < (r.from ?? '')) {
        best = r;
        bestValue = value;
      }
    }
    if (best !== null && bestValue !== null && !(bestValue.to !== null && date !== null && bestValue.to < date)) return bestValue.pct;
  }
  return null;
}

/** A grade a person has from a date (null: from the beginning of time). */
export interface GradeFrom {
  from: string | null;
  grade: string;
}

/** The grade in force on a date (yyyy-mm-dd): the one whose from-date is the latest on or before it. */
export function gradeAt(grades: readonly GradeFrom[], date: string | null): string | null {
  let best: GradeFrom | null = null;
  for (const g of grades) {
    if (g.from !== null && (date === null || g.from > date)) continue;
    if (best === null || (best.from ?? '') < (g.from ?? '')) best = g;
  }
  return best?.grade ?? null;
}

// The sheet's rate per grade: a form to set one, and the rate in force for each grade.
@Component({
  selector: 'app-rates',
  template: `
    <section aria-labelledby="rates-heading">
      <h2 id="rates-heading">Rates</h2>
      <form aria-label="Rate" (submit)="submit($event)">
        <label for="rate-form-grade">Grade</label>
        <select
          id="rate-form-grade"
          data-testid="rate-form-grade"
          [value]="grade()"
          (change)="grade.set(inputValue($event)); error.set(null)"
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
          (input)="pct.set(inputValue($event)); error.set(null)"
        />
        <label for="rate-form-from">From (blank: from the start)</label>
        <input
          id="rate-form-from"
          type="date"
          data-testid="rate-form-from"
          [value]="from()"
          (input)="from.set(inputValue($event)); error.set(null)"
        />
        <label for="rate-form-to">To (blank: open-ended)</label>
        <input
          id="rate-form-to"
          type="date"
          data-testid="rate-form-to"
          [value]="to()"
          (input)="to.set(inputValue($event)); error.set(null)"
        />
        <button type="submit" data-testid="rate-form-submit" [disabled]="busy()">Set rate</button>
        @if (error(); as err) {
          <p role="alert" data-testid="rate-form-error">{{ err }}</p>
        }
      </form>
      <form aria-label="Import rates" (submit)="importRates($event)">
        <label for="import-rates">Import rates, one per line: grade,rate,from,to</label>
        <textarea
          id="import-rates"
          data-testid="import-rates"
          rows="4"
          [value]="importText()"
          (input)="importText.set(inputValue($event)); importError.set(null)"
        ></textarea>
        <button type="submit" data-testid="import-rates-submit" [disabled]="importing()">Import rates</button>
        @if (importSet() !== null) {
          <p role="status">Set <strong data-testid="import-rates-set">{{ importSet() }}</strong></p>
        }
        @if (importError(); as err) {
          <p role="alert" data-testid="import-rates-error">{{ err }}</p>
        }
      </form>
      <form aria-label="Rate preview" (submit)="runPreview($event)">
        <label for="rate-preview-grade">Preview grade</label>
        <select
          id="rate-preview-grade"
          data-testid="rate-preview-grade"
          [value]="previewGrade()"
          (change)="previewGrade.set(inputValue($event)); clearPreview()"
        >
          @for (g of grades; track g) {
            <option [value]="g" [selected]="g === previewGrade()">{{ g }}</option>
          }
        </select>
        <label for="rate-preview-pct">Candidate rate (%)</label>
        <input
          id="rate-preview-pct"
          data-testid="rate-preview-pct"
          inputmode="decimal"
          [value]="previewPct()"
          (input)="previewPct.set(inputValue($event)); clearPreview()"
        />
        <button type="submit" data-testid="rate-preview">Preview</button>
        @if (previewResult(); as r) {
          <p aria-live="polite">
            Claims changed: <span data-testid="rate-preview-count">{{ r.count }}</span>,
            difference: <span data-testid="rate-preview-diff">{{ r.diff }}</span>
          </p>
        }
        @if (previewError(); as err) {
          <p role="alert" data-testid="rate-preview-error">{{ err }}</p>
        }
      </form>
      <ul data-testid="rates-list">
        @for (g of grades; track g) {
          <li>
            Grade {{ g }}, in force today:
            <span [attr.data-testid]="'rate-current-' + g">{{ current(g) ?? 'n/a' }}</span>
            <ul [attr.aria-label]="'Rates of grade ' + g">
              @for (r of byGrade().get(g) ?? []; track r.from) {
                <li [attr.data-testid]="'rate-row-' + g + '-' + (r.from ?? 'start')">
                  from <span data-testid="rate-from">{{ r.from ?? 'start' }}</span>:
                  <span data-testid="rate-pct">{{ r.pct }}</span>%
                  @if (r.to) {
                    to <span data-testid="rate-to">{{ r.to }}</span>
                  }
                  (version <span data-testid="rate-version">{{ r.version ?? 1 }}</span>)
                  <button
                    type="button"
                    data-testid="rate-withdraw"
                    [attr.aria-label]="'Withdraw rate of grade ' + g + ' from ' + (r.from ?? 'start')"
                    (click)="withdraw(r)"
                  >
                    Withdraw
                  </button>
                </li>
              }
            </ul>
          </li>
        }
      </ul>
      <table data-testid="rate-calendar">
        <caption>Rate calendar {{ calendarYear() ?? '' }}: the rate in force on the first of each month</caption>
        <thead>
          <tr>
            <th scope="col">Grade</th>
            @for (m of calendarMonths(); track m) {
              <th scope="col">{{ m }}</th>
            }
          </tr>
        </thead>
        <tbody>
          @for (g of grades; track g) {
            <tr>
              <th scope="row">{{ g }}</th>
              @for (m of calendarMonths(); track m) {
                <td [attr.data-testid]="'rate-month-' + g + '-' + m">{{ monthRate(g, m) ?? 'n/a' }}</td>
              }
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
})
export class Rates {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  readonly rates = input.required<Rate[]>();
  /** Works out what a candidate rate (percent, two decimals) for a grade would change. */
  readonly previewer = input<((grade: string, pct: string) => RatePreview) | null>(null);
  /** A rate was set. */
  readonly saved = output<Rate>();
  /** A rate was withdrawn: the sheet's rates now. */
  readonly withdrawn = output<Rate[]>();

  /** The sheet's grades: every select, the rates in force and the rate calendar list each. */
  protected get grades(): readonly string[] {
    return this.session.grades();
  }
  /** Each grade's own rates (not its ancestors'), oldest from-date first (no from-date first of all). */
  protected readonly byGrade = computed(() => {
    const by = new Map<string, Rate[]>();
    for (const r of this.rates()) if ((r.level ?? 0) === 0) by.set(r.grade, [...(by.get(r.grade) ?? []), r]);
    for (const list of by.values()) list.sort((a, b) => (a.from ?? '').localeCompare(b.from ?? ''));
    return by;
  });
  /** The calendar year of the sheet's today; null when there is none. */
  protected readonly calendarYear = computed(() => this.session.today()?.slice(0, 4) ?? null);
  /** The months (yyyy-mm) of the sheet's today's calendar year. */
  protected readonly calendarMonths = computed(() => {
    const y = this.calendarYear();
    return y === null ? [] : Array.from({ length: 12 }, (_, i) => `${y}-${String(i + 1).padStart(2, '0')}`);
  });
  protected readonly grade = signal<string>('A');
  protected readonly pct = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly importText = signal('');
  protected readonly importSet = signal<number | null>(null);
  protected readonly importError = signal<string | null>(null);
  protected readonly importing = signal(false);
  protected readonly previewGrade = signal<string>('A');
  protected readonly previewPct = signal('');
  protected readonly previewResult = signal<{ count: number; diff: string } | null>(null);
  protected readonly previewError = signal<string | null>(null);

  /** Set a rate per pasted line; any failing line refuses the whole import. */
  protected async importRates(e: Event): Promise<void> {
    e.preventDefault();
    if (this.importing()) return;
    this.importSet.set(null);
    this.importError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.importError.set('Load a sheet first.');
      return;
    }
    this.importing.set(true);
    try {
      const r = await firstValueFrom(
        this.http.post<{ set: number; rates: Rate[] }>(`/api/sheets/${encodeURIComponent(sheet)}/import-rates`, {
          by,
          text: this.importText(),
        }),
      );
      if (this.session.sheet() !== sheet) return;
      for (const rate of r.rates) this.saved.emit(rate);
      this.importText.set('');
      this.importSet.set(r.set);
    } catch (err) {
      this.importError.set(
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
          ? err.error
          : 'The rates could not be imported.',
      );
    } finally {
      this.importing.set(false);
    }
  }

  protected clearPreview(): void {
    this.previewResult.set(null);
    this.previewError.set(null);
  }

  /** Show what the candidate rate would change; nothing is saved. */
  protected runPreview(e: Event): void {
    e.preventDefault();
    this.clearPreview();
    const pct = this.previewPct().trim();
    if (!/^\d{1,5}(\.\d{1,2})?$/.test(pct)) {
      this.previewError.set('Enter a rate from 0.00 to 99999.99, with at most two decimals.');
      return;
    }
    const previewer = this.previewer();
    if (previewer === null || this.session.sheet() === null) {
      this.previewError.set('Load a sheet first.');
      return;
    }
    const r = previewer(this.previewGrade(), pct);
    // Shown once the old count is gone, so two presses with the same result are told apart.
    setTimeout(() => this.previewResult.set({ count: r.count, diff: money(r.diff) }), 0);
  }

  /** The grade's rate in force on the sheet's today. */
  protected current(grade: string): string | null {
    return rateAt(this.rates(), grade, this.session.today());
  }

  /** The grade's rate in force on the first day of a month (yyyy-mm). */
  protected monthRate(grade: string, month: string): string | null {
    return rateAt(this.rates(), grade, `${month}-01`);
  }

  protected inputValue(e: Event): string {
    return (e.target as HTMLInputElement | HTMLSelectElement).value;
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
    const pct = this.pct().trim();
    if (!/^\d{1,5}(\.\d{1,2})?$/.test(pct)) {
      this.error.set('Enter a rate from 0.00 to 99999.99, with at most two decimals.');
      return;
    }
    const from = this.from().trim();
    if (from !== '' && !/^\d{4}-\d{2}-\d{2}$/.test(from)) {
      this.error.set('Enter the from-date as yyyy-mm-dd, or leave it blank.');
      return;
    }
    const to = this.to().trim();
    if (to !== '' && !/^\d{4}-\d{2}-\d{2}$/.test(to)) {
      this.error.set('Enter the to-date as yyyy-mm-dd, or leave it blank.');
      return;
    }
    if (to !== '' && from !== '' && to < from) {
      this.error.set('The to-date cannot be before the from-date.');
      return;
    }
    this.busy.set(true);
    try {
      const r = await firstValueFrom(
        this.http.post<Rate>(`/api/sheets/${encodeURIComponent(sheet)}/rates`, {
          by,
          grade: this.grade(),
          pct,
          from: from === '' ? null : from,
          to: to === '' ? null : to,
        }),
      );
      this.pct.set('');
      this.from.set('');
      this.to.set('');
      this.saved.emit(r);
    } catch (err) {
      this.error.set(
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
          ? err.error
          : 'The rate could not be set.',
      );
    } finally {
      this.busy.set(false);
    }
  }

  /** Withdraw a rate's newest version; the version before it, when there is one, applies again. */
  protected async withdraw(r: Rate): Promise<void> {
    if (this.busy()) return;
    this.error.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.error.set('Load a sheet first.');
      return;
    }
    this.busy.set(true);
    try {
      const rates = await firstValueFrom(
        this.http.post<Rate[]>(`/api/sheets/${encodeURIComponent(sheet)}/rates/withdraw`, {
          by,
          grade: r.grade,
          from: r.from,
        }),
      );
      if (this.session.sheet() === sheet) this.withdrawn.emit(rates);
    } catch (err) {
      this.error.set(
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
          ? err.error
          : 'The rate could not be withdrawn.',
      );
    } finally {
      this.busy.set(false);
    }
  }
}
