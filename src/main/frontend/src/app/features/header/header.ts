import { Component, computed, inject } from '@angular/core';
import { Claims, trimmedSum } from '../claims/claims.service';
import { People } from '../people/people.service';
import { Session } from '../../core/session';
import { FigurePipe } from '../../core/locale';
import { STATUSES } from '../summary/summary';
import { formatCents, toCents } from '../claims/money';
import { Crews } from '../crews/crews.service';
import { crewDueCents } from '../crews/crews';
import { Settings } from '../settings/settings.service';
import { Grades } from '../grades/grades.service';
import { gradeOn } from '../people/grades';
import { PoolCuts } from '../pools/pool-cuts';

// The sheet's headline counters, always on screen: everyone on the sheet (retired people included),
// the claims in each status (the summary's figures) and the sheet's due- and overdue-totals (the
// rollup's figures). Each is worked from the very same source as the figure it repeats.
@Component({
  selector: 'app-header-counters',
  imports: [FigurePipe],
  template: `
    <header aria-label="Sheet counters" data-testid="header-counters">
      <p>People <strong data-testid="header-people-count">{{ people.list().length }}</strong></p>
      <p>
        @for (s of byStatus(); track s.status) {
          {{ s.status }} <strong [attr.data-testid]="'header-claims-' + s.status + '-count'">{{ s.count }}</strong>
        }
      </p>
      <p>Due total <strong data-testid="header-due-total">{{ claims.sheetTrimmedDueTotal(people.list()) | fig }}</strong></p>
      <p>Overdue total <strong data-testid="header-overdue-total">{{ claims.sheetOverdueTotal(people.list()) | fig }}</strong></p>
      <p>
        My due total <strong data-testid="my-due-total">{{ mine()?.due ?? '' | fig }}</strong>,
        my overdue total <strong data-testid="my-overdue-total">{{ mine()?.overdue ?? '' | fig }}</strong>,
        my crew total <strong data-testid="my-crew-due-total">{{ myCrewDue() ?? '' | fig }}</strong>,
        my reviews <strong data-testid="my-reviews-count">{{ myReviews() }}</strong>
      </p>
      <p>Watched due total <strong data-testid="watched-due-total">{{ watchedDue() | fig }}</strong></p>
      <p aria-label="Steward's dashboard">
        Steward's dashboard: pending <strong data-testid="dash-pending-count">{{ dash()?.pending ?? '' }}</strong>,
        in review <strong data-testid="dash-review-count">{{ dash()?.review ?? '' }}</strong>,
        overdue <strong data-testid="dash-overdue-count">{{ dash()?.overdue ?? '' }}</strong>
      </p>
      @if (consolidated(); as c) {
        <p>
          Consolidated (this sheet and its descendants):
          people <strong data-testid="consolidated-people-count">{{ c.people }}</strong>,
          due total <strong data-testid="consolidated-due-total">{{ c.due | fig }}</strong>,
          overdue total <strong data-testid="consolidated-overdue-total">{{ c.overdue | fig }}</strong>,
          settled total <strong data-testid="consolidated-settled-total">{{ c.settled | fig }}</strong>,
          open total <strong data-testid="consolidated-open-total">{{ c.open | fig }}</strong>,
          cut total <strong data-testid="consolidated-cut-total">{{ c.cut | fig }}</strong>
        </p>
        <p>
          Consolidated due total by grade:
          @for (g of c.grades; track g.grade) {
            {{ g.grade }} <strong [attr.data-testid]="'consolidated-grade-' + g.grade + '-due-total'">{{ g.due | fig }}</strong>
          }
        </p>
        <p>
          Consolidated claims by status:
          @for (s of c.statuses; track s.status) {
            {{ s.status }} <strong [attr.data-testid]="'consolidated-status-' + s.status + '-count'">{{ s.count }}</strong>
          }
        </p>
      }
    </header>
  `,
})
export class HeaderCounters {
  protected readonly people = inject(People);
  protected readonly claims = inject(Claims);
  private readonly gradeCodes = inject(Grades).codes;
  private readonly session = inject(Session);
  private readonly crews = inject(Crews);
  private readonly settings = inject(Settings);
  private readonly poolCuts = inject(PoolCuts);

  /** Whether the signed-in user acts as a steward on the sheet's today (the as-of date while one is shown):
   *  assigned the steward role, or holding a delegation of it over that day — as the store decides it. */
  private readonly steward = computed(() => {
    const user = (this.session.user() ?? '').trim();
    const today = this.session.sheet()?.today;
    if (!user || !today) return false;
    if (this.settings.roles().some((r) => r.user === user && r.role === 'steward')) return true;
    return this.settings.delegations().some((d) => d.user === user && d.from <= today && today <= d.to);
  });

  /** The steward's dashboard over the sheet and all its descendants: their PENDING and REVIEW claims and their
   *  overdue claims that count (each sheet's rollup overdue count), added up; null — the cells left empty — for a
   *  user who is not a steward of the sheet, or until the descendants' figures have been read. */
  protected readonly dash = computed(() => {
    if (!this.steward()) return null;
    const d = this.people.descendants();
    if (!d) return null;
    const claims = this.claims.list();
    const count = (status: string) =>
      claims.filter((c) => (c.status as string) === status).length + (d.statusCounts?.[status] ?? 0);
    return {
      pending: count('PENDING'),
      review: count('REVIEW'),
      overdue: this.claims.sheetOverdueCount(this.people.list()) + (d.overdueCount ?? 0),
    };
  });

