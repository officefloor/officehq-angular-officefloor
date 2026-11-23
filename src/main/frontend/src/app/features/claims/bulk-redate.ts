import { Component, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { BulkRedateResult, SheetStore } from '../../core/sheet-store';

// Re-date the ticked claims together, then show how many were re-dated and how many refused.
@Component({
  selector: 'app-bulk-redate',
  template: `
    <section aria-label="Bulk re-date claims">
      <label for="bulk-redate-date">Re-date selected claims to</label>
      <input
        id="bulk-redate-date"
        type="text"
        placeholder="yyyy-mm-dd"
        data-testid="bulk-redate-date"
        [value]="date()"
        (input)="onDate($event)"
      />
      <button type="button" data-testid="bulk-redate" (click)="redate()">Re-date selected claims</button>
      @if (result(); as r) {
        <p role="status">
          Re-dated <span data-testid="bulk-redated">{{ r.redated }}</span>,
          refused <span data-testid="bulk-redate-refused">{{ r.refused }}</span>
        </p>
      }
      @if (error()) {
        <p role="alert" data-testid="bulk-redate-error">{{ error() }}</p>
      }
    </section>
  `,
})
export class BulkRedate {
  private readonly sheets = inject(SheetStore);
  protected readonly date = signal('');
  protected readonly result = signal<BulkRedateResult | null>(null);
  protected readonly error = signal('');
  /** A bulk re-date is waiting for its answer: another press meanwhile is ignored. */
  private busy = false;

  protected onDate(e: Event): void {
    this.date.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async redate(): Promise<void> {
    if (this.busy) return;
    this.busy = true;
    // the old counts go as soon as the button is pressed, so two equal results are told apart
    this.result.set(null);
    this.error.set('');
    try {
      const ids = [...this.sheets.selectedClaims()];
      if (ids.length === 0) {
        this.error.set('Select the claims to re-date.');
        return;
      }
      this.result.set(await this.sheets.bulkRedate(ids, this.date().trim()));
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.error.set(reason || 'The claims could not be re-dated.');
    } finally {
      this.busy = false;
    }
  }
}
