import { Component, inject, signal } from '@angular/core';
import { ClaimsStore } from './claims-store';

// The paste box: lines of name,amount,date,note each add an OPEN claim for the named person (or update
// and open a matching draft). Every line is checked before any goes through; the count shows how many did.
@Component({
  selector: 'app-paste-claims',
  template: `
    <form (submit)="submit($event)" class="paste" aria-label="Paste claims">
      <label for="paste-claims">Paste claims (name,amount,date,note — one per line)</label>
      <textarea id="paste-claims" data-testid="paste-claims" rows="4" [value]="text()"
        (input)="text.set($any($event.target).value); error.set(null)"></textarea>
      <button type="submit" data-testid="paste-submit" [disabled]="busy()">Add pasted claims</button>
      @if (added() !== null) {
        <span>Opened <strong data-testid="paste-added">{{ added() }}</strong></span>
      }
    </form>
    @if (error(); as err) {
      <p role="alert" class="error" data-testid="paste-error">{{ err }}</p>
    }
  `,
  styles: `
    .paste { display: flex; gap: 0.5rem; align-items: flex-start; flex-wrap: wrap; margin-top: 0.75rem; }
    .paste label { flex-basis: 100%; }
    textarea { min-width: 20rem; }
    .error { color: #b00020; }
  `,
})
export class PasteClaims {
  private readonly claims = inject(ClaimsStore);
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
      this.error.set('Paste at least one line of name,amount,date,note.');
      return;
    }
    this.busy.set(true);
    try {
      this.added.set(await this.claims.paste(this.text()));
      this.text.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : 'The claims could not be pasted.');
    } finally {
      this.busy.set(false);
    }
  }
}
