import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { SheetStore } from '../../core/sheet-store';

// A rate import box: lines of grade,rate,from,to are each set in order as the rate form sets them.
// Every line is checked first; one bad line refuses the whole import. Shows how many were set.
@Component({
  selector: 'app-import-rates',
  template: `
    <form (submit)="submit($event)" aria-label="Import rates">
      <label for="import-rates">Import rates (grade,rate,from,to — one per line; from and to may be left out)</label>
      <textarea
        id="import-rates"
        data-testid="import-rates"
        rows="4"
        [value]="text()"
        (input)="onText($event)"
      ></textarea>
      <button type="submit" data-testid="import-rates-submit">Import rates</button>
      @if (set() !== null) {
        <p role="status">Set <span data-testid="import-rates-set">{{ set() }}</span></p>
      }
      @if (error()) {
        <p role="alert" data-testid="import-rates-error">{{ error() }}</p>
      }
    </form>
  `,
})
export class ImportRates {
  private readonly sheets = inject(SheetStore);
  protected readonly text = signal('');
  protected readonly set = signal<number | null>(null);
  protected readonly error = signal('');
  /** An import is waiting for its answer: another submit meanwhile is ignored. */
  private busy = false;
  private readonly sheetId = computed(() => this.sheets.current()?.id ?? '');

  constructor() {
    // A different sheet empties the box.
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.text.set('');
        this.set.set(null);
        this.error.set('');
      });
    });
  }

  protected onText(e: Event): void {
    this.text.set((e.target as HTMLTextAreaElement).value);
    this.error.set('');
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy) return;
    this.busy = true;
    // the old count goes as soon as the button is pressed, so two equal results are told apart
    this.set.set(null);
    this.error.set('');
    try {
      if (this.text().trim() === '') {
        this.error.set('Paste at least one line of grade,rate,from,to.');
        return;
      }
      const result = await this.sheets.importRates(this.text());
      this.set.set(result.set);
      this.text.set('');
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.error.set(reason || 'The rates could not be imported.');
    } finally {
      this.busy = false;
    }
  }
}
