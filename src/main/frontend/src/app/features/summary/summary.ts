import { FigurePipe } from '../../shared/figure.pipe';
import { Component, computed, inject } from '@angular/core';
import { GRADES, Session, Sheet, statusCounts } from '../../core/session';

/** Two-decimal money as whole cents; null for "n/a" or anything else that is not a figure. */
function cents(value: string | null | undefined): number | null {
  const m = /^(-?)(\d+)(?:\.(\d{1,2}))?$/.exec((value ?? '').trim());
  if (!m) return null;
  const c = Number(m[2]) * 100 + Number((m[3] ?? '').padEnd(2, '0'));
  return m[1] ? -c : c;
}

function money(total: number): string {
  const sign = total < 0 ? '-' : '';
  const abs = Math.abs(total);
  return `${sign}${Math.floor(abs / 100)}.${String(abs % 100).padStart(2, '0')}`;
}

/** Per grade, the summary's due-total of the sheet: its people on the grade today, retired excluded, added up. */
export function gradeDueTotals(sheet: Sheet | null): Record<string, string> {
  const people = (sheet?.people ?? []).filter((p) => !p.retired);
  const totals: Record<string, string> = {};
  for (const grade of sheet?.grades ?? GRADES) {
    totals[grade] = money(people.filter((p) => p.grade === grade).reduce((sum, p) => sum + (cents(p.dueTotal) ?? 0), 0));
  }
  return totals;
}

// The sheet's summary: per grade (people on it today, retired excluded) its count, due-totals added up and active people,
// per period its due-total and its change from the period before it by start date, and per status the count of claims with it. Derived from the loaded sheet only.
@Component({
  selector: 'app-summary',
  imports: [FigurePipe],
  template: `
    <section aria-labelledby="summary-heading">
      <h2 id="summary-heading">Summary</h2>
      <table>
        <caption>By grade</caption>
        <thead><tr><th scope="col">Grade</th><th scope="col">People</th><th scope="col">Due-total</th><th scope="col">Active</th></tr></thead>
        <tbody>
          @for (g of grades(); track g.grade) {
            <tr>
              <th scope="row">{{ g.grade }}</th>
              <td [attr.data-testid]="'summary-grade-' + g.grade + '-count'">{{ g.count }}</td>
              <td [attr.data-testid]="'summary-grade-' + g.grade + '-due-total'">{{ g.dueTotal | figure }}</td>
              <td [attr.data-testid]="'summary-grade-' + g.grade + '-active'">{{ g.active }}</td>
            </tr>
          }
        </tbody>
      </table>
      <table>
        <caption>By period</caption>
        <thead><tr><th scope="col">Period</th><th scope="col">Due-total</th><th scope="col">Change</th></tr></thead>
        <tbody>
          @for (p of periods(); track p.name) {
            <tr>
              <th scope="row">{{ p.name }}</th>
              <td [attr.data-testid]="'summary-period-' + p.name + '-due-total'">{{ p.dueTotal | figure }}</td>
              <td [attr.data-testid]="'summary-period-' + p.name + '-change'">{{ p.change | figure }}</td>
            </tr>
          } @empty {
            <tr><td colspan="3">No periods.</td></tr>
          }
        </tbody>
      </table>
      <table>
        <caption>By status</caption>
        <thead><tr><th scope="col">Status</th><th scope="col">Claims</th></tr></thead>
        <tbody>
          @for (s of statuses(); track s.status) {
            <tr>
              <th scope="row">{{ s.status }}</th>
              <td [attr.data-testid]="'summary-status-' + s.status + '-count'">{{ s.count }}</td>
            </tr>
          }
        </tbody>
      </table>
      <p>Review-late claims: <span data-testid="summary-review-late-count">{{ reviewLateCount() }}</span></p>
      <p>Pending-late claims: <span data-testid="summary-pending-late-count">{{ pendingLateCount() }}</span></p>
      <h3 id="classic-summary-heading">Classic summary</h3>
      <table aria-labelledby="classic-summary-heading">
        <caption>By period, each claim counted by its status now</caption>
        <thead><tr><th scope="col">Period</th><th scope="col">Due-total</th></tr></thead>
        <tbody>
          @for (p of classicPeriods(); track p.name) {
            <tr>
              <th scope="row">{{ p.name }}</th>
              <td [attr.data-testid]="'classic-period-' + p.name + '-due-total'">{{ p.dueTotal | figure }}</td>
            </tr>
          } @empty {
            <tr><td colspan="2">No periods.</td></tr>
          }
        </tbody>
        <tfoot>
          <tr>
            <th scope="row">Sheet due-total (not trimmed)</th>
            <td data-testid="classic-due-total">{{ classicDueTotal() | figure }}</td>
          </tr>
        </tfoot>
      </table>
      @if (voidReasons().length) {
        <table>
          <caption>By void reason</caption>
          <thead><tr><th scope="col">Void reason</th><th scope="col">Voided claims</th></tr></thead>
          <tbody>
            @for (v of voidReasons(); track v.reason) {
              <tr>
                <th scope="row">{{ v.reason }}</th>
                <td [attr.data-testid]="'summary-void-' + v.reason + '-count'">{{ v.count }}</td>
              </tr>
            }
          </tbody>
        </table>
      }
    </section>
  `,
})
export class Summary {
  private readonly session = inject(Session);
  private readonly sheet = this.session.sheet;

  protected readonly grades = computed(() => {
    const people = (this.sheet()?.people ?? []).filter((p) => !p.retired);
    return this.session.grades().map((grade) => {
      const onGrade = people.filter((p) => p.grade === grade);
      const total = onGrade.reduce((sum, p) => sum + (cents(p.dueTotal) ?? 0), 0);
      return { grade, count: onGrade.length, dueTotal: money(total), active: onGrade.filter((p) => p.active).length };
    });
  });

  // Each period with the change of its due-total from the period before it by start date; blank for the earliest.
  protected readonly periods = computed(() => {
    const periods = this.sheet()?.periods ?? [];
    const byStart = [...periods].sort((a, b) => a.from.localeCompare(b.from) || a.name.localeCompare(b.name));
    const changes = new Map<string, string>();
    byStart.forEach((p, i) => {
      const prev = i > 0 ? cents(byStart[i - 1].dueTotal) : null;
      const cur = cents(p.dueTotal);
      changes.set(p.name, prev === null || cur === null ? '' : money(cur - prev));
    });
    return periods.map((p) => ({ ...p, change: changes.get(p.name) ?? '' }));
  });

  // The classic summary: per period its due-total counting each claim by its status now (fixed once closed), and the
  // sheet's due-total with no trimming; both worked out by the server.
  protected readonly classicPeriods = computed(() =>
    (this.sheet()?.periods ?? []).map((p) => ({ name: p.name, dueTotal: p.classicDueTotal ?? '0.00' })),
  );

  protected readonly classicDueTotal = computed(() => this.sheet()?.classicDueTotal ?? '0.00');

  protected readonly voidReasons = computed(() => {
    const sheet = this.sheet();
    const counts = sheet?.voidReasonCounts ?? {};
    return (sheet?.voidReasons ?? []).map((reason) => ({ reason, count: counts[reason] ?? 0 }));
  });

  protected readonly reviewLateCount = computed(() => this.sheet()?.reviewLateCount ?? 0);
  protected readonly pendingLateCount = computed(() => this.sheet()?.pendingLateCount ?? 0);
  protected readonly statuses = computed(() => statusCounts(this.sheet()));
}
