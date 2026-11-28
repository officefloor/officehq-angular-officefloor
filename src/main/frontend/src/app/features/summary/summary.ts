import { Component, input } from '@angular/core';

/** A grade's line: how many people (not retired) are on it today, their due-totals added up, and how many of them are active. */
export interface GradeSummary {
  grade: string;
  count: number;
  dueTotal: string;
  /** How many of them are active (an OPEN or PENDING claim that counts, dated in the last 30 days). */
  active: number;
}

/** A period's line: its due-total and its change from the period before it by start date ('' for the earliest). */
export interface PeriodSummary {
  name: string;
  dueTotal: string;
  change: string;
}

/** A status's line: how many claims have it. */
export interface StatusSummary {
  status: string;
  count: number;
}

/** A void reason's line: how many VOID claims were voided with it. */
export interface VoidReasonSummary {
  reason: string;
  count: number;
}

/** The claim statuses the summary counts, in the order shown. */
export const SUMMARY_STATUSES = ['DRAFT', 'OPEN', 'PENDING', 'SETTLED', 'VOID', 'REVIEW'] as const;

// The sheet's summary panel: figures per grade, per period and per claim status, as the list shows them.
@Component({
  selector: 'app-summary',
  template: `
    <section aria-labelledby="summary-heading" data-testid="summary">
      <h2 id="summary-heading">Summary</h2>
      <table>
        <caption>By grade</caption>
        <thead>
          <tr><th scope="col">Grade</th><th scope="col">People</th><th scope="col">Due total</th><th scope="col">Active</th></tr>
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
          <tr><th scope="col">Period</th><th scope="col">Due total</th><th scope="col">Change</th></tr>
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
        <caption>By status</caption>
        <thead>
          <tr><th scope="col">Status</th><th scope="col">Claims</th></tr>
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
      <p>Review late <span data-testid="summary-review-late-count">{{ reviewLate() }}</span></p>
      <p>Pending late <span data-testid="summary-pending-late-count">{{ pendingLate() }}</span></p>
      @if (voids().length > 0) {
        <table>
          <caption>Voided by reason</caption>
          <thead>
            <tr><th scope="col">Reason</th><th scope="col">Claims</th></tr>
          </thead>
          <tbody>
            @for (v of voids(); track v.reason) {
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
  readonly grades = input.required<GradeSummary[]>();
  readonly periods = input.required<PeriodSummary[]>();
  readonly statuses = input.required<StatusSummary[]>();
  /** Per void reason on the list: how many VOID claims were voided with it. */
  readonly voids = input<VoidReasonSummary[]>([]);
  /** How many REVIEW claims are review-late. */
  readonly reviewLate = input(0);
  /** How many PENDING claims are pending-late. */
  readonly pendingLate = input(0);
}

/** A period's line in the classic summary: its due-total counting each claim by its status now. */
export interface ClassicPeriodSummary {
  name: string;
  dueTotal: string;
}

// The classic summary, shown beside the summary: per period its due-total by each claim's status now
// (a closed period shows the figure fixed when it closed), and the sheet's due-total untrimmed.
@Component({
  selector: 'app-classic-summary',
  template: `
    <section aria-labelledby="classic-summary-heading" data-testid="classic-summary">
      <h2 id="classic-summary-heading">Classic summary</h2>
      <p>Due total <span data-testid="classic-due-total">{{ dueTotal() }}</span></p>
      <table>
        <caption>By period</caption>
        <thead>
          <tr><th scope="col">Period</th><th scope="col">Due total</th></tr>
        </thead>
        <tbody>
          @for (p of periods(); track p.name) {
            <tr>
              <th scope="row">{{ p.name }}</th>
              <td [attr.data-testid]="'classic-period-' + p.name + '-due-total'">{{ p.dueTotal }}</td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
})
export class ClassicSummary {
  readonly periods = input.required<ClassicPeriodSummary[]>();
  readonly dueTotal = input.required<string>();
}
