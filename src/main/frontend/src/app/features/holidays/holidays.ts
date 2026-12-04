import { Component, effect, inject, signal } from '@angular/core';
import { Session, errorText } from '../../core/session';
import { Holiday, HolidaysApi } from './holidays-api';

// The sheet's holidays (by date) and an entry to add one.
@Component({
  selector: 'app-holidays',
  template: `
    <section aria-labelledby="holidays-heading">
      <h2 id="holidays-heading">Holidays</h2>
      <form data-testid="holiday-form" (submit)="submit($event)">
        <label for="holiday-date">Holiday (yyyy-mm-dd)</label>
        <input
          id="holiday-date"
          data-testid="holiday-date"
          inputmode="numeric"
          placeholder="yyyy-mm-dd"
          [value]="date()"
          (input)="date.set(asValue($event)); error.set(null)"
        />
        <button type="submit" data-testid="holiday-add">Add holiday</button>
        @if (error(); as err) {
          <p role="alert" data-testid="holiday-error">{{ err }}</p>
        }
      </form>
      <ul data-testid="holiday-list">
        @for (h of holidays(); track h.date) {
          <li [attr.data-testid]="'holiday-row-' + h.date">{{ h.date }}</li>
        }
      </ul>
    </section>
  `,
})
export class Holidays {
  private readonly session = inject(Session);
  private readonly api = inject(HolidaysApi);

  protected readonly holidays = signal<readonly Holiday[]>([]);
  protected readonly date = signal('');
  protected readonly error = signal<string | null>(null);
  /** An add is waiting for its answer: a second submit is ignored until it comes. */
  private busy = false;
  private listSeq = 0;

  constructor() {
    // Re-read the holidays every time a sheet is (re-)loaded.
    effect(() => {
      this.session.loads();
      const sheet = this.session.sheetId();
      this.holidays.set([]);
      this.error.set(null);
      const seq = ++this.listSeq;
      if (!sheet) return;
      this.api.list(sheet).subscribe({
        next: (list) => {
          if (seq === this.listSeq && this.session.sheetId() === sheet) this.holidays.set(list);
        },
        error: () => undefined,
      });
    });
  }

  protected asValue(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected submit(event: Event): void {
    event.preventDefault();
    if (this.busy) return;
    this.error.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.error.set('Load a sheet first.');
      return;
    }
    const date = this.date().trim() || (this.session.realToday() ?? '');
    if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) {
      this.error.set('Enter a holiday date as yyyy-mm-dd.');
      return;
    }
    if (this.holidays().some((h) => h.date === date)) {
      this.error.set(`${date} is already a holiday.`);
      return;
    }
    this.busy = true;
    this.api.add(sheet, date).subscribe({
      next: (added) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        this.holidays.update((list) =>
          [...list.filter((h) => h.date !== added.date), added].sort((a, b) => a.date.localeCompare(b.date)),
        );
        // the holiday may have re-fixed claims' due-bys (and moved figures): re-read the sheet
        this.session.loadSheet(sheet).subscribe();
      },
      error: (e: unknown) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        this.error.set(errorText(e));
      },
    });
  }
}
