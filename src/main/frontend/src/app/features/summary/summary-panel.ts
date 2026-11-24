import { Component, computed, inject } from '@angular/core';
import { Session } from '../../core/session';
import { Claims, money } from '../claims/claims';
import { GRADES, People, gradeOn } from '../people/people';
import { Periods } from '../periods/periods';
import { DueTotals } from './due-totals';

/** Every status a claim's count is summarised under. */
const STATUSES = ['DRAFT', 'OPEN', 'PENDING', 'SETTLED', 'VOID'] as const;

/** The sheet at a glance, from the same figures the lists show: per grade, the people on it today
 *  (retired people excluded) and their due-totals added up; per period, its due-total; per
 *  status, how many claims have it. */
@Component({
  selector: 'app-summary-panel',
  template: `
    <section aria-labelledby="summary-heading" data-testid="summary">
      <h2 id="summary-heading">Summary</h2>
      <table>
        <caption>By grade (people not retired, on their grade today)</caption>
        <thead>
          <tr>
            <th scope="col">Grade</th>
            <th scope="col">People</th>
            <th scope="col">Due total</th>
          </tr>
        </thead>
        <tbody>
          @for (g of byGrade(); track g.grade) {
            <tr>
              <th scope="row">{{ g.grade }}</th>
              <td [attr.data-testid]="'summary-grade-' + g.grade + '-count'">{{ g.count }}</td>
              <td [attr.data-testid]="'summary-grade-' + g.grade + '-due-total'">{{ money(g.cents) }}</td>
            </tr>
          }
        </tbody>
      </table>
      <table>
        <caption>By period</caption>
        <thead>
          <tr>
            <th scope="col">Period</th>
            <th scope="col">Due total</th>
          </tr>
        </thead>
        <tbody>
          @for (p of periods.list(); track p.name) {
            <tr>
              <th scope="row">{{ p.name }}</th>
              <td [attr.data-testid]="'summary-period-' + p.name + '-due-total'">{{ dueTotals.periodShown(p) }}</td>
            </tr>
          }
        </tbody>
      </table>
      <table>
        <caption>By claim status</caption>
        <thead>
          <tr>
            <th scope="col">Status</th>
            <th scope="col">Claims</th>
          </tr>
        </thead>
        <tbody>
          @for (s of byStatus(); track s.status) {
            <tr>
              <th scope="row">{{ s.status }}</th>
              <td [attr.data-testid]="'summary-status-' + s.status + '-count'">{{ s.count }}</td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
})
export class SummaryPanel {
  protected readonly periods = inject(Periods);
  protected readonly dueTotals = inject(DueTotals);
  private readonly people = inject(People);
  private readonly claims = inject(Claims);
  private readonly session = inject(Session);
  protected readonly money = money;

  protected readonly byGrade = computed(() => {
    const today = this.session.today();
    const totals = this.dueTotals.byPerson();
    const out = GRADES.map((grade) => ({ grade, count: 0, cents: 0 }));
    for (const p of this.people.list()) {
      if (p.retiredFrom) continue;
      const row = out.find((r) => r.grade === gradeOn(p, today));
      if (!row) continue;
      row.count++;
      row.cents += totals.get(p.id) ?? 0;
    }
    return out;
  });

  protected readonly byStatus = computed(() => {
    const n = new Map<string, number>();
    for (const c of this.claims.list()) n.set(c.status, (n.get(c.status) ?? 0) + 1);
    return STATUSES.map((status) => ({ status, count: n.get(status) ?? 0 }));
  });
}
