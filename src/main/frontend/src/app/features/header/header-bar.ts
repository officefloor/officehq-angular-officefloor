import { Component, computed, inject } from '@angular/core';
import { money } from '../../core/claims';
import { Consolidated } from '../../core/consolidated';
import { Figures } from '../../core/figures';
import { People } from '../../core/people';
import { Session } from '../../core/session';

// The header shown at all times: the people on the sheet (retired included), the claims per status
// as the summary counts them, the sheet's due-total and overdue-total as the people panel shows them, and the
// consolidated figures over the sheet and its descendant sheets; and the signed-in user's own due-total and
// overdue-total, when a person on the sheet has the user's name (by name or alias, as names are compared), and the
// due-totals of the crews that person leads, added up, when they lead one.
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
  protected readonly money = money;

  /** The person on the sheet whose name or an alias is the signed-in user's name, compared ignoring case; none when no such person. */
  protected readonly me = computed(() => {
    const user = (this.session.user() ?? '').trim().toLowerCase();
    if (!user) return undefined;
    const same = (n: string) => n.trim().toLowerCase() === user;
    return this.people.list().find((p) => same(p.name) || (p.aliases ?? []).some(same));
  });

  /** The due-totals of the crews the signed-in user's person leads, added up; blank when they lead none. */
  protected readonly myCrewDue = computed(() => {
    const me = this.me();
    const due = me ? this.figures.crewLeadDue(me) : null;
    return due === null ? '' : money(due);
  });

  protected shown(c: number | null): string {
    return c === null ? 'n/a' : money(c);
  }
}
