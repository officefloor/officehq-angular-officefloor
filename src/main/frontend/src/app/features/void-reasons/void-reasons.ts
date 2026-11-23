import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { SheetStore } from '../../core/sheet-store';

/** The reason a 400 gave, or `fallback`. */
function reasonOf(err: unknown, fallback: string): string {
  const reason =
    err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' ? err.error : '';
  return reason || fallback;
}

// The sheet's list of void reasons, and a form to add one. While the list is not empty, voiding a claim
// needs a reason chosen from it.
@Component({
  selector: 'app-void-reasons',
  template: `
    <section aria-label="Void reasons">
      <h2>Void reasons</h2>
      <ul>
        @for (r of reasons(); track r) {
          <li [attr.data-testid]="'void-reason-row-' + r">{{ r }}</li>
        } @empty {
          <li>No void reasons.</li>
        }
      </ul>
      <form (submit)="add($event)" aria-label="Add void reason">
        <label for="void-reason-text">Void reason</label>
        <input id="void-reason-text" data-testid="void-reason-text" [value]="text()" (input)="onInput($event)" />
        <button type="submit" data-testid="void-reason-add">Add void reason</button>
        @if (error()) {
          <p role="alert" data-testid="void-reason-error">{{ error() }}</p>
        }
      </form>
    </section>
  `,
})
export class VoidReasons {
  private readonly sheets = inject(SheetStore);
  protected readonly reasons = computed(() => (this.sheets.current()?.voidReasons ?? []).map((v) => v.reason));
  protected readonly text = signal('');
  protected readonly error = signal('');
  private readonly sheetId = computed(() => this.sheets.current()?.id ?? '');
  private busy = false;

  constructor() {
    // A different sheet empties the form.
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.text.set('');
        this.error.set('');
      });
    });
  }

  protected onInput(e: Event): void {
    this.text.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async add(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy) return;
    this.busy = true;
    try {
      this.error.set('');
      const reason = this.text().trim().replace(/\s+/g, ' ');
      if (!reason) {
        this.error.set('Give the void reason.');
        return;
      }
      if (this.reasons().includes(reason)) {
        this.error.set(`"${reason}" is already a void reason.`);
        return;
      }
      try {
        await this.sheets.addVoidReason(reason);
        this.text.set('');
      } catch (err) {
        this.error.set(reasonOf(err, 'The void reason could not be added.'));
      }
    } finally {
      this.busy = false;
    }
  }
}
