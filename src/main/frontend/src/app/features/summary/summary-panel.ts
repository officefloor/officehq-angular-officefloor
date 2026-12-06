import { Component, computed, inject } from '@angular/core';
import { Claims, money } from '../../core/claims';
import { Figures } from '../../core/figures';
import { People, gradeOn } from '../../core/people';
import { Grades } from '../../core/grades';
import { Periods } from '../../core/periods';
import { Session } from '../../core/session';
import { VoidReasons } from '../../core/void-reasons';

// The sheet's summary: per grade the people on it today (retired people excluded) and their due-totals
// added up and how many of them are active, per period its due-total, and per status how many claims have it (and how many REVIEW claims are review-late, and PENDING claims pending-late) — all as the list shows them.
@Component({
  selector: 'app-summary-panel',
  template: `
    <section aria-labelledby="summary-heading">
      <h2 id="summary-heading">Summary</h2>
      <table>
        <caption>By grade</caption>
        <thead>
          <tr><th scope="col">Grade</th><th scope="col">People</th><th scope="col">Due total</th><th scope="col">Active</th></tr>
        </thead>
        <tbody>
          @for (g of byGrade(); track g.grade) {
            <tr>
              <th scope="row">{{ g.grade }}</th>
              <td [attr.data-testid]="'summary-grade-' + g.grade + '-count'">{{ g.count }}</td>
              <td [attr.data-testid]="'summary-grade-' + g.grade + '-due-total'">{{ money(g.due) }}</td>
              <td [attr.data-testid]="'summary-grade-' + g.grade + '-active'">{{ g.active }}</td>
            </tr>
          }
        </tbody>
      </table>
      <table>
        <caption>By period</caption>
        <thead>
          <tr><th scope="col">Period</th><th scope="col">Due total</th><th scope="col">Change</th></tr>
        </thead>
        <tbody>
          @for (p of byPeriod(); track p.name) {
            <tr>
              <th scope="row">{{ p.name }}</th>
              <td [attr.data-testid]="'summary-period-' + p.name + '-due-total'">{{ p.due }}</td>
              <td [attr.data-testid]="'summary-period-' + p.name + '-change'">{{ p.change }}</td>
            </tr>
          }
        </tbody>
      </table>
      <table>
        <caption>By status</caption>
        <thead>
          <tr><th scope="col">Status</th><th scope="col">Claims</th></tr>
        </thead>
        <tbody>
          @for (s of byStatus(); track s.status) {
            <tr>
              <th scope="row">{{ s.status }}</th>
              <td [attr.data-testid]="'summary-status-' + s.status + '-count'">{{ s.count }}</td>
            </tr>
          }
          <tr>
            <th scope="row">REVIEW late</th>
            <td data-testid="summary-review-late-count">{{ reviewLateCount() }}</td>
          </tr>
          <tr>
            <th scope="row">PENDING late</th>
            <td data-testid="summary-pending-late-count">{{ pendingLateCount() }}</td>
          </tr>
        </tbody>
      </table>
      @if (byVoidReason().length) {
        <table>
          <caption>Voided by reason</caption>
          <thead>
            <tr><th scope="col">Reason</th><th scope="col">Claims</th></tr>
          </thead>
          <tbody>
            @for (r of byVoidReason(); track r.reason) {
              <tr>
                <th scope="row">{{ r.reason }}</th>
                <td [attr.data-testid]="'summary-void-' + r.reason + '-count'">{{ r.count }}</td>
              </tr>
            }
          </tbody>
        </table>
      }
    </section>
  `,
})
export class SummaryPanel {
  private readonly people = inject(People);
  private readonly claims = inject(Claims);
  private readonly periods = inject(Periods);
  private readonly figures = inject(Figures);
  private readonly session = inject(Session);
  private readonly voidReasons = inject(VoidReasons);
  private readonly grades = inject(Grades);
  protected readonly money = money;

  /**
   * Per grade: the people not retired whose grade in force today is it, their due-totals (n/a skipped), and how
   * many of them are active.
   */
  protected readonly byGrade = computed(() => {
    const today = this.session.sheet()?.today ?? '';
    return this.grades.codes().map((grade) => {
      const on = this.people.list().filter((p) => !p.retired && gradeOn(p, today) === grade);
      const due = this.figures.gradeDues().find((g) => g.grade === grade)?.due ?? 0;
      const active = on.filter((p) => this.figures.activePeople().has(p.id)).length;
      return { grade, count: on.length, due, active };
    });
  });

  /**
   * Per period (by from-date): its due-total as its row shows it — fixed once closed, else live — and its change
   * from the period before it (blank for the earliest).
   */
  protected readonly byPeriod = computed(() => {
    const dues = this.figures.periodDues();
    const rows = this.periods.sorted().map((p) => {
      const cents = p.closed ? Math.round(parseFloat(p.closedTotal) * 100) : (dues.get(p.id) ?? 0);
      return { name: p.name, cents, due: p.closed ? p.closedTotal : money(cents) };
    });
    return rows.map((r, i) => ({
      name: r.name,
      due: r.due,
      change: i === 0 ? '' : money(r.cents - rows[i - 1].cents),
    }));
  });

  /** Per reason on the sheet's list of void reasons: how many VOID claims were voided with it. */
  protected readonly byVoidReason = computed(() => {
    const voided = this.claims.list().filter((c) => c.status === 'VOID');
    return this.voidReasons.list().map((reason) => ({
      reason,
      count: voided.filter((c) => c.voidReason === reason).length,
    }));
  });

  /** Per status: how many claims on the sheet have it. */
  protected readonly byStatus = this.figures.statusCounts;

  /** How many REVIEW claims are past the sheet's review SLA. */
  protected readonly reviewLateCount = this.figures.reviewLateCount;

  /** How many PENDING claims are past the sheet's pending SLA. */
  protected readonly pendingLateCount = this.figures.pendingLateCount;
}
