import { Component, inject, signal } from '@angular/core';
import { errorMessage } from '../../core/session';
import { Notes } from './notes';

/** The sheet's notes: an entry to add one, and the notes newest first. */
@Component({
  selector: 'app-note-panel',
  template: `
    <section aria-labelledby="notes-heading">
      <h2 id="notes-heading">Notes</h2>
      <form (submit)="add($event)" aria-label="Add a note">
        <label for="note-text">Note</label>
        <input id="note-text" data-testid="note-text" [value]="text()" (input)="onText($event)" />
        <button type="submit" data-testid="note-add" [disabled]="busy()">Add note</button>
        @if (error()) {
          <p role="alert" data-testid="note-error">{{ error() }}</p>
        }
      </form>
      <ul aria-labelledby="notes-heading">
        @for (n of notes.list(); track n.id) {
          <li data-testid="note-line">{{ n.date }} {{ n.user }}: {{ n.text }}</li>
        }
      </ul>
    </section>
  `,
})
export class NotePanel {
  protected readonly notes = inject(Notes);
  protected readonly text = signal('');
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  protected onText(e: Event): void {
    this.text.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async add(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const text = this.text().trim();
    if (!text) {
      this.error.set('Enter a note.');
      return;
    }
    this.busy.set(true);
    try {
      await this.notes.add(text);
      this.text.set('');
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not add the note.'));
    } finally {
      this.busy.set(false);
    }
  }
}
