import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { FigurePipe } from '../../core/figure.pipe';
import { Note, Session } from '../../core/session';

// The sheet's notes, newest first, each as "<sheet's today when added> <user>: <text>". A blank note is refused.
@Component({
  imports: [FigurePipe],
  selector: 'app-notes',
  template: `
    <section aria-labelledby="notes-heading">
      <h2 id="notes-heading">Notes</h2>
      <form aria-label="Add a note" (submit)="add($event)">
        <label for="note-text">Note</label>
        <input id="note-text" data-testid="note-text" [value]="text()"
          (input)="text.set(value($event)); error.set(null)" />
        <button type="submit" data-testid="note-add" [disabled]="saving()">Add note</button>
        @if (error(); as err) {
          <p role="alert" data-testid="note-error">{{ err | figure }}</p>
        }
      </form>
      <ul aria-label="Notes">
        @for (n of notes(); track $index) {
          <li data-testid="note-line">{{ n.date }} {{ n.user }}: {{ n.text }}</li>
        } @empty {
          <li>No notes.</li>
        }
      </ul>
    </section>
  `,
})
export class Notes {
  private readonly session = inject(Session);
  readonly sheetId = input.required<string>();
  readonly notes = input.required<Note[]>();

  protected readonly text = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly saving = signal(false);

  constructor() {
    // a different sheet clears the form
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.text.set('');
        this.error.set(null);
      });
    });
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async add(e: Event): Promise<void> {
    e.preventDefault();
    if (this.saving()) return;
    this.error.set(null);
    this.saving.set(true);
    try {
      const err = await this.session.addNote(this.text());
      this.error.set(err);
      if (!err) this.text.set('');
    } finally {
      this.saving.set(false);
    }
  }
}
