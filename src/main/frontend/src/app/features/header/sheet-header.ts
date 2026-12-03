import { Component, input } from '@angular/core';

/** One status's claim count, as the summary gives it. */
export interface StatusCount {
  status: string;
  count: number;
}

// The sheet's header: counters that repeat figures shown elsewhere on the screen, always in view.
@Component({
  selector: 'app-sheet-header',
  template: `
    <header aria-label="Sheet counters" data-testid="sheet-header">
      <dl>
        <dt>People</dt>
        <dd data-testid="header-people-count">{{ peopleCount() }}</dd>
        @for (s of statusCounts(); track s.status) {
          <dt>{{ s.status }}</dt>
          <dd [attr.data-testid]="'header-claims-' + s.status + '-count'">{{ s.count }}</dd>
        }
        <dt>Due total</dt>
        <dd data-testid="header-due-total">{{ dueTotal() }}</dd>
        <dt>Overdue total</dt>
        <dd data-testid="header-overdue-total">{{ overdueTotal() }}</dd>
      </dl>
    </header>
  `,
  styles: `
    header { position: sticky; top: 0; z-index: 1; background: #fff; border-bottom: 1px solid #767676; }
    dl { display: flex; flex-wrap: wrap; gap: 0.25rem 1rem; margin: 0; padding: 0.5rem 0; }
    dt { font-weight: bold; }
    dd { margin: 0 0 0 -0.75rem; }
    dt::after { content: ':'; }
  `,
})
export class SheetHeader {
  /** Everyone on the sheet, retired people included. */
  readonly peopleCount = input.required<number>();
  /** The summary's per-status claim counts. */
  readonly statusCounts = input.required<readonly StatusCount[]>();
  /** The sheet's due-total. */
  readonly dueTotal = input.required<string>();
  /** The sheet's overdue-total. */
  readonly overdueTotal = input.required<string>();
}
