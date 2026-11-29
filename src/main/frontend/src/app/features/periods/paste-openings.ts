import { Component, inject, signal } from '@angular/core';
import { PeriodsStore } from './periods-store';

// The openings box: lines of name,period,amount each add an opening balance to the person's carried
// figure for the period. Every line is checked before any goes through; the count shows how many did.
@Component({
  selector: 'app-paste-openings',
  template: `
    <form (submit)="submit($event)" class="paste" aria-label="Paste opening balances">
      <label for="opening-import">Paste opening balances (name,period,amount — one per line)</label>
      <textarea id="opening-import" data-testid="opening-import" rows="3" [value]="text()"
        (input)="text.set($any($event.target).value); error.set(null)"></textarea>
      <button type="submit" data-testid="opening-import-submit" [disabled]="busy()">Add opening balances</button>
      @if (added() !== null) {
        <span>Added <strong data-testid="opening-import-done">{{ added() }}</strong></span>
      }
    </form>
    @if (error(); as err) {
      <p role="alert" class="error" data-testid="opening-error">{{ err }}</p>
    }
  `,
  styles: `
    .paste { display: flex; gap: 0.5rem; align-items: flex-start; flex-wrap: wrap; margin-top: 0.75rem; }
    .paste label { flex-basis: 100%; }
    textarea { min-width: 20rem; }
    .error { color: #b00020; }
  `,
})
export class PasteOpenings {
  private readonly periods = inject(PeriodsStore);
  protected readonly text = signal('');
  protected readonly added = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    this.added.set(null);
    if (!this.text().trim()) {
      this.error.set('Paste at least one line of name,period,amount.');
      return;
    }
    this.busy.set(true);
    try {
      this.added.set(await this.periods.pasteOpenings(this.text()));
      this.text.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : 'The opening balances could not be pasted.');
    } finally {
      this.busy.set(false);
    }
  }
}
