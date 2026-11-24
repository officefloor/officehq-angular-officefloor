import { Component, inject } from '@angular/core';
import { money } from '../claims/claims';
import { People } from '../people/people';
import { DueTotals } from './due-totals';

/** The sheet's counters, shown at all times: its people (retired included), its claims per status,
 *  its due-total and its overdue-total — the same figures the summary and the totals show. */
@Component({
  selector: 'app-sheet-header',
  template: `
    <header aria-label="Sheet counters" data-testid="header">
      <dl class="counters">
        <div>
          <dt>People</dt>
          <dd data-testid="header-people-count">{{ people.list().length }}</dd>
        </div>
        @for (s of dueTotals.byStatus(); track s.status) {
          <div>
            <dt>{{ s.status }}</dt>
            <dd [attr.data-testid]="'header-claims-' + s.status + '-count'">{{ s.count }}</dd>
          </div>
        }
        <div>
          <dt>Due total</dt>
          <dd data-testid="header-due-total">{{ money(dueTotals.sheetDueCents()) }}</dd>
        </div>
        <div>
          <dt>Overdue total</dt>
          <dd data-testid="header-overdue-total">{{ money(dueTotals.sheetOverdue().cents) }}</dd>
        </div>
      </dl>
    </header>
  `,
  styles: `
    .counters { display: flex; flex-wrap: wrap; gap: 0.5rem 1.5rem; margin: 0; }
    .counters div { display: flex; gap: 0.4rem; }
    dt { font-weight: normal; }
    dd { margin: 0; font-weight: bold; }
  `,
})
export class SheetHeader {
  protected readonly people = inject(People);
  protected readonly dueTotals = inject(DueTotals);
  protected readonly money = money;
}
