import { Component, inject, signal } from '@angular/core';
import { SheetStore } from '../../core/sheet-store';
import { cents, GRADES, text } from './summary';

// Compare this sheet with another by id: one line per grade of this sheet,
// "<grade> <this sheet's summary due-total> <the other sheet's>", 0.00 for a grade the other sheet
// has no one on. A sheet never used gives no lines (and is not created). Reads only.
@Component({
  selector: 'app-sheet-compare',
  template: `
    <section aria-label="Sheet comparison">
      <h2>Compare with another sheet</h2>
      <form (submit)="compare($event)" aria-label="Compare with another sheet">
        <label for="compare-sheet">Other sheet id</label>
        <input id="compare-sheet" data-testid="compare-sheet" [value]="other()" (input)="onInput($event)" />
        <button type="submit" data-testid="compare">Compare</button>
      </form>
      @if (error()) {
        <p role="alert" data-testid="compare-error">{{ error() }}</p>
      }
      <ul aria-label="Sheet comparison lines">
        @for (line of lines(); track $index) {
          <li data-testid="compare-line">{{ line }}</li>
        }
      </ul>
    </section>
  `,
})
export class SheetCompare {
  private readonly sheets = inject(SheetStore);
  protected readonly other = signal('');
  protected readonly lines = signal<string[]>([]);
  protected readonly error = signal('');
  private seq = 0;

  protected onInput(e: Event): void {
    this.other.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async compare(e: Event): Promise<void> {
    e.preventDefault();
    const sheet = this.sheets.current();
    if (!sheet) return;
    const mine = ++this.seq;
    this.lines.set([]);
    this.error.set('');
    const id = this.other().trim();
    if (!id) return;
    try {
      const got = await this.sheets.gradeTotals(id);
      if (mine !== this.seq || !got.exists) return;
      const active = (this.sheets.current()?.people ?? []).filter((p) => p.retired !== 'yes');
      this.lines.set(
        (this.sheets.current()?.grades ?? GRADES).map((grade) => {
          const mineTotal = active
            .filter((p) => p.grade === grade && p.dueTotal !== 'n/a')
            .reduce((sum, p) => sum + cents(p.dueTotal), 0);
          const theirs = got.totals[grade] ?? '0.00';
          return `${grade} ${text(mineTotal)} ${theirs}`;
        }),
      );
    } catch {
      if (mine === this.seq) this.error.set('The comparison could not be run.');
    }
  }
}
