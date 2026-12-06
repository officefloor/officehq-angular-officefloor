import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { Claims, money } from '../../core/claims';
import { Figures } from '../../core/figures';
import { Openings } from '../../core/openings';
import { PoolHistory } from '../../core/pool-history';
import { DATE_PATTERN, Period, Periods } from '../../core/periods';
import { Session } from '../../core/session';
import { Settings } from '../../core/settings';
import { ImportOpeningsBox } from '../import-openings/import-openings-box';

// The sheet's periods: a form that adds one, and each period with its dates, its count of claims (due by in it; VOID and DELETED left out), due-total (fixed once
// closed), its cap on each person's open claims (blank: none) and whether it is closed, with a button that closes it and one that reopens it, whether it is locked with buttons that lock and unlock it (a steward only) (by the roles the permission matrix allows).
@Component({
  selector: 'app-periods-panel',
  imports: [ImportOpeningsBox],
  template: `
    <section aria-labelledby="periods-heading">
      <h2 id="periods-heading">Periods</h2>
      <form (submit)="submit($event)">
        <label for="period-name">Name</label>
        <input
          id="period-name"
          data-testid="period-form-name"
          [value]="name()"
          (input)="name.set(value($event)); error.set('')"
        />
        <label for="period-from">From</label>
        <input
          id="period-from"
          type="date"
          data-testid="period-form-from"
          [value]="from()"
          (input)="from.set(value($event)); error.set('')"
        />
        <label for="period-to">To</label>
        <input
          id="period-to"
          type="date"
          data-testid="period-form-to"
          [value]="to()"
          (input)="to.set(value($event)); error.set('')"
        />
        <label for="period-cap">Cap on open claims per person</label>
        <input
          id="period-cap"
          inputmode="numeric"
          data-testid="period-form-cap"
          [value]="cap()"
          (input)="cap.set(value($event)); error.set('')"
        />
        <button type="submit" data-testid="period-form-submit">Add period</button>
      </form>
      @if (error()) {
        <p role="alert" data-testid="period-form-error">{{ error() }}</p>
      }
      <form (submit)="generate($event)">
        <label for="period-generate-from">Generate monthly from</label>
        <input
          id="period-generate-from"
          type="date"
          data-testid="period-generate-from"
          [value]="genFrom()"
          (input)="genFrom.set(value($event)); genError.set('')"
        />
        <label for="period-generate-to">to</label>
        <input
          id="period-generate-to"
          type="date"
          data-testid="period-generate-to"
          [value]="genTo()"
          (input)="genTo.set(value($event)); genError.set('')"
        />
        <button type="submit" data-testid="period-generate">Generate periods</button>
        @if (generated() !== null) {
          Made <span data-testid="period-generated">{{ generated() }}</span>
        }
      </form>
      <form (submit)="generateFy($event)">
        <label for="period-generate-fy-year">Generate fiscal year</label>
        <input
          id="period-generate-fy-year"
          inputmode="numeric"
          data-testid="period-generate-fy-year"
          [value]="fyYear()"
          (input)="fyYear.set(value($event)); genError.set('')"
        />
        <button type="submit" data-testid="period-generate-fy">Generate fiscal year</button>
      </form>
      <form (submit)="generateQuarters($event)">
        <label for="period-generate-quarters-year">Generate quarters of year</label>
        <input
          id="period-generate-quarters-year"
          inputmode="numeric"
          data-testid="period-generate-quarters-year"
          [value]="quarterYear()"
          (input)="quarterYear.set(value($event)); genError.set('')"
        />
        <button type="submit" data-testid="period-generate-quarters">Generate quarters</button>
      </form>
      <form (submit)="rollover($event)">
        <label for="rollover-year">Roll over fiscal year</label>
        <input
          id="rollover-year"
          inputmode="numeric"
          data-testid="rollover-year"
          [value]="rollYear()"
          (input)="rollYear.set(value($event)); rollError.set('')"
        />
        <button type="submit" data-testid="rollover">Roll year over</button>
        <button type="button" data-testid="rollover-undo" (click)="rolloverUndo()">Undo last rollover</button>
        <span aria-live="polite">
          @if (rolled() !== null) {
            Made <span data-testid="rollover-made">{{ rolled() }}</span>
          }
        </span>
      </form>
      @if (rollError()) {
        <p role="alert" data-testid="rollover-error">{{ rollError() }}</p>
      }
      @if (genError()) {
        <p role="alert" data-testid="period-generate-error">{{ genError() }}</p>
      }
      <ul data-testid="period-list">
        @for (p of periods.sorted(); track p.id) {
          <li [attr.data-testid]="'period-row-' + p.name">
            <span data-testid="period-name">{{ p.name }}</span>:
            <span data-testid="period-from">{{ p.from }}</span> to
            <span data-testid="period-to">{{ p.to }}</span>
            (<span data-testid="period-fy">{{ settings.fiscalYearOf(p.from) }}</span>)
            — due <span data-testid="period-due-total">{{ p.closed ? p.closedTotal : money(dueTotals().get(p.id) ?? 0) }}</span>
            — claims <span data-testid="period-claims-count">{{ claimCounts().get(p.id) ?? 0 }}</span>
            — cap <span data-testid="period-cap">{{ p.cap ?? '' }}</span>
            — closed <span data-testid="period-closed">{{ p.closed ? (p.soft ? 'soft' : 'yes') : 'no' }}</span>
            @if (!p.closed || p.soft) {
              <button type="button" data-testid="period-close" (click)="close(p)"
                [attr.aria-label]="'Close period ' + p.name">Close</button>
            }
            <button type="button" data-testid="period-soft-close" (click)="softClose(p)"
              [attr.aria-label]="'Soft-close period ' + p.name">Soft-close</button>
            <button type="button" data-testid="period-reopen" (click)="reopen(p)"
              [attr.aria-label]="'Reopen period ' + p.name">Reopen</button>
            — locked <span data-testid="period-locked">{{ p.locked ? 'yes' : 'no' }}</span>
            <button type="button" data-testid="period-lock" (click)="setLocked(p, true)"
              [attr.aria-label]="'Lock period ' + p.name">Lock</button>
            <button type="button" data-testid="period-unlock" (click)="setLocked(p, false)"
              [attr.aria-label]="'Unlock period ' + p.name">Unlock</button>
            @if (rowError()[p.id]; as message) {
              <p role="alert" data-testid="period-error">{{ message }}</p>
            }
          </li>
        }
      </ul>
      <app-import-openings-box />
    </section>
  `,
})
export class PeriodsPanel {
  protected readonly periods = inject(Periods);
  private readonly session = inject(Session);
  protected readonly settings = inject(Settings);
  protected readonly money = money;
  protected readonly name = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly cap = signal('');
  protected readonly error = signal('');
  /** The error of each period's last refused action, by period id. */
  protected readonly rowError = signal<Record<string, string>>({});
  /** A submit is waiting for its answer; another submit meanwhile is ignored. */
  protected readonly busy = signal(false);

