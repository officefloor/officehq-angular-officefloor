import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { SheetStore } from '../../core/sheet-store';

const DATE = /^\d{4}-\d{2}-\d{2}$/;

/** The reason a 400 gave, or `fallback`. */
function reasonOf(err: unknown, fallback: string): string {
  const reason =
    err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' ? err.error : '';
  return reason || fallback;
}

// The sheet's holidays, and a form to add one. A claim's due-by, fixed when it is created, counts business days
// skipping weekends and the holidays on the sheet then; a holiday added later leaves existing due-by dates alone.
@Component({
  selector: 'app-holidays',
  template: `
    <section aria-label="Holidays">
      <h2>Holidays</h2>
      <ul>
        @for (h of holidays(); track h) {
          <li [attr.data-testid]="'holiday-row-' + h">{{ h }}</li>
        } @empty {
          <li>No holidays.</li>
        }
      </ul>
      <form (submit)="add($event)" aria-label="Add holiday">
        <label for="holiday-date">Holiday (yyyy-mm-dd)</label>
        <input id="holiday-date" data-testid="holiday-date" [value]="date()" (input)="onInput($event)" />
        <button type="submit" data-testid="holiday-add">Add holiday</button>
        @if (error()) {
          <p role="alert" data-testid="holiday-error">{{ error() }}</p>
        }
      </form>
    </section>
  `,
})
export class Holidays {
  private readonly sheets = inject(SheetStore);
  protected readonly holidays = computed(() => this.sheets.current()?.holidays ?? []);
  protected readonly date = signal('');
  protected readonly error = signal('');
  private readonly sheetId = computed(() => this.sheets.current()?.id ?? '');
  private busy = false;

  constructor() {
    // A different sheet empties the form.
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.date.set('');
        this.error.set('');
      });
    });
  }

  protected onInput(e: Event): void {
    this.date.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async add(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy) return;
    this.busy = true;
    try {
      this.error.set('');
      const date = this.date().trim();
      if (!DATE.test(date)) {
        this.error.set('Give the holiday as a real date (yyyy-mm-dd).');
        return;
      }
      if (this.holidays().includes(date)) {
        this.error.set(`${date} is already a holiday.`);
        return;
      }
      try {
        await this.sheets.addHoliday(date);
        this.date.set('');
      } catch (err) {
        this.error.set(reasonOf(err, 'The holiday could not be added.'));
      }
    } finally {
      this.busy = false;
    }
  }
}
