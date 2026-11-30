import { Component, computed, inject } from '@angular/core';
import { Session } from '../../core/session';
import { GradesStore } from '../grades/grades-store';
import { fixed2 } from '../rates/rates-store';
import { STATUSES, trimmedSum } from '../summary/due-totals';
import { FigurePipe } from '../../core/figure';
import { TreeFigures, distinctPeople } from '../tree/tree-figures';

// The consolidated figures over the active sheet and all its descendants (its children — the sheets
// naming it as their parent — theirs, and so on). The due-total, overdue-total, settled-total, open-total and cut total take every person's figure
// over the whole tree, as each sheet shows it, and leave out the single highest and single lowest when three or
// more have one; the people count counts once those whose names or aliases match (as names are compared). A sheet with no children shows its own figures. While the screen shows
// the sheet as of a date, they are the figures as of that date: the tree as it stood at the end of that day
// and every sheet of it (the active one too, read afresh) as it stood then, with that date as its today.
@Component({
  selector: 'app-consolidated',
  imports: [FigurePipe],
  template: `
    <section aria-label="Consolidated figures" class="consolidated" data-testid="consolidated">
      <span>Consolidated people <strong data-testid="consolidated-people-count">{{ figures()?.people ?? '' }}</strong></span>
      <span>Consolidated due total <strong data-testid="consolidated-due-total">{{ (figures()?.due ?? '') | figure: figLocale() }}</strong></span>
      <span>Consolidated overdue total <strong data-testid="consolidated-overdue-total">{{ (figures()?.overdue ?? '') | figure: figLocale() }}</strong></span>
      <span>Consolidated settled total <strong data-testid="consolidated-settled-total">{{ (figures()?.settled ?? '') | figure: figLocale() }}</strong></span>
      <span>Consolidated open total <strong data-testid="consolidated-open-total">{{ (figures()?.open ?? '') | figure: figLocale() }}</strong></span>
      <span>Consolidated cut total <strong data-testid="consolidated-cut-total">{{ (figures()?.cut ?? '') | figure: figLocale() }}</strong></span>
      @for (g of grades(); track g) {
        <span>Consolidated grade {{ g }} due total <strong [attr.data-testid]="'consolidated-grade-' + g + '-due-total'">{{ (figures() ? (figures()!.grades.get(g) ?? '0.00') : '') | figure: figLocale() }}</strong></span>
      }
      @for (s of statuses; track s) {
        <span>Consolidated {{ s }} claims <strong [attr.data-testid]="'consolidated-status-' + s + '-count'">{{ figures()?.statuses?.get(s) ?? '' }}</strong></span>
      }
    </section>
  `,
  styles: `
    .consolidated { display: flex; gap: 1.25rem; flex-wrap: wrap; padding: 0.5rem 0; border-bottom: 1px solid #ccc; margin-bottom: 0.5rem; }
  `,
})
export class Consolidated {
  /** The signed-in user\'s locale: how figures are shown. */
  protected readonly figLocale = inject(Session).locale;
  private readonly tree = inject(TreeFigures);

  /** The active sheet's grades. */
  protected readonly grades = inject(GradesStore).codes;
  protected readonly statuses = STATUSES;

  protected readonly figures = computed(() => {
    const sum = this.tree.figures();
    if (sum === null) return null;
    return {
      people: distinctPeople(sum.people),
      due: fixed2(trimmedSum(sum.due)),
      overdue: fixed2(trimmedSum(sum.overdue)),
      settled: fixed2(trimmedSum(sum.settled)),
      open: fixed2(trimmedSum(sum.open)),
      cut: fixed2(trimmedSum(sum.cut)),
      grades: new Map([...sum.grades].map(([g, c]) => [g, fixed2(c)] as const)),
      statuses: sum.statuses,
    };
  });
}
