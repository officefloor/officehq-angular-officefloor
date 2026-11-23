import { Component, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { BulkOpenResult, SheetStore } from '../../core/sheet-store';

// Open the ticked claims together, then show how many were opened and how many refused.
@Component({
  selector: 'app-bulk-open',
  template: `
    <section aria-label="Bulk open claims">
      <button type="button" data-testid="bulk-open" (click)="open()">Open selected claims</button>
      @if (result(); as r) {
        <p role="status">
          Opened <span data-testid="bulk-opened">{{ r.opened }}</span>,
          refused <span data-testid="bulk-refused">{{ r.refused }}</span>
        </p>
      }
      @if (error()) {
        <p role="alert" data-testid="bulk-open-error">{{ error() }}</p>
      }
    </section>
  `,
})
export class BulkOpen {
  private readonly sheets = inject(SheetStore);
  protected readonly result = signal<BulkOpenResult | null>(null);
  protected readonly error = signal('');
  /** A bulk open is waiting for its answer: another press meanwhile is ignored. */
  private busy = false;

  protected async open(): Promise<void> {
    if (this.busy) return;
    this.busy = true;
    // the old counts go as soon as the button is pressed, so two equal results are told apart
    this.result.set(null);
    this.error.set('');
    try {
      const ids = [...this.sheets.selectedClaims()];
      if (ids.length === 0) {
        this.error.set('Select the claims to open.');
        return;
      }
      this.result.set(await this.sheets.bulkOpen(ids));
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.error.set(reason || 'The claims could not be opened.');
    } finally {
      this.busy = false;
    }
  }
}
