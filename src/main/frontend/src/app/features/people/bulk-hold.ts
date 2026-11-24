import { Component, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { SheetStore } from '../../core/sheet-store';

// Hold the ticked people together from a from-date (blank: the sheet's today) to an optional to-date,
// then show how many were held.
@Component({
  selector: 'app-bulk-hold',
  template: `
    <section aria-label="Hold selected people">
      <label for="bulk-hold-from">Hold from (blank: today)</label>
      <input
        id="bulk-hold-from"
        type="text"
        placeholder="yyyy-mm-dd"
        data-testid="bulk-hold-from"
        [value]="from()"
        (input)="onFrom($event)"
      />
      <label for="bulk-hold-to">Hold to (blank: open-ended)</label>
      <input
        id="bulk-hold-to"
        type="text"
        placeholder="yyyy-mm-dd"
        data-testid="bulk-hold-to"
        [value]="to()"
        (input)="onTo($event)"
      />
      <button type="button" data-testid="bulk-hold" (click)="apply()">Hold selected people</button>
      @if (held() !== null) {
        <p role="status">Held <span data-testid="bulk-held">{{ held() }}</span></p>
      }
      @if (error()) {
        <p role="alert" data-testid="person-error">{{ error() }}</p>
      }
    </section>
  `,
})
export class BulkHold {
  private readonly sheets = inject(SheetStore);
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly held = signal<number | null>(null);
  protected readonly error = signal('');
  /** A bulk hold is waiting for its answer: another press meanwhile is ignored. */
  private busy = false;

  protected onFrom(e: Event): void {
    this.from.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected onTo(e: Event): void {
    this.to.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async apply(): Promise<void> {
    if (this.busy) return;
    this.busy = true;
    // the old count goes as soon as the button is pressed, so two equal results are told apart
    this.held.set(null);
    this.error.set('');
    try {
      const ids = [...this.sheets.selectedPeople()];
      if (ids.length === 0) {
        this.error.set('Select the people to hold.');
        return;
      }
      const result = await this.sheets.bulkHold(ids, this.from().trim(), this.to().trim());
      this.held.set(result.held);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : err instanceof Error && !(err instanceof HttpErrorResponse)
            ? err.message
            : '';
      this.error.set(reason || 'The people could not be held.');
    } finally {
      this.busy = false;
    }
  }
}