  protected readonly genFrom = signal('');
  protected readonly genTo = signal('');
  protected readonly genError = signal('');
  /** How many periods the last generate made; null while one runs or before any. */
  protected readonly generated = signal<number | null>(null);
  protected readonly generating = signal(false);
  protected readonly fyYear = signal('');
  protected readonly quarterYear = signal('');
  private readonly openings = inject(Openings);
  private readonly poolHistory = inject(PoolHistory);
  protected readonly rollYear = signal('');
  protected readonly rollError = signal('');
  /** How many periods the last rollover made; null while one runs or before any. */
  protected readonly rolled = signal<number | null>(null);
  protected readonly rolling = signal(false);

  private readonly claims = inject(Claims);

  /** How many claims belong to each period (due by inside it), VOID and DELETED claims left out, by period id. */
  protected readonly claimCounts = computed(() => {
    const out = new Map<string, number>();
    for (const c of this.claims.list()) {
      if (c.status === 'VOID' || c.status === 'DELETED') continue;
      const period = this.periods.containing(c.dueBy);
      if (period) out.set(period.id, (out.get(period.id) ?? 0) + 1);
    }
    return out;
  });

  /** Each period's live due-total in cents, by period id. */
  protected readonly dueTotals = inject(Figures).periodDues;

  /** Closes a period, fixing its due-total; a refusal shows the error on its row. */
  protected async close(p: Period): Promise<void> {
    const sheet = this.session.sheet();
    if (!sheet) return;
    this.rowError.update((m) => ({ ...m, [p.id]: '' }));
    try {
      await this.periods.close(sheet.id, this.session.user() ?? '', p.id);
      await this.refreshPoolCuts(sheet.id);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.rowError.update((m) => ({ ...m, [p.id]: reason || 'The period could not be closed.' }));
    }
  }

