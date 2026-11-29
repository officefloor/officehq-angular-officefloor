import { Component, inject, signal } from '@angular/core';
import { NotesStore } from './notes-store';

// The sheet's notes: a form that adds one and the list, newest first.
@Component({
  selector: 'app-notes',
  template: `
    <section aria-labelledby="notes-heading">
      <h2 id="notes-heading">Notes</h2>
      <form (submit)="submit($event)" class="inline" aria-label="Add note">
        <label for="note-text">Note</label>
        <input
          id="note-text"
          data-testid="note-text"
          size="40"
          [value]="text()"
          (input)="text.set($any($event.target).value); error.set(null)"
        />
        <button type="submit" data-testid="note-add" [disabled]="busy()">Add note</button>
        @if (error(); as err) {
          <p role="alert" class="error" data-testid="note-error">{{ err }}</p>
        }
      </form>
      <ul aria-label="Notes on the sheet">
        @for (n of store.notes(); track n.id) {
          <li data-testid="note-line">{{ n.addedOn }} {{ n.user }}: {{ n.text }}</li>
        }
      </ul>
    </section>
  `,
  styles: `
    .inline { display: flex; gap: 0.5rem; align-items: center; flex-wrap: wrap; }
    .error { color: #b00020; margin: 0; }
  `,
})
export class Notes {
  protected readonly store = inject(NotesStore);
  protected readonly text = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const text = this.text().trim();
    if (!text) {
      this.error.set("Enter the note's text.");
      return;
    }
    this.busy.set(true);
    try {
      await this.store.add(text);
      this.text.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : 'The note could not be added.');
    } finally {
      this.busy.set(false);
    }
  }
}
