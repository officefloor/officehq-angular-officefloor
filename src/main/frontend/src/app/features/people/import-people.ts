import { Component, inject, signal } from '@angular/core';
import { PeopleStore } from './people-store';

// The import box: lines of name,grade,terms,contact add a person each, as the person form would.
// Every line is checked before any is added; the count shows how many were added.
@Component({
  selector: 'app-import-people',
  template: `
    <form (submit)="submit($event)" class="import" aria-label="Import people">
      <label for="import-people">Import people (name,grade,terms,contact — one per line)</label>
      <textarea id="import-people" data-testid="import-people" rows="4" [value]="text()"
        (input)="text.set($any($event.target).value); error.set(null)"></textarea>
      <button type="submit" data-testid="import-submit" [disabled]="busy()">Import people</button>
      @if (added() !== null) {
        <span>Added <strong data-testid="import-added">{{ added() }}</strong></span>
      }
    </form>
    @if (error(); as err) {
      <p role="alert" class="error" data-testid="import-error">{{ err }}</p>
    }
  `,
  styles: `
    .import { display: flex; gap: 0.5rem; align-items: flex-start; flex-wrap: wrap; margin-top: 0.75rem; }
    .import label { flex-basis: 100%; }
    textarea { min-width: 20rem; }
    .error { color: #b00020; }
  `,
})
export class ImportPeople {
  private readonly people = inject(PeopleStore);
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
      this.error.set('Paste at least one line of name,grade,terms,contact.');
      return;
    }
    this.busy.set(true);
    try {
      this.added.set(await this.people.importPeople(this.text()));
      this.text.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : 'The people could not be imported.');
    } finally {
      this.busy.set(false);
    }
  }
}