  /** Soft-closes a period, fixing its figures while its claims stay changeable; a refusal shows the error on its row. */
  protected async softClose(p: Period): Promise<void> {
    const sheet = this.session.sheet();
    if (!sheet) return;
    this.rowError.update((m) => ({ ...m, [p.id]: '' }));
    try {
      await this.periods.softClose(sheet.id, this.session.user() ?? '', p.id);
      await this.refreshPoolCuts(sheet.id);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.rowError.update((m) => ({ ...m, [p.id]: reason || 'The period could not be soft-closed.' }));
    }
  }

  /** Reopens a closed period (by the roles the permission matrix allows), making its due-total live; a refusal shows the error on its row. */
  protected async reopen(p: Period): Promise<void> {
    const sheet = this.session.sheet();
    if (!sheet) return;
    this.rowError.update((m) => ({ ...m, [p.id]: '' }));
    try {
      await this.periods.reopen(sheet.id, this.session.user() ?? '', p.id);
      await this.refreshPoolCuts(sheet.id);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.rowError.update((m) => ({ ...m, [p.id]: reason || 'The period could not be reopened.' }));
    }
  }

  /** Re-reads the pools' per-period cuts, fixed or made live again by a close, soft-close or reopen (best effort). */
  private async refreshPoolCuts(sheetId: string): Promise<void> {
    try {
      this.poolHistory.list.set(await this.poolHistory.fetch(sheetId, this.session.user() ?? ''));
    } catch {
      // the cuts are shown again on the next load of the sheet
    }
  }

  /** Locks or unlocks a period (a steward only); a refusal shows the error on its row. */
  protected async setLocked(p: Period, lock: boolean): Promise<void> {
    const sheet = this.session.sheet();
    if (!sheet) return;
    this.rowError.update((m) => ({ ...m, [p.id]: '' }));
    try {
      await this.periods.setLocked(sheet.id, this.session.user() ?? '', p.id, lock);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.rowError.update((m) => ({ ...m, [p.id]: reason || `The period could not be ${lock ? 'locked' : 'unlocked'}.` }));
    }
  }

  /** Generates monthly periods between the two dates (blank: the sheet's today); shows how many were made. */
  protected async generate(e: Event): Promise<void> {
    e.preventDefault();
    if (this.generating()) return;
    this.genError.set('');
    this.generated.set(null);
    const sheet = this.session.sheet();
    if (!sheet) return;
    // a change uses the sheet's real today, even while the screen shows a preview date
    const from = this.genFrom().trim() || this.session.storedToday();
    const to = this.genTo().trim() || this.session.storedToday();
    if (!DATE_PATTERN.test(from) || !DATE_PATTERN.test(to)) {
      this.genError.set('The from-date and to-date must be dates (yyyy-mm-dd).');
      return;
    }
    if (to < from) {
      this.genError.set('The to-date must be on or after the from-date.');
      return;
    }
    this.generating.set(true);
    try {
      this.generated.set(await this.periods.generate(sheet.id, this.session.user() ?? '', from, to));
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.genError.set(reason || 'The periods could not be generated.');
    } finally {
      this.generating.set(false);
    }
  }

