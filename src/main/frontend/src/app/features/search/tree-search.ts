import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

function errorText(err: unknown, fallback: string): string {
  return err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== '' ? err.error : fallback;
}

// Search this sheet and every other sheet of its tree for people whose name or an alias contains the text
// (case ignored): one line per person as "<sheet id> <name> <due-total>", this sheet's people first.
@Component({
  selector: 'app-tree-search',
  template: `
    <section aria-labelledby="tree-search-heading">
      <h2 id="tree-search-heading">Search the sheet tree</h2>
      <form aria-label="Search the sheet tree" (submit)="submit($event)">
        <label for="search-name">Name or alias contains</label>
        <input id="search-name" data-testid="search-name" [value]="text()"
          (input)="text.set(inputValue($event)); error.set(null)" />
        <button type="submit" data-testid="search" [disabled]="busy()">Search</button>
        <p>Found: <strong data-testid="search-count">{{ count() ?? '' }}</strong></p>
        @if (error(); as err) {
          <p role="alert" data-testid="search-error">{{ err }}</p>
        }
      </form>
      <ul aria-label="Search results">
        @for (line of lines(); track $index) {
          <li data-testid="search-line">{{ line }}</li>
        }
      </ul>
    </section>
  `,
})
export class TreeSearch {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  protected readonly text = signal('');
  protected readonly lines = signal<string[]>([]);
  protected readonly count = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  private searches = 0;

  constructor() {
    // A (re-)loaded sheet clears the last results.
    effect(() => {
      this.session.sheet();
      this.session.loads();
      untracked(() => {
        this.searches++;
        this.lines.set([]);
        this.count.set(null);
        this.error.set(null);
      });
    });
  }

  protected inputValue(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    const n = ++this.searches;
    this.lines.set([]);
    this.count.set(null);
    this.error.set(null);
    const sheet = this.session.sheet();
    if (sheet === null) {
      this.error.set('Load a sheet first.');
      return;
    }
    this.busy.set(true);
    try {
      const found = await firstValueFrom(
        this.http.get<string[]>(`/api/sheets/${encodeURIComponent(sheet)}/search`, {
          params: { text: this.text() },
        }),
      );
      if (n === this.searches) {
        this.lines.set(found);
        this.count.set(found.length);
      }
    } catch (err) {
      if (n === this.searches) this.error.set(errorText(err, 'The search could not be run.'));
    } finally {
      if (n === this.searches) this.busy.set(false);
    }
  }
}
