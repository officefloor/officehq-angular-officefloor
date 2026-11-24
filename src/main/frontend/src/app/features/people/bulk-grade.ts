import { Component, computed, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { BASE_GRADES, Grade, SheetStore } from '../../core/sheet-store';

// Give the ticked people a grade together from a from-date (blank: the sheet's today), then show how
// many were changed.
@Component({
  selector: 'app-bulk-grade',
  template: `
    <section aria-label="Grade selected people">
      <label for="bulk-grade">Grade for selected</label>
      <select id="bulk-grade" data-testid="bulk-grade" (change)="onGrade($event)">
        @for (g of grades(); track g) {
          <option [value]="g" [selected]="g === grade()">{{ g }}</option>
        }
      </select>
      <label for="bulk-grade-from">From (blank: today)</label>
      <input
        id="bulk-grade-from"
        type="text"
        placeholder="yyyy-mm-dd"
        data-testid="bulk-grade-from"
        [value]="from()"
        (input)="onFrom($event)"
      />
      <button type="button" data-testid="bulk-grade-apply" (click)="apply()">Grade selected people</button>
      @if (graded() !== null) {
        <p role="status">Changed <span data-testid="bulk-graded">{{ graded() }}</span></p>
      }
      @if (error()) {
        <p role="alert" data-testid="person-error">{{ error() }}</p>
      }
    </section>
  `,
})
export class BulkGrade {
  private readonly sheets = inject(SheetStore);
  protected readonly grades = computed(() => this.sheets.current()?.grades ?? [...BASE_GRADES]);
  protected readonly grade = signal<Grade>('A');
  protected readonly from = signal('');
  protected readonly graded = signal<number | null>(null);
  protected readonly error = signal('');
  /** A bulk grade is waiting for its answer: another press meanwhile is ignored. */
  private busy = false;

  protected onGrade(e: Event): void {
    this.grade.set((e.target as HTMLSelectElement).value as Grade);
    this.error.set('');
  }

  protected onFrom(e: Event): void {
    this.from.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async apply(): Promise<void> {
    if (this.busy) return;
    this.busy = true;
    // the old count goes as soon as the button is pressed, so two equal results are told apart
    this.graded.set(null);
    this.error.set('');
    try {
      const ids = [...this.sheets.selectedPeople()];
      if (ids.length === 0) {
        this.error.set('Select the people to grade.');
        return;
      }
      const from = this.from().trim();
      if (from !== '' && !/^\d{4}-\d{2}-\d{2}$/.test(from)) {
        this.error.set("The grade's from-date must be a date (yyyy-mm-dd).");
        return;
      }
      const result = await this.sheets.bulkGrade(ids, this.grade(), from);
      this.graded.set(result.graded);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : err instanceof Error && !(err instanceof HttpErrorResponse)
            ? err.message
            : '';
      this.error.set(reason || 'The people could not be graded.');
    } finally {
      this.busy = false;
    }
  }
}