  /** The sheet's own figures, as shown above (per grade and per status, as the summary shows them), with
   *  those of all its descendants added. The due-, overdue-, settled-, open- and cut totals are trimmed once over every person of the
   *  tree (the single highest and lowest figure left out when three or more have one); the people count counts
   *  people whose names or aliases match (as names are compared) across the tree once; a sheet with no
   *  children shows its own. While the sheet is shown as of a date, every sheet of the tree is taken as it
   *  stood at the end of that date. Absent until the descendants' figures have been read. */
  protected readonly consolidated = computed(() => {
    const d = this.people.descendants();
    if (!d) return null;
    const list = this.people.list();
    const today = this.session.figureToday() ?? '';
    const others = d.people ?? [];
    const everyone = [
      ...list.map((p) => ({
        names: [p.name, ...(p.aliases ?? [])],
        due: this.claims.dueTotal(p.id, p.grades),
        overdue: this.claims.overdueTotal(p.id, p.grades),
        settled: this.claims.settledCents(p.id, p.grades),
        open: this.claims.openCents(p.id, p.grades),
        cut: toCents(this.poolCuts.personTotal(p.id)),
      })),
      ...others.map((p) => ({
        names: [p.name, ...(p.aliases ?? [])],
        due: p.dueTotal,
        overdue: p.overdueTotal,
        settled: toCents(p.settledTotal ?? '0.00'),
        open: toCents(p.openTotal ?? '0.00'),
        cut: toCents(p.cutTotal ?? '0.00'),
      })),
    ];
    const dues = everyone.filter((p) => p.due !== 'n/a').map((p) => toCents(p.due));
    const overdues = everyone.map((p) => toCents(p.overdue));
    return {
      people: d.people ? distinctPeople(everyone.map((p) => p.names)) : list.length + d.peopleCount,
      due: formatCents(trimmedSum(dues)),
      overdue: formatCents(trimmedSum(overdues)),
      settled: formatCents(trimmedSum(everyone.map((p) => p.settled))),
      open: formatCents(trimmedSum(everyone.map((p) => p.open))),
      cut: formatCents(trimmedSum(everyone.map((p) => p.cut))),
      grades: this.gradeCodes().map((grade) => {
        const own = list
          .filter((p) => p.retiredFrom === null && (gradeOn(p.grades, today) ?? p.grade) === grade)
          .reduce((sum, p) => {
            const due = this.claims.dueTotal(p.id, p.grades);
            return due === 'n/a' ? sum : sum + toCents(due);
          }, 0);
        return { grade, due: formatCents(own + toCents(d.gradeDueTotals?.[grade] ?? '0.00')) };
      }),
      statuses: this.byStatus().map((s) => ({ status: s.status, count: s.count + (d.statusCounts?.[s.status] ?? 0) })),
    };
  });

  /** The signed-in user's own figures: those of the person on the sheet whose name or an alias is the
   *  user's name (compared trimmed and ignoring case, as names are); null when there is no such person. */
  protected readonly mine = computed(() => {
    const key = (this.session.user() ?? '').trim().toLowerCase();
    if (!key) return null;
    const same = (n: string) => n.trim().toLowerCase() === key;
    const me = this.people.list().find((p) => same(p.name) || (p.aliases ?? []).some(same));
    if (!me) return null;
    return {
      due: this.claims.dueTotal(me.id, me.grades),
      overdue: this.claims.overdueTotal(me.id, me.grades),
    };
  });

  /** The due-totals of the crews led by a person whose name or an alias is the signed-in user's name,
   *  added up (each crew as its row shows it); null when no such person leads a crew. */
  protected readonly myCrewDue = computed(() => {
    const key = (this.session.user() ?? '').trim().toLowerCase();
    if (!key) return null;
    const same = (n: string) => n.trim().toLowerCase() === key;
    const list = this.people.list();
    const mine = new Set(list.filter((p) => same(p.name) || (p.aliases ?? []).some(same)).map((p) => p.id));
    const led = this.crews.list().filter((c) => c.leadId !== null && mine.has(c.leadId));
    if (!led.length) return null;
    const byId = new Map(list.map((p) => [p.id, p]));
    return formatCents(led.reduce((sum, c) => sum + crewDueCents(c, byId, this.claims), 0));
  });

  /** The due-totals of the people the signed-in user watches, added up (each as its row shows it, a person
   *  whose due-total reads n/a adding nothing); 0.00 when watching no one. */
  protected readonly watchedDue = computed(() => {
    const watched = this.people.watched();
    return formatCents(
      this.people
        .list()
        .filter((p) => watched.has(p.id))
        .reduce((sum, p) => sum + (this.claims.dueCents(p.id, p.grades) ?? 0), 0),
    );
  });

  /** How many of the sheet's REVIEW claims are assigned to the signed-in user. */
  protected readonly myReviews = computed(() => {
    const user = (this.session.user() ?? '').trim();
    if (!user) return 0;
    return this.claims.list().filter((c) => (c.status as string) === 'REVIEW' && c.reviewAssigned === user).length;
  });

  protected readonly byStatus = computed(() => {
    const claims = this.claims.list();
    return STATUSES.map((status) => ({
      status,
      count: claims.filter((c) => (c.status as string) === status).length,
    }));
  });
}

/** How many distinct people there are when those sharing a name or alias (compared trimmed and ignoring case, as
 *  names are) are one person — matching carried through, so two people each matching a third are one. */
function distinctPeople(people: readonly (readonly string[])[]): number {
  const parent = people.map((_, i) => i);
  const find = (i: number): number => {
    while (parent[i] !== i) {
      parent[i] = parent[parent[i]];
      i = parent[i];
    }
    return i;
  };
  const byKey = new Map<string, number>();
  people.forEach((names, i) => {
    for (const n of names) {
      const key = n.trim().toLowerCase();
      if (!key) continue;
      const j = byKey.get(key);
      if (j === undefined) byKey.set(key, i);
      else parent[find(i)] = find(j);
    }
  });
  return people.filter((_, i) => find(i) === i).length;
}
