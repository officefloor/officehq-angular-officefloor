import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { FigurePipe } from '../../core/figure.pipe';
import { Session } from '../../core/session';

// The import box: lines of name,grade,terms,contact each add a person, or update the person the name (or alias)
// matches, as the person form would.
// Every line is checked first; if any fails, nothing is added.
@Component({
  imports: [FigurePipe],
  selector: 'app-import-people',
  template: `
    <form aria-label="Import people" (submit)="submit($event)">
      <label for="import-people">Import people (name,grade,terms,contact per line; terms and contact optional)</label>
      <textarea
        id="import-people"
        data-testid="import-people"
        rows="4"
        [value]="text()"
        (input)="text.set(value($event)); error.set(null)"
      ></textarea>
      <button type="submit" data-testid="import-submit" [disabled]="saving()">Import people</button>
      @if (added(); as a) {
        <span aria-live="polite">Added <span data-testid="import-added">{{ a.count | figure }}</span>, updated
          <span data-testid="import-updated">{{ a.updated | figure }}</span></span>
      }
      @if (error(); as err) {
        <p role="alert" data-testid="import-error">{{ err | figure }}</p>
      }
    </form>
  `,
})
export class ImportPeople {
  private readonly session = inject(Session);
  readonly sheetId = input.required<string>();

  protected readonly text = signal('');
  /** How many the last import added and updated; cleared while the next one runs. */
  protected readonly added = signal<{ count: number; updated: number } | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly saving = signal(false);

  constructor() {
    // a different sheet clears the box
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.text.set('');
        this.added.set(null);
        this.error.set(null);
      });
    });
  }

  protected value(e: Event): string {
    return (e.target as HTMLTextAreaElement).value;
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.saving()) return;
    this.error.set(null);
    this.added.set(null);
    this.saving.set(true);
    try {
      const result = await this.session.importPeople(this.text());
      if (typeof result === 'string') this.error.set(result);
      else {
        this.added.set({ count: result.added, updated: result.updated });
        this.text.set('');
      }
    } finally {
      this.saving.set(false);
    }
  }
}
