import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { Notes } from '../../core/notes';
import { Session } from '../../core/session';

// The sheet's notes: a form that adds one, and the list of them, newest first.
@Component({
  selector: 'app-notes-panel',
  template: `
    <section aria-labelledby="notes-heading">
      <h2 id="notes-heading">Notes</h2>
      <form (submit)="submit($event)">
        <label for="note-text">Note</label>
        <input id="note-text" data-testid="note-text" [value]="text()"
          (input)="text.set(value($event)); error.set('')" />
        <button type="submit" data-testid="note-add">Add note</button>
        @if (error()) {
          <p role="alert" data-testid="note-error">{{ error() }}</p>
        }
      </form>
      <ul data-testid="note-list">
        @for (n of notes.list(); track $index) {
          <li data-testid="note-line">{{ n.addedOn }} {{ n.addedBy }}: {{ n.text }}</li>
        }
      </ul>
    </section>
  `,
})
export class NotesPanel {
  protected readonly notes = inject(Notes);
  private readonly session = inject(Session);
  protected readonly text = signal('');
  protected readonly error = signal('');
  /** A submit is waiting for its answer; another submit meanwhile is ignored. */
  protected readonly busy = signal(false);

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const text = this.text().trim();
    if (!text) {
      this.error.set('A note cannot be blank.');
      return;
    }
    this.busy.set(true);
    try {
      await this.notes.add(sheet.id, this.session.user() ?? '', text);
      this.text.set('');
    } catch (err) {
      const msg = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.error.set(msg || 'The note could not be added.');
    } finally {
      this.busy.set(false);
    }
  }
}
