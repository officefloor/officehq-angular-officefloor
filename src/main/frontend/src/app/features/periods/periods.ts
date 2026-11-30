import { Component, inject, signal } from '@angular/core';
import { DATE, PeriodsStore } from './periods-store';
import { DueTotals } from '../summary/due-totals';
import { SettingsStore } from '../settings/settings-store';
import { FigurePipe } from '../../core/figure';
import { Session } from '../../core/session';
import { PasteOpenings } from './paste-openings';

// The periods on the sheet: a form that adds one, and each period with the due-total of the claims
// that count whose date falls in it.
@Component({
  selector: 'app-periods',
  imports: [FigurePipe, PasteOpenings],
  template: `
    <section aria-labelledby="periods-heading">
      <h2 id="periods-heading">Periods</h2>
      <form (submit)="submit($event)" class="inline" aria-label="Add period">
        <label for="period-form-name">Name</label>
        <input
          id="period-form-name"
          data-testid="period-form-name"
          [value]="name()"
          (input)="name.set($any($event.target).value); error.set(null)"
        />
        <label for="period-form-from">From (yyyy-mm-dd, blank for today)</label>
        <input
          id="period-form-from"
          data-testid="period-form-from"
          size="10"
          placeholder="yyyy-mm-dd"
          [value]="from()"
          (input)="from.set($any($event.target).value); error.set(null)"
        />
        <label for="period-form-to">To (yyyy-mm-dd)</label>
        <input
          id="period-form-to"
          data-testid="period-form-to"
          size="10"
          placeholder="yyyy-mm-dd"
          [value]="to()"
          (input)="to.set($any($event.target).value); error.set(null)"
        />
        <label for="period-form-cap">Cap on open claims per person (blank for none)</label>
        <input
          id="period-form-cap"
          data-testid="period-form-cap"
          size="4"
          inputmode="numeric"
          [value]="cap()"
          (input)="cap.set($any($event.target).value); error.set(null)"
        />
        <button type="submit" data-testid="period-form-submit" [disabled]="busy()">Add period</button>
      </form>
      @if (error(); as err) {
        <p role="alert" class="error" data-testid="period-form-error">{{ err }}</p>
      }
      <form (submit)="generate($event)" class="inline" aria-label="Generate monthly periods">
        <label for="period-generate-from">Generate months from (yyyy-mm-dd, blank for today)</label>
        <input
          id="period-generate-from"
          data-testid="period-generate-from"
          size="10"
          placeholder="yyyy-mm-dd"
          [value]="genFrom()"
          (input)="genFrom.set($any($event.target).value); genError.set(null)"
        />
        <label for="period-generate-to">To (yyyy-mm-dd)</label>
        <input
          id="period-generate-to"
          data-testid="period-generate-to"
          size="10"
          placeholder="yyyy-mm-dd"
          [value]="genTo()"
          (input)="genTo.set($any($event.target).value); genError.set(null)"
        />
        <button type="submit" data-testid="period-generate" [disabled]="generating()">Generate periods</button>
        <output aria-live="polite">
          @if (generated() !== null) {
            Made <span data-testid="period-generated">{{ generated() }}</span>
          }
        </output>
      </form>
      <form (submit)="generateFy($event)" class="inline" aria-label="Generate a fiscal year's periods">
        <label for="period-generate-fy-year">Generate fiscal year (yyyy)</label>
        <input
          id="period-generate-fy-year"
          data-testid="period-generate-fy-year"
          size="6"
          inputmode="numeric"
          placeholder="yyyy"
          [value]="fyYear()"
          (input)="fyYear.set($any($event.target).value); genError.set(null)"
        />
        <button type="submit" data-testid="period-generate-fy" [disabled]="generating()">Generate fiscal year</button>
      </form>
      <form (submit)="generateQuarters($event)" class="inline" aria-label="Generate a year's quarterly periods">
        <label for="period-generate-quarters-year">Generate quarters of year (yyyy)</label>
        <input
          id="period-generate-quarters-year"
          data-testid="period-generate-quarters-year"
          size="6"
          inputmode="numeric"
          placeholder="yyyy"
          [value]="quarterYear()"
          (input)="quarterYear.set($any($event.target).value); genError.set(null)"
        />
        <button type="submit" data-testid="period-generate-quarters" [disabled]="generating()">Generate quarters</button>
      </form>
      <form (submit)="rollover($event)" class="inline" aria-label="Roll a fiscal year over">
        <label for="rollover-year">Roll over fiscal year (yyyy)</label>
        <input
          id="rollover-year"
          data-testid="rollover-year"
          size="6"
          inputmode="numeric"
          placeholder="yyyy"
          [value]="rolloverYear()"
          (input)="rolloverYear.set($any($event.target).value); rolloverError.set(null)"
        />
        <button type="submit" data-testid="rollover" [disabled]="rollingOver()">Roll over</button>
        @if (rolloverMade() !== null) {
          Made <span data-testid="rollover-made">{{ rolloverMade() }}</span>
        }
        <button type="button" data-testid="rollover-undo" [disabled]="rollingOver()" (click)="rolloverUndo()">
          Undo last rollover
        </button>
      </form>
      @if (rolloverError(); as err) {
        <p role="alert" class="error" data-testid="rollover-error">{{ err }}</p>
      }
      @if (genError(); as err) {
        <p role="alert" class="error" data-testid="period-generate-error">{{ err }}</p>
      }
      <app-paste-openings />
      @if (store.periods().length) {
        <table aria-label="Periods">
          <thead>
            <tr><th scope="col">Name</th><th scope="col">From</th><th scope="col">To</th><th scope="col">Due total</th><th scope="col">Closed</th><th scope="col">Fiscal year</th><th scope="col">Cap</th><th scope="col">Locked</th><th scope="col">Claims</th><th scope="col">Actions</th></tr>
          </thead>
          <tbody>
            @for (p of store.periods(); track p.id) {
              <tr [attr.data-testid]="'period-row-' + p.name">
                <th scope="row" data-testid="period-name">{{ p.name }}</th>
                <td data-testid="period-from">{{ p.from }}</td>
                <td data-testid="period-to">{{ p.to }}</td>
                <td class="num" data-testid="period-due-total">{{ (totals.periodTotal(p)) | figure: figLocale() }}</td>
                <td data-testid="period-closed">{{ p.closed ? (p.soft ? 'soft' : 'yes') : 'no' }}</td>
                <td data-testid="period-fy">{{ fiscalYear(p.from) }}</td>
                <td class="num" data-testid="period-cap">{{ (p.cap ?? '') | figure: figLocale() }}</td>
                <td data-testid="period-locked">{{ p.locked ? 'yes' : 'no' }}</td>
                <td class="num" data-testid="period-claims-count">{{ p.claimsCount ?? 0 }}</td>
                <td>
                  @if (!p.closed || p.soft) {
                    <button type="button" data-testid="period-close" (click)="close(p.id)" [disabled]="closing() === p.id"
                      [attr.aria-label]="'Close period ' + p.name">Close</button>
                  }
                  <button type="button" data-testid="period-soft-close" (click)="softClose(p.id)" [disabled]="closing() === p.id"
                    [attr.aria-label]="'Soft-close period ' + p.name">Soft close</button>
                  <button type="button" data-testid="period-reopen" (click)="reopen(p.id)" [disabled]="closing() === p.id"
                    [attr.aria-label]="'Reopen period ' + p.name">Reopen</button>
                  <button type="button" data-testid="period-lock" (click)="lock(p.id)" [disabled]="closing() === p.id"
                    [attr.aria-label]="'Lock period ' + p.name">Lock</button>
                  <button type="button" data-testid="period-unlock" (click)="unlock(p.id)" [disabled]="closing() === p.id"
                    [attr.aria-label]="'Unlock period ' + p.name">Unlock</button>
                  @if (rowErrors().get(p.id); as err) {
                    <p role="alert" class="error" data-testid="period-error">{{ err }}</p>
                  }
                </td>
              </tr>
            }
          </tbody>
        </table>
      }
    </section>
  `,
  styles: `
    .inline { display: flex; gap: 0.5rem; align-items: center; flex-wrap: wrap; }
    .error { color: #b00020; }
    table { border-collapse: collapse; margin-top: 0.5rem; }
    th, td { text-align: left; padding: 0.15rem 0.75rem; border-bottom: 1px solid #ccc; }
    td.num { text-align: right; }
  `,
})
export class Periods {
  /** The signed-in user\'s locale: how figures are shown. */
  protected readonly figLocale = inject(Session).locale;
  protected readonly store = inject(PeriodsStore);
  protected readonly name = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  /** The cap on open claims per person typed (a whole number, blank for none). */
  protected readonly cap = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly closing = signal<number | null>(null);
  protected readonly rowErrors = signal<ReadonlyMap<number, string>>(new Map());

