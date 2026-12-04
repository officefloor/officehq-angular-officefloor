import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { Session, errorText } from '../../core/session';
import { CompareApi } from './compare-api';

/** One grade of this sheet's summary with its due-total. */
export interface GradeDue {
  grade: string;
  dueTotal: string;
}

// Compares this sheet's summary due-total per grade with another sheet's.
@Component({
  selector: 'app-sheet-compare',
  template: `
    <section aria-labelledby="compare-heading">
      <h3 id="compare-heading">Compare with another sheet</h3>
      <form (submit)="submit($event)">
        <label for="compare-sheet">Other sheet id</label>
        <input
          id="compare-sheet"
          data-testid="compare-sheet"
          [value]="other()"
          (input)="other.set(asValue($event)); error.set(null)"
        />
        <button type="submit" data-testid="compare">Compare</button>
        @if (error(); as err) {
          <p role="alert" data-testid="compare-error">{{ err }}</p>
        }
      </form>
      @if (compared(); as c) {
        <p>Due total by grade: this sheet, then {{ c }}</p>
      }
      <ul>
        @for (l of lines(); track l.grade) {
          <li data-testid="compare-line">{{ l.grade }} {{ l.mine }} {{ l.theirs }}</li>
        }
      </ul>
    </section>
  `,
})
export class SheetCompare {
  private readonly session = inject(Session);
  private readonly api = inject(CompareApi);

  /** This sheet's summary due-total per grade, as shown. */
  readonly grades = input.required<readonly GradeDue[]>();

  protected readonly other = signal('');
  protected readonly error = signal<string | null>(null);
  /** The sheet last compared with, and its totals; null: none (or it does not exist). */
  protected readonly compared = signal<string | null>(null);
  private readonly theirs = signal<Record<string, string> | null>(null);
  private seq = 0;

  protected readonly lines = computed(() => {
    const theirs = this.theirs();
    if (theirs === null) return [];
    return this.grades().map((g) => ({ grade: g.grade, mine: g.dueTotal, theirs: theirs[g.grade] ?? '0.00' }));
  });

  constructor() {
    // another sheet loaded: the old comparison no longer applies
    effect(() => {
      this.session.sheetId();
      this.seq++;
      this.theirs.set(null);
      this.compared.set(null);
      this.error.set(null);
    });
  }

  protected submit(event: Event): void {
    event.preventDefault();
    const other = this.other().trim();
    const seq = ++this.seq;
    this.theirs.set(null);
    this.compared.set(null);
    this.error.set(null);
    if (other === '') {
      this.error.set('Enter a sheet id to compare with.');
      return;
    }
    this.api.gradeDueTotals(other).subscribe({
      next: (r) => {
        if (seq !== this.seq) return;
        if (r.exists) {
          this.compared.set(other);
          this.theirs.set(r.gradeDueTotals);
        }
      },
      error: (e: unknown) => {
        if (seq !== this.seq) return;
        this.error.set(errorText(e));
      },
    });
  }

  protected asValue(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }
}
