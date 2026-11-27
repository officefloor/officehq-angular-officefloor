import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { FigurePipe } from '../../core/figure.pipe';
import { Session } from '../../core/session';

// The paste box: lines of name,amount,date,note each add a claim for the named person on the sheet and open it (a line matching a DRAFT by date and note updates and opens that DRAFT instead). A note ending " #<ref>" gives the claim that reference.
// Every line is checked first; if any fails, nothing is added.
@Component({
  imports: [FigurePipe],
  selector: 'app-paste-claims',
  template: `
    <form aria-label="Paste claims" (submit)="submit($event)">
      <label for="paste-claims">Paste claims (name,amount,date,note per line; end the note with " #ref" for a reference)</label>
      <textarea
        id="paste-claims"
        data-testid="paste-claims"
        rows="4"
        [value]="text()"
        (input)="text.set(value($event)); error.set(null)"
      ></textarea>
      <button type="submit" data-testid="paste-submit" [disabled]="saving()">Add claims</button>
      @if (added(); as a) {
        <span aria-live="polite">Went through <span data-testid="paste-added">{{ a.count | figure }}</span></span>
      }
      @if (error(); as err) {
        <p role="alert" data-testid="paste-error">{{ err | figure }}</p>
      }
    </form>
  `,
})
export class PasteClaims {
  private readonly session = inject(Session);
  readonly sheetId = input.required<string>();

  protected readonly text = signal('');
  /** How many the last paste added; cleared while the next one runs. */
  protected readonly added = signal<{ count: number } | null>(null);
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
      const result = await this.session.pasteClaims(this.text());
      if (typeof result === 'string') this.error.set(result);
      else {
        this.added.set({ count: result });
        this.text.set('');
      }
    } finally {
      this.saving.set(false);
    }
  }
}
