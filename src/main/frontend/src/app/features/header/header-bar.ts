import { Component, computed, inject } from '@angular/core';
import { Claims, money } from '../../core/claims';
import { Consolidated } from '../../core/consolidated';
import { Figures } from '../../core/figures';
import { People } from '../../core/people';
import { Session } from '../../core/session';
import { Settings } from '../../core/settings';

// The header shown at all times: the people on the sheet (retired included), the claims per status
// as the summary counts them, the sheet's due-total and overdue-total as the people panel shows them, and the
// consolidated figures over the sheet and its descendant sheets; and the signed-in user's own due-total and
// overdue-total, and how many REVIEW claims are assigned to them for review, when a person on the sheet has the user's name (by name or alias, as names are compared), and the
// due-totals of the crews that person leads, added up, when they lead one. A steward also sees their dashboard: how
// many claims on the sheet and all its descendant sheets are PENDING and REVIEW, and how many counted claims on them
// are overdue (each descendant as the consolidated figures read it); under an as-of date, as
// they stood then, for the role the user had then. Every user also sees the due-totals of the people they watch,
// added up (0.00 when watching no one), and the current policy version (the number of policy versions made).
@Component({
  selector: 'app-header-bar',
  template: `
    <header aria-label="Sheet counters">
      <dl class="counters">
        <div>
          <dt>People</dt>
          <dd data-testid="header-people-count">{{ people.list().length }}</dd>
        </div>
        @for (s of figures.statusCounts(); track s.status) {
          <div>
            <dt>{{ s.status }}</dt>
            <dd [attr.data-testid]="'header-claims-' + s.status + '-count'">{{ s.count }}</dd>
          </div>
        }
        <div>
          <dt>Due total</dt>
          <dd data-testid="header-due-total">{{ money(figures.dueTotal()) }}</dd>
        </div>
        <div>
          <dt>Overdue total</dt>
          <dd data-testid="header-overdue-total">{{ money(figures.sheetOverdue().total) }}</dd>
        </div>
        <div>
          <dt>My due total</dt>
          <dd data-testid="my-due-total">{{ me() ? shown(figures.personDue(me()!)) : '' }}</dd>
        </div>
        <div>
          <dt>My overdue total</dt>
          <dd data-testid="my-overdue-total">{{ me() ? money(figures.overdueByPerson().get(me()!.id)?.total ?? 0) : '' }}</dd>
        </div>
        <div>
          <dt>My crew due total</dt>
          <dd data-testid="my-crew-due-total">{{ myCrewDue() }}</dd>
        </div>
        <div>
          <dt>My reviews</dt>
          <dd data-testid="my-reviews-count">{{ myReviews() }}</dd>
        </div>
        <div>
          <dt>Watched due total</dt>
          <dd data-testid="watched-due-total">{{ money(watchedDue()) }}</dd>
        </div>
        <div>
          <dt>Policy version</dt>
          <dd data-testid="policy-version">{{ settings.policyVersion() }}</dd>
        </div>
      </dl>
      <dl class="counters" aria-label="Consolidated with descendant sheets">
        <div>
          <dt>Consolidated people</dt>
          <dd data-testid="consolidated-people-count">{{ consolidated.peopleCount() }}</dd>
        </div>
        <div>
          <dt>Consolidated due total</dt>
          <dd data-testid="consolidated-due-total">{{ money(consolidated.dueTotal()) }}</dd>
        </div>
        <div>
          <dt>Consolidated overdue total</dt>
          <dd data-testid="consolidated-overdue-total">{{ money(consolidated.overdueTotal()) }}</dd>
        </div>
        <div>
          <dt>Consolidated settled total</dt>
          <dd data-testid="consolidated-settled-total">{{ money(consolidated.settledTotal()) }}</dd>
        </div>
        <div>
          <dt>Consolidated open total</dt>
          <dd data-testid="consolidated-open-total">{{ money(consolidated.openTotal()) }}</dd>
        </div>
        <div>
          <dt>Consolidated cut total</dt>
          <dd data-testid="consolidated-cut-total">{{ money(consolidated.cutTotal()) }}</dd>
        </div>
        @for (g of consolidated.gradeDues(); track g.grade) {
          <div>
            <dt>Consolidated grade {{ g.grade }} due total</dt>
            <dd [attr.data-testid]="'consolidated-grade-' + g.grade + '-due-total'">{{ money(g.due) }}</dd>
          </div>
        }
        @for (s of consolidated.statusCounts(); track s.status) {
          <div>
            <dt>Consolidated {{ s.status }}</dt>
            <dd [attr.data-testid]="'consolidated-status-' + s.status + '-count'">{{ s.count }}</dd>
          </div>
        }
      </dl>
      <dl class="counters" aria-label="Steward dashboard">
        <div>
          <dt>Pending to approve</dt>
          <dd data-testid="dash-pending-count">{{ dashboard()?.pending ?? '' }}</dd>
        </div>
        <div>
          <dt>Awaiting review</dt>
          <dd data-testid="dash-review-count">{{ dashboard()?.review ?? '' }}</dd>
        </div>
        <div>
          <dt>Overdue</dt>
          <dd data-testid="dash-overdue-count">{{ dashboard()?.overdue ?? '' }}</dd>
        </div>
      </dl>
    </header>
  `,
  styles: `
    .counters { display: flex; flex-wrap: wrap; gap: 1rem; margin: 0 0 1rem; }
    .counters div { display: flex; gap: 0.25rem; }
    dd { margin: 0; font-weight: bold; }
  `,
})
export class HeaderBar {
  protected readonly people = inject(People);
  protected readonly figures = inject(Figures);
  protected readonly consolidated = inject(Consolidated);
  private readonly session = inject(Session);
  private readonly claims = inject(Claims);
  protected readonly settings = inject(Settings);
  protected readonly money = money;

