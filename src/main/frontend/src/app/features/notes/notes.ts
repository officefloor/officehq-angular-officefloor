import { HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject, signal } from '@angular/core';
import { NotesService } from '../../core/notes.service';
import { Session } from '../../core/session';
import { SheetService } from '../../core/sheet.service';

function messageOf(e: unknown): string | null {
  return e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
}

// The sheet's notes, newest first, each stamped with the sheet's today when it was added. The store refuses a blank
// note (and any change by a viewer, on an archived sheet or while shown as of a date).
@Component({
  selector: 'app-notes',
  template: `
    <section aria-labelledby="notes-heading">
      <h2 id="notes-heading">Notes</h2>
      <form (submit)="add($event)" aria-labelledby="notes-heading">
        <label for="note-text">Note</label>
        <input
          id="note-text"
          data-testid="note-text"
          [value]="text()"
          (input)="text.set(value($event)); error.set(null)"
        />
        <button type="submit" data-testid="note-add">Add note</button>
        @if (error(); as err) {
          <p role="alert" data-testid="note-error">{{ err }}</p>
        }
      </form>
      <ul data-testid="note-list" aria-label="Notes">
        @for (n of service.notes(); track n.id) {
          <li data-testid="note-line">{{ n.date }} {{ n.user }}: {{ n.text }}</li>
        }
      </ul>
    </section>
  `,
})
export class Notes {
  private readonly session = inject(Session);
  private readonly sheets = inject(SheetService);
  protected readonly service = inject(NotesService);

  protected readonly text = signal('');
  protected readonly error = signal<string | null>(null);
  private busy = false;

  constructor() {
    effect(() => {
      const sheet = this.sheets.current();
      this.error.set(null);
      if (sheet) {
        this.service.reload(sheet.id).catch(() => this.error.set('The notes could not be loaded.'));
      }
    });
  }

  protected value(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected async add(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.error.set(null);
    const sheet = this.sheets.current();
    const actor = this.session.user();
    if (!sheet || !actor) {
      this.error.set('Load a sheet first.');
      return;
    }
    const text = this.text().trim();
    if (!text) {
      this.error.set('Type a note.');
      return;
    }
    this.busy = true;
    try {
      await this.service.add(sheet.id, actor, text);
      this.text.set('');
    } catch (e) {
      this.error.set(messageOf(e) ?? 'The note could not be added.');
    } finally {
      this.busy = false;
    }
  }
}
