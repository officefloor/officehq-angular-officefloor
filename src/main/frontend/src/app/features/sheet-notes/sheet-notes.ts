import { Component, inject, signal } from '@angular/core';
import { SheetNotes } from '../../core/sheet-notes';

// The sheet's notes: add one (a text); the list shows them newest first.
@Component({
  selector: 'app-sheet-notes',
  template: `
    <section aria-labelledby="sheet-notes-heading">
      <h2 id="sheet-notes-heading">Notes</h2>
      <form aria-label="Add a note" (submit)="submit($event)">
        <label for="note-text">Note</label>
        <input id="note-text" data-testid="note-text" [value]="text()"
          (input)="text.set(inputValue($event)); error.set(null)" />
        <button type="submit" data-testid="note-add" [disabled]="busy()">Add note</button>
        @if (error(); as err) {
          <p role="alert" data-testid="note-error">{{ err }}</p>
        }
      </form>
      <ul aria-label="Notes">
        @for (n of store.notes(); track n.id) {
          <li data-testid="note-line">{{ n.date }} {{ n.by }}: {{ n.text }}</li>
        }
      </ul>
    </section>
  `,
})
export class SheetNotesList {
  protected readonly store = inject(SheetNotes);
  protected readonly text = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected inputValue(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const text = this.text().trim();
    if (text === '') {
      this.error.set('Enter a note.');
      return;
    }
    this.busy.set(true);
    try {
      const err = await this.store.add(text);
      if (err === null) this.text.set('');
      else this.error.set(err);
    } finally {
      this.busy.set(false);
    }
  }
}
