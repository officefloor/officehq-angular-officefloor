import { HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject, signal, untracked } from '@angular/core';
import { Session } from '../../core/session';
import { Notes } from './notes.service';

function refusal(err: unknown, fallback: string): string {
  return err instanceof HttpErrorResponse && (err.status === 400 || err.status === 403 || err.status === 409)
    && typeof err.error === 'string' && err.error
    ? err.error
    : fallback;
}

/** The sheet's notes: add one, and the list newest first. */
@Component({
  selector: 'app-notes',
  template: `
    <section aria-labelledby="notes-heading">
      <h2 id="notes-heading">Notes</h2>
      <form (submit)="submit($event)" aria-label="Add a note">
        <label for="note-text">Note</label>
        <input id="note-text" data-testid="note-text" [value]="text()" (input)="onText($event)" />
        <button type="submit" data-testid="note-add" [disabled]="busy()">Add note</button>
        @if (error(); as err) {
          <p role="alert" data-testid="note-error">{{ err }}</p>
        }
      </form>
      <ul aria-label="Notes">
        @for (n of notes.list(); track n.id) {
          <li data-testid="note-line">{{ n.addedOn }} {{ n.addedBy }}: {{ n.text }}</li>
        }
      </ul>
    </section>
  `,
})
export class NotesSection {
  protected readonly notes = inject(Notes);
  private readonly session = inject(Session);
  protected readonly text = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  constructor() {
    // A newly loaded sheet starts with an empty form.
    effect(() => {
      this.session.loads();
      untracked(() => {
        this.text.set('');
        this.error.set(null);
      });
    });
  }

  protected onText(e: Event): void {
    this.text.set((e.target as HTMLInputElement).value);
    this.error.set(null);
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const text = this.text().trim();
    if (!text) {
      this.error.set("Write the note's text.");
      return;
    }
    this.busy.set(true);
    try {
      await this.notes.add(text);
      this.text.set('');
    } catch (err: unknown) {
      this.error.set(refusal(err, 'The note could not be added.'));
    } finally {
      this.busy.set(false);
    }
  }
}
