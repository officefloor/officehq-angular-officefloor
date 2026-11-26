import { Component, computed, inject } from '@angular/core';
import { Session, Sheet } from '../../core/session';

/** The role a user acts in on the sheet as loaded (case ignored): steward while a steward's delegation to them
 *  covers the sheet's today, else the role assigned to them (clerk unless assigned another). */
function actingRole(sheet: Sheet, user: string): string {
  const key = user.trim().toLowerCase();
  const roleOf = (name: string) => sheet.roles.find((r) => r.user.trim().toLowerCase() === name.trim().toLowerCase())?.role ?? 'clerk';
  const stored = roleOf(key);
  if (stored === 'steward') return stored;
  const delegated = (sheet.delegations ?? []).some(
    (d) => d.user.trim().toLowerCase() === key && d.from <= sheet.today && sheet.today <= d.to && roleOf(d.by) === 'steward',
  );
  return delegated ? 'steward' : stored;
}

// The steward's dashboard: the counts of PENDING claims, of REVIEW claims and of overdue claims that count, over the
// sheet as loaded (as it stood then, under an as-of date). Empty for a user who is not a steward.
@Component({
  selector: 'app-dashboard',
  template: `
    <section aria-labelledby="dashboard-heading">
      <h2 id="dashboard-heading">Steward's dashboard</h2>
      <dl>
        <dt>Pending claims</dt>
        <dd data-testid="dash-pending-count">{{ counts()?.pending ?? '' }}</dd>
        <dt>Review claims</dt>
        <dd data-testid="dash-review-count">{{ counts()?.review ?? '' }}</dd>
        <dt>Overdue claims</dt>
        <dd data-testid="dash-overdue-count">{{ counts()?.overdue ?? '' }}</dd>
      </dl>
    </section>
  `,
})
export class Dashboard {
  private readonly session = inject(Session);

  protected readonly counts = computed(() => {
    const sheet = this.session.sheet();
    const user = this.session.user();
    if (!sheet || !user || actingRole(sheet, user) !== 'steward') return null;
    const claims = sheet.people.flatMap((p) => p.claims);
    return {
      pending: claims.filter((c) => c.status === 'PENDING').length,
      review: claims.filter((c) => c.status === 'REVIEW').length,
      overdue: claims.filter((c) => c.overdue && c.counting).length,
    };
  });
}
