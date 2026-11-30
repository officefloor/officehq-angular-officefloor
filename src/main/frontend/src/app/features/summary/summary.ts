import { Component, computed, inject } from '@angular/core';
import { Session } from '../../core/session';
import { GradesStore } from '../grades/grades-store';
import { PeopleStore, gradeOn } from '../people/people-store';
import { PeriodsStore } from '../periods/periods-store';
import { fixed2 } from '../rates/rates-store';
import { DueTotals } from './due-totals';
import { VoidReasonsStore } from '../void-reasons/void-reasons-store';
import { FigurePipe } from '../../core/figure';

// The sheet at a glance: per grade, per period and per status, worked out from what the list shows.
@Component({
  selector: 'app-summary',
  imports: [FigurePipe],
  template: `
    <section aria-labelledby="summary-heading">
      <h2 id="summary-heading">Summary</h2>
      <div class="panel">
        <table aria-label="By grade">
          <thead><tr><th scope="col">Grade</th><th scope="col">People</th><th scope="col">Due total</th><th scope="col">Active</th></tr></thead>
          <tbody>
            @for (g of byGrade(); track g.grade) {
              <tr>
                <th scope="row">{{ g.grade }}</th>
                <td class="num" [attr.data-testid]="'summary-grade-' + g.grade + '-count'">{{ g.count }}</td>
                <td class="num" [attr.data-testid]="'summary-grade-' + g.grade + '-due-total'">{{ (g.due) | figure: figLocale() }}</td>
                <td class="num" [attr.data-testid]="'summary-grade-' + g.grade + '-active'">{{ g.active }}</td>
              </tr>
            }
          </tbody>
        </table>
        <table aria-label="By period">
          <thead><tr><th scope="col">Period</th><th scope="col">Due total</th><th scope="col">Change</th></tr></thead>
          <tbody>
            @for (p of byPeriod(); track p.id) {
              <tr>
                <th scope="row">{{ p.name }}</th>
                <td class="num" [attr.data-testid]="'summary-period-' + p.name + '-due-total'">{{ (p.due) | figure: figLocale() }}</td>
                <td class="num" [attr.data-testid]="'summary-period-' + p.name + '-change'">{{ (p.change) | figure: figLocale() }}</td>
              </tr>
            } @empty {
              <tr><td colspan="3">No periods.</td></tr>
            }
          </tbody>
        </table>
        <table aria-label="By tag">
          <thead><tr><th scope="col">Tag</th><th scope="col">Due total</th></tr></thead>
          <tbody>
            @for (t of byTag(); track t.tag) {
              <tr>
                <th scope="row">{{ t.tag }}</th>
                <td class="num" [attr.data-testid]="'tag-' + t.tag + '-due-total'">{{ (t.due) | figure: figLocale() }}</td>
              </tr>
            } @empty {
              <tr><td colspan="2">No tags.</td></tr>
            }
          </tbody>
        </table>
        <table aria-label="By month">
          <thead><tr><th scope="col">Month</th><th scope="col">Due total</th></tr></thead>
          <tbody>
            @for (m of byMonth(); track m.month) {
              <tr>
                <th scope="row">{{ m.month }}</th>
                <td class="num" [attr.data-testid]="'month-' + m.month + '-due-total'">{{ (m.due) | figure: figLocale() }}</td>
              </tr>
            } @empty {
              <tr><td colspan="2">No claims.</td></tr>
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
            <tr>
              <th scope="row">Late in review</th>
              <td class="num" data-testid="summary-review-late-count">{{ reviewLateCount() }}</td>
            </tr>
            <tr>
              <th scope="row">Late pending</th>
              <td class="num" data-testid="summary-pending-late-count">{{ pendingLateCount() }}</td>
            </tr>
          </tbody>
        </table>
        <table aria-label="By void reason">
          <thead><tr><th scope="col">Void reason</th><th scope="col">Voided claims</th></tr></thead>
          <tbody>
            @for (r of byVoidReason(); track r.reason) {
              <tr>
                <th scope="row">{{ r.reason }}</th>
                <td class="num" [attr.data-testid]="'summary-void-' + r.reason + '-count'">{{ r.count }}</td>
              </tr>
            } @empty {
              <tr><td colspan="2">No void reasons.</td></tr>
            }
          </tbody>
        </table>
      </div>
    </section>
    <section aria-labelledby="classic-summary-heading">
      <h2 id="classic-summary-heading">Classic summary</h2>
      <div class="panel">
        <table aria-label="Classic by period">
          <thead><tr><th scope="col">Period</th><th scope="col">Due total</th></tr></thead>
          <tbody>
            @for (p of classicByPeriod(); track p.id) {
              <tr>
                <th scope="row">{{ p.name }}</th>
                <td class="num" [attr.data-testid]="'classic-period-' + p.name + '-due-total'">{{ (p.due) | figure: figLocale() }}</td>
              </tr>
            } @empty {
              <tr><td colspan="2">No periods.</td></tr>
            }
          </tbody>
        </table>
        <table aria-label="Classic sheet">
          <tbody>
            <tr>
              <th scope="row">Sheet due total</th>
              <td class="num" data-testid="classic-due-total">{{ (classicDueTotal()) | figure: figLocale() }}</td>
            </tr>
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
  /** The signed-in user\'s locale: how figures are shown. */
  protected readonly figLocale = inject(Session).locale;
  private readonly session = inject(Session);
  private readonly people = inject(PeopleStore);
  private readonly periods = inject(PeriodsStore);
  private readonly totals = inject(DueTotals);
  private readonly grades = inject(GradesStore);
  private readonly voidReasons = inject(VoidReasonsStore);

  /** Per reason on the sheet's list: how many VOID claims were voided with it. */
  protected readonly byVoidReason = this.voidReasons.reasons;

  /** Per grade: the people on it today (retired people left out) and their due-totals added up (n/a skipped), and how many of them are active. */
  protected readonly byGrade = computed(() => {
    const today = this.session.today() ?? '';
    const due = this.totals.dueCents();
    const active = this.totals.active();
    const grades = this.grades.codes();
    const rows = new Map(grades.map((g) => [g, { count: 0, cents: 0n, active: 0 }]));
    for (const p of this.people.people()) {
      if (p.retired) continue;
      const row = rows.get(gradeOn(p, today));
      if (!row) continue;
      row.count++;
      row.cents += due.get(p.id) ?? 0n;
      if (active.has(p.id)) row.active++;
    }
    return grades.map((grade) => ({ grade, count: rows.get(grade)!.count, due: fixed2(rows.get(grade)!.cents), active: rows.get(grade)!.active }));
  });

  /**
   * Per period: its due-total as the periods list shows it, and its change from the period before
   * it by from-date (this one's due-total minus that one's); the earliest period shows no change.
   */
  protected readonly byPeriod = computed(() => {
    const list = this.periods.periods();
    const cents = new Map(list.map((p) => [p.id, this.totals.periodCents(p)]));
    const byStart = [...list].sort((a, b) => (a.from < b.from ? -1 : a.from > b.from ? 1 : 0));
    const change = new Map<number, string>();
    byStart.forEach((p, i) => {
      change.set(p.id, i === 0 ? '' : fixed2(cents.get(p.id)! - cents.get(byStart[i - 1].id)!));
    });
    return list.map((p) => ({ id: p.id, name: p.name, due: fixed2(cents.get(p.id)!), change: change.get(p.id) ?? '' }));
  });

  /** Classic, per period: its due-total counting each claim by its status now (a closed period: the figure fixed when it closed). */
  protected readonly classicByPeriod = computed(() =>
    this.periods.periods().map((p) => ({ id: p.id, name: p.name, due: fixed2(this.totals.classicPeriodCents(p)) })),
  );

  /** Classic: the sheet's due-total with no trimming (everyone's due-total added up). */
  protected readonly classicDueTotal = this.totals.classicDueTotal;

  /** Per tag ever used on the sheet: the due of the claims that count which carry it. */
  protected readonly byTag = this.totals.byTag;

  /** Per calendar month any claim is dated in: the due of the claims dated in it that count. */
  protected readonly byMonth = this.totals.byMonth;

  /** Per status: how many claims on the sheet have it. */
  protected readonly byStatus = this.totals.byStatus;

  /** How many REVIEW claims are past the sheet's review SLA. */
  protected readonly reviewLateCount = this.totals.reviewLateCount;
  protected readonly pendingLateCount = this.totals.pendingLateCount;
}
