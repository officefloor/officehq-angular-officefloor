import { Component, inject } from '@angular/core';
import { money } from '../../core/claims';
import { Figures } from '../../core/figures';
import { People } from '../../core/people';

// The header shown at all times: the people on the sheet (retired included), the claims per status
// as the summary counts them, and the sheet's due-total and overdue-total as the people panel shows them.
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
  protected readonly money = money;
}
