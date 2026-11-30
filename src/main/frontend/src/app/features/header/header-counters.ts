import { Component, computed, inject } from '@angular/core';
import { PeopleStore } from '../people/people-store';
import { DueTotals } from '../summary/due-totals';
import { FigurePipe } from '../../core/figure';
import { Session } from '../../core/session';
import { ClaimsStore } from '../claims/claims-store';
import { SettingsStore } from '../settings/settings-store';
import { TreeFigures } from '../tree/tree-figures';

// The sheet's counters, shown at all times: people (retired included), claims per status, and the
// sheet's due-total and overdue-total, and the signed-in user's own (blank when no one on the sheet has their name) and their crew total (blank when no one with their name leads a crew) and the due-totals of the people they watch, added up — each read from the same figures the summary and rollup show.
@Component({
  selector: 'app-header-counters',
  imports: [FigurePipe],
  template: `
    <header aria-label="Sheet counters" class="counters" data-testid="header">
      <span>People <strong data-testid="header-people-count">{{ peopleCount() }}</strong></span>
      @for (s of totals.byStatus(); track s.status) {
        <span>{{ s.status }} <strong [attr.data-testid]="'header-claims-' + s.status + '-count'">{{ s.count }}</strong></span>
      }
      <span>Due total <strong data-testid="header-due-total">{{ (totals.dueTotal()) | figure: figLocale() }}</strong></span>
      <span>Overdue total <strong data-testid="header-overdue-total">{{ (totals.overdueTotals().total) | figure: figLocale() }}</strong></span>
      <span>My due total <strong data-testid="my-due-total">{{ (totals.mine()?.due ?? '') | figure: figLocale() }}</strong></span>
      <span>My overdue total <strong data-testid="my-overdue-total">{{ (totals.mine()?.overdue ?? '') | figure: figLocale() }}</strong></span>
      <span>My reviews <strong data-testid="my-reviews-count">{{ myReviews() }}</strong></span>
      <span>My crew due total <strong data-testid="my-crew-due-total">{{ (totals.myCrewDue() ?? '') | figure: figLocale() }}</strong></span>
      <span>Watched due total <strong data-testid="watched-due-total">{{ totals.watchedDue() | figure: figLocale() }}</strong></span>
    </header>
    <section aria-label="Steward dashboard" class="counters" data-testid="dash">
      <span>Pending <strong data-testid="dash-pending-count">{{ dash()?.pending ?? '' }}</strong></span>
      <span>In review <strong data-testid="dash-review-count">{{ dash()?.review ?? '' }}</strong></span>
      <span>Overdue <strong data-testid="dash-overdue-count">{{ dash()?.overdue ?? '' }}</strong></span>
    </section>
  `,
  styles: `
    .counters { display: flex; gap: 1.25rem; flex-wrap: wrap; padding: 0.5rem 0; border-bottom: 1px solid #ccc; margin-bottom: 0.5rem; }
  `,
})
export class HeaderCounters {
  /** The signed-in user\'s locale: how figures are shown. */
  protected readonly figLocale = inject(Session).locale;
  private readonly session = inject(Session);
  private readonly settings = inject(SettingsStore);
  private readonly people = inject(PeopleStore);
  protected readonly totals = inject(DueTotals);
  private readonly claims = inject(ClaimsStore);
  private readonly tree = inject(TreeFigures);
  /** How many REVIEW claims are assigned to the signed-in user for review. */
  protected readonly myReviews = computed(() => {
    const me = this.session.user();
    return this.claims.claims().filter((c) => c.status === 'REVIEW' && !!me && c.reviewAssigned === me).length;
  });
  /** Everyone on the sheet, retired people included. */
  protected readonly peopleCount = computed(() => this.people.people().length);

  /**
   * Whether the signed-in user acts as a steward on the sheet's today (the as-of date when one is set):
   * the role set (as it stood then) is steward, or a delegation of the steward role holds that day.
   */
  private readonly isSteward = computed(() => {
    const me = this.session.user();
    const today = this.session.today();
    if (!me || !today) return false;
    if (this.settings.roles().some((r) => r.user === me && r.role === 'steward')) return true;
    return this.settings.delegations().some((d) => d.user === me && d.from <= today && today <= d.to);
  });

  /**
   * The steward's dashboard: PENDING and REVIEW claims and overdue claims that count, over the sheet and
   * all its descendants (each as that sheet shows it); null for anyone else, or while the tree is being read.
   */
  protected readonly dash = computed(() => {
    if (!this.isSteward()) return null;
    const tree = this.tree.figures();
    if (tree === null) return null;
    return { pending: tree.statuses.get('PENDING') ?? 0, review: tree.statuses.get('REVIEW') ?? 0, overdue: tree.overdueCount };
  });
}
