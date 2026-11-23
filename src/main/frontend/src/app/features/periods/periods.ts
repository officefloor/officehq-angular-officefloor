import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { SheetStore } from '../../core/sheet-store';

const DATE = /^\d{4}-\d{2}-\d{2}$/;

// The sheet's periods, each with the due-total of the counting claims dated in it (fixed once it is
// closed), whether it is closed, a button that closes it and one that reopens it (stewards only), and a form that adds one.
@Component({
  selector: 'app-periods',
  template: `
    <section aria-label="Periods">
      <h2>Periods</h2>
      <table>
        <caption>Periods and their due-totals</caption>
        <thead>
          <tr>
            <th scope="col">Period</th>
            <th scope="col">From</th>
            <th scope="col">To</th>
            <th scope="col">Due-total</th>
            <th scope="col">Closed</th>
            <th scope="col">Actions</th>
          </tr>
        </thead>
        <tbody>
          @for (p of periods(); track p.name) {
            <tr [attr.data-testid]="'period-row-' + p.name">
              <th scope="row" data-testid="period-name">{{ p.name }}</th>
              <td data-testid="period-from">{{ p.from }}</td>
              <td data-testid="period-to">{{ p.to }}</td>
              <td data-testid="period-due-total">{{ p.dueTotal }}</td>
              <td data-testid="period-closed">{{ p.closed }}</td>
              <td>
                @if (p.closed === 'no') {
                  <button
                    type="button"
                    data-testid="period-close"
                    [attr.aria-label]="'Close period ' + p.name"
                    (click)="close(p.name)"
                  >
                    Close
                  </button>
                }
                <button
                  type="button"
                  data-testid="period-reopen"
                  [attr.aria-label]="'Reopen period ' + p.name"
                  (click)="reopen(p.name)"
                >
                  Reopen
                </button>
                @if (rowErrors()[p.name]; as rowError) {
                  <p role="alert" data-testid="period-error">{{ rowError }}</p>
                }
              </td>
            </tr>
          }
        </tbody>
      </table>
      <form (submit)="submit($event)" aria-label="Add period">
        <label for="period-form-name">Name</label>
        <input
          id="period-form-name"
          data-testid="period-form-name"
          [value]="name()"
          (input)="onName($event)"
        />
        <label for="period-form-from">From</label>
        <input
          id="period-form-from"
          type="date"
          data-testid="period-form-from"
          [value]="from()"
          (input)="onFrom($event)"
        />
        <label for="period-form-to">To</label>
        <input
          id="period-form-to"
          type="date"
          data-testid="period-form-to"
          [value]="to()"
          (input)="onTo($event)"
        />
        <button type="submit" data-testid="period-form-submit">Add period</button>
        @if (error()) {
          <p role="alert" data-testid="period-form-error">{{ error() }}</p>
        }
      </form>
    </section>
  `,
})
export class Periods {
  private readonly sheets = inject(SheetStore);
  protected readonly periods = computed(() => this.sheets.current()?.periods ?? []);
  protected readonly name = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal('');
  /** Each period's last refused action, by name; cleared when its next action is taken. */
  protected readonly rowErrors = signal<Record<string, string>>({});
  /** A submit is waiting for its answer: another submit meanwhile is ignored. */
  private busy = false;
  private readonly sheetId = computed(() => this.sheets.current()?.id ?? '');

  constructor() {
    // A different sheet empties the form.
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.name.set('');
        this.from.set('');
        this.to.set('');
        this.error.set('');
        this.rowErrors.set({});
      });
    });
  }

  protected onName(e: Event): void {
    this.name.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected onFrom(e: Event): void {
    this.from.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected onTo(e: Event): void {
    this.to.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy) return;
    this.busy = true;
    try {
      await this.save();
    } finally {
      this.busy = false;
    }
  }

  protected async close(name: string): Promise<void> {
    this.setRowError(name, '');
    try {
      await this.sheets.closePeriod(name);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(name, reason || 'The period could not be closed.');
    }
  }

  protected async reopen(name: string): Promise<void> {
    this.setRowError(name, '');
    try {
      await this.sheets.reopenPeriod(name);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(name, reason || 'The period could not be reopened.');
    }
  }

  private setRowError(name: string, message: string): void {
    this.rowErrors.update((all) => {
      const next = { ...all };
      if (message) next[name] = message;
      else delete next[name];
      return next;
    });
  }

  private async save(): Promise<void> {
    this.error.set('');
    const name = this.name().trim();
    if (name === '') {
      this.error.set('Type a name for the period.');
      return;
    }
    const from = this.from().trim();
    const to = this.to().trim();
    if (!DATE.test(from) || !DATE.test(to)) {
      this.error.set('The from and to dates must be real dates (yyyy-mm-dd).');
      return;
    }
    if (from > to) {
      this.error.set('The from-date must be on or before the to-date.');
      return;
    }
    try {
      await this.sheets.addPeriod({ name, from, to });
      this.name.set('');
      this.from.set('');
      this.to.set('');
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.error.set(reason || 'The period could not be added.');
    }
  }
}
