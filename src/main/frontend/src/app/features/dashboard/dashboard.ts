import { Component, computed, input } from '@angular/core';
import { FigurePipe } from '../../core/figure.pipe';
import { Sheet } from '../../core/session';

/**
 * The role a user acts in on a sheet as loaded: steward while a delegation to them covers the sheet's today,
 * otherwise the role set (clerk unless another was set). Under an as-of date the sheet carries the roles,
 * delegations and today as they stood then, so this is the role the user had then.
 */
export function roleOn(sheet: Sheet, user: string | null): string {
  const name = user?.trim() ?? '';
  if (!name) return 'clerk';
  const role = sheet.roles.find((r) => r.user === name)?.role ?? 'clerk';
  if (role === 'steward') return role;
  const delegated = (sheet.delegations ?? []).some(
    (d) => d.user === name && d.from <= sheet.today && d.to >= sheet.today,
  );
  return delegated ? 'steward' : role;
}

// A steward's dashboard: the count of PENDING claims, of REVIEW claims and of overdue claims that count, over the
// sheet. A user who is not a steward (then, under an as-of date) sees the cells empty.
@Component({
  selector: 'app-dashboard',
  imports: [FigurePipe],
  template: `
    <section aria-labelledby="dashboard-heading">
      <h2 id="dashboard-heading">Steward's dashboard</h2>
      <dl>
        <dt>Pending</dt>
        <dd data-testid="dash-pending-count">{{ counts()?.pending ?? '' | figure }}</dd>
        <dt>Review</dt>
        <dd data-testid="dash-review-count">{{ counts()?.review ?? '' | figure }}</dd>
        <dt>Overdue</dt>
        <dd data-testid="dash-overdue-count">{{ counts()?.overdue ?? '' | figure }}</dd>
      </dl>
    </section>
  `,
})
export class Dashboard {
  readonly sheet = input.required<Sheet>();
  readonly user = input<string | null>(null);

  protected readonly counts = computed(() => {
    const sheet = this.sheet();
    if (roleOn(sheet, this.user()) !== 'steward') return null;
    const claims = sheet.people.flatMap((p) => p.claims);
    return {
      pending: claims.filter((c) => c.status === 'PENDING').length,
      review: claims.filter((c) => c.status === 'REVIEW').length,
      overdue: sheet.overdueCount,
    };
  });
}
