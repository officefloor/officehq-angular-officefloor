import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { SheetStore } from '../../core/sheet-store';

// An opening-balance paste box: lines of name,period,amount each add their amount to the person's
// carried figure for the period. Every line is checked first; one bad line refuses the whole paste.
// Shows how many lines went through.
@Component({
  selector: 'app-import-openings',
  template: `
    <form (submit)="submit($event)" aria-label="Paste opening balances">
      <label for="opening-import">Opening balances (name,period,amount — one per line)</label>
      <textarea
        id="opening-import"
        data-testid="opening-import"
        rows="4"
        [value]="text()"
        (input)="onText($event)"
      ></textarea>
      <button type="submit" data-testid="opening-import-submit">Paste opening balances</button>
      @if (done() !== null) {
        <p role="status">Went through <span data-testid="opening-import-done">{{ done() }}</span></p>
      }
      @if (error()) {
        <p role="alert" data-testid="opening-error">{{ error() }}</p>
      }
    </form>
  `,
})
export class ImportOpenings {
  private readonly sheets = inject(SheetStore);
  protected readonly text = signal('');
  protected readonly done = signal<number | null>(null);
  protected readonly error = signal('');
  /** A paste is waiting for its answer: another submit meanwhile is ignored. */
  private busy = false;
  private readonly sheetId = computed(() => this.sheets.current()?.id ?? '');

  constructor() {
    // A different sheet empties the box.
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.text.set('');
        this.done.set(null);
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
    this.done.set(null);
    this.error.set('');
    try {
      if (this.text().trim() === '') {
        this.error.set('Paste at least one line of name,period,amount.');
        return;
      }
      const result = await this.sheets.importOpenings(this.text());
      this.done.set(result.set);
      this.text.set('');
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.error.set(reason || 'The opening balances could not be pasted.');
    } finally {
      this.busy = false;
    }
  }
}
