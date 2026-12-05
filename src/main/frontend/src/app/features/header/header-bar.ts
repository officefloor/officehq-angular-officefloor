import { Component, inject } from '@angular/core';
import { money } from '../../core/claims';
import { Consolidated } from '../../core/consolidated';
import { Figures } from '../../core/figures';
import { People } from '../../core/people';

// The header shown at all times: the people on the sheet (retired included), the claims per status
// as the summary counts them, the sheet's due-total and overdue-total as the people panel shows them, and the
// consolidated figures over the sheet and its descendant sheets.
@Component({
  selector: 'app-header-bar',
  template: `
    <header aria-label="Sheet counters">
      <dl class="counters">
        <div>
          <dt>People</dt>
          <dd data-testid="header-people-count">{{ people.list().length }}</dd>
        </div>
        @for (s of figures.statusCounts(); track s.status) {
          <div>
            <dt>{{ s.status }}</dt>
            <dd [attr.data-testid]="'header-claims-' + s.status + '-count'">{{ s.count }}</dd>
          </div>
        }
        <div>
          <dt>Due total</dt>
          <dd data-testid="header-due-total">{{ money(figures.dueTotal()) }}</dd>
        </div>
        <div>
          <dt>Overdue total</dt>
          <dd data-testid="header-overdue-total">{{ money(figures.sheetOverdue().total) }}</dd>
        </div>
      </dl>
      <dl class="counters" aria-label="Consolidated with descendant sheets">
        <div>
          <dt>Consolidated people</dt>
          <dd data-testid="consolidated-people-count">{{ consolidated.peopleCount() }}</dd>
        </div>
        <div>
          <dt>Consolidated due total</dt>
          <dd data-testid="consolidated-due-total">{{ money(consolidated.dueTotal()) }}</dd>
        </div>
        <div>
          <dt>Consolidated overdue total</dt>
          <dd data-testid="consolidated-overdue-total">{{ money(consolidated.overdueTotal()) }}</dd>
        </div>
      </dl>
    </header>
  `,
  styles: `
    .counters { display: flex; flex-wrap: wrap; gap: 1rem; margin: 0 0 1rem; }
    .counters div { display: flex; gap: 0.25rem; }
    dd { margin: 0; font-weight: bold; }
  `,
})
export class HeaderBar {
  protected readonly people = inject(People);
  protected readonly figures = inject(Figures);
  protected readonly consolidated = inject(Consolidated);
  protected readonly money = money;
}
