import { Component, inject, signal } from '@angular/core';
import { GRADES, Session } from '../../core/session';
import { gradeDueTotals } from '../summary/summary';

// Compares the loaded sheet's summary due-total per grade with another sheet's; no lines when that sheet does not exist.
@Component({
  selector: 'app-sheet-compare',
  template: `
    <section aria-labelledby="sheet-compare-heading">
      <h2 id="sheet-compare-heading">Compare with another sheet</h2>
      <form (submit)="compare($event)" aria-label="Compare with another sheet">
        <label for="compare-sheet">Other sheet id</label>
        <input id="compare-sheet" data-testid="compare-sheet" [value]="other()"
          (input)="other.set($any($event.target).value); error.set(null)" />
        <button type="submit" data-testid="compare">Compare</button>
        @if (error(); as err) {
          <p role="alert" data-testid="compare-error">{{ err }}</p>
        }
      </form>
      <ul aria-label="Sheet comparison">
        @for (line of lines(); track $index) {
          <li data-testid="compare-line">{{ line }}</li>
        }
      </ul>
    </section>
  `,
})
export class SheetCompare {
  private readonly session = inject(Session);
  protected readonly other = signal('');
  protected readonly lines = signal<readonly string[]>([]);
  protected readonly error = signal<string | null>(null);

  protected async compare(event: Event): Promise<void> {
    event.preventDefault();
    this.lines.set([]);
    this.error.set(null);
    try {
      const other = await this.session.peekSheet(this.other());
      if (!other) return;
      const mine = gradeDueTotals(this.session.sheet());
      const theirs = gradeDueTotals(other);
      const grades = [...new Set([...GRADES, ...Object.keys(mine), ...Object.keys(theirs)])];
      this.lines.set(grades.map((g) => `${g} ${mine[g] ?? '0.00'} ${theirs[g] ?? '0.00'}`));
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : String(e));
    }
  }
}
