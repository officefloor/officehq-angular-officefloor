import { HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { SheetService } from '../../core/sheet.service';
import { DATE_PATTERN, SettingsService } from '../../core/settings.service';

function messageOf(e: unknown): string | null {
  return e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
}

// The sheet's holidays: a claim's due-by fixed at creation that falls on one moves to the next day
// that is not a holiday. The store refuses a date already on the list.
@Component({
  selector: 'app-holidays',
  template: `
    <h3 id="holiday-heading">Holidays</h3>
    <form (submit)="add($event)" aria-labelledby="holiday-heading">
      <label for="holiday-date">Date (yyyy-mm-dd)</label>
      <input
        id="holiday-date"
        data-testid="holiday-date"
        placeholder="yyyy-mm-dd"
        [value]="date()"
        (input)="date.set(value($event)); error.set(null)"
      />
      <button type="submit" data-testid="holiday-add">Add holiday</button>
      @if (error(); as err) {
        <p role="alert" data-testid="holiday-error">{{ err }}</p>
      }
    </form>
    <ul data-testid="holiday-list" aria-label="Holidays">
      @for (d of service.holidays(); track d) {
        <li [attr.data-testid]="'holiday-row-' + d">{{ d }}</li>
      }
    </ul>
  `,
})
export class Holidays {
  private readonly session = inject(Session);
  private readonly sheets = inject(SheetService);
  protected readonly service = inject(SettingsService);

  protected readonly date = signal('');
  protected readonly error = signal<string | null>(null);
  private busy = false;

  constructor() {
    effect(() => {
      this.sheets.current();
      this.error.set(null);
    });
  }

  protected value(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected async add(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.error.set(null);
    const sheet = this.sheets.current();
    const actor = this.session.user();
    if (!sheet || !actor) {
      this.error.set('Load a sheet first.');
      return;
    }
    const date = this.date().trim();
    if (!DATE_PATTERN.test(date)) {
      this.error.set('A holiday must be a date (yyyy-mm-dd).');
      return;
    }
    if (this.service.holidays().includes(date)) {
      this.error.set(`${date} is already a holiday.`);
      return;
    }
    this.busy = true;
    try {
      await this.service.addHoliday(sheet.id, actor, date);
      this.date.set('');
    } catch (e) {
      this.error.set(messageOf(e) ?? 'The holiday could not be added.');
    } finally {
      this.busy = false;
    }
  }
}
