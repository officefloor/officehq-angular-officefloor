import { Component, computed, inject } from '@angular/core';
import { SheetStore } from '../../core/sheet-store';
import { statusCounts } from '../summary/summary';

// Counters shown at all times: the people on the sheet (retired included), the claims in each
// status (the same figures as the summary) and the sheet's due- and overdue-totals.
@Component({
  selector: 'app-header',
  template: `
    <header aria-label="Sheet counters">
      <ul>
        <li>People: <strong data-testid="header-people-count">{{ peopleCount() }}</strong></li>
        @for (s of statuses(); track s.status) {
          <li>
            {{ s.status }}:
            <strong [attr.data-testid]="'header-claims-' + s.status + '-count'">{{ s.count }}</strong>
          </li>
        }
        <li>Due total: <strong data-testid="header-due-total">{{ dueTotal() }}</strong></li>
        <li>Overdue total: <strong data-testid="header-overdue-total">{{ overdueTotal() }}</strong></li>
      </ul>
    </header>
  `,
})
export class Header {
  private readonly sheets = inject(SheetStore);
  private readonly people = computed(() => this.sheets.current()?.people ?? []);
  protected readonly peopleCount = computed(() => this.people().length);
  protected readonly statuses = computed(() => statusCounts(this.people()));
  protected readonly dueTotal = computed(() => this.sheets.current()?.dueTotal ?? '0.00');
  protected readonly overdueTotal = computed(() => this.sheets.current()?.overdueTotal ?? '0.00');
}
