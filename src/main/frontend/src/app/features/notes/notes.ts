import { Component, effect, inject, signal } from '@angular/core';
import { Session, errorText } from '../../core/session';
import { Notes } from './notes-api';

// The sheet's notes, newest first, and an entry to add one.
@Component({
  selector: 'app-notes',
  template: `
    <section aria-labelledby="notes-heading">
      <h2 id="notes-heading">Notes</h2>
      <form (submit)="submit($event)">
        <label for="note-text">Note</label>
        <input
          id="note-text"
          data-testid="note-text"
          [value]="text()"
          (input)="text.set(asValue($event)); error.set(null)"
        />
        <button type="submit" data-testid="note-add">Add note</button>
        @if (error(); as err) {
          <p role="alert" data-testid="note-error">{{ err }}</p>
        }
      </form>
      <ul>
        @for (n of notes.list(); track n.seq) {
          <li data-testid="note-line">{{ n.on }} {{ n.by }}: {{ n.text }}</li>
        }
      </ul>
    </section>
  `,
})
export class NotesList {
  private readonly session = inject(Session);
  protected readonly notes = inject(Notes);

  protected readonly text = signal('');
  protected readonly error = signal<string | null>(null);
  /** An add is waiting for its answer: a second submit is ignored until it comes. */
  private busy = false;

  constructor() {
    effect(() => {
      this.session.loads();
      this.session.sheetId();
      this.error.set(null);
    });
  }

  protected asValue(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected submit(event: Event): void {
    event.preventDefault();
    if (this.busy) return;
    this.error.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.error.set('Load a sheet first.');
      return;
    }
    const text = this.text().trim();
    if (!text) {
      this.error.set("Enter the note's text.");
      return;
    }
    this.busy = true;
    this.notes.add(sheet, text).subscribe({
      next: () => {
        this.busy = false;
      },
      error: (e: unknown) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        this.error.set(errorText(e));
      },
    });
  }
}
