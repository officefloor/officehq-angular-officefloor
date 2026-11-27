import { Component, computed, input } from '@angular/core';
import { Person } from '../../core/session';
import { countByStatus } from '../summary/summary';

// Counters shown at all times: people on the sheet (retired included), claims per status (the
// summary's counts), and the sheet's due-total and overdue-total (the sheet's totals).
@Component({
  selector: 'app-header',
  template: `
    <header aria-label="Sheet counters">
      <dl class="counters">
        <div>
          <dt>People</dt>
          <dd data-testid="header-people-count">{{ people().length }}</dd>
        </div>
        @for (s of byStatus(); track s.status) {
          <div>
            <dt>{{ s.status }}</dt>
            <dd [attr.data-testid]="'header-claims-' + s.status + '-count'">{{ s.count }}</dd>
          </div>
        }
        <div>
          <dt>Due-total</dt>
          <dd data-testid="header-due-total">{{ dueTotal() }}</dd>
        </div>
        <div>
          <dt>Overdue-total</dt>
          <dd data-testid="header-overdue-total">{{ overdueTotal() }}</dd>
        </div>
      </dl>
    </header>
  `,
  styles: `
    .counters { display: flex; flex-wrap: wrap; gap: 1rem; margin: 0; }
    .counters div { display: flex; gap: 0.25rem; }
    .counters dd { margin: 0; font-weight: bold; }
  `,
})
export class Header {
  readonly people = input.required<Person[]>();
  readonly dueTotal = input.required<string>();
  readonly overdueTotal = input.required<string>();

  protected readonly byStatus = computed(() => countByStatus(this.people()));
}
