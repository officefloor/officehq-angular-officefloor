import { Component, effect, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { DashboardApi, DashboardCounts } from './dashboard-api';

const EMPTY: DashboardCounts = { pending: null, review: null, overdue: null };

// The steward's dashboard: how many claims are PENDING, in REVIEW, and overdue (of those that count).
// Empty cells for a user who is not a steward.
@Component({
  selector: 'app-dashboard',
  template: `
    <section aria-labelledby="dashboard-heading">
      <h2 id="dashboard-heading">Steward's dashboard</h2>
      <table>
        <thead>
          <tr>
            <th scope="col">Pending</th>
            <th scope="col">Review</th>
            <th scope="col">Overdue</th>
          </tr>
        </thead>
        <tbody>
          <tr>
            <td data-testid="dash-pending-count">{{ counts().pending ?? '' }}</td>
            <td data-testid="dash-review-count">{{ counts().review ?? '' }}</td>
            <td data-testid="dash-overdue-count">{{ counts().overdue ?? '' }}</td>
          </tr>
        </tbody>
      </table>
    </section>
  `,
})
export class Dashboard {
  private readonly session = inject(Session);
  private readonly api = inject(DashboardApi);

  protected readonly counts = signal<DashboardCounts>(EMPTY);
  private seq = 0;

  constructor() {
    // Re-read the counts every time a sheet is (re-)loaded.
    effect(() => {
      this.session.loads();
      const sheet = this.session.sheetId();
      this.counts.set(EMPTY);
      const seq = ++this.seq;
      if (!sheet) return;
      this.api.load(sheet).subscribe({
        next: (c) => {
          if (seq === this.seq && this.session.sheetId() === sheet) this.counts.set(c);
        },
        error: () => undefined,
      });
    });
  }
}
