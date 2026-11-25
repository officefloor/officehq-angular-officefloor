import { Component, inject, signal } from '@angular/core';
import { errorMessage } from '../../core/session';
import { Periods } from './periods';

/** Paste box for opening balances: lines of name,period,amount (a person by name or alias, a period
 *  on the sheet, an amount of two decimals, 0.00 or more), each adding to the person's carried figure
 *  for the period. Every line is checked first; one bad line refuses the whole paste. Shows how many
 *  lines went through. */
@Component({
  selector: 'app-import-openings',
  template: `
    <form (submit)="submit($event)" aria-label="Paste opening balances">
      <label for="opening-import">Opening balances (name,period,amount — one per line)</label>
      <textarea
        id="opening-import"
        data-testid="opening-import"
        rows="3"
        [value]="text()"
        (input)="onText($event)"
      ></textarea>
      <button type="submit" data-testid="opening-import-submit" [disabled]="busy()">Add opening balances</button>
      @if (done() !== null) {
        <p aria-live="polite">Lines added: <span data-testid="opening-import-done">{{ done() }}</span></p>
      }
      @if (error()) {
        <p role="alert" data-testid="opening-error">{{ error() }}</p>
      }
    </form>
  `,
})
export class ImportOpenings {
  private readonly periods = inject(Periods);
  protected readonly text = signal('');
  protected readonly error = signal('');
  protected readonly done = signal<number | null>(null);
  protected readonly busy = signal(false);

  protected onText(e: Event): void {
    this.text.set((e.target as HTMLTextAreaElement).value);
    this.error.set('');
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    this.done.set(null);
    this.busy.set(true);
    try {
      this.done.set(await this.periods.importOpenings(this.text()));
      this.text.set('');
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not add the opening balances.'));
    } finally {
      this.busy.set(false);
    }
  }
}
