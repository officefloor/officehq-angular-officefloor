import { Component, inject, signal } from '@angular/core';
import { HolidaysStore } from './holidays-store';

/** A date as yyyy-mm-dd. */
const DATE = /^\d{4}-\d{2}-\d{2}$/;

// The sheet's holidays: a form that adds one and the list. A claim's due-by, fixed when it is created,
// is moved past the holidays on the sheet then.
@Component({
  selector: 'app-holidays',
  template: `
    <section aria-labelledby="holidays-heading">
      <h2 id="holidays-heading">Holidays</h2>
      <form (submit)="submit($event)" class="inline" aria-label="Add holiday">
        <label for="holiday-date">Date (yyyy-mm-dd)</label>
        <input
          id="holiday-date"
          data-testid="holiday-date"
          size="10"
          placeholder="yyyy-mm-dd"
          [value]="date()"
          (input)="date.set($any($event.target).value); error.set(null)"
        />
        <button type="submit" data-testid="holiday-add" [disabled]="busy()">Add holiday</button>
        @if (error(); as err) {
          <p role="alert" class="error" data-testid="holiday-error">{{ err }}</p>
        }
      </form>
      <ul aria-label="Holidays on the sheet">
        @for (h of store.holidays(); track h.date) {
          <li [attr.data-testid]="'holiday-row-' + h.date">{{ h.date }}</li>
        }
      </ul>
    </section>
  `,
  styles: `
    .inline { display: flex; gap: 0.5rem; align-items: center; flex-wrap: wrap; }
    .error { color: #b00020; margin: 0; }
  `,
})
export class Holidays {
  protected readonly store = inject(HolidaysStore);
  protected readonly date = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const date = this.date().trim();
    if (!date) {
      this.error.set('Enter a holiday date.');
      return;
    }
    if (!DATE.test(date)) {
      this.error.set('Enter a holiday date as yyyy-mm-dd.');
      return;
    }
    this.busy.set(true);
    try {
      await this.store.add(date);
      this.date.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : 'The holiday could not be added.');
    } finally {
      this.busy.set(false);
    }
  }
}
