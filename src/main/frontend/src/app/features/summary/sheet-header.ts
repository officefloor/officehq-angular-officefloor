import { FigPipe } from '../../core/locale';
import { Component, computed, inject } from '@angular/core';
import { Session } from '../../core/session';
import { Claims, money } from '../claims/claims';
import { People } from '../people/people';
import { DueTotals } from './due-totals';
import { Crews, crewDueCents } from '../crews/crews';

/** The sheet's counters, shown at all times: its people (retired included), its claims per status,
 *  its due-total and its overdue-total — the same figures the summary and the totals show — and
 *  the signed-in user's own figures when a person on the sheet has the user's name (by name or
 *  alias, as names are compared): that person's due-total and overdue-total; nothing otherwise — and, when that person leads a
 *  crew, the due-totals of the crews they lead added up; nothing otherwise — and the count of REVIEW
 *  claims whose review is assigned to the signed-in user — and the due-totals of the people the
 *  signed-in user watches, added up. */
@Component({
  selector: 'app-sheet-header',
  imports: [FigPipe],
  template: `
    <header aria-label="Sheet counters" data-testid="header">
      <dl class="counters">
        <div>
          <dt>People</dt>
          <dd data-testid="header-people-count">{{ people.list().length }}</dd>
        </div>
        @for (s of dueTotals.byStatus(); track s.status) {
          <div>
            <dt>{{ s.status }}</dt>
            <dd [attr.data-testid]="'header-claims-' + s.status + '-count'">{{ s.count }}</dd>
          </div>
        }
        <div>
          <dt>Due total</dt>
          <dd data-testid="header-due-total">{{ (money(dueTotals.sheetDueCents())) | fig }}</dd>
        </div>
        <div>
          <dt>Overdue total</dt>
          <dd data-testid="header-overdue-total">{{ (money(dueTotals.sheetOverdue().cents)) | fig }}</dd>
        </div>
        <div>
          <dt>My due total</dt>
          <dd data-testid="my-due-total">{{ (mine()?.due ?? '') | fig }}</dd>
        </div>
        <div>
          <dt>My overdue total</dt>
          <dd data-testid="my-overdue-total">{{ (mine()?.overdue ?? '') | fig }}</dd>
        </div>
        <div>
          <dt>My crew due total</dt>
          <dd data-testid="my-crew-due-total">{{ (myCrewDue() ?? '') | fig }}</dd>
        </div>
        <div>
          <dt>My reviews</dt>
          <dd data-testid="my-reviews-count">{{ myReviews() }}</dd>
        </div>
        <div>
          <dt>Watched due total</dt>
          <dd data-testid="watched-due-total">{{ watchedDue() | fig }}</dd>
        </div>
      </dl>
    </header>
  `,
  styles: `
    .counters { display: flex; flex-wrap: wrap; gap: 0.5rem 1.5rem; margin: 0; }
    .counters div { display: flex; gap: 0.4rem; }
    dt { font-weight: normal; }
    dd { margin: 0; font-weight: bold; }
  `,
})
export class SheetHeader {
  protected readonly people = inject(People);
  protected readonly dueTotals = inject(DueTotals);
  protected readonly money = money;
  private readonly session = inject(Session);
  private readonly crews = inject(Crews);
  private readonly claims = inject(Claims);

  /** How many of the sheet's REVIEW claims are assigned to the signed-in user. */
  protected readonly myReviews = computed(() => {
    const user = this.session.user()?.trim();
    if (!user) return 0;
    return this.claims.list().filter((c) => c.status === 'REVIEW' && c.reviewUser === user).length;
  });

  /** The due-totals of the people the signed-in user watches, added up (skipping those shown as
   *  n/a); 0.00 when watching no one. */
  protected readonly watchedDue = computed(() => {
    const watched = this.people.watched();
    const totals = this.dueTotals.byPerson();
    let sum = 0;
    for (const id of watched) sum += totals.get(id) ?? 0;
    return money(sum);
  });

  /** The person on the sheet who has the signed-in user's name, by name or alias (trimmed, case
   *  ignored); undefined when there is none. */
  private readonly me = computed(() => {
    const user = this.session.user();
    if (!user) return undefined;
    const key = nameKey(user);
    return this.people
      .list()
      .find((p) => nameKey(p.name) === key || (p.aliases ?? []).some((a) => nameKey(a) === key));
  });

  /** The signed-in user's own due-total and overdue-total as shown; null with no such person. */
  protected readonly mine = computed(() => {
    const p = this.me();
    if (!p) return null;
    const due = this.dueTotals.byPerson().get(p.id);
    return {
      due: due === null || due === undefined ? 'n/a' : money(due),
      overdue: money(this.dueTotals.overdueByPerson().get(p.id)?.cents ?? 0),
    };
  });

  /** The due-totals of the crews the signed-in user's person leads, added up; null when that
   *  person leads no crew (or there is no such person). */
  protected readonly myCrewDue = computed(() => {
    const p = this.me();
    if (!p) return null;
    const led = this.crews.list().filter((c) => c.lead?.personId === p.id);
    if (led.length === 0) return null;
    const totals = this.dueTotals.byPerson();
    return money(led.reduce((sum, c) => sum + crewDueCents(c, totals), 0));
  });
}

/** A name as names are compared: trimmed, case ignored. */
function nameKey(name: string): string {
  return name.trim().toLowerCase();
}
