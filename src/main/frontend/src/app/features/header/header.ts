import { Component, computed, inject } from '@angular/core';
import { Claims } from '../claims/claims.service';
import { People } from '../people/people.service';
import { Session } from '../../core/session';
import { STATUSES } from '../summary/summary';
import { formatCents, toCents } from '../claims/money';

// The sheet's headline counters, always on screen: everyone on the sheet (retired people included),
// the claims in each status (the summary's figures) and the sheet's due- and overdue-totals (the
// rollup's figures). Each is worked from the very same source as the figure it repeats.
@Component({
  selector: 'app-header-counters',
  template: `
    <header aria-label="Sheet counters" data-testid="header-counters">
      <p>People <strong data-testid="header-people-count">{{ people.list().length }}</strong></p>
      <p>
        @for (s of byStatus(); track s.status) {
          {{ s.status }} <strong [attr.data-testid]="'header-claims-' + s.status + '-count'">{{ s.count }}</strong>
        }
      </p>
      <p>Due total <strong data-testid="header-due-total">{{ claims.sheetTrimmedDueTotal(people.list()) }}</strong></p>
      <p>Overdue total <strong data-testid="header-overdue-total">{{ claims.sheetOverdueTotal(people.list()) }}</strong></p>
      @if (consolidated(); as c) {
        <p>
          Consolidated (this sheet and its descendants):
          people <strong data-testid="consolidated-people-count">{{ c.people }}</strong>,
          due total <strong data-testid="consolidated-due-total">{{ c.due }}</strong>,
          overdue total <strong data-testid="consolidated-overdue-total">{{ c.overdue }}</strong>
        </p>
      }
    </header>
  `,
})
export class HeaderCounters {
  protected readonly people = inject(People);
  protected readonly claims = inject(Claims);
  private readonly session = inject(Session);

  /** The sheet's own figures, as shown above, with those of all its descendants added; a sheet with no
   *  children shows its own. While the sheet is shown as of a date, its own figures as it stands now are
   *  used. Absent until the descendants' figures have been read. */
  protected readonly consolidated = computed(() => {
    const d = this.people.descendants();
    if (!d) return null;
    const list = this.people.list();
    if (this.session.asOf() !== null && d.ownPeopleCount !== undefined) {
      // the consolidated figures are the sheet's as it stands now, not as of the date shown
      return {
        people: d.ownPeopleCount + d.peopleCount,
        due: formatCents(toCents(d.ownDueTotal ?? '0.00') + toCents(d.dueTotal)),
        overdue: formatCents(toCents(d.ownOverdueTotal ?? '0.00') + toCents(d.overdueTotal)),
      };
    }
    return {
      people: list.length + d.peopleCount,
      due: formatCents(toCents(this.claims.sheetTrimmedDueTotal(list)) + toCents(d.dueTotal)),
      overdue: formatCents(toCents(this.claims.sheetOverdueTotal(list)) + toCents(d.overdueTotal)),
    };
  });

  protected readonly byStatus = computed(() => {
    const claims = this.claims.list();
    return STATUSES.map((status) => ({
      status,
      count: claims.filter((c) => (c.status as string) === status).length,
    }));
  });
}
