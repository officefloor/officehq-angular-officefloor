import { HttpClient } from '@angular/common/http';
import { Component, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { errorMessage, Session } from '../../core/session';

/** The server's answer: one line per person found, in order. */
interface SearchResult {
  lines: string[];
}

/** Search over the sheet and every other sheet of its tree: every person whose name or an alias
 *  contains the typed text (case ignored), one line per person as "<sheet id> <name> <due-total>",
 *  this sheet's people first in list order, then the other sheets' by sheet id. */
@Component({
  selector: 'app-tree-search',
  template: `
    <form (submit)="submit($event)" aria-label="Search the tree">
      <label for="search-name">Search the tree by name or alias</label>
      <input id="search-name" data-testid="search-name" type="search" [value]="text()" (input)="onText($event)" />
      <button type="submit" data-testid="search" [disabled]="busy()">Search</button>
      @if (lines() !== null) {
        <p aria-live="polite">Found: <span data-testid="search-count">{{ lines()!.length }}</span></p>
        <ul>
          @for (line of lines(); track $index) {
            <li data-testid="search-line">{{ line }}</li>
          }
        </ul>
      }
      @if (error()) {
        <p role="alert" data-testid="search-error">{{ error() }}</p>
      }
    </form>
  `,
})
export class TreeSearch {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  protected readonly text = signal('');
  protected readonly lines = signal<string[] | null>(null);
  protected readonly error = signal('');
  protected readonly busy = signal(false);
  private seq = 0;

  constructor() {
    effect(() => {
      this.session.sheetId();
      this.session.loads();
      this.seq++;
      this.lines.set(null);
      this.error.set('');
    });
  }

  protected onText(e: Event): void {
    this.text.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    const sheet = this.session.sheetId();
    if (!sheet || this.busy()) return;
    const seq = ++this.seq;
    this.error.set('');
    this.lines.set(null);
    this.busy.set(true);
    try {
      const r = await firstValueFrom(
        this.http.get<SearchResult>(`/api/sheets/${encodeURIComponent(sheet)}/search`, {
          params: { text: this.text() },
        }),
      );
      if (seq === this.seq) this.lines.set(r.lines);
    } catch (err) {
      if (seq === this.seq) this.error.set(errorMessage(err, 'Could not search.'));
    } finally {
      this.busy.set(false);
    }
  }
}
