import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { Holidays } from '../../core/holidays';
import { Claims } from '../../core/claims';
import { DATE_PATTERN } from '../../core/periods';
import { Session } from '../../core/session';

// The sheet's holidays: a date entry that adds one, and the list of them by date.
@Component({
  selector: 'app-holidays-panel',
  template: `
    <section aria-labelledby="holidays-heading">
      <h2 id="holidays-heading">Holidays</h2>
      <form (submit)="submit($event)">
        <label for="holiday-date">Holiday</label>
        <input
          id="holiday-date"
          type="date"
          data-testid="holiday-date"
          [value]="date()"
          (input)="date.set(value($event)); error.set('')"
        />
        <button type="submit" data-testid="holiday-add">Add holiday</button>
        @if (error()) {
          <p role="alert" data-testid="holiday-error">{{ error() }}</p>
        }
      </form>
      <ul data-testid="holiday-list">
        @for (d of holidays.list(); track d) {
          <li [attr.data-testid]="'holiday-row-' + d">{{ d }}</li>
        }
      </ul>
    </section>
  `,
})
export class HolidaysPanel {
  protected readonly holidays = inject(Holidays);
  private readonly session = inject(Session);
  private readonly claims = inject(Claims);
  protected readonly date = signal('');
  protected readonly error = signal('');
  /** A submit is waiting for its answer; another submit meanwhile is ignored. */
  protected readonly busy = signal(false);

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const date = this.date().trim();
    if (!DATE_PATTERN.test(date)) {
      this.error.set('The holiday must be a date (yyyy-mm-dd).');
      return;
    }
    if (this.holidays.list().includes(date)) {
      this.error.set(`${date} is already a holiday on the sheet.`);
      return;
    }
    this.busy.set(true);
    try {
      await this.holidays.add(sheet.id, this.session.user() ?? '', date);
      this.date.set('');
      // Adding a holiday re-fixes the due-by of claims due on or after it: show them as they now are.
      await this.claims.reload(sheet.id, this.session.user() ?? '').catch(() => undefined);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.error.set(reason || 'The holiday could not be added.');
    } finally {
      this.busy.set(false);
    }
  }
}
