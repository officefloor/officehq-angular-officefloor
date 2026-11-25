import { Component, computed, inject } from '@angular/core';
import { GRADES, Session } from '../../core/session';

/** Every status the summary counts, in the order shown. */
const STATUSES = ['DRAFT', 'OPEN', 'PENDING', 'SETTLED', 'VOID'] as const;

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

// The sheet's summary: per grade (people on it today, retired excluded) its count and due-totals added up,
// per period its due-total, and per status the count of claims with it. Derived from the loaded sheet only.
@Component({
  selector: 'app-summary',
  template: `
    <section aria-labelledby="summary-heading">
      <h2 id="summary-heading">Summary</h2>
      <table>
        <caption>By grade</caption>
        <thead><tr><th scope="col">Grade</th><th scope="col">People</th><th scope="col">Due-total</th></tr></thead>
        <tbody>
          @for (g of grades(); track g.grade) {
            <tr>
              <th scope="row">{{ g.grade }}</th>
              <td [attr.data-testid]="'summary-grade-' + g.grade + '-count'">{{ g.count }}</td>
              <td [attr.data-testid]="'summary-grade-' + g.grade + '-due-total'">{{ g.dueTotal }}</td>
            </tr>
          }
        </tbody>
      </table>
      <table>
        <caption>By period</caption>
        <thead><tr><th scope="col">Period</th><th scope="col">Due-total</th></tr></thead>
        <tbody>
          @for (p of periods(); track p.name) {
            <tr>
              <th scope="row">{{ p.name }}</th>
              <td [attr.data-testid]="'summary-period-' + p.name + '-due-total'">{{ p.dueTotal }}</td>
            </tr>
          } @empty {
            <tr><td colspan="2">No periods.</td></tr>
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
    </section>
  `,
})
export class Summary {
  private readonly session = inject(Session);
  private readonly sheet = this.session.sheet;

  protected readonly grades = computed(() => {
    const people = (this.sheet()?.people ?? []).filter((p) => !p.retired);
    return GRADES.map((grade) => {
      const onGrade = people.filter((p) => p.grade === grade);
      const total = onGrade.reduce((sum, p) => sum + (cents(p.dueTotal) ?? 0), 0);
      return { grade, count: onGrade.length, dueTotal: money(total) };
    });
  });

  protected readonly periods = computed(() => this.sheet()?.periods ?? []);

  protected readonly statuses = computed(() => {
    const claims = (this.sheet()?.people ?? []).flatMap((p) => p.claims);
    return STATUSES.map((status) => ({ status, count: claims.filter((c) => c.status === status).length }));
  });
}
