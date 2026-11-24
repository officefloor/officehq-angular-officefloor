import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { ImportPeopleResult, SheetStore } from '../../core/sheet-store';

// An import box: lines of name,grade,terms,contact become people, in order, as the person form adds them.
// A line naming a person on the sheet (by name or alias) updates them instead, as the person form edits.
// Every line is checked first; one bad line refuses the whole import. Shows how many were added and updated.
@Component({
  selector: 'app-import-people',
  template: `
    <form (submit)="submit($event)" aria-label="Import people">
      <label for="import-people">Import people (name,grade,terms,contact — one per line; a blank grade takes the default grade; terms and contact may be left out)</label>
      <textarea
        id="import-people"
        data-testid="import-people"
        rows="4"
        [value]="text()"
        (input)="onText($event)"
      ></textarea>
      <button type="submit" data-testid="import-submit">Import people</button>
      @if (result(); as r) {
        <p role="status">
          Added <span data-testid="import-added">{{ r.added }}</span>,
          updated <span data-testid="import-updated">{{ r.updated }}</span>
        </p>
      }
      @if (error()) {
        <p role="alert" data-testid="import-error">{{ error() }}</p>
      }
    </form>
  `,
})
export class ImportPeople {
  private readonly sheets = inject(SheetStore);
  protected readonly text = signal('');
  protected readonly result = signal<ImportPeopleResult | null>(null);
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
        this.result.set(null);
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
    this.result.set(null);
    this.error.set('');
    try {
      if (this.text().trim() === '') {
        this.error.set('Paste at least one line of name,grade,terms,contact.');
        return;
      }
      const result = await this.sheets.importPeople(this.text());
      this.result.set(result);
      this.text.set('');
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.error.set(reason || 'The people could not be imported.');
    } finally {
      this.busy = false;
    }
  }
}
