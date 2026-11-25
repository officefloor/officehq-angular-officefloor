import { Grades } from '../grades/grades';
import { FigPipe } from '../../core/locale';
import { Component, computed, inject } from '@angular/core';
import { Session } from '../../core/session';
import { money, toCents } from '../claims/claims';
import { People, gradeOn } from '../people/people';
import { Periods } from '../periods/periods';
import { DueTotals } from './due-totals';
import { VoidReasons } from '../settings/void-reasons';

/** The sheet at a glance, from the same figures the lists show: per grade, the people on it today
 *  (retired people excluded), their due-totals added up and how many are active; per period, its due-total and
 *  its change from the period before it by start date (none for the earliest); per
 *  status, how many claims have it. */
@Component({
  selector: 'app-summary-panel',
  imports: [FigPipe],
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
            <th scope="col">Active</th>
          </tr>
        </thead>
        <tbody>
          @for (g of byGrade(); track g.grade) {
            <tr>
              <th scope="row">{{ g.grade }}</th>
              <td [attr.data-testid]="'summary-grade-' + g.grade + '-count'">{{ g.count }}</td>
              <td [attr.data-testid]="'summary-grade-' + g.grade + '-due-total'">{{ (money(g.cents)) | fig }}</td>
              <td [attr.data-testid]="'summary-grade-' + g.grade + '-active'">{{ g.active }}</td>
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
            <th scope="col">Change</th>
          </tr>
        </thead>
        <tbody>
          @for (p of periods.list(); track p.name) {
            <tr>
              <th scope="row">{{ p.name }}</th>
              <td [attr.data-testid]="'summary-period-' + p.name + '-due-total'">{{ (dueTotals.periodShown(p)) | fig }}</td>
              <td [attr.data-testid]="'summary-period-' + p.name + '-change'">{{ (periodChange().get(p.name) ?? '') | fig }}</td>
            </tr>
          }
        </tbody>
      </table>
      <table>
        <caption>By tag (claims that count)</caption>
        <thead>
          <tr>
            <th scope="col">Tag</th>
            <th scope="col">Due total</th>
          </tr>
        </thead>
        <tbody>
          @for (t of dueTotals.byTag(); track t.tag) {
            <tr>
              <th scope="row">{{ t.tag }}</th>
              <td [attr.data-testid]="'tag-' + t.tag + '-due-total'">{{ (money(t.cents)) | fig }}</td>
            </tr>
          }
        </tbody>
      </table>
      <table>
        <caption>By month (claims that count, by their date)</caption>
        <thead>
          <tr>
            <th scope="col">Month</th>
            <th scope="col">Due total</th>
          </tr>
        </thead>
        <tbody>
          @for (m of dueTotals.byMonth(); track m.month) {
            <tr>
              <th scope="row">{{ m.month }}</th>
              <td [attr.data-testid]="'month-' + m.month + '-due-total'">{{ (money(m.cents)) | fig }}</td>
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
      <p>Claims late in review: <span data-testid="summary-review-late-count">{{ dueTotals.reviewLateCount() }}</span></p>
      <p>Claims late in pending: <span data-testid="summary-pending-late-count">{{ dueTotals.pendingLateCount() }}</span></p>
      @if (voidReasons.list().length) {
        <table>
          <caption>By void reason (VOID claims)</caption>
          <thead>
            <tr>
              <th scope="col">Reason</th>
              <th scope="col">Claims</th>
            </tr>
          </thead>
          <tbody>
            @for (r of voidReasons.list(); track r.reason) {
              <tr>
                <th scope="row">{{ r.reason }}</th>
                <td [attr.data-testid]="'summary-void-' + r.reason + '-count'">{{ r.count }}</td>
              </tr>
            }
          </tbody>
        </table>
      }
    </section>
    <section aria-labelledby="classic-summary-heading" data-testid="classic-summary">
      <h2 id="classic-summary-heading">Classic summary</h2>
      <table>
        <caption>By period (claims counted by their status now)</caption>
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
              <td [attr.data-testid]="'classic-period-' + p.name + '-due-total'">{{ (dueTotals.periodClassicShown(p)) | fig }}</td>
            </tr>
          }
        </tbody>
      </table>
      <p>Sheet due total (not trimmed): <span data-testid="classic-due-total">{{ (money(dueTotals.sheetClassicCents())) | fig }}</span></p>
    </section>
  `,
})
export class SummaryPanel {
  protected readonly periods = inject(Periods);
  protected readonly dueTotals = inject(DueTotals);
  protected readonly voidReasons = inject(VoidReasons);
  private readonly people = inject(People);
  private readonly session = inject(Session);
  private readonly grades = inject(Grades);
  protected readonly money = money;

  protected readonly byGrade = computed(() => {
    const today = this.session.today();
    const totals = this.dueTotals.byPerson();
    const active = this.dueTotals.activeIds();
    const out = this.grades.codes().map((grade) => ({ grade, count: 0, cents: 0, active: 0 }));
    for (const p of this.people.list()) {
      if (p.retiredFrom) continue;
      const row = out.find((r) => r.grade === gradeOn(p, today));
      if (!row) continue;
      row.count++;
      row.cents += totals.get(p.id) ?? 0;
      if (active.has(p.id)) row.active++;
    }
    return out;
  });

  /** Per period name, its shown due-total minus that of the period before it by start date; the
   *  earliest period has no entry. */
  protected readonly periodChange = computed(() => {
    const sorted = [...this.periods.list()].sort((a, b) => a.from.localeCompare(b.from));
    const out = new Map<string, string>();
    for (let i = 1; i < sorted.length; i++) {
      const diff = toCents(this.dueTotals.periodShown(sorted[i])) - toCents(this.dueTotals.periodShown(sorted[i - 1]));
      out.set(sorted[i].name, money(diff));
    }
    return out;
  });

  protected readonly byStatus = this.dueTotals.byStatus;
}