  /** Generates the fiscal year's twelve monthly periods as the period generator does; shows how many were made. */
  protected async generateFy(e: Event): Promise<void> {
    e.preventDefault();
    if (this.generating()) return;
    this.genError.set('');
    this.generated.set(null);
    const sheet = this.session.sheet();
    if (!sheet) return;
    const year = this.fyYear().trim();
    if (!/^\d{4}$/.test(year)) {
      this.genError.set('The fiscal year must be a year (yyyy).');
      return;
    }
    this.generating.set(true);
    try {
      this.generated.set(await this.periods.generateFiscalYear(sheet.id, this.session.user() ?? '', year));
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.genError.set(reason || 'The fiscal year could not be generated.');
    } finally {
      this.generating.set(false);
    }
  }

  /** Rolls the fiscal year over (a steward only); shows how many periods were made. */
  protected async rollover(e: Event): Promise<void> {
    e.preventDefault();
    if (this.rolling()) return;
    this.rollError.set('');
    this.rolled.set(null);
    const sheet = this.session.sheet();
    if (!sheet) return;
    const year = this.rollYear().trim();
    if (!/^\d{4}$/.test(year)) {
      this.rollError.set('The fiscal year must be a year (yyyy).');
      return;
    }
    const user = this.session.user() ?? '';
    this.rolling.set(true);
    try {
      const made = await this.periods.rollover(sheet.id, user, year);
      this.openings.list.set(await this.openings.fetch(sheet.id, user));
      this.rolled.set(made);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.rollError.set(reason || 'The year could not be rolled over.');
    } finally {
      this.rolling.set(false);
    }
  }

  /** Undoes the last rollover (its steward, the same sheet-today); a refusal shows the rollover error. */
  protected async rolloverUndo(): Promise<void> {
    if (this.rolling()) return;
    this.rollError.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const user = this.session.user() ?? '';
    this.rolling.set(true);
    try {
      await this.periods.rolloverUndo(sheet.id, user);
      this.openings.list.set(await this.openings.fetch(sheet.id, user));
      this.rolled.set(null);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.rollError.set(reason || 'The rollover could not be undone.');
    } finally {
      this.rolling.set(false);
    }
  }

  /** Generates the year's four calendar quarters as the period form adds them; shows how many were made. */
  protected async generateQuarters(e: Event): Promise<void> {
    e.preventDefault();
    if (this.generating()) return;
    this.genError.set('');
    this.generated.set(null);
    const sheet = this.session.sheet();
    if (!sheet) return;
    const year = this.quarterYear().trim();
    if (!/^\d{4}$/.test(year)) {
      this.genError.set('The year must be a year (yyyy).');
      return;
    }
    this.generating.set(true);
    try {
      this.generated.set(await this.periods.generateQuarters(sheet.id, this.session.user() ?? '', year));
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.genError.set(reason || 'The quarters could not be generated.');
    } finally {
      this.generating.set(false);
    }
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const name = this.name().trim();
    const from = this.from().trim();
    const to = this.to().trim();
    const cap = this.cap().trim();
    if (!name) {
      this.error.set('The period needs a name.');
      return;
    }
    if (!DATE_PATTERN.test(from) || !DATE_PATTERN.test(to)) {
      this.error.set('The period needs a from-date and a to-date (yyyy-mm-dd).');
      return;
    }
    if (to < from) {
      this.error.set("The period's to-date must be on or after its from-date.");
      return;
    }
    if (cap && (!/^\d+$/.test(cap) || Number(cap) < 1)) {
      this.error.set("The period's cap must be a whole number of 1 or more, or blank for none.");
      return;
    }
    this.busy.set(true);
    try {
      await this.periods.add(sheet.id, this.session.user() ?? '', name, from, to, cap);
      this.name.set('');
      this.from.set('');
      this.to.set('');
      this.cap.set('');
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.error.set(reason || 'The period could not be added.');
    } finally {
      this.busy.set(false);
    }
  }
}
