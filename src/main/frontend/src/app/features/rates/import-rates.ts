import { Component, inject, signal } from '@angular/core';
import { errorMessage } from '../../core/session';
import { Rates } from './rates';

/** Rate import box: lines of grade,rate,from,to (from and to may be absent or blank) each set a
 *  rate as the rate form would. Every line is checked first; one bad line refuses the whole
 *  import. Shows how many were set. */
@Component({
  selector: 'app-import-rates',
  template: `
    <form (submit)="submit($event)" aria-label="Import rates">
      <label for="import-rates">Import rates (grade,rate,from,to — one per line; from and to optional)</label>
      <textarea
        id="import-rates"
        data-testid="import-rates"
        rows="4"
        [value]="text()"
        (input)="onText($event)"
      ></textarea>
      <button type="submit" data-testid="import-rates-submit" [disabled]="busy()">Import rates</button>
      @if (set() !== null) {
        <p aria-live="polite">Set: <span data-testid="import-rates-set">{{ set() }}</span></p>
      }
      @if (error()) {
        <p role="alert" data-testid="import-rates-error">{{ error() }}</p>
      }
    </form>
  `,
})
export class ImportRates {
  private readonly rates = inject(Rates);
  protected readonly text = signal('');
  protected readonly error = signal('');
  protected readonly set = signal<number | null>(null);
  protected readonly busy = signal(false);

  protected onText(e: Event): void {
    this.text.set((e.target as HTMLTextAreaElement).value);
    this.error.set('');
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    this.set.set(null);
    this.busy.set(true);
    try {
      this.set.set(await this.rates.import(this.text()));
      this.text.set('');
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not import the rates.'));
    } finally {
      this.busy.set(false);
    }
  }
}
