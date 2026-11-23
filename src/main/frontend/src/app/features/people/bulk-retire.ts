import { Component, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { SheetStore } from '../../core/sheet-store';

// Retire the ticked people together from a date (blank: the sheet's today), then show how many were
// retired.
@Component({
  selector: 'app-bulk-retire',
  template: `
    <section aria-label="Retire selected people">
      <label for="bulk-retire-date">Retire selected from (blank: today)</label>
      <input
        id="bulk-retire-date"
        type="text"
        placeholder="yyyy-mm-dd"
        data-testid="bulk-retire-date"
        [value]="from()"
        (input)="onFrom($event)"
      />
      <button type="button" data-testid="bulk-retire" (click)="apply()">Retire selected people</button>
      @if (retired() !== null) {
        <p role="status">Retired <span data-testid="bulk-retired">{{ retired() }}</span></p>
      }
      @if (error()) {
        <p role="alert" data-testid="person-error">{{ error() }}</p>
      }
    </section>
  `,
})
export class BulkRetire {
  private readonly sheets = inject(SheetStore);
  protected readonly from = signal('');
  protected readonly retired = signal<number | null>(null);
  protected readonly error = signal('');
  /** A bulk retire is waiting for its answer: another press meanwhile is ignored. */
  private busy = false;

  protected onFrom(e: Event): void {
    this.from.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async apply(): Promise<void> {
    if (this.busy) return;
    this.busy = true;
    // the old count goes as soon as the button is pressed, so two equal results are told apart
    this.retired.set(null);
    this.error.set('');
    try {
      const ids = [...this.sheets.selectedPeople()];
      if (ids.length === 0) {
        this.error.set('Select the people to retire.');
        return;
      }
      const from = this.from().trim();
      if (from !== '' && !/^\d{4}-\d{2}-\d{2}$/.test(from)) {
        this.error.set('The retirement date must be a real date (yyyy-mm-dd).');
        return;
      }
      const result = await this.sheets.bulkRetire(ids, from);
      this.retired.set(result.retired);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : err instanceof Error && !(err instanceof HttpErrorResponse)
            ? err.message
            : '';
      this.error.set(reason || 'The people could not be retired.');
    } finally {
      this.busy = false;
    }
  }
}
