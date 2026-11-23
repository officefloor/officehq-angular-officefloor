import { HttpClient } from '@angular/common/http';
import { Component, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { SheetService } from '../../core/sheet.service';

interface TreePersonLine {
  sheet: string;
  name: string;
  grade: string;
  dueTotal: string;
}

function csvField(value: string): string {
  return /[",\r\n]/.test(value) ? '"' + value.replace(/"/g, '""') + '"' : value;
}

interface TreeSearchLine {
  sheet: string;
  name: string;
  dueTotal: string;
}

// Search the sheet's tree: every person on this sheet or another sheet of its tree whose name or an
// alias contains the typed text (case ignored), as <sheet id> <name> <due-total>.
@Component({
  selector: 'app-tree-search',
  template: `
    <section aria-labelledby="tree-search-heading">
      <h2 id="tree-search-heading">Search the tree</h2>
      <form (submit)="search($event)" aria-labelledby="tree-search-heading">
        <label for="search-name">Name or alias contains</label>
        <input
          id="search-name"
          data-testid="search-name"
          [value]="text()"
          (input)="text.set(value($event)); error.set(null)"
        />
        <button type="submit" data-testid="search">Search</button>
      </form>
      @if (error(); as err) {
        <p role="alert" data-testid="search-error">{{ err }}</p>
      }
      <p>
        <button type="button" data-testid="export-tree" (click)="exportTree()">Export the tree's people (CSV)</button>
      </p>
      @if (exportError(); as err) {
        <p role="alert" data-testid="export-tree-error">{{ err }}</p>
      }
      <p>Found: <strong data-testid="search-count">{{ count() ?? '' }}</strong></p>
      <ul aria-label="Search results">
        @for (l of lines(); track $index) {
          <li data-testid="search-line">{{ l.sheet }} {{ l.name }} {{ l.dueTotal }}</li>
        }
      </ul>
    </section>
  `,
})
export class TreeSearch {
  private readonly http = inject(HttpClient);
  private readonly sheets = inject(SheetService);

  protected readonly text = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly count = signal<number | null>(null);
  protected readonly lines = signal<TreeSearchLine[]>([]);
  protected readonly exportError = signal<string | null>(null);
  private seq = 0;

  constructor() {
    effect(() => {
      this.sheets.current();
      this.seq++;
      this.error.set(null);
      this.count.set(null);
      this.lines.set([]);
      this.exportError.set(null);
    });
  }

  protected value(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected async search(event: Event): Promise<void> {
    event.preventDefault();
    const seq = ++this.seq;
    this.error.set(null);
    this.count.set(null);
    this.lines.set([]);
    const sheet = this.sheets.current();
    if (!sheet) {
      this.error.set('Load a sheet first.');
      return;
    }
    try {
      const found = await firstValueFrom(
        this.http.get<TreeSearchLine[]>(`/api/sheets/${encodeURIComponent(sheet.id)}/tree-search`, {
          params: { q: this.text() },
        }),
      );
      if (seq !== this.seq) return;
      this.lines.set(found);
      this.count.set(found.length);
    } catch {
      if (seq === this.seq) this.error.set('The tree could not be searched.');
    }
  }

  /** Download every person of the sheet's tree as a CSV file: this sheet first, then the others by sheet id. */
  protected async exportTree(): Promise<void> {
    this.exportError.set(null);
    const sheet = this.sheets.current();
    if (!sheet) {
      this.exportError.set('Load a sheet first.');
      return;
    }
    try {
      const people = await firstValueFrom(
        this.http.get<TreePersonLine[]>(`/api/sheets/${encodeURIComponent(sheet.id)}/tree-people`),
      );
      const lines = ['sheet,name,grade,due-total'];
      for (const p of people) {
        lines.push([p.sheet, p.name, p.grade, p.dueTotal].map(csvField).join(','));
      }
      const blob = new Blob([lines.map((l) => l + '\n').join('')], { type: 'text/csv;charset=utf-8' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = 'tree-people.csv';
      document.body.appendChild(a);
      a.click();
      a.remove();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch {
      this.exportError.set("The tree's people could not be exported.");
    }
  }
}
