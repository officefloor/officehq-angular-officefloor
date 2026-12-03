import { HttpClient } from '@angular/common/http';
import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { FigurePipe } from '../../core/locale';
import { Claims } from '../claims/claims.service';
import { formatCents, toCents } from '../claims/money';
import { gradeOn } from '../people/grades';
import { People } from '../people/people.service';
import { Grades } from '../grades/grades.service';
import { Periods } from '../periods/periods.service';
import { Settings } from '../settings/settings.service';

/** Every status a claim can have, in the order the summary lists them. */
export const STATUSES = ['DRAFT', 'OPEN', 'PENDING', 'SETTLED', 'VOID', 'REVIEW'] as const;

// The sheet at a glance, worked from the same figures the lists show: per grade, the people on it
// today (retired people left out), their due-totals added up and how many are active; per period, its due-total and its change from the period before it by start date; per
// status, how many claims have it; per void reason on the sheet's list, how many VOID claims were voided with it; per tag ever used on the sheet, the due of the claims that count which carry it; per calendar month any claim is dated in, the due of the claims that count dated in it.
@Component({
  selector: 'app-summary',
  imports: [FigurePipe],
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
              <td [attr.data-testid]="'summary-grade-' + g.grade + '-due-total'">{{ g.dueTotal | fig }}</td>
              <td [attr.data-testid]="'summary-grade-' + g.grade + '-active'">{{ g.active }}</td>
            </tr>
          }
        </tbody>
      </table>
      <form (submit)="compare($event)" aria-label="Compare with another sheet">
        <label for="compare-sheet">Compare with sheet</label>
        <input id="compare-sheet" type="text" data-testid="compare-sheet" [value]="compareWith()"
          (input)="compareWith.set($any($event.target).value)" />
        <button type="submit" data-testid="compare" [disabled]="comparing()">Compare</button>
      </form>
      @if (compareError(); as err) {
        <p role="alert" data-testid="compare-error">{{ err }}</p>
      }
      <ul aria-label="Due total by grade, this sheet and the other">
        @for (line of compareLines(); track $index) {
          <li data-testid="compare-line">{{ line }}</li>
        }
      </ul>
      <table>
        <caption>By period</caption>
        <thead>
          <tr><th scope="col">Period</th><th scope="col">Due total</th><th scope="col">Change</th></tr>
        </thead>
        <tbody>
          @for (p of byPeriod(); track p.name) {
            <tr>
              <th scope="row">{{ p.name }}</th>
              <td [attr.data-testid]="'summary-period-' + p.name + '-due-total'">{{ p.dueTotal | fig }}</td>
              <td [attr.data-testid]="'summary-period-' + p.name + '-change'">{{ p.change | fig }}</td>
            </tr>
          }
        </tbody>
      </table>
      <table>
        <caption>Classic summary</caption>
        <thead>
          <tr><th scope="col">Period</th><th scope="col">Due total</th></tr>
        </thead>
        <tbody>
          @for (p of classicByPeriod(); track p.name) {
            <tr>
              <th scope="row">{{ p.name }}</th>
              <td [attr.data-testid]="'classic-period-' + p.name + '-due-total'">{{ p.dueTotal | fig }}</td>
            </tr>
          }
        </tbody>
        <tfoot>
          <tr>
            <th scope="row">Sheet</th>
            <td data-testid="classic-due-total">{{ classicDueTotal() | fig }}</td>
          </tr>
        </tfoot>
      </table>
      <table>
        <caption>By tag</caption>
        <thead>
          <tr><th scope="col">Tag</th><th scope="col">Due total</th></tr>
        </thead>
        <tbody>
          @for (t of byTag(); track t.tag) {
            <tr>
              <th scope="row">{{ t.tag }}</th>
              <td [attr.data-testid]="'tag-' + t.tag + '-due-total'">{{ t.dueTotal | fig }}</td>
            </tr>
          }
        </tbody>
      </table>
      <table>
        <caption>By month</caption>
        <thead>
          <tr><th scope="col">Month</th><th scope="col">Due total</th></tr>
        </thead>
        <tbody>
          @for (m of byMonth(); track m.month) {
            <tr>
              <th scope="row">{{ m.month }}</th>
              <td [attr.data-testid]="'month-' + m.month + '-due-total'">{{ m.dueTotal | fig }}</td>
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
        </tbody>
        <tfoot>
          <tr>
            <th scope="row">Review late</th>
            <td data-testid="summary-review-late-count">{{ reviewLateCount() }}</td>
          </tr>
          <tr>
            <th scope="row">Pending late</th>
            <td data-testid="summary-pending-late-count">{{ pendingLateCount() }}</td>
          </tr>
        </tfoot>
      </table>
      <table>
        <caption>By void reason</caption>
        <thead>
          <tr><th scope="col">Void reason</th><th scope="col">Voided claims</th></tr>
        </thead>
        <tbody>
          @for (v of byVoidReason(); track v.reason) {
            <tr>
              <th scope="row">{{ v.reason }}</th>
              <td [attr.data-testid]="'summary-void-' + v.reason + '-count'">{{ v.count }}</td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
})
export class SummarySection {
  private readonly session = inject(Session);
  private readonly people = inject(People);
  private readonly claims = inject(Claims);
  private readonly periods = inject(Periods);
  private readonly settings = inject(Settings);
  private readonly http = inject(HttpClient);
  private readonly gradeCodes = inject(Grades).codes;

  /** The id of the sheet to compare this one with, and the lines of the last comparison:
   *  per grade of this sheet, `<grade> <this sheet's due-total> <the other sheet's>`. */
  protected readonly compareWith = signal('');
  protected readonly compareLines = signal<string[]>([]);
  protected readonly compareError = signal<string | null>(null);
  protected readonly comparing = signal(false);

  constructor() {
    // A newly loaded sheet starts with no comparison shown.
    effect(() => {
      this.session.loads();
      untracked(() => {
        this.compareLines.set([]);
        this.compareError.set(null);
      });
    });
  }

  /** Compare this sheet's summary due-total per grade with another sheet's (0.00 for a grade it has no one on);
   *  a sheet that does not exist gives no lines. */
  protected async compare(event: Event): Promise<void> {
    event.preventDefault();
    const sheet = this.session.sheet();
    const other = this.compareWith().trim();
    if (!sheet || this.comparing()) return;
    this.compareLines.set([]);
    this.compareError.set(null);
    if (other === '') {
      this.compareError.set('Enter a sheet id to compare with.');
      return;
    }
    this.comparing.set(true);
    try {
      const res = await firstValueFrom(
        this.http.get<{ exists: boolean; dueTotals: Record<string, string> }>(
          `/api/sheets/${encodeURIComponent(other)}/grade-due-totals`,
        ),
      );
      this.compareLines.set(
        res.exists ? this.byGrade().map((g) => `${g.grade} ${g.dueTotal} ${res.dueTotals[g.grade] ?? '0.00'}`) : [],
      );
    } catch {
      this.compareError.set('The sheets could not be compared.');
    } finally {
      this.comparing.set(false);
    }
  }

  protected readonly byGrade = computed(() => {
    const today = this.session.figureToday() ?? '';
    const current = this.people.list().filter((p) => p.retiredFrom === null);
    return this.gradeCodes().map((grade) => {
      const mine = current.filter((p) => (gradeOn(p.grades, today) ?? p.grade) === grade);
      const cents = mine.reduce((s, p) => {
        const d = this.claims.dueTotal(p.id, p.grades);
        return d === 'n/a' ? s : s + toCents(d);
      }, 0);
      return { grade, count: mine.length, dueTotal: formatCents(cents), active: mine.filter((p) => this.claims.isActive(p.id)).length };
    });
  });

  protected readonly byPeriod = computed(() => {
    const rows = this.periods.list().map((p) => ({ name: p.name, from: p.from, dueTotal: this.claims.shownPeriodDueTotal(p, this.people.list()) }));
    // Each period's change is its due-total minus that of the period before it by start date; the earliest shows nothing.
    const byStart = [...rows].sort((a, b) => a.from.localeCompare(b.from) || a.name.localeCompare(b.name));
    const change = new Map<string, string>();
    byStart.forEach((r, i) => change.set(r.name, i === 0 ? '' : formatCents(toCents(r.dueTotal) - toCents(byStart[i - 1].dueTotal))));
    return rows.map((r) => ({ name: r.name, dueTotal: r.dueTotal, change: change.get(r.name) ?? '' }));
  });

  /** The classic summary: per period, its due-total counting each claim at its status now (a closed period
   *  shows the figure fixed when it closed); and the sheet's due-total, everyone's added up, not trimmed. */
  protected readonly classicByPeriod = computed(() =>
    this.periods.list().map((p) => ({ name: p.name, dueTotal: this.claims.classicPeriodDueTotal(p, this.people.list()) })),
  );

  protected readonly classicDueTotal = computed(() => this.claims.sheetDueTotal(this.people.list()));

  protected readonly byTag = computed(() =>
    [...new Set([...this.claims.usedTags(), ...this.people.list().flatMap((p) => (p.tags ? p.tags.split(',') : []))])]
      .sort()
      .map((tag) => ({ tag, dueTotal: this.claims.tagDueTotal(tag, this.people.list()) })),
  );

  protected readonly byMonth = computed(() =>
    this.claims.usedMonths().map((month) => ({ month, dueTotal: this.claims.monthDueTotal(month, this.people.list()) })),
  );

  protected readonly byStatus = computed(() => {
    const claims = this.claims.list();
    return STATUSES.map((status) => ({
      status,
      count: claims.filter((c) => (c.status as string) === status).length,
    }));
  });

  protected readonly reviewLateCount = computed(() => this.claims.list().filter((c) => this.claims.reviewLate(c)).length);
  protected readonly pendingLateCount = computed(() => this.claims.list().filter((c) => this.claims.pendingLate(c)).length);

  protected readonly byVoidReason = computed(() => {
    const voided = this.claims.list().filter((c) => (c.status as string) === 'VOID');
    return this.settings.voidReasons().map((reason) => ({
      reason,
      count: voided.filter((c) => c.voidReason === reason).length,
    }));
  });
}
