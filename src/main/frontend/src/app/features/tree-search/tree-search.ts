import { Component, inject, signal } from '@angular/core';
import { Session } from '../../core/session';

// The tree search: every person on this sheet and the other sheets of its tree whose name or an alias contains the
// typed text (case ignored), one line each as "sheet name (grade) due-total". It reads; it changes nothing.
@Component({
  selector: 'app-tree-search',
  template: `
    <section aria-labelledby="tree-search-heading">
      <h2 id="tree-search-heading">Search the tree</h2>
      <form (submit)="search($event)" aria-label="Search the tree">
        <label for="search-name">Name or alias contains</label>
        <input
          id="search-name"
          type="text"
          data-testid="search-name"
          [value]="text()"
          (input)="text.set($any($event.target).value); error.set(null)"
        />
        <button type="submit" data-testid="search">Search</button>
        <p>Found: <span data-testid="search-count">{{ count() }}</span></p>
        @if (error(); as err) {
          <p role="alert" data-testid="search-error">{{ err }}</p>
        }
      </form>
      <ol aria-label="Search results">
        @for (line of lines(); track $index) {
          <li data-testid="search-line">{{ line }}</li>
        }
      </ol>
      <button type="button" data-testid="export-tree" (click)="exportTree()">Export the tree's people (CSV)</button>
      @if (exportError(); as err) {
        <p role="alert" data-testid="export-tree-error">{{ err }}</p>
      }
    </section>
  `,
})
export class TreeSearch {
  private readonly session = inject(Session);
  protected readonly text = signal('');
  protected readonly lines = signal<readonly string[]>([]);
  protected readonly count = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly exportError = signal<string | null>(null);
  /** Counts presses so only the latest press's answer is shown. */
  private request = 0;

  protected async search(event: Event): Promise<void> {
    event.preventDefault();
    const mine = ++this.request;
    this.error.set(null);
    this.count.set('');
    this.lines.set([]);
    try {
      const lines = await this.session.searchTree(this.text());
      if (mine !== this.request) return;
      this.lines.set(lines);
      this.count.set(String(lines.length));
    } catch (e) {
      if (mine === this.request) this.error.set(e instanceof Error ? e.message : String(e));
    }
  }

  /** Downloads the people of the whole tree as a CSV file: sheet,name,grade,due-total, this sheet first. */
  protected async exportTree(): Promise<void> {
    this.exportError.set(null);
    try {
      const rows = await this.session.treePeople();
      const lines = ['sheet,name,grade,due-total', ...rows.map((r) => r.map((v) => csvCell(v ?? '')).join(','))];
      const blob = new Blob([lines.join('\n') + '\n'], { type: 'text/csv;charset=utf-8' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = 'tree-' + (this.session.sheet()?.id ?? 'sheet') + '.csv';
      document.body.appendChild(a);
      a.click();
      a.remove();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch (e) {
      this.exportError.set(e instanceof Error ? e.message : String(e));
    }
  }
}

function csvCell(v: string): string {
  return /[",\r\n]/.test(v) ? '"' + v.replace(/"/g, '""') + '"' : v;
}
