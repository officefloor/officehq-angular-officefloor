import { Component, computed, inject } from '@angular/core';
import { PeopleStore } from '../people/people-store';
import { DueTotals } from '../summary/due-totals';

// The sheet's counters, shown at all times: people (retired included), claims per status, and the
// sheet's due-total and overdue-total, and the signed-in user's own (blank when no one on the sheet has their name) — each read from the same figures the summary and rollup show.
@Component({
  selector: 'app-header-counters',
  template: `
    <header aria-label="Sheet counters" class="counters" data-testid="header">
      <span>People <strong data-testid="header-people-count">{{ peopleCount() }}</strong></span>
      @for (s of totals.byStatus(); track s.status) {
        <span>{{ s.status }} <strong [attr.data-testid]="'header-claims-' + s.status + '-count'">{{ s.count }}</strong></span>
      }
      <span>Due total <strong data-testid="header-due-total">{{ totals.dueTotal() }}</strong></span>
      <span>Overdue total <strong data-testid="header-overdue-total">{{ totals.overdueTotals().total }}</strong></span>
      <span>My due total <strong data-testid="my-due-total">{{ totals.mine()?.due ?? '' }}</strong></span>
      <span>My overdue total <strong data-testid="my-overdue-total">{{ totals.mine()?.overdue ?? '' }}</strong></span>
    </header>
  `,
  styles: `
    .counters { display: flex; gap: 1.25rem; flex-wrap: wrap; padding: 0.5rem 0; border-bottom: 1px solid #ccc; margin-bottom: 0.5rem; }
  `,
})
export class HeaderCounters {
  private readonly people = inject(PeopleStore);
  protected readonly totals = inject(DueTotals);
  /** Everyone on the sheet, retired people included. */
  protected readonly peopleCount = computed(() => this.people.people().length);
}
