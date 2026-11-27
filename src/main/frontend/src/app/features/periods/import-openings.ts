import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { FigurePipe } from '../../core/figure.pipe';
import { Session } from '../../core/session';

// The opening balance paste box: lines of name,period,amount each add the amount to the person's carried
// figure for the period. Every line is checked first; if any fails, nothing is added.
@Component({
  imports: [FigurePipe],
  selector: 'app-import-openings',
  template: `
    <form aria-label="Paste opening balances" (submit)="submit($event)">
      <label for="opening-import">Opening balances (name,period,amount per line)</label>
      <textarea
        id="opening-import"
        data-testid="opening-import"
        rows="4"
        [value]="text()"
        (input)="text.set(value($event)); error.set(null)"
      ></textarea>
      <button type="submit" data-testid="opening-import-submit" [disabled]="saving()">Paste openings</button>
      @if (done() !== null) {
        <span aria-live="polite">Added <span data-testid="opening-import-done">{{ done() | figure }}</span></span>
      }
      @if (error(); as err) {
        <p role="alert" data-testid="opening-error">{{ err | figure }}</p>
      }
    </form>
  `,
})
export class ImportOpenings {
  private readonly session = inject(Session);
  readonly sheetId = input.required<string>();

  protected readonly text = signal('');
  /** How many lines the last paste added; cleared while the next one runs. */
  protected readonly done = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly saving = signal(false);

  constructor() {
    // a different sheet clears the box
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.text.set('');
        this.done.set(null);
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
    this.done.set(null);
    this.saving.set(true);
    try {
      const result = await this.session.importOpenings(this.text());
      if (typeof result === 'string') this.error.set(result);
      else {
        this.done.set(result);
        this.text.set('');
      }
    } finally {
      this.saving.set(false);
    }
  }
}
