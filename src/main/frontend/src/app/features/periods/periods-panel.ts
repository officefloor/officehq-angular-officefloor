import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { money } from '../../core/claims';
import { Figures } from '../../core/figures';
import { DATE_PATTERN, Period, Periods } from '../../core/periods';
import { Session } from '../../core/session';

// The sheet's periods: a form that adds one, and each period with its dates, due-total (fixed once
// closed) and whether it is closed, with a button that closes it and one that reopens it (by the roles the permission matrix allows).
@Component({
  selector: 'app-periods-panel',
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
        <button type="submit" data-testid="period-form-submit">Add period</button>
      </form>
      @if (error()) {
        <p role="alert" data-testid="period-form-error">{{ error() }}</p>
      }
      <ul data-testid="period-list">
        @for (p of periods.sorted(); track p.id) {
          <li [attr.data-testid]="'period-row-' + p.name">
            <span data-testid="period-name">{{ p.name }}</span>:
            <span data-testid="period-from">{{ p.from }}</span> to
            <span data-testid="period-to">{{ p.to }}</span>
            — due <span data-testid="period-due-total">{{ p.closed ? p.closedTotal : money(dueTotals().get(p.id) ?? 0) }}</span>
            — closed <span data-testid="period-closed">{{ p.closed ? 'yes' : 'no' }}</span>
            @if (!p.closed) {
              <button type="button" data-testid="period-close" (click)="close(p)"
                [attr.aria-label]="'Close period ' + p.name">Close</button>
            }
            <button type="button" data-testid="period-reopen" (click)="reopen(p)"
              [attr.aria-label]="'Reopen period ' + p.name">Reopen</button>
            @if (rowError()[p.id]; as message) {
              <p role="alert" data-testid="period-error">{{ message }}</p>
            }
          </li>
        }
      </ul>
    </section>
  `,
})
export class PeriodsPanel {
  protected readonly periods = inject(Periods);
  private readonly session = inject(Session);
  protected readonly money = money;
  protected readonly name = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal('');
  /** The error of each period's last refused action, by period id. */
  protected readonly rowError = signal<Record<string, string>>({});
  /** A submit is waiting for its answer; another submit meanwhile is ignored. */
  protected readonly busy = signal(false);

  /** Each period's live due-total in cents, by period id. */
  protected readonly dueTotals = inject(Figures).periodDues;

  /** Closes a period, fixing its due-total; a refusal shows the error on its row. */
  protected async close(p: Period): Promise<void> {
    const sheet = this.session.sheet();
    if (!sheet) return;
    this.rowError.update((m) => ({ ...m, [p.id]: '' }));
    try {
      await this.periods.close(sheet.id, this.session.user() ?? '', p.id);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.rowError.update((m) => ({ ...m, [p.id]: reason || 'The period could not be closed.' }));
    }
  }

  /** Reopens a closed period (by the roles the permission matrix allows), making its due-total live; a refusal shows the error on its row. */
  protected async reopen(p: Period): Promise<void> {
    const sheet = this.session.sheet();
    if (!sheet) return;
    this.rowError.update((m) => ({ ...m, [p.id]: '' }));
    try {
      await this.periods.reopen(sheet.id, this.session.user() ?? '', p.id);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.rowError.update((m) => ({ ...m, [p.id]: reason || 'The period could not be reopened.' }));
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
    this.busy.set(true);
    try {
      await this.periods.add(sheet.id, this.session.user() ?? '', name, from, to);
      this.name.set('');
      this.from.set('');
      this.to.set('');
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.error.set(reason || 'The period could not be added.');
    } finally {
      this.busy.set(false);
    }
  }
}
