import { Component, inject, signal } from '@angular/core';
import { SheetStore } from '../../core/sheet-store';

// Searches the active sheet's tree (this sheet, its ancestors and descendants) for people whose name
// or an alias contains the typed text, case ignored. Reads only.
@Component({
  selector: 'app-tree-search',
  template: `
    <section aria-label="Tree search">
      <h2>Search this sheet's tree</h2>
      <form (submit)="search($event)">
        <label for="search-name">Name or alias contains</label>
        <input id="search-name" data-testid="search-name" [value]="text()" (input)="onInput($event)" />
        <button type="submit" data-testid="search">Search</button>
      </form>
      @if (error()) {
        <p role="alert" data-testid="search-error">{{ error() }}</p>
      }
      <p>Found: <strong data-testid="search-count">{{ count() }}</strong></p>
      <ul>
        @for (line of lines(); track $index) {
          <li data-testid="search-line">{{ line }}</li>
        }
      </ul>
    </section>
  `,
})
export class TreeSearch {
  private readonly sheets = inject(SheetStore);
  protected readonly text = signal('');
  protected readonly lines = signal<string[]>([]);
  protected readonly count = signal('');
  protected readonly error = signal('');
  private seq = 0;

  protected onInput(e: Event): void {
    this.text.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async search(e: Event): Promise<void> {
    e.preventDefault();
    const sheet = this.sheets.current();
    if (!sheet) return;
    const mine = ++this.seq;
    this.count.set('');
    this.lines.set([]);
    this.error.set('');
    try {
      const got = await this.sheets.treeSearch(sheet.id, this.text());
      if (mine !== this.seq) return;
      this.lines.set(got);
      this.count.set(String(got.length));
    } catch {
      if (mine === this.seq) this.error.set('The search could not be run.');
    }
  }
}
