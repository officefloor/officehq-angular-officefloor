import { Component, computed, inject, signal } from '@angular/core';
import { Session } from '../../core/session';

// The sheet's notes, newest first, and the entry that adds one.
@Component({
  selector: 'app-notes',
  template: `
    <section aria-labelledby="notes-heading">
      <h2 id="notes-heading">Notes</h2>
      <form (submit)="add($event)" aria-label="Add note">
        <label for="note-text">Note</label>
        <input
          id="note-text"
          type="text"
          data-testid="note-text"
          [value]="text()"
          (input)="text.set($any($event.target).value); error.set(null)"
        />
        <button type="submit" data-testid="note-add">Add note</button>
        @if (error(); as err) {
          <p role="alert" data-testid="note-error">{{ err }}</p>
        }
      </form>
      <ul aria-label="All notes">
        @for (n of notes(); track $index) {
          <li data-testid="note-line">{{ n.date }} {{ n.user }}: {{ n.text }}</li>
        }
      </ul>
    </section>
  `,
})
export class Notes {
  private readonly session = inject(Session);
  protected readonly notes = computed(() => this.session.sheet()?.notes ?? []);
  protected readonly text = signal('');
  protected readonly error = signal<string | null>(null);
  /** A submit is waiting for its answer; a second submit meanwhile is ignored. */
  private busy = false;

  protected async add(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.busy = true;
    this.error.set(null);
    try {
      await this.session.addNote(this.text());
      this.text.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.busy = false;
    }
  }
}
