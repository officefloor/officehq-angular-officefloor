import { Component, computed, inject } from '@angular/core';
import { Session } from '../../core/session';
import { ClaimsStore } from '../claims/claims-store';
import { GRADES, PeopleStore, gradeOn } from '../people/people-store';
import { PeriodsStore } from '../periods/periods-store';
import { fixed2 } from '../rates/rates-store';
import { DueTotals } from './due-totals';

/** Every status a claim may be counted under in the summary. */
const STATUSES = ['DRAFT', 'OPEN', 'PENDING', 'SETTLED', 'VOID'] as const;

// The sheet at a glance: per grade, per period and per status, worked out from what the list shows.
@Component({
  selector: 'app-summary',
  template: `
    <section aria-labelledby="summary-heading">
      <h2 id="summary-heading">Summary</h2>
      <div class="panel">
        <table aria-label="By grade">
          <thead><tr><th scope="col">Grade</th><th scope="col">People</th><th scope="col">Due total</th></tr></thead>
          <tbody>
            @for (g of byGrade(); track g.grade) {
              <tr>
                <th scope="row">{{ g.grade }}</th>
                <td class="num" [attr.data-testid]="'summary-grade-' + g.grade + '-count'">{{ g.count }}</td>
                <td class="num" [attr.data-testid]="'summary-grade-' + g.grade + '-due-total'">{{ g.due }}</td>
              </tr>
            }
          </tbody>
        </table>
        <table aria-label="By period">
          <thead><tr><th scope="col">Period</th><th scope="col">Due total</th></tr></thead>
          <tbody>
            @for (p of byPeriod(); track p.id) {
              <tr>
                <th scope="row">{{ p.name }}</th>
                <td class="num" [attr.data-testid]="'summary-period-' + p.name + '-due-total'">{{ p.due }}</td>
              </tr>
            } @empty {
              <tr><td colspan="2">No periods.</td></tr>
            }
          </tbody>
        </table>
        <table aria-label="By status">
          <thead><tr><th scope="col">Status</th><th scope="col">Claims</th></tr></thead>
          <tbody>
            @for (s of byStatus(); track s.status) {
              <tr>
                <th scope="row">{{ s.status }}</th>
                <td class="num" [attr.data-testid]="'summary-status-' + s.status + '-count'">{{ s.count }}</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    </section>
  `,
  styles: `
    .panel { display: flex; gap: 2rem; flex-wrap: wrap; align-items: flex-start; }
    table { border-collapse: collapse; }
    th, td { text-align: left; padding: 0.15rem 0.75rem; border-bottom: 1px solid #ccc; }
    td.num { text-align: right; }
  `,
})
export class Summary {
  private readonly session = inject(Session);
  private readonly people = inject(PeopleStore);
  private readonly claims = inject(ClaimsStore);
  private readonly periods = inject(PeriodsStore);
  private readonly totals = inject(DueTotals);

  /** Per grade: the people on it today (retired people left out) and their due-totals added up (n/a skipped). */
  protected readonly byGrade = computed(() => {
    const today = this.session.today() ?? '';
    const due = this.totals.dueCents();
    const rows = new Map(GRADES.map((g) => [g, { count: 0, cents: 0n }]));
    for (const p of this.people.people()) {
      if (p.retired) continue;
      const row = rows.get(gradeOn(p, today));
      if (!row) continue;
      row.count++;
      row.cents += due.get(p.id) ?? 0n;
    }
    return GRADES.map((grade) => ({ grade, count: rows.get(grade)!.count, due: fixed2(rows.get(grade)!.cents) }));
  });

  /** Per period: its due-total as the periods list shows it. */
  protected readonly byPeriod = computed(() =>
    this.periods.periods().map((p) => ({ id: p.id, name: p.name, due: this.totals.periodTotal(p) })),
  );

  /** Per status: how many claims on the sheet have it. */
  protected readonly byStatus = computed(() => {
    const counts = new Map<string, number>(STATUSES.map((s) => [s, 0]));
    for (const c of this.claims.claims()) counts.set(c.status, (counts.get(c.status) ?? 0) + 1);
    return STATUSES.map((status) => ({ status, count: counts.get(status) ?? 0 }));
  });
}
