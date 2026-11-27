import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { FigurePipe } from '../../core/figure.pipe';
import { Session } from '../../core/session';

// The rate import box: lines of grade,rate,from,to each set a rate as the rate form would.
// Every line is checked first; if any fails, nothing is set.
@Component({
  imports: [FigurePipe],
  selector: 'app-import-rates',
  template: `
    <form aria-label="Import rates" (submit)="submit($event)">
      <label for="import-rates">Import rates (grade,rate,from,to per line; from and to optional)</label>
      <textarea
        id="import-rates"
        data-testid="import-rates"
        rows="4"
        [value]="text()"
        (input)="text.set(value($event)); error.set(null)"
      ></textarea>
      <button type="submit" data-testid="import-rates-submit" [disabled]="saving()">Import rates</button>
      @if (set() !== null) {
        <span aria-live="polite">Set <span data-testid="import-rates-set">{{ set() | figure }}</span></span>
      }
      @if (error(); as err) {
        <p role="alert" data-testid="import-rates-error">{{ err | figure }}</p>
      }
    </form>
  `,
})
export class ImportRates {
  private readonly session = inject(Session);
  readonly sheetId = input.required<string>();

  protected readonly text = signal('');
  /** How many the last import set; cleared while the next one runs. */
  protected readonly set = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly saving = signal(false);

  constructor() {
    // a different sheet clears the box
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.text.set('');
        this.set.set(null);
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
    this.set.set(null);
    this.saving.set(true);
    try {
      const result = await this.session.importRates(this.text());
      if (typeof result === 'string') this.error.set(result);
      else {
        this.set.set(result);
        this.text.set('');
      }
    } finally {
      this.saving.set(false);
    }
  }
}
