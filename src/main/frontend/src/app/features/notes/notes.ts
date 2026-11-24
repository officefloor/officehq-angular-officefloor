import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { SheetStore } from '../../core/sheet-store';

/** The reason a 400 gave, or `fallback`. */
function reasonOf(err: unknown, fallback: string): string {
  const reason =
    err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' ? err.error : '';
  return reason || fallback;
}

// The sheet's notes, newest first, and a form to add one.
@Component({
  selector: 'app-notes',
  template: `
    <section aria-label="Notes">
      <h2>Notes</h2>
      <form (submit)="add($event)" aria-label="Add note">
        <label for="note-text">Note</label>
        <input id="note-text" data-testid="note-text" [value]="text()" (input)="onInput($event)" />
        <button type="submit" data-testid="note-add">Add note</button>
        @if (error()) {
          <p role="alert" data-testid="note-error">{{ error() }}</p>
        }
      </form>
      <ul>
        @for (n of notes(); track $index) {
          <li data-testid="note-line">{{ n }}</li>
        } @empty {
          <li>No notes.</li>
        }
      </ul>
    </section>
  `,
})
export class Notes {
  private readonly sheets = inject(SheetStore);
  protected readonly notes = computed(() => this.sheets.current()?.notes ?? []);
  protected readonly text = signal('');
  protected readonly error = signal('');
  private readonly sheetId = computed(() => this.sheets.current()?.id ?? '');
  private busy = false;

  constructor() {
    // A different sheet empties the form.
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.text.set('');
        this.error.set('');
      });
    });
  }

  protected onInput(e: Event): void {
    this.text.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async add(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy) return;
    this.busy = true;
    try {
      this.error.set('');
      const text = this.text().trim();
      if (!text) {
        this.error.set("Give the note's text.");
        return;
      }
      try {
        await this.sheets.addNote(text);
        this.text.set('');
      } catch (err) {
        this.error.set(reasonOf(err, err instanceof Error && !(err instanceof HttpErrorResponse) ? err.message : 'The note could not be added.'));
      }
    } finally {
      this.busy = false;
    }
  }
}
