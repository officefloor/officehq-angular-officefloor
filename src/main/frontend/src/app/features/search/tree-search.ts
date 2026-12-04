import { Component, effect, inject, signal } from '@angular/core';
import { Session, errorText } from '../../core/session';
import { csvField, downloadCsv } from '../../core/csv';
import { SearchApi, SearchHit } from './search-api';

// Search the sheet and every other sheet of its tree for people whose name or an alias contains the text.
@Component({
  selector: 'app-tree-search',
  template: `
    <section aria-labelledby="search-heading">
      <h2 id="search-heading">Search the sheet tree</h2>
      <form data-testid="search-form" (submit)="submit($event)">
        <label for="search-name">Name or alias contains</label>
        <input
          id="search-name"
          data-testid="search-name"
          [value]="text()"
          (input)="text.set(asValue($event)); error.set(null)"
        />
        <button type="submit" data-testid="search">Search</button>
        @if (error(); as err) {
          <p role="alert" data-testid="search-error">{{ err }}</p>
        }
      </form>
      <p>
        <button type="button" data-testid="export-tree" (click)="exportTree()">Export tree people (CSV)</button>
        @if (exportError(); as err) {
          <span role="alert" data-testid="export-tree-error">{{ err }}</span>
        }
      </p>
      <p>Found: <strong data-testid="search-count">{{ count() ?? '' }}</strong></p>
      <ul aria-label="Search results">
        @for (h of hits(); track $index) {
          <li data-testid="search-line">{{ h.sheet }} {{ h.name }} ({{ h.grade }}) {{ h.dueTotal }}</li>
        }
      </ul>
    </section>
  `,
})
export class TreeSearch {
  private readonly session = inject(Session);
  private readonly api = inject(SearchApi);

  protected readonly text = signal('');
  protected readonly hits = signal<readonly SearchHit[]>([]);
  protected readonly count = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly exportError = signal<string | null>(null);
  private seq = 0;

  constructor() {
    // A (re-)loaded sheet clears the last search's results.
    effect(() => {
      this.session.loads();
      this.session.sheetId();
      this.seq++;
      this.hits.set([]);
      this.count.set(null);
      this.error.set(null);
      this.exportError.set(null);
    });
  }

  /**
   * Download the people of the whole tree as CSV: sheet, name, grade, due-total — this sheet's people
   * first in list order, then the other sheets' of the tree by sheet id, each as that sheet shows them.
   */
  protected exportTree(): void {
    this.exportError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.exportError.set('Load a sheet first.');
      return;
    }
    this.api.treePeople(sheet).subscribe({
      next: (people) => {
        if (this.session.sheetId() !== sheet) return;
        const lines = ['sheet,name,grade,due-total'];
        for (const h of people) {
          lines.push([h.sheet, h.name, h.grade, h.dueTotal].map(csvField).join(','));
        }
        downloadCsv(lines, 'tree-people.csv');
      },
      error: (e: unknown) => {
        if (this.session.sheetId() === sheet) this.exportError.set(errorText(e));
      },
    });
  }

  protected asValue(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected submit(event: Event): void {
    event.preventDefault();
    this.error.set(null);
    this.hits.set([]);
    this.count.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.error.set('Load a sheet first.');
      return;
    }
    const seq = ++this.seq;
    this.api.search(sheet, this.text().trim()).subscribe({
      next: (found) => {
        if (seq !== this.seq) return;
        this.hits.set(found);
        this.count.set(found.length);
      },
      error: (e: unknown) => {
        if (seq !== this.seq) return;
        this.error.set(errorText(e));
      },
    });
  }
}
