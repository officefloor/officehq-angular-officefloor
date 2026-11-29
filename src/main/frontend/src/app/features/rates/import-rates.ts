import { Component, inject, signal } from '@angular/core';
import { RatesStore } from './rates-store';

// The rate import box: lines of grade,rate,from,to (the last two may be absent or blank), each set as
// the rate form would. Every line is checked before any is set; the count shows how many were set.
@Component({
  selector: 'app-import-rates',
  template: `
    <form (submit)="submit($event)" class="import" aria-label="Import rates">
      <label for="import-rates">Import rates (grade,rate,from,to — one per line)</label>
      <textarea id="import-rates" data-testid="import-rates" rows="3" [value]="text()"
        (input)="text.set($any($event.target).value); error.set(null)"></textarea>
      <button type="submit" data-testid="import-rates-submit" [disabled]="busy()">Import rates</button>
      @if (count() !== null) {
        <span>Set <strong data-testid="import-rates-set">{{ count() }}</strong></span>
      }
    </form>
    @if (error(); as err) {
      <p role="alert" class="error" data-testid="import-rates-error">{{ err }}</p>
    }
  `,
  styles: `
    .import { display: flex; gap: 0.5rem; align-items: flex-start; flex-wrap: wrap; margin-top: 0.75rem; }
    .import label { flex-basis: 100%; }
    textarea { min-width: 20rem; }
    .error { color: #b00020; }
  `,
})
export class ImportRates {
  private readonly store = inject(RatesStore);
  protected readonly text = signal('');
  protected readonly count = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    this.count.set(null);
    if (!this.text().trim()) {
      this.error.set('Paste at least one line of grade,rate,from,to.');
      return;
    }
    this.busy.set(true);
    try {
      this.count.set(await this.store.importRates(this.text()));
      this.text.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : 'The rates could not be imported.');
    } finally {
      this.busy.set(false);
    }
  }
}
