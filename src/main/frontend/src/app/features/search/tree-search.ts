import { HttpClient } from '@angular/common/http';
import { Component, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

interface SearchResult {
  lines: string[];
}

interface TreeExport {
  rows: string[][];
}

/** Search the sheet's tree: every person on this sheet and every other sheet of its tree whose name or an
 *  alias contains the text (case ignored), as "<sheet id> <name> <due-total>" — this sheet's people first in
 *  list order, then the other sheets' by sheet id. */
@Component({
  selector: 'app-tree-search',
  template: `
    <section aria-labelledby="search-heading">
      <h2 id="search-heading">Search the tree</h2>
      <form (submit)="search($event)" aria-label="Search the tree">
        <label for="search-name">Name or alias contains</label>
        <input id="search-name" data-testid="search-name" [value]="text()" (input)="onInput($event)" />
        <button type="submit" data-testid="search" [disabled]="busy()">Search</button>
        <span aria-live="polite">Found <span data-testid="search-count">{{ count() }}</span></span>
        @if (error(); as err) {
          <p role="alert" data-testid="search-error">{{ err }}</p>
        }
      </form>
      <ul aria-label="Search results">
        @for (line of lines(); track $index) {
          <li data-testid="search-line">{{ line }}</li>
        }
      </ul>
      <button type="button" data-testid="export-tree" (click)="exportTree()">Export the tree's people as CSV</button>
      @if (exportError(); as err) {
        <p role="alert" data-testid="export-tree-error">{{ err }}</p>
      }
    </section>
  `,
})
export class TreeSearchSection {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  protected readonly text = signal('');
  protected readonly lines = signal<string[]>([]);
  protected readonly count = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly exportError = signal<string | null>(null);

  constructor() {
    // A newly loaded sheet starts with no results.
    effect(() => {
      this.session.loads();
      untracked(() => {
        this.lines.set([]);
        this.count.set('');
        this.error.set(null);
        this.exportError.set(null);
      });
    });
  }

  protected onInput(e: Event): void {
    this.text.set((e.target as HTMLInputElement).value);
    this.error.set(null);
  }

  protected async search(e: Event): Promise<void> {
    e.preventDefault();
    const sheet = this.session.sheet();
    if (!sheet || this.busy()) return;
    this.error.set(null);
    this.lines.set([]);
    this.count.set('');
    this.busy.set(true);
    try {
      const name = this.text().trim();
      const params: Record<string, string> = name ? { name } : {};
      const res = await firstValueFrom(
        this.http.get<SearchResult>(`/api/sheets/${encodeURIComponent(sheet.id)}/search`, { params }),
      );
      this.lines.set(res.lines);
      this.count.set(String(res.lines.length));
    } catch {
      this.error.set('The search could not be run.');
    } finally {
      this.busy.set(false);
    }
  }

  /**
   * Download the people of the whole tree as CSV: a header "sheet,name,grade,due-total", then this sheet's
   * people in list order, then the other sheets' of the tree by sheet id.
   */
  protected async exportTree(): Promise<void> {
    const sheet = this.session.sheet();
    if (!sheet) return;
    this.exportError.set(null);
    await this.session.settled();
    try {
      const res = await firstValueFrom(
        this.http.get<TreeExport>(`/api/sheets/${encodeURIComponent(sheet.id)}/tree-export`),
      );
      const field = (v: string) => (/[",\r\n]/.test(v) ? `"${v.replace(/"/g, '""')}"` : v);
      const lines = [['sheet', 'name', 'grade', 'due-total'], ...res.rows];
      const csv = lines.map((l) => l.map(field).join(',') + '\n').join('');
      const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }));
      const a = document.createElement('a');
      a.href = url;
      a.download = `tree-${sheet.id}.csv`;
      a.click();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch {
      this.exportError.set('The tree could not be exported.');
    }
  }
}
