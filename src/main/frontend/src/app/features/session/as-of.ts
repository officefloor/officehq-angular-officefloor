import { Component, inject, signal } from '@angular/core';
import { Session, errorMessage } from '../../core/session';

/** This user's as-of view: shows the whole sheet as it stood at the end of a date, with that date
 *  standing in for the sheet's today; every change is refused while it is set. */
@Component({
  selector: 'app-as-of',
  template: `
    <form (submit)="set($event)" aria-label="Show the sheet as of a date">
      <label for="asof-date">As of</label>
      <input id="asof-date" type="date" data-testid="asof-date" [value]="date()" (input)="onInput($event)" />
      <button type="submit" data-testid="asof-set" [disabled]="busy()">Show as of</button>
      <button type="button" data-testid="asof-clear" [disabled]="busy()" (click)="clear()">Clear as of</button>
    </form>
    <p>Showing as of: <strong data-testid="sheet-asof">{{ session.asOf() ?? '' }}</strong></p>
    @if (error()) {
      <p role="alert" data-testid="asof-error">{{ error() }}</p>
    }
  `,
})
export class AsOf {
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
      await this.session.setAsOf(date);
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not show the sheet as of that date.'));
    } finally {
      this.busy.set(false);
    }
  }
}