  /** The person on the sheet whose name or an alias is the signed-in user's name, compared ignoring case; none when no such person. */
  protected readonly me = computed(() => {
    const user = (this.session.user() ?? '').trim().toLowerCase();
    if (!user) return undefined;
    const same = (n: string) => n.trim().toLowerCase() === user;
    return this.people.list().find((p) => same(p.name) || (p.aliases ?? []).some(same));
  });

  /** How many REVIEW claims on the sheet have their review assigned to the signed-in user. */
  protected readonly myReviews = computed(() => {
    const user = (this.session.user() ?? '').trim();
    if (!user) return 0;
    return this.claims.list().filter((c) => c.status === 'REVIEW' && c.reviewAssigned === user).length;
  });

  /** The due-totals of the crews the signed-in user's person leads, added up; blank when they lead none. */
  protected readonly myCrewDue = computed(() => {
    const me = this.me();
    const due = me ? this.figures.crewLeadDue(me) : null;
    return due === null ? '' : money(due);
  });

  /** The due-totals (in cents) of the people the signed-in user watches, added up, skipping n/a ones; 0 when watching no one. */
  protected readonly watchedDue = computed(() =>
    this.people
      .list()
      .filter((p) => p.watched)
      .reduce((s, p) => s + (this.figures.personDue(p) ?? 0), 0),
  );

  /**
   * Whether the signed-in user acts as a steward on the sheet's today (the as-of date when one is set): their own
   * role is steward, or a delegation of the steward role to them is in force on it.
   */
  private readonly steward = computed(() => {
    const user = (this.session.user() ?? '').trim();
    const today = this.session.sheet()?.today ?? '';
    if (!user) return false;
    const current = this.settings.current();
    if (current.roles.some((r) => r.user === user && r.role === 'steward')) return true;
    return !!today && (current.delegations ?? []).some((d) => d.user === user && d.from <= today && today <= d.to);
  });

  /** The steward's dashboard counts; none (blank cells) for anyone who is not a steward. */
  protected readonly dashboard = computed(() => {
    if (!this.steward()) return null;
    const count = (status: string) => this.consolidated.statusCounts().find((s) => s.status === status)?.count ?? 0;
    return { pending: count('PENDING'), review: count('REVIEW'), overdue: this.consolidated.overdueCount() };
  });

  protected shown(c: number | null): string {
    return c === null ? 'n/a' : money(c);
  }
}
