import { Component, computed, inject, input } from '@angular/core';
import { FigurePipe } from '../../core/figure.pipe';
import { Period, Person, Session, VoidReason } from '../../core/session';

/** Two-decimal money strings added up exactly, in cents. */
export function addMoney(values: readonly (string | null)[]): string {
  let cents = 0;
  for (const v of values) {
    if (v == null || v === '') continue;
    const neg = v.startsWith('-');
    const [whole, frac = ''] = (neg ? v.slice(1) : v).split('.');
    const c = Number(whole) * 100 + Number((frac + '00').slice(0, 2));
    cents += neg ? -c : c;
  }
  const neg = cents < 0;
  const abs = Math.abs(cents);
  return `${neg ? '-' : ''}${Math.floor(abs / 100)}.${String(abs % 100).padStart(2, '0')}`;
}

export const CLAIM_STATUSES = ['DRAFT', 'OPEN', 'PENDING', 'SETTLED', 'VOID', 'REVIEW'] as const;

/** Per status, the count of claims with it across every person on the sheet (retired included). */
export function countByStatus(people: readonly Person[]): { status: string; count: number }[] {
  const claims = people.flatMap((p) => p.claims);
  return CLAIM_STATUSES.map((status) => ({
    status,
    count: claims.filter((c) => (c.status as string) === status).length,
  }));
}

// A summary of the sheet, derived from the same figures the lists show: per grade, the people on it
// today (retired people excluded), their due-totals and how many are active; per period, its due-total and its change from the period before it; per status, the
// count of claims with it; per void reason, the count of VOID claims voided with it.
@Component({
  imports: [FigurePipe],
  selector: 'app-summary',
  template: `
    <section aria-labelledby="summary-heading">
      <h2 id="summary-heading">Summary</h2>

      <table>
        <caption>By grade</caption>
        <thead>
          <tr>
            <th scope="col">Grade</th>
            <th scope="col">People</th>
            <th scope="col">Due-total</th>
            <th scope="col">Active</th>
          </tr>
        </thead>
        <tbody>
          @for (g of byGrade(); track g.grade) {
            <tr>
              <th scope="row">{{ g.grade | figure }}</th>
              <td [attr.data-testid]="'summary-grade-' + g.grade + '-count'">{{ g.count | figure }}</td>
              <td [attr.data-testid]="'summary-grade-' + g.grade + '-due-total'">{{ g.dueTotal | figure }}</td>
              <td [attr.data-testid]="'summary-grade-' + g.grade + '-active'">{{ g.active | figure }}</td>
            </tr>
          }
        </tbody>
      </table>

      <table>
        <caption>By period</caption>
        <thead>
          <tr>
            <th scope="col">Period</th>
            <th scope="col">Due-total</th>
            <th scope="col">Change</th>
          </tr>
        </thead>
        <tbody>
          @for (p of periods(); track p.name) {
            <tr>
              <th scope="row">{{ p.name | figure }}</th>
              <td [attr.data-testid]="'summary-period-' + p.name + '-due-total'">{{ p.dueTotal | figure }}</td>
              <td [attr.data-testid]="'summary-period-' + p.name + '-change'">{{ (periodChanges().get(p.name) ?? '') | figure }}</td>
            </tr>
          }
        </tbody>
      </table>

      <table>
        <caption>By status</caption>
        <thead>
          <tr>
            <th scope="col">Status</th>
            <th scope="col">Claims</th>
          </tr>
        </thead>
        <tbody>
          @for (s of byStatus(); track s.status) {
            <tr>
              <th scope="row">{{ s.status | figure }}</th>
              <td [attr.data-testid]="'summary-status-' + s.status + '-count'">{{ s.count | figure }}</td>
            </tr>
          }
        </tbody>
      </table>

      <p>
        Late for review:
        <span data-testid="summary-review-late-count">{{ reviewLateCount() | figure }}</span>
      </p>

      <p>
        Late pending:
        <span data-testid="summary-pending-late-count">{{ pendingLateCount() | figure }}</span>
      </p>

      @if (voidReasons().length > 0) {
        <table>
          <caption>Voided by reason</caption>
          <thead>
            <tr>
              <th scope="col">Reason</th>
              <th scope="col">Claims</th>
            </tr>
          </thead>
          <tbody>
            @for (v of voidReasons(); track v.reason) {
              <tr>
                <th scope="row">{{ v.reason | figure }}</th>
                <td [attr.data-testid]="'summary-void-' + v.reason + '-count'">{{ v.count | figure }}</td>
              </tr>
            }
          </tbody>
        </table>
      }
    </section>
  `,
})
export class Summary {
  readonly people = input.required<Person[]>();
  readonly periods = input.required<Period[]>();
  /** The sheet's void reasons, each with the count of VOID claims voided with it. */
  readonly voidReasons = input<VoidReason[]>([]);

  private readonly grades = inject(Session).grades;

  protected readonly byGrade = computed(() => {
    const current = this.people().filter((p) => !p.retired);
    return this.grades().map((grade) => {
      const on = current.filter((p) => p.grade === grade);
      return { grade, count: on.length, dueTotal: addMoney(on.map((p) => p.dueTotal)),
        active: on.filter((p) => p.active).length,
      };
    });
  });

  /**
   * Per period name, its due-total minus that of the period before it by start date (the earliest
   * period has none).
   */
  protected readonly periodChanges = computed(() => {
    const ordered = [...this.periods()].sort(
      (a, b) => a.from.localeCompare(b.from) || a.name.localeCompare(b.name),
    );
    const changes = new Map<string, string>();
    for (let i = 1; i < ordered.length; i++) {
      const prev = ordered[i - 1].dueTotal;
      const negPrev = prev.startsWith('-') ? prev.slice(1) : '-' + prev;
      changes.set(ordered[i].name, addMoney([ordered[i].dueTotal, negPrev]));
    }
    return changes;
  });

  protected readonly byStatus = computed(() => countByStatus(this.people()));

  /** The count of claims late for review across every person on the sheet. */
  protected readonly reviewLateCount = computed(
    () => this.people().flatMap((p) => p.claims).filter((c) => c.reviewLate).length,
  );

  /** The count of claims late pending across every person on the sheet. */
  protected readonly pendingLateCount = computed(
    () => this.people().flatMap((p) => p.claims).filter((c) => c.pendingLate).length,
  );
}
