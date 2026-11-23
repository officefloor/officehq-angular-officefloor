import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { SheetStore } from '../../core/sheet-store';

// Make the plans' claims due up to the sheet's today, then show how many were made.
@Component({
  selector: 'app-generate-plans',
  template: `
    <section aria-label="Generate plan claims">
      <button type="button" data-testid="plan-generate" (click)="generate()">Generate plan claims</button>
      @if (made() !== null) {
        <p role="status">Made <span data-testid="plan-generated-count">{{ made() }}</span></p>
      }
      @if (error()) {
        <p role="alert" data-testid="plan-generate-error">{{ error() }}</p>
      }
    </section>
  `,
})
export class GeneratePlans {
  private readonly sheets = inject(SheetStore);
  /** How many claims the last generate made; null while one runs or before any. */
  protected readonly made = signal<number | null>(null);
  protected readonly error = signal('');
  /** A generate is waiting for its answer: another press meanwhile is ignored. */
  private busy = false;
  private readonly sheetId = computed(() => this.sheets.current()?.id ?? '');

  constructor() {
    // A different sheet clears the last result.
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.made.set(null);
        this.error.set('');
      });
    });
  }

  protected async generate(): Promise<void> {
    if (this.busy) return;
    this.busy = true;
    // the old count goes as soon as the button is pressed, so two equal results are told apart
    this.made.set(null);
    this.error.set('');
    try {
      const result = await this.sheets.generatePlans();
      this.made.set(result.made);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.error.set(reason || 'The plan claims could not be generated.');
    } finally {
      this.busy = false;
    }
  }
}
