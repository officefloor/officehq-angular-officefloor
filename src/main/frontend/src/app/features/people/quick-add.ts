import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { SheetStore } from '../../core/sheet-store';

// The quick-add bar: a name and an amount make a DRAFT claim, dated the sheet's today with an empty
// note, for the named person, who is added with grade A when not on the sheet yet.
@Component({
  selector: 'app-quick-add',
  template: `
    <form (submit)="submit($event)" aria-label="Quick add claim">
      <label for="quick-name">Name</label>
      <input id="quick-name" data-testid="quick-name" [value]="name()" (input)="onName($event)" />
      <label for="quick-amount">Amount</label>
      <input
        id="quick-amount"
        data-testid="quick-amount"
        inputmode="decimal"
        [value]="amount()"
        (input)="onAmount($event)"
      />
      <button type="submit" data-testid="quick-submit">Quick add</button>
      @if (error()) {
        <p role="alert" data-testid="quick-error">{{ error() }}</p>
      }
    </form>
  `,
})
export class QuickAdd {
  private readonly sheets = inject(SheetStore);
  protected readonly name = signal('');
  protected readonly amount = signal('');
  protected readonly error = signal('');
  /** A submit is waiting for its answer: another submit meanwhile is ignored. */
  private busy = false;
  private readonly sheetId = computed(() => this.sheets.current()?.id ?? '');

  constructor() {
    // A different sheet empties the bar.
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.name.set('');
        this.amount.set('');
        this.error.set('');
      });
    });
  }

  protected onName(e: Event): void {
    this.name.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected onAmount(e: Event): void {
    this.amount.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy) return;
    this.busy = true;
    this.error.set('');
    try {
      if (this.name().trim() === '') {
        this.error.set('Type a name for the person.');
        return;
      }
      await this.sheets.quickAdd(this.name().trim(), this.amount().trim());
      this.name.set('');
      this.amount.set('');
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.error.set(reason || 'The claim could not be added.');
    } finally {
      this.busy = false;
    }
  }
}
