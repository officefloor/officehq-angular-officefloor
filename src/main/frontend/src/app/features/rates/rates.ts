import { Component, computed, inject, signal } from '@angular/core';
import { ClaimsStore, claimDueCents, isOpenStatus } from '../claims/claims-store';
import { PeopleStore, gradeOn } from '../people/people-store';
import { SettingsStore } from '../settings/settings-store';
import { DueTotals } from '../summary/due-totals';
import { FROM, PCT, RatesStore, fixed2, hundredths } from './rates-store';
import { ImportRates } from './import-rates';
import { FigurePipe } from '../../core/figure';
import { Session } from '../../core/session';
import { GradesStore } from '../grades/grades-store';

// The rates for each grade: a form that sets one (optionally from a date), every rate set, and each
// grade's rate in force on the sheet's today. A rate may also carry a to-date it applies through.
@Component({
  selector: 'app-rates',
  imports: [FigurePipe, ImportRates],
  template: `
    <section aria-labelledby="rates-heading">
      <h2 id="rates-heading">Rates</h2>
      <form (submit)="submit($event)" class="inline" aria-label="Set rate">
        <label for="rate-form-grade">Grade</label>
        <select
          id="rate-form-grade"
          data-testid="rate-form-grade"
          [value]="grade()"
          (change)="grade.set($any($event.target).value); error.set(null)"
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
          size="8"
          [value]="pct()"
          (input)="pct.set($any($event.target).value); error.set(null)"
        />
        <label for="rate-form-from">From (yyyy-mm-dd, blank for always)</label>
        <input
          id="rate-form-from"
          data-testid="rate-form-from"
          size="10"
          placeholder="yyyy-mm-dd"
          [value]="from()"
          (input)="from.set($any($event.target).value); error.set(null)"
        />
        <label for="rate-form-to">To (yyyy-mm-dd, blank for no end)</label>
        <input
          id="rate-form-to"
          data-testid="rate-form-to"
          size="10"
          placeholder="yyyy-mm-dd"
          [value]="to()"
          (input)="to.set($any($event.target).value); error.set(null)"
        />
        <button type="submit" data-testid="rate-form-submit" [disabled]="busy()">Set rate</button>
      </form>
      @if (error(); as err) {
        <p role="alert" class="error" data-testid="rate-form-error">{{ err }}</p>
      }
      <app-import-rates />
      <form (submit)="preview($event)" class="inline" aria-label="Preview a rate">
        <label for="rate-preview-grade">Preview grade</label>
        <select
          id="rate-preview-grade"
          data-testid="rate-preview-grade"
          [value]="previewGrade()"
          (change)="previewGrade.set($any($event.target).value); clearPreview()"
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
          size="8"
          [value]="previewPct()"
          (input)="previewPct.set($any($event.target).value); clearPreview()"
        />
        <button type="submit" data-testid="rate-preview">Preview</button>
      </form>
      @if (previewError(); as err) {
        <p role="alert" class="error" data-testid="rate-preview-error">{{ err }}</p>
      }
      @if (previewResult(); as r) {
        <p aria-live="polite">
          Claims that would change: <span data-testid="rate-preview-count">{{ r.count }}</span>;
          difference in due: <span data-testid="rate-preview-diff">{{ (r.diff) | figure: figLocale() }}</span>
        </p>
      }
      <table aria-label="Rate in force today by grade">
        <thead>
          <tr><th scope="col">Grade</th><th scope="col">Rate today (%)</th></tr>
        </thead>
        <tbody>
          @for (g of grades(); track g) {
            <tr>
              <th scope="row">{{ g }}</th>
              <td class="num" [attr.data-testid]="'rate-current-' + g">{{ (store.current(g)) | figure: figLocale() }}</td>
            </tr>
          }
        </tbody>
      </table>
      <table aria-label="Rate calendar: rate in force on the first of each month by grade">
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
                <td class="num" [attr.data-testid]="'rate-month-' + g + '-' + m">{{ (store.monthRate(g, m)) | figure: figLocale() }}</td>
              }
            </tr>
          }
        </tbody>
      </table>
      <table aria-label="All rates">
        <thead>
          <tr><th scope="col">Grade</th><th scope="col">From</th><th scope="col">To</th><th scope="col">Rate (%)</th><th scope="col">Versions</th><th scope="col"><span class="visually-hidden">Actions</span></th></tr>
        </thead>
        <tbody>
          @for (r of store.rates(); track r.grade + '-' + (r.from ?? 'start')) {
            <tr [attr.data-testid]="'rate-row-' + r.grade + '-' + (r.from ?? 'start')">
              <th scope="row">{{ r.grade }}</th>
              <td data-testid="rate-from">{{ r.from ?? 'always' }}</td>
              <td data-testid="rate-to">{{ r.to ?? '' }}</td>
              <td class="num" data-testid="rate-pct">{{ (r.pct) | figure: figLocale() }}</td>
              <td class="num" data-testid="rate-version">{{ r.version }}</td>
              <td>
                <button
                  type="button"
                  data-testid="rate-withdraw"
                  [disabled]="busy()"
                  [attr.aria-label]="'Withdraw rate ' + r.grade + ' from ' + (r.from ?? 'always')"
                  (click)="withdraw(r.grade, r.from)"
                >Withdraw</button>
              </td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
  styles: `
    .inline { display: flex; gap: 0.5rem; align-items: center; flex-wrap: wrap; }
    .error { color: #b00020; }
    table { border-collapse: collapse; margin-top: 0.5rem; }
    th, td { text-align: left; padding: 0.15rem 0.75rem; border-bottom: 1px solid #ccc; }
    td.num { text-align: right; }
    .visually-hidden { position: absolute; width: 1px; height: 1px; overflow: hidden; clip: rect(0 0 0 0); white-space: nowrap; }
  `,
})
export class Rates {
  /** The signed-in user\'s locale: how figures are shown. */
  protected readonly figLocale = inject(Session).locale;
  protected readonly store = inject(RatesStore);
  /** The sheet's grades: the rate form's select, the rates today and the rate calendar. */
  protected readonly grades = inject(GradesStore).codes;
  private readonly session = inject(Session);
  /** The months (yyyy-mm) of the sheet's today's calendar year. */
  protected readonly months = computed(() => {
    const year = (this.session.today() ?? '').slice(0, 4);
    if (!/^\d{4}$/.test(year)) return [];
    return Array.from({ length: 12 }, (_, i) => `${year}-${String(i + 1).padStart(2, '0')}`);
  });
  protected readonly grade = signal<string>('A');
  protected readonly pct = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  private readonly people = inject(PeopleStore);
  private readonly claims = inject(ClaimsStore);
  private readonly settings = inject(SettingsStore);
  private readonly late = inject(DueTotals).late;
  protected readonly previewGrade = signal<string>('A');
  protected readonly previewPct = signal('');
  protected readonly previewError = signal<string | null>(null);
  protected readonly previewResult = signal<{ count: number; diff: string } | null>(null);

  protected clearPreview(): void {
    this.previewError.set(null);
    this.previewResult.set(null);
  }

  /**
   * Previews a candidate rate for a grade, saving nothing: how many open and pending claims of people
   * on that grade (in force on the claim's date) would show a different due were the rate in force on
   * every date, and the sum of the differences (new due minus current). A claim a statement binds keeps
   * its figure; a settled claim is not counted.
   */
  protected preview(event: Event): void {
    event.preventDefault();
    this.clearPreview();
    const pct = this.previewPct().trim();
    if (!pct) {
      this.previewError.set('Enter a rate.');
      return;
    }
    if (!PCT.test(pct)) {
      this.previewError.set('Enter a rate of 0.00 or more, with at most two decimals.');
      return;
    }
    const grade = this.previewGrade();
    const candidate = hundredths(pct);
    const late = this.late();
    const persons = new Map(this.people.people().map((p) => [p.id, p]));
    let count = 0;
    let diff = 0n;
    for (const c of this.claims.claims()) {
      if (!isOpenStatus(c.status)) continue;
      const person = persons.get(c.personId);
      if (!person || gradeOn(person, c.date) !== grade) continue;
      const floor = this.settings.floorCentsOn(c.date);
      const now = claimDueCents(c, this.store.rateOn(grade, c.date, c), floor, late);
      const next = claimDueCents(c, candidate, floor, late);
      if (now === next) continue;
      count++;
      diff += (next ?? 0n) - (now ?? 0n);
    }
    this.previewResult.set({ count, diff: fixed2(diff) });
  }

  /** Withdraws the newest version of a rate; a refusal shows in the rate form's error. */
  protected async withdraw(grade: string, from: string | null): Promise<void> {
    if (this.busy()) return;
    this.error.set(null);
    this.busy.set(true);
    try {
      await this.store.withdraw(grade, from);
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.busy.set(false);
    }
  }

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const pct = this.pct().trim();
    if (!pct) {
      this.error.set('Enter a rate.');
      return;
    }
    if (!PCT.test(pct)) {
      this.error.set('Enter a rate of 0.00 or more, with at most two decimals.');
      return;
    }
    const from = this.from().trim();
    if (from && !FROM.test(from)) {
      this.error.set('Enter a from-date as yyyy-mm-dd.');
      return;
    }
    const to = this.to().trim();
    if (to && !FROM.test(to)) {
      this.error.set('Enter a to-date as yyyy-mm-dd.');
      return;
    }
    if (to && from && to < from) {
      this.error.set('Enter a to-date on or after the from-date.');
      return;
    }
    this.busy.set(true);
    try {
      await this.store.set(this.grade(), pct, from || null, to || null);
      this.pct.set('');
      this.from.set('');
      this.to.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.busy.set(false);
    }
  }
}
