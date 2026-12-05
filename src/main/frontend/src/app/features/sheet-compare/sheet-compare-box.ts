import { Component, inject, signal } from '@angular/core';
import { AsOf } from '../../core/as-of';
import { money } from '../../core/claims';
import { Consolidated } from '../../core/consolidated';
import { Figures } from '../../core/figures';
import { Session } from '../../core/session';

/** A read of another sheet's per-grade due-totals, for one id. */
interface Pending {
  id: string;
  dues: Promise<Record<string, number> | null>;
}

// Compares this sheet with another, by id: one line per grade of this sheet,
// "<grade> <this sheet's summary due-total> <the other sheet's>" (0.00 for a grade the other sheet has no one on);
// a sheet that does not exist gives no lines.
@Component({
  selector: 'app-sheet-compare-box',
  template: `
    <form (submit)="compare($event)" aria-label="Compare with another sheet">
      <label for="compare-sheet">Compare with sheet id</label>
      <input id="compare-sheet" data-testid="compare-sheet" [value]="other()" (input)="typed(value($event))" />
      <button type="submit" data-testid="compare">Compare sheets</button>
    </form>
    @if (lines().length) {
      <ul aria-label="Sheet comparison">
        @for (l of lines(); track $index) {
          <li data-testid="compare-line">{{ l }}</li>
        }
      </ul>
    }
  `,
})
export class SheetCompareBox {
  private readonly session = inject(Session);
  private readonly figures = inject(Figures);
  private readonly consolidated = inject(Consolidated);
  private readonly asOf = inject(AsOf);
  protected readonly other = signal('');
  protected readonly lines = signal<string[]>([]);
  /** The other sheet read ahead as its id is typed, so a compare answers promptly. */
  private pending: Pending | null = null;
  private run = 0;

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected typed(id: string): void {
    this.other.set(id);
    this.pending = id.trim() ? this.read(id) : null;
  }

  private read(id: string): Pending {
    const dues = this.consolidated.gradeDuesOf(id, this.session.user() ?? '', this.asOf.date()).catch(() => null);
    return { id: id.trim(), dues };
  }

  protected async compare(e: Event): Promise<void> {
    e.preventDefault();
    const run = ++this.run;
    this.lines.set([]);
    const id = this.other().trim();
    if (!id) return;
    const read = this.pending?.id === id ? this.pending : this.read(id);
    this.pending = null;
    const theirs = await read.dues;
    if (run !== this.run || !theirs) return;
    this.lines.set(
      this.figures.gradeDues().map((g) => `${g.grade} ${money(g.due)} ${money(theirs[g.grade] ?? 0)}`),
    );
  }
}
