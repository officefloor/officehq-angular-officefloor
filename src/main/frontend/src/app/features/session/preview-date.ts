import { Component, inject, signal } from '@angular/core';
import { Session, errorMessage } from '../../core/session';

/** This user's preview date: every figure on their screen is shown as if the sheet's today were that
 *  date, over the sheet's current records; changes still go by the sheet's real today. */
@Component({
  selector: 'app-preview-date',
  template: `
    <form (submit)="set($event)" aria-label="Preview the figures on a date">
      <label for="preview-date">Preview date</label>
      <input id="preview-date" type="date" data-testid="preview-date" [value]="date()" (input)="onInput($event)" />
      <button type="submit" data-testid="preview-set" [disabled]="busy()">Set preview</button>
      <button type="button" data-testid="preview-clear" [disabled]="busy()" (click)="clear()">Clear preview</button>
    </form>
    <p>Previewing: <strong data-testid="sheet-preview">{{ session.preview() ?? '' }}</strong></p>
    @if (error()) {
      <p role="alert" data-testid="preview-error">{{ error() }}</p>
    }
  `,
})
export class PreviewDate {
  protected readonly session = inject(Session);
  protected readonly date = signal('');
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  protected onInput(e: Event): void {
    this.date.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async set(e: Event): Promise<void> {
    e.preventDefault();
    const date = this.date().trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) {
      this.error.set('Enter a date as yyyy-mm-dd.');
      return;
    }
    await this.apply(date);
  }

  protected async clear(): Promise<void> {
    await this.apply(null);
  }

  private async apply(date: string | null): Promise<void> {
    if (this.busy()) return;
    this.error.set('');
    this.busy.set(true);
    try {
      await this.session.setPreview(date);
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not preview that date.'));
    } finally {
      this.busy.set(false);
    }
  }
}
