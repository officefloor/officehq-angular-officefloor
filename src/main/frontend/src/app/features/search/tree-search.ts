import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { FigurePipe } from '../../core/figure.pipe';
import { Session } from '../../core/session';

// The tree search: over this sheet and every other sheet of its tree, every person whose name or an alias contains
// the typed text (case ignored), one line per person as `<sheet id> <name> <due-total>` — this sheet's people first
// in list order, then the other sheets' by sheet id. It reads the store each time Search is pressed.
@Component({
  imports: [FigurePipe],
  selector: 'app-tree-search',
  template: `
    <section aria-labelledby="search-heading">
      <h2 id="search-heading">Search the tree</h2>
      <form aria-label="Search the tree" (submit)="search($event)">
        <label for="search-name">Name or alias contains</label>
        <input id="search-name" data-testid="search-name" [value]="text()"
          (input)="text.set(value($event)); error.set(null)" />
        <button type="submit" data-testid="search" [disabled]="loading()">Search</button>
        @if (count() !== null) {
          <p>Found <span data-testid="search-count">{{ count() | figure }}</span></p>
        }
        @if (error(); as err) {
          <p role="alert" data-testid="search-error">{{ err | figure }}</p>
        }
      </form>
      <ol aria-label="Search results">
        @for (line of lines(); track $index) {
          <li data-testid="search-line">{{ line | figure }}</li>
        }
      </ol>
    </section>
  `,
})
export class TreeSearch {
  private readonly session = inject(Session);
  readonly sheetId = input.required<string>();

  protected readonly text = signal('');
  protected readonly lines = signal<string[]>([]);
  protected readonly count = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly loading = signal(false);

  constructor() {
    // a different sheet clears the search
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.text.set('');
        this.lines.set([]);
        this.count.set(null);
        this.error.set(null);
      });
    });
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async search(e: Event): Promise<void> {
    e.preventDefault();
    if (this.loading()) return;
    this.error.set(null);
    this.lines.set([]);
    this.count.set(null);
    this.loading.set(true);
    try {
      const res = await this.session.searchTree(this.text());
      if (typeof res === 'string') this.error.set(res);
      else {
        this.lines.set(res);
        this.count.set(res.length);
      }
    } finally {
      this.loading.set(false);
    }
  }
}
