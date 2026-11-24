import { Component, inject, signal } from '@angular/core';
import { Session, errorMessage } from '../../core/session';
import { Settings } from '../settings/settings';

/** Shows the active sheet's today and lets it be changed; shows whether the sheet is archived and
 *  lets a steward archive it; shows the sheet's parent sheet (nothing when none). */
@Component({
  selector: 'app-sheet-today',
  template: `
    <p>Today: <strong data-testid="sheet-today">{{ session.today() ?? '' }}</strong></p>
    <form (submit)="submit($event)" aria-label="Change the sheet's today">
      <label for="sheet-today-input">Sheet today</label>
      <input
        id="sheet-today-input"
        type="date"
        data-testid="sheet-today-input"
        [value]="date()"
        (input)="onInput($event)"
      />
      <button type="submit" data-testid="sheet-today-save" [disabled]="busy()">Set today</button>
    </form>
    <p>
      Archived: <strong data-testid="sheet-archived">{{ session.archived() ? 'yes' : 'no' }}</strong>
      <button type="button" data-testid="sheet-archive" [disabled]="busy()" (click)="archive()">
        Archive sheet
      </button>
    </p>
    <p>Parent sheet: <strong data-testid="sheet-parent">{{ settings.parent() ?? '' }}</strong></p>
    @if (error()) {
      <p role="alert" data-testid="sheet-error">{{ error() }}</p>
    }
  `,
})
export class SheetToday {
  protected readonly session = inject(Session);
  protected readonly settings = inject(Settings);
  protected readonly date = signal('');
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  protected onInput(e: Event): void {
    this.date.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const date = this.date().trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) {
      this.error.set('Enter a date as yyyy-mm-dd.');
      return;
    }
    this.busy.set(true);
    try {
      await this.session.setToday(date);
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not change the sheet today.'));
    } finally {
      this.busy.set(false);
    }
  }

  protected async archive(): Promise<void> {
    if (this.busy()) return;
    this.error.set('');
    this.busy.set(true);
    try {
      await this.session.archive();
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not archive the sheet.'));
    } finally {
      this.busy.set(false);
    }
  }
}
