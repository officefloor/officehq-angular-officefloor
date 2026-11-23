import { Component, computed, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { BulkSettleResult, SheetStore } from '../../core/sheet-store';

// Settle the ticked claims together, then show how many were settled and how many refused.
@Component({
  selector: 'app-bulk-settle',
  template: `
    <section aria-label="Bulk settle claims">
      <button type="button" data-testid="bulk-settle" (click)="settle()">Settle selected claims</button>
      @if (lastBatch()) {Last batch }<span data-testid="bulk-settle-batch">{{ lastBatch() }}</span>
      @if (result(); as r) {
        <p role="status">
          Settled <span data-testid="bulk-settled">{{ r.settled }}</span>,
          refused <span data-testid="bulk-settle-refused">{{ r.refused }}</span>
        </p>
      }
      @if (error()) {
        <p role="alert" data-testid="bulk-settle-error">{{ error() }}</p>
      }
    </section>
  `,
})
export class BulkSettle {
  private readonly sheets = inject(SheetStore);
  protected readonly result = signal<BulkSettleResult | null>(null);
  protected readonly error = signal('');
  /** The number of the sheet's last bulk-settle batch; '' when there has been none. */
  protected readonly lastBatch = computed(() => this.sheets.current()?.lastBatch ?? '');
  /** A bulk settle is waiting for its answer: another press meanwhile is ignored. */
  private busy = false;

  protected async settle(): Promise<void> {
    if (this.busy) return;
    this.busy = true;
    // the old counts go as soon as the button is pressed, so two equal results are told apart
    this.result.set(null);
    this.error.set('');
    try {
      const ids = [...this.sheets.selectedClaims()];
      if (ids.length === 0) {
        this.error.set('Select the claims to settle.');
        return;
      }
      this.result.set(await this.sheets.bulkSettle(ids));
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.error.set(reason || 'The claims could not be settled.');
    } finally {
      this.busy = false;
    }
  }
}
