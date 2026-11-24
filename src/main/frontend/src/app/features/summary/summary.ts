import { Component, computed, inject } from '@angular/core';
import { ClaimStatus, Grade, PersonDto, SheetStore } from '../../core/sheet-store';

export const GRADES: Grade[] = ['A', 'B', 'C'];
/** The statuses the summary counts. */
export const STATUSES: ClaimStatus[] = ['DRAFT', 'OPEN', 'PENDING', 'SETTLED', 'VOID', 'REVIEW'];

/** Per status, how many of the people's claims have it (in STATUSES order). */
export function statusCounts(people: readonly PersonDto[]): { status: ClaimStatus; count: number }[] {
  const claims = people.flatMap((p) => p.claims);
  return STATUSES.map((status) => ({
    status,
    count: claims.filter((c) => c.status === status).length,
  }));
}

/** Two-decimal text to whole cents. */
export function cents(text: string): number {
  const negative = text.trim().startsWith('-');
  const [whole, frac = ''] = text.trim().replace('-', '').split('.');
  const value = Number(whole) * 100 + Number((frac + '00').slice(0, 2));
  return negative ? -value : value;
}

/** Whole cents to two-decimal text. */
export function text(c: number): string {
  const sign = c < 0 ? '-' : '';
  const abs = Math.abs(c);
  return `${sign}${Math.floor(abs / 100)}.${String(abs % 100).padStart(2, '0')}`;
}

// A summary of the loaded sheet, derived from the same figures the lists show: per grade, the
// people on it today (retired people excluded), their due-totals added up (skipping n/a) and how
// many of them are active; per
// period, its due-total and its change from the period before it by start date; per status, how many claims have it.
@Component({
  selector: 'app-summary',
  template: `
    <section aria-label="Summary">
      <h2>Summary</h2>
      <table>
        <caption>By grade (retired people excluded)</caption>
        <thead>
          <tr>
            <th scope="col">Grade</th>
            <th scope="col">People</th>
            <th scope="col">Due-total</th>
            <th scope="col">Active</th>
          </tr>
        </thead>
        <tbody>
          @for (g of grades(); track g.grade) {
            <tr>
              <th scope="row">{{ g.grade }}</th>
              <td [attr.data-testid]="'summary-grade-' + g.grade + '-count'">{{ g.count }}</td>
              <td [attr.data-testid]="'summary-grade-' + g.grade + '-due-total'">{{ g.dueTotal }}</td>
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
            <th scope="col">Due-total</th>
            <th scope="col">Change</th>
          </tr>
        </thead>
        <tbody>
          @for (p of periods(); track p.name) {
            <tr>
              <th scope="row">{{ p.name }}</th>
              <td [attr.data-testid]="'summary-period-' + p.name + '-due-total'">{{ p.dueTotal }}</td>
              <td [attr.data-testid]="'summary-period-' + p.name + '-change'">{{ p.change }}</td>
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
          @for (s of statuses(); track s.status) {
            <tr>
              <th scope="row">{{ s.status }}</th>
              <td [attr.data-testid]="'summary-status-' + s.status + '-count'">{{ s.count }}</td>
            </tr>
          }
        </tbody>
      </table>
      <p>
        Late reviews: <span data-testid="summary-review-late-count">{{ reviewLateCount() }}</span>
      </p>
      <p>
        Late pending claims: <span data-testid="summary-pending-late-count">{{ pendingLateCount() }}</span>
      </p>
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
              <th scope="row">{{ v.reason }}</th>
              <td [attr.data-testid]="'summary-void-' + v.reason + '-count'">{{ v.count }}</td>
            </tr>
          } @empty {
            <tr>
              <td colspan="2">No void reasons.</td>
            </tr>
          }
        </tbody>
      </table>
    </section>
    <section aria-label="Classic summary">
      <h2>Classic summary</h2>
      <p>Due-total: <strong data-testid="classic-due-total">{{ classicDueTotal() }}</strong></p>
      <table>
        <caption>By period (claims counted by their status now)</caption>
        <thead>
          <tr>
            <th scope="col">Period</th>
            <th scope="col">Due-total</th>
          </tr>
        </thead>
        <tbody>
          @for (p of classicPeriods(); track p.name) {
            <tr>
              <th scope="row">{{ p.name }}</th>
              <td [attr.data-testid]="'classic-period-' + p.name + '-due-total'">{{ p.classicDueTotal }}</td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
})
export class Summary {
  private readonly sheets = inject(SheetStore);
  private readonly people = computed(() => this.sheets.current()?.people ?? []);

  protected readonly grades = computed(() => {
    const active = this.people().filter((p) => p.retired !== 'yes');
    return (this.sheets.current()?.grades ?? GRADES).map((grade) => {
      const on = active.filter((p) => p.grade === grade);
      const total = on
        .filter((p) => p.dueTotal !== 'n/a')
        .reduce((sum, p) => sum + cents(p.dueTotal), 0);
      return { grade, count: on.length, dueTotal: text(total), active: on.filter((p) => p.active === 'yes').length };
    });
  });

  protected readonly periods = computed(() => {
    const periods = this.sheets.current()?.periods ?? [];
    const byStart = [...periods].sort((a, b) => (a.from < b.from ? -1 : a.from > b.from ? 1 : 0));
    const change = new Map<string, string>();
    byStart.forEach((p, i) =>
      change.set(p.name, i === 0 ? '' : text(cents(p.dueTotal) - cents(byStart[i - 1].dueTotal))),
    );
    return periods.map((p) => ({ ...p, change: change.get(p.name) ?? '' }));
  });

  protected readonly classicPeriods = computed(() => this.sheets.current()?.periods ?? []);

  protected readonly classicDueTotal = computed(() => this.sheets.current()?.classicDueTotal ?? '');

  protected readonly statuses = computed(() => statusCounts(this.people()));

  protected readonly reviewLateCount = computed(
    () => this.people().flatMap((p) => p.claims).filter((c) => c.reviewLate === 'yes').length,
  );

  protected readonly pendingLateCount = computed(
    () => this.people().flatMap((p) => p.claims).filter((c) => c.pendingLate === 'yes').length,
  );

  protected readonly voidReasons = computed(() => this.sheets.current()?.voidReasons ?? []);
}
