import { Component, input } from '@angular/core';
import { StatusSummary } from '../summary/summary';

// The sheet's header counters, shown at all times: people (retired included), claims per status
// (as the summary counts them), and the sheet's due-total and overdue-total (as the totals show them);
// then the signed-in user's own figures: the due-total and overdue-total of the person with the user's name
// (by name or alias, as names are compared), blank when there is no such person; and the crew total:
// the due-totals of the crews that person leads, added up, blank when they lead none; and how many REVIEW
// claims have their review assigned to the user; and the due-totals of the people the user watches, added up
// (0.00 when watching no one).
@Component({
  selector: 'app-header',
  template: `
    <header aria-label="Sheet counters" data-testid="header">
      <dl>
        <dt>People</dt>
        <dd data-testid="header-people-count">{{ peopleCount() }}</dd>
        @for (s of statuses(); track s.status) {
          <dt>{{ s.status }}</dt>
          <dd [attr.data-testid]="'header-claims-' + s.status + '-count'">{{ s.count }}</dd>
        }
        <dt>Due total</dt>
        <dd data-testid="header-due-total">{{ dueTotal() }}</dd>
        <dt>Overdue total</dt>
        <dd data-testid="header-overdue-total">{{ overdueTotal() }}</dd>
        <dt>My due total</dt>
        <dd data-testid="my-due-total">{{ myDueTotal() }}</dd>
        <dt>My overdue total</dt>
        <dd data-testid="my-overdue-total">{{ myOverdueTotal() }}</dd>
        <dt>My crew due total</dt>
        <dd data-testid="my-crew-due-total">{{ myCrewDueTotal() }}</dd>
        <dt>My reviews</dt>
        <dd data-testid="my-reviews-count">{{ myReviewsCount() }}</dd>
        <dt>Watched due total</dt>
        <dd data-testid="watched-due-total">{{ watchedDueTotal() }}</dd>
      </dl>
    </header>
  `,
})
export class Header {
  readonly peopleCount = input.required<number>();
  readonly statuses = input.required<StatusSummary[]>();
  readonly dueTotal = input.required<string>();
  readonly overdueTotal = input.required<string>();
  readonly myDueTotal = input.required<string>();
  readonly myOverdueTotal = input.required<string>();
  readonly myCrewDueTotal = input.required<string>();
  readonly myReviewsCount = input.required<number>();
  readonly watchedDueTotal = input.required<string>();
}
