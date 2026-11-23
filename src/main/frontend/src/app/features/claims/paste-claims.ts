import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { SheetStore } from '../../core/sheet-store';

// A paste box: lines of name,amount,date,note become OPEN claims, in order, for the named people (a line
// matching a person's DRAFT by date and note updates and opens it instead). One refused line refuses the
// whole paste. Shows how many lines went through.
@Component({
  selector: 'app-paste-claims',
  template: `
    <form (submit)="submit($event)" aria-label="Paste claims">
      <label for="paste-claims">Paste claims (name,amount,date,note — one per line; end the note with " #ref" for a reference)</label>
      <textarea
        id="paste-claims"
        data-testid="paste-claims"
        rows="4"
        [value]="text()"
        (input)="onText($event)"
      ></textarea>
      <button type="submit" data-testid="paste-submit">Open pasted claims</button>
      @if (added() !== null) {
        <p role="status">Lines through: <span data-testid="paste-added">{{ added() }}</span></p>
      }
      @if (error()) {
        <p role="alert" data-testid="paste-error">{{ error() }}</p>
      }
    </form>
  `,
})
export class PasteClaims {
  private readonly sheets = inject(SheetStore);
  protected readonly text = signal('');
  protected readonly added = signal<number | null>(null);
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
        this.added.set(null);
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
    this.added.set(null);
    this.error.set('');
    try {
      if (this.text().trim() === '') {
        this.error.set('Paste at least one line of name,amount,date,note.');
        return;
      }
      const result = await this.sheets.pasteClaims(this.text());
      this.added.set(result.added);
      this.text.set('');
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.error.set(reason || 'The pasted claims could not be opened.');
    } finally {
      this.busy = false;
    }
  }
}
