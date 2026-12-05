import { Component, computed, inject } from '@angular/core';
import { money } from '../../core/claims';
import { Figures } from '../../core/figures';
import { Periods } from '../../core/periods';

// The classic summary, shown beside the summary: per period its due-total counting each claim by its status now
// (fixed once the period is closed), and the sheet's due-total with no trimming.
@Component({
  selector: 'app-classic-summary-panel',
  template: `
    <section aria-labelledby="classic-summary-heading">
      <h2 id="classic-summary-heading">Classic summary</h2>
      <table>
        <caption>By period</caption>
        <thead>
          <tr><th scope="col">Period</th><th scope="col">Due total</th></tr>
        </thead>
        <tbody>
          @for (p of byPeriod(); track p.name) {
            <tr>
              <th scope="row">{{ p.name }}</th>
              <td [attr.data-testid]="'classic-period-' + p.name + '-due-total'">{{ p.due }}</td>
            </tr>
          }
        </tbody>
      </table>
      <p>Due total: <span data-testid="classic-due-total">{{ dueTotal() }}</span></p>
    </section>
  `,
})
export class ClassicSummaryPanel {
  private readonly periods = inject(Periods);
  private readonly figures = inject(Figures);

  /** Per period (by from-date): its classic due-total — fixed once closed, else live by each claim's status now. */
  protected readonly byPeriod = computed(() => {
    const dues = this.figures.classicPeriodDues();
    return this.periods.sorted().map((p) => ({
      name: p.name,
      due: p.closed ? p.closedTotal : money(dues.get(p.id) ?? 0),
    }));
  });

  /** The sheet's due-total with no trimming. */
  protected readonly dueTotal = computed(() => money(this.figures.classicDueTotal()));
}
