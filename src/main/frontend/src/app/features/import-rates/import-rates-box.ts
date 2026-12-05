import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { Rates } from '../../core/rates';
import { Session } from '../../core/session';

// The rate import box: lines of grade,rate,from,to (the last two may be absent or blank) each set a rate, as the
// rate form would. Every line is checked first; if any fails, nothing is set and the box shows why.
@Component({
  selector: 'app-import-rates-box',
  template: `
    <form (submit)="submit($event)" aria-label="Import rates">
      <label for="import-rates">Import rates (grade,rate,from,to — one per line)</label>
      <textarea
        id="import-rates"
        data-testid="import-rates"
        rows="4"
        [value]="text()"
        (input)="text.set(value($event)); error.set('')"
      ></textarea>
      <button type="submit" data-testid="import-rates-submit" [attr.aria-busy]="busy()">Import rates</button>
      <span aria-live="polite">
        @if (set() !== null) {
          set <strong data-testid="import-rates-set">{{ set() }}</strong>
        }
      </span>
    </form>
    @if (error()) {
      <p role="alert" data-testid="import-rates-error">{{ error() }}</p>
    }
  `,
})
export class ImportRatesBox {
  private readonly rates = inject(Rates);
  private readonly session = inject(Session);
  protected readonly text = signal('');
  /** How many the last import set; null while an import runs or before any. */
  protected readonly set = signal<number | null>(null);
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
    this.set.set(null);
    const sheet = this.session.sheet();
    if (!sheet) return;
    if (!this.text().trim()) {
      this.error.set('Paste at least one line of grade,rate,from,to.');
      return;
    }
    this.busy.set(true);
    try {
      const n = await this.rates.importRates(sheet.id, this.session.user() ?? '', this.text());
      this.set.set(n);
      this.text.set('');
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.error.set(reason || 'The rates could not be imported.');
    } finally {
      this.busy.set(false);
    }
  }
}
