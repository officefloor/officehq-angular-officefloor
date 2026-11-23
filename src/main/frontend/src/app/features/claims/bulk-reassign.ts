import { Component, computed, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { BulkReassignResult, SheetStore } from '../../core/sheet-store';

// Move the ticked claims to a chosen person together, then show how many were moved and how many refused.
@Component({
  selector: 'app-bulk-reassign',
  template: `
    <section aria-label="Bulk move claims">
      <label for="bulk-reassign-to">Move selected claims to</label>
      <select id="bulk-reassign-to" data-testid="bulk-reassign-to" (change)="onTo($event)">
        <option value="" [selected]="to() === null">Choose a person</option>
        @for (p of people(); track p.id) {
          <option [value]="p.id" [selected]="to() === p.id">{{ p.name }}</option>
        }
      </select>
      <button type="button" data-testid="bulk-reassign" (click)="reassign()">Move selected claims</button>
      @if (result(); as r) {
        <p role="status">
          Moved <span data-testid="bulk-reassigned">{{ r.reassigned }}</span>,
          refused <span data-testid="bulk-reassign-refused">{{ r.refused }}</span>
        </p>
      }
      @if (error()) {
        <p role="alert" data-testid="bulk-reassign-error">{{ error() }}</p>
      }
    </section>
  `,
})
export class BulkReassign {
  private readonly sheets = inject(SheetStore);
  protected readonly people = computed(() => this.sheets.current()?.people ?? []);
  protected readonly to = signal<number | null>(null);
  protected readonly result = signal<BulkReassignResult | null>(null);
  protected readonly error = signal('');
  /** A bulk move is waiting for its answer: another press meanwhile is ignored. */
  private busy = false;

  protected onTo(e: Event): void {
    const value = (e.target as HTMLSelectElement).value;
    this.to.set(value ? Number(value) : null);
    this.error.set('');
  }

  protected async reassign(): Promise<void> {
    if (this.busy) return;
    this.busy = true;
    // the old counts go as soon as the button is pressed, so two equal results are told apart
    this.result.set(null);
    this.error.set('');
    try {
      const ids = [...this.sheets.selectedClaims()];
      if (ids.length === 0) {
        this.error.set('Select the claims to move.');
        return;
      }
      const to = this.to();
      if (to === null) {
        this.error.set('Choose the person the claims move to.');
        return;
      }
      this.result.set(await this.sheets.bulkReassign(ids, to));
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.error.set(reason || 'The claims could not be moved.');
    } finally {
      this.busy = false;
    }
  }
}
