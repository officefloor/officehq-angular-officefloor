import { Component, effect, inject, output, signal } from '@angular/core';
import { Session, errorText } from '../../core/session';
import { PeriodsApi } from './periods-api';

/** Year end rollover (stewards only): a fiscal year and a button; shows how many periods it made. */
@Component({
  selector: 'app-rollover',
  template: `
    <form aria-label="Year end rollover" (submit)="submit($event)">
      <label for="rollover-year">Roll over fiscal year (yyyy)</label>
      <input
        id="rollover-year"
        data-testid="rollover-year"
        inputmode="numeric"
        placeholder="yyyy"
        [value]="year()"
        (input)="year.set(asValue($event)); error.set(null)"
      />
      <button type="submit" data-testid="rollover">Roll year over</button>
      <button type="button" data-testid="rollover-undo" (click)="undo()">Undo last rollover</button>
      @if (made() !== null) {
        <span role="status">Periods made: <strong data-testid="rollover-made">{{ made() }}</strong></span>
      }
      @if (error(); as err) {
        <p role="alert" data-testid="rollover-error">{{ err }}</p>
      }
    </form>
  `,
})
export class Rollover {
  private readonly session = inject(Session);
  private readonly api = inject(PeriodsApi);

  /** Emitted with the sheet once a rollover went through, so its periods can be read again. */
  readonly rolled = output<string>();

  protected readonly year = signal('');
  /** How many periods the last rollover made; gone while the next one runs. */
  protected readonly made = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);
  private busy = false;

  constructor() {
    // A sheet loaded afresh starts with no rollover result or refusal showing.
    effect(() => {
      this.session.sheetId();
      this.made.set(null);
      this.error.set(null);
    });
  }

  protected asValue(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected undo(): void {
    if (this.busy) return;
    this.error.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.error.set('Load a sheet first.');
      return;
    }
    this.busy = true;
    this.api.rolloverUndo(sheet).subscribe({
      next: () => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        this.made.set(null);
        this.rolled.emit(sheet);
      },
      error: (e: unknown) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        this.error.set(errorText(e));
      },
    });
  }

  protected submit(event: Event): void {
    event.preventDefault();
    if (this.busy) return;
    this.made.set(null);
    this.error.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.error.set('Load a sheet first.');
      return;
    }
    const year = this.year().trim();
    if (!/^\d{4}$/.test(year)) {
      this.error.set('Enter a fiscal year as yyyy.');
      return;
    }
    this.busy = true;
    this.api.rollover(sheet, year).subscribe({
      next: (r) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        this.made.set(r.made);
        this.rolled.emit(sheet);
      },
      error: (e: unknown) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        this.error.set(errorText(e));
      },
    });
  }
}
