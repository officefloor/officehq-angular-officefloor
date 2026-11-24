import { Component, computed, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { BulkVoidResult, SheetStore } from '../../core/sheet-store';

// Void the ticked claims together (with a reason while the sheet has void reasons), then show how many
// were voided and how many refused.
@Component({
  selector: 'app-bulk-void',
  template: `
    <section aria-label="Bulk void claims">
      @if (reasons().length > 0) {
        <label>
          Void reason
          <select data-testid="bulk-void-reason" [value]="reason()" (change)="choose($event)">
            <option value="" [selected]="reason() === ''">Choose a reason</option>
            @for (r of reasons(); track r) {
              <option [value]="r" [selected]="reason() === r">{{ r }}</option>
            }
          </select>
        </label>
      }
      <button type="button" data-testid="bulk-void" (click)="voidAll()">Void selected claims</button>
      @if (result(); as r) {
        <p role="status">
          Voided <span data-testid="bulk-voided">{{ r.voided }}</span>,
          refused <span data-testid="bulk-void-refused">{{ r.refused }}</span>
        </p>
      }
      @if (error()) {
        <p role="alert" data-testid="bulk-void-error">{{ error() }}</p>
      }
    </section>
  `,
})
export class BulkVoid {
  private readonly sheets = inject(SheetStore);
  protected readonly reasons = computed(() => (this.sheets.current()?.voidReasons ?? []).map((r) => r.reason));
  protected readonly reason = signal('');
  protected readonly result = signal<BulkVoidResult | null>(null);
  protected readonly error = signal('');
  /** A bulk void is waiting for its answer: another press meanwhile is ignored. */
  private busy = false;

  protected choose(event: Event): void {
    this.reason.set((event.target as HTMLSelectElement).value);
    this.error.set('');
  }

  protected async voidAll(): Promise<void> {
    if (this.busy) return;
    this.busy = true;
    // the old counts go as soon as the button is pressed, so two equal results are told apart
    this.result.set(null);
    this.error.set('');
    try {
      const ids = [...this.sheets.selectedClaims()];
      if (ids.length === 0) {
        this.error.set('Select the claims to void.');
        return;
      }
      const reason = this.reasons().includes(this.reason()) ? this.reason() : '';
      this.result.set(await this.sheets.bulkVoid(ids, reason));
      this.reason.set('');
    } catch (err) {
      const why =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' ? err.error : '';
      this.error.set(why || 'The claims could not be voided.');
    } finally {
      this.busy = false;
    }
  }
}
