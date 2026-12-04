import { Component, inject, output, signal } from '@angular/core';
import { Session, errorText } from '../../core/session';
import { PeriodsApi } from './periods-api';

/** The form to paste opening balances: lines of name,period,amount, all put through or none. */
@Component({
  selector: 'app-opening-import',
  template: `
    <form aria-label="Paste opening balances" (submit)="submit($event)">
      <label for="opening-import">Opening balances (one per line: name,period,amount)</label>
      <textarea
        id="opening-import"
        data-testid="opening-import"
        rows="3"
        [value]="text()"
        (input)="text.set(asValue($event)); error.set(null)"
      ></textarea>
      <button type="submit" data-testid="opening-import-submit">Paste opening balances</button>
      @if (done() !== null) {
        <span role="status">Lines put through: <strong data-testid="opening-import-done">{{ done() }}</strong></span>
      }
      @if (error(); as err) {
        <p role="alert" data-testid="opening-error">{{ err }}</p>
      }
    </form>
  `,
})
export class OpeningImport {
  private readonly session = inject(Session);
  private readonly api = inject(PeriodsApi);

  /** Emitted with the sheet once a paste went through, so its periods can be read again. */
  readonly imported = output<string>();

  protected readonly text = signal('');
  /** How many lines the last paste put through; gone while the next one runs. */
  protected readonly done = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);
  private busy = false;

  protected asValue(event: Event): string {
    return (event.target as HTMLTextAreaElement).value;
  }

  protected submit(event: Event): void {
    event.preventDefault();
    if (this.busy) return;
    this.done.set(null);
    this.error.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.error.set('Load a sheet first.');
      return;
    }
    this.busy = true;
    this.api.importOpenings(sheet, this.text()).subscribe({
      next: (r) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        this.text.set('');
        this.done.set(r.count);
        this.imported.emit(sheet);
      },
      error: (e: unknown) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        this.error.set(errorText(e));
      },
    });
  }
}
