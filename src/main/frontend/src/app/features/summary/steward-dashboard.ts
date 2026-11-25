import { Component, computed, inject } from '@angular/core';
import { Session } from '../../core/session';
import { Settings } from '../settings/settings';
import { DueTotals } from './due-totals';

/** The steward's dashboard: over the sheet, the count of PENDING claims, of REVIEW claims and of
 *  overdue claims that count. Shown only to a user who is a steward on the sheet's today (the role
 *  set, or a delegation covering that day); the cells are empty for anyone else. Under an as-of
 *  date the counts and the role are as they stood then. */
@Component({
  selector: 'app-steward-dashboard',
  template: `
    <section aria-label="Steward dashboard" data-testid="dash">
      <dl class="counters">
        <div>
          <dt>Pending</dt>
          <dd data-testid="dash-pending-count">{{ counts()?.pending ?? '' }}</dd>
        </div>
        <div>
          <dt>In review</dt>
          <dd data-testid="dash-review-count">{{ counts()?.review ?? '' }}</dd>
        </div>
        <div>
          <dt>Overdue</dt>
          <dd data-testid="dash-overdue-count">{{ counts()?.overdue ?? '' }}</dd>
        </div>
      </dl>
    </section>
  `,
  styles: `
    .counters { display: flex; flex-wrap: wrap; gap: 0.5rem 1.5rem; margin: 0; }
    .counters div { display: flex; gap: 0.4rem; }
    dt { font-weight: normal; }
    dd { margin: 0; font-weight: bold; min-width: 1ch; }
  `,
})
export class StewardDashboard {
  private readonly session = inject(Session);
  private readonly settings = inject(Settings);
  private readonly dueTotals = inject(DueTotals);

  /** Whether the signed-in user is a steward on the sheet's today (or the as-of date). */
  private readonly steward = computed(() => {
    const user = this.session.user();
    const today = this.session.today();
    if (!user) return false;
    if (today && this.settings.delegations().some((d) => d.user === user && d.from <= today && d.to >= today))
      return true;
    return this.settings.roles().some((r) => r.user === user && r.role === 'steward');
  });

  /** The three counts; null when the user is not a steward. */
  protected readonly counts = computed(() => {
    if (!this.steward()) return null;
    const byStatus = this.dueTotals.byStatus();
    const of = (s: string) => byStatus.find((x) => x.status === s)?.count ?? 0;
    return { pending: of('PENDING'), review: of('REVIEW'), overdue: this.dueTotals.sheetOverdue().count };
  });
}
