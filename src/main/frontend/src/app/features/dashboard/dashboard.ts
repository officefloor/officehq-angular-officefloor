import { Component, input } from '@angular/core';

// The steward's dashboard: over the sheet and all its descendants, how many claims are PENDING, how many are in REVIEW, and how many
// overdue claims count (as the totals count them). A user who is not a steward sees the three cells empty.
@Component({
  selector: 'app-dashboard',
  template: `
    <section aria-labelledby="dashboard-heading" data-testid="dashboard">
      <h2 id="dashboard-heading">Steward dashboard</h2>
      <dl>
        <dt>Pending</dt>
        <dd data-testid="dash-pending-count">{{ shown(pending()) }}</dd>
        <dt>In review</dt>
        <dd data-testid="dash-review-count">{{ shown(review()) }}</dd>
        <dt>Overdue</dt>
        <dd data-testid="dash-overdue-count">{{ shown(overdue()) }}</dd>
      </dl>
    </section>
  `,
})
export class Dashboard {
  /** Whether the signed-in user is a steward on the sheet (as of the as-of date, when set). */
  readonly steward = input.required<boolean>();
  readonly pending = input.required<number>();
  readonly review = input.required<number>();
  readonly overdue = input.required<number>();

  protected shown(n: number): string {
    return this.steward() ? String(n) : '';
  }
}
