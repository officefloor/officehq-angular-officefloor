import { Component, inject, signal } from '@angular/core';
import { TreeSearch } from '../../core/tree-search';

// Searches this sheet and every other sheet of its tree for people by name or alias.
@Component({
  selector: 'app-tree-search-box',
  template: `
    <section aria-labelledby="search-heading">
      <h2 id="search-heading">Search the tree</h2>
      <form (submit)="search($event)">
        <label for="search-name">Name or alias contains</label>
        <input id="search-name" data-testid="search-name" [value]="text()" (input)="text.set(value($event)); error.set('')" />
        <button type="submit" data-testid="search">Search</button>
        <p>Found <strong data-testid="search-count">{{ count() }}</strong></p>
        @if (error()) {
          <p role="alert" data-testid="search-error">{{ error() }}</p>
        }
      </form>
      <ol>
        @for (l of lines(); track $index) {
          <li data-testid="search-line">{{ l }}</li>
        }
      </ol>
    </section>
  `,
})
export class TreeSearchBox {
  private readonly treeSearch = inject(TreeSearch);
  protected readonly text = signal('');
  protected readonly lines = signal<string[]>([]);
  protected readonly count = signal('');
  protected readonly error = signal('');
  private seq = 0;

  protected async search(e: Event): Promise<void> {
    e.preventDefault();
    const run = ++this.seq;
    this.count.set('');
    this.lines.set([]);
    this.error.set('');
    try {
      const lines = await this.treeSearch.search(this.text());
      if (run !== this.seq) return;
      this.lines.set(lines);
      this.count.set(String(lines.length));
    } catch {
      if (run === this.seq) this.error.set('The search could not be done.');
    }
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }
}
