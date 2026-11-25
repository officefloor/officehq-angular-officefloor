import { Component, computed, inject } from '@angular/core';
import { Session, statusCounts } from '../../core/session';

// The header's counters, shown at all times: people on the sheet (retired included), claims per status
// (the summary's counts) and the sheet's due-total and overdue-total. Derived from the loaded sheet only.
@Component({
  selector: 'app-header',
  template: `
    <header aria-label="Sheet counters">
      <dl class="counters">
        <div><dt>People</dt><dd data-testid="header-people-count">{{ peopleCount() }}</dd></div>
        @for (s of statuses(); track s.status) {
          <div><dt>{{ s.status }}</dt><dd [attr.data-testid]="'header-claims-' + s.status + '-count'">{{ s.count }}</dd></div>
        }
        <div><dt>Due total</dt><dd data-testid="header-due-total">{{ dueTotal() }}</dd></div>
        <div><dt>Overdue total</dt><dd data-testid="header-overdue-total">{{ overdueTotal() }}</dd></div>
      </dl>
    </header>
  `,
  styles: `
    .counters { display: flex; flex-wrap: wrap; gap: 1rem; margin: 0; }
    .counters dd { margin: 0; font-weight: bold; }
  `,
})
export class Header {
  private readonly sheet = inject(Session).sheet;

  protected readonly peopleCount = computed(() => this.sheet()?.people.length ?? 0);
  protected readonly statuses = computed(() => statusCounts(this.sheet()));
  protected readonly dueTotal = computed(() => this.sheet()?.dueTotal ?? '0.00');
  protected readonly overdueTotal = computed(() => this.sheet()?.overdueTotal ?? '0.00');
}