  protected readonly totals = inject(DueTotals);

  protected readonly settings = inject(SettingsStore);
  /** The fiscal year typed for a fiscal-year generate (yyyy). */
  protected readonly fyYear = signal('');
  /** The calendar year typed for a quarterly generate (yyyy). */
  protected readonly quarterYear = signal('');
  protected readonly genFrom = signal('');
  protected readonly genTo = signal('');
  protected readonly genError = signal<string | null>(null);
  protected readonly generating = signal(false);
  /** How many periods the last generate made; null while one runs or before the first. */
  protected readonly generated = signal<number | null>(null);

  protected async generate(event: Event): Promise<void> {
    event.preventDefault();
    if (this.generating()) return;
    this.genError.set(null);
    this.generated.set(null);
    const from = this.genFrom().trim();
    const to = this.genTo().trim();
    if (from && !DATE.test(from)) {
      this.genError.set('Enter a from-date as yyyy-mm-dd.');
      return;
    }
    if (!DATE.test(to)) {
      this.genError.set(to ? 'Enter a to-date as yyyy-mm-dd.' : 'Enter a to-date.');
      return;
    }
    if (from && from > to) {
      this.genError.set('The from-date must be on or before the to-date.');
      return;
    }
    this.generating.set(true);
    try {
      this.generated.set(await this.store.generate(from || null, to));
    } catch (e) {
      this.genError.set(e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.generating.set(false);
    }
  }

  /** The fiscal year a date (yyyy-mm-dd) falls in: FY<yyyy>, named by the calendar year its first day falls in. */
  protected fiscalYear(date: string): string {
    const year = Number(date.slice(0, 4));
    const month = Number(date.slice(5, 7));
    return 'FY' + String(month >= this.settings.fiscalStartMonth() ? year : year - 1).padStart(4, '0');
  }

  /** The fiscal year typed for a year end rollover (yyyy). */
  protected readonly rolloverYear = signal('');
  protected readonly rolloverError = signal<string | null>(null);
  protected readonly rollingOver = signal(false);
  /** How many periods the last rollover made; null while one runs or before the first. */
  protected readonly rolloverMade = signal<number | null>(null);

  protected async rollover(event: Event): Promise<void> {
    event.preventDefault();
    if (this.rollingOver()) return;
    this.rolloverError.set(null);
    this.rolloverMade.set(null);
    const year = this.rolloverYear().trim();
    if (!/^\d{4}$/.test(year) || Number(year) < 1) {
      this.rolloverError.set('Enter a fiscal year as yyyy.');
      return;
    }
    this.rollingOver.set(true);
    try {
      this.rolloverMade.set(await this.store.rollover(year));
    } catch (e) {
      this.rolloverError.set(e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.rollingOver.set(false);
    }
  }

  protected async rolloverUndo(): Promise<void> {
    if (this.rollingOver()) return;
    this.rolloverError.set(null);
    this.rollingOver.set(true);
    try {
      await this.store.rolloverUndo();
    } catch (e) {
      this.rolloverError.set(e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.rollingOver.set(false);
    }
  }

  protected async generateFy(event: Event): Promise<void> {
    event.preventDefault();
    if (this.generating()) return;
    this.genError.set(null);
    this.generated.set(null);
    const year = this.fyYear().trim();
    if (!/^\d{4}$/.test(year)) {
      this.genError.set('Enter a fiscal year as yyyy.');
      return;
    }
    this.generating.set(true);
    try {
      this.generated.set(await this.store.generateFiscalYear(year));
    } catch (e) {
      this.genError.set(e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.generating.set(false);
    }
  }

  protected async generateQuarters(event: Event): Promise<void> {
    event.preventDefault();
    if (this.generating()) return;
    this.genError.set(null);
    this.generated.set(null);
    const year = this.quarterYear().trim();
    if (!/^\d{4}$/.test(year) || Number(year) < 1) {
      this.genError.set('Enter a year as yyyy.');
      return;
    }
    this.generating.set(true);
    try {
      this.generated.set(await this.store.generateQuarters(year));
    } catch (e) {
      this.genError.set(e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.generating.set(false);
    }
  }

  protected close(id: number): Promise<void> {
    return this.act(id, () => this.store.close(id));
  }

  protected softClose(id: number): Promise<void> {
    return this.act(id, () => this.store.softClose(id));
  }

  protected reopen(id: number): Promise<void> {
    return this.act(id, () => this.store.reopen(id));
  }

  protected lock(id: number): Promise<void> {
    return this.act(id, () => this.store.lock(id));
  }

  protected unlock(id: number): Promise<void> {
    return this.act(id, () => this.store.unlock(id));
  }

  private async act(id: number, action: () => Promise<void>): Promise<void> {
    if (this.closing() !== null) return;
    this.setRowError(id, null);
    this.closing.set(id);
    try {
      await action();
    } catch (e) {
      this.setRowError(id, e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.closing.set(null);
    }
  }

  private setRowError(id: number, error: string | null): void {
    this.rowErrors.update((errors) => {
      const next = new Map(errors);
      if (error === null) next.delete(id);
      else next.set(id, error);
      return next;
    });
  }

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const name = this.name().trim();
    const from = this.from().trim();
    const to = this.to().trim();
    const cap = this.cap().trim();
    if (!name) {
      this.error.set('Enter a name.');
      return;
    }
    if (from && !DATE.test(from)) {
      this.error.set('Enter a from-date as yyyy-mm-dd.');
      return;
    }
    if (!DATE.test(to)) {
      this.error.set(to ? 'Enter a to-date as yyyy-mm-dd.' : 'Enter a to-date.');
      return;
    }
    if (cap && (!/^\d+$/.test(cap) || Number(cap) < 1)) {
      this.error.set('Enter the cap as a whole number of at least 1, or leave it blank.');
      return;
    }
    this.busy.set(true);
    try {
      await this.store.add(name, from || null, to, cap || null);
      this.name.set('');
      this.from.set('');
      this.to.set('');
      this.cap.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.busy.set(false);
    }
  }
}
