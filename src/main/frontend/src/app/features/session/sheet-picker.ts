import { Component, inject, signal } from '@angular/core';
import { Session, errorMessage } from '../../core/session';

/** Choose the active sheet by typing its id and loading it. */
@Component({
  selector: 'app-sheet-picker',
  template: `
    <form (submit)="submit($event)" aria-label="Load sheet">
      <label for="sheet-id-input">Sheet id</label>
      <input
        id="sheet-id-input"
        data-testid="sheet-id-input"
        [value]="id()"
        (input)="onInput($event)"
      />
      <button type="submit" data-testid="sheet-load" [disabled]="busy()">Load</button>
      @if (error()) {
        <p role="alert" data-testid="sheet-load-error">{{ error() }}</p>
      }
    </form>
    <p>Sheet: <strong data-testid="sheet-current-id">{{ session.sheetId() ?? '' }}</strong></p>
  `,
})
export class SheetPicker {
  protected readonly session = inject(Session);
  protected readonly id = signal('');
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  protected onInput(e: Event): void {
    this.id.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const id = this.id().trim();
    if (!id) {
      this.error.set('Enter a sheet id.');
      return;
    }
    this.busy.set(true);
    try {
      await this.session.loadSheet(id);
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not load the sheet.'));
    } finally {
      this.busy.set(false);
    }
  }
}
