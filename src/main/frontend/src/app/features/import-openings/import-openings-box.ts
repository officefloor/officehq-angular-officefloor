import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { Openings } from '../../core/openings';
import { Session } from '../../core/session';

// The opening balance box: lines of name,period,amount each add the amount to that person's carried figure for the
// period. Every line is checked first; if any fails, nothing is added and the box shows why.
@Component({
  selector: 'app-import-openings-box',
  template: `
    <form (submit)="submit($event)" aria-label="Paste opening balances">
      <label for="opening-import">Opening balances (name,period,amount — one per line)</label>
      <textarea
        id="opening-import"
        data-testid="opening-import"
        rows="4"
        [value]="text()"
        (input)="text.set(value($event)); error.set('')"
      ></textarea>
      <button type="submit" data-testid="opening-import-submit" [attr.aria-busy]="busy()">Paste openings</button>
      <span aria-live="polite">
        @if (done() !== null) {
          added <strong data-testid="opening-import-done">{{ done() }}</strong>
        }
      </span>
    </form>
    @if (error()) {
      <p role="alert" data-testid="opening-error">{{ error() }}</p>
    }
  `,
})
export class ImportOpeningsBox {
  private readonly openings = inject(Openings);
  private readonly session = inject(Session);
  protected readonly text = signal('');
  /** How many lines the last paste took; null while a paste runs or before any. */
  protected readonly done = signal<number | null>(null);
  /** A submit is waiting for its answer; another submit meanwhile is ignored. */
  protected readonly busy = signal(false);
  protected readonly error = signal('');

  protected value(e: Event): string {
    return (e.target as HTMLTextAreaElement).value;
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    this.done.set(null);
    const sheet = this.session.sheet();
    if (!sheet) return;
    if (!this.text().trim()) {
      this.error.set('Paste at least one line of name,period,amount.');
      return;
    }
    this.busy.set(true);
    try {
      const n = await this.openings.importOpenings(sheet.id, this.session.user() ?? '', this.text());
      this.done.set(n);
      this.text.set('');
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.error.set(reason || 'The opening balances could not be pasted.');
    } finally {
      this.busy.set(false);
    }
  }
}
