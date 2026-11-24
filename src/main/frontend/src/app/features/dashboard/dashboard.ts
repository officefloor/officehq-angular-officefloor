import { Component, computed, inject } from '@angular/core';
import { Session } from '../../core/session';
import { SheetStore } from '../../core/sheet-store';
import { statusCounts } from '../summary/summary';

// The steward's dashboard: the count of PENDING claims, of REVIEW claims and of overdue claims that
// count, over the sheet. The signed-in user's role is the one they hold on the sheet's today (a
// delegation covering it makes them a steward, else the role assigned); a user who is not a
// steward sees the three cells empty. Under an as-of date the sheet, its roles and delegations are
// as they stood then, so the counts and the role are those of that day.
@Component({
  selector: 'app-dashboard',
  template: `
    <section aria-label="Steward dashboard">
      <ul>
        <li>Pending: <strong data-testid="dash-pending-count">{{ counts()?.pending ?? '' }}</strong></li>
        <li>In review: <strong data-testid="dash-review-count">{{ counts()?.review ?? '' }}</strong></li>
        <li>Overdue: <strong data-testid="dash-overdue-count">{{ counts()?.overdue ?? '' }}</strong></li>
      </ul>
    </section>
  `,
})
export class Dashboard {
  private readonly sheets = inject(SheetStore);
  private readonly session = inject(Session);

  /** Whether the signed-in user is a steward on the shown sheet's today. */
  private readonly steward = computed(() => {
    const sheet = this.sheets.current();
    const user = this.session.user().trim();
    if (!sheet || user === '') {
      return false;
    }
    const today = sheet.today;
    const delegated = (sheet.delegations ?? []).some((d) => d.user === user && d.from <= today && today <= d.to);
    if (delegated) {
      return true;
    }
    return (sheet.roles ?? []).some((r) => r.user === user && r.role === 'steward');
  });

  protected readonly counts = computed(() => {
    const sheet = this.sheets.current();
    if (!sheet || !this.steward()) {
      return undefined;
    }
    const statuses = statusCounts(sheet.people);
    const of = (s: string) => statuses.find((x) => x.status === s)?.count ?? 0;
    return { pending: of('PENDING'), review: of('REVIEW'), overdue: sheet.overdueCount };
  });
}
