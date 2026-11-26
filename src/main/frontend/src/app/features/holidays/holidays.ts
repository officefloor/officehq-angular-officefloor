import { Component, computed, inject, signal } from '@angular/core';
import { Session } from '../../core/session';

// The sheet's holidays and the entry that adds one.
@Component({
  selector: 'app-holidays',
  template: `
    <section aria-labelledby="holidays-heading">
      <h2 id="holidays-heading">Holidays</h2>
      <form (submit)="save($event)" aria-label="Add holiday">
        <label for="holiday-date">Date</label>
        <input
          id="holiday-date"
          type="date"
          data-testid="holiday-date"
          [value]="date()"
          (input)="date.set($any($event.target).value); error.set(null)"
        />
        <button type="submit" data-testid="holiday-add">Add holiday</button>
        @if (error(); as err) {
          <p role="alert" data-testid="holiday-error">{{ err }}</p>
        }
      </form>
      <ul aria-label="All holidays">
        @for (h of holidays(); track h) {
          <li [attr.data-testid]="'holiday-row-' + h">{{ h }}</li>
        }
      </ul>
    </section>
  `,
})
export class Holidays {
  private readonly session = inject(Session);
  protected readonly holidays = computed(() => this.session.sheet()?.holidays ?? []);
  protected readonly date = signal('');
  protected readonly error = signal<string | null>(null);
  /** A submit is waiting for its answer; a second submit meanwhile is ignored. */
  private busy = false;

  protected async save(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.busy = true;
    this.error.set(null);
    try {
      await this.session.addHoliday(this.date());
      this.date.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.busy = false;
    }
  }
}
