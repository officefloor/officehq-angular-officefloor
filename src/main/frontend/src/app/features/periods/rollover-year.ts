import { Component, inject, signal } from '@angular/core';
import { errorMessage } from '../../core/session';
import { Periods } from './periods';

/** Year-end rollover (a steward only): a fiscal year (yyyy) and a button. Makes the next fiscal year's
 *  monthly periods and carries each person's open figure into its first period; shows how many
 *  periods were made. The steward who made the last rollover can undo it on the same sheet-today. */
@Component({
  selector: 'app-rollover-year',
  template: `
    <form (submit)="submit($event)" aria-label="Roll a fiscal year over">
      <label for="rollover-year">Roll over fiscal year (yyyy)</label>
      <input
        id="rollover-year"
        data-testid="rollover-year"
        type="text"
        inputmode="numeric"
        [value]="year()"
        (input)="onYear($event)"
      />
      <button type="submit" data-testid="rollover" [disabled]="busy()">Roll year over</button>
      <button type="button" data-testid="rollover-undo" [disabled]="busy()" (click)="undo()">
        Undo last rollover
      </button>
      @if (made() !== null) {
        <p role="status">Periods made: <span data-testid="rollover-made">{{ made() }}</span></p>
      }
      @if (error()) {
        <p role="alert" data-testid="rollover-error">{{ error() }}</p>
      }
    </form>
  `,
})
export class RolloverYear {
  private readonly periods = inject(Periods);
  protected readonly year = signal('');
  protected readonly error = signal('');
  protected readonly made = signal<number | null>(null);
  protected readonly busy = signal(false);

  protected onYear(e: Event): void {
    this.year.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async undo(): Promise<void> {
    if (this.busy()) return;
    this.error.set('');
    this.made.set(null);
    this.busy.set(true);
    try {
      await this.periods.undoRollover();
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not undo the rollover.'));
    } finally {
      this.busy.set(false);
    }
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    this.made.set(null);
    const year = this.year().trim();
    if (!/^\d{4}$/.test(year)) {
      this.error.set('Enter a fiscal year as yyyy.');
      return;
    }
    this.busy.set(true);
    try {
      this.made.set(await this.periods.rollover(year));
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not roll the year over.'));
    } finally {
      this.busy.set(false);
    }
  }
}
