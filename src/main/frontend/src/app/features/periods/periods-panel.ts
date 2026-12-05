import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { Claims, cents, dueWithCharge, figure, money } from '../../core/claims';
import { People, gradeOn } from '../../core/people';
import { DATE_PATTERN, Period, Periods } from '../../core/periods';
import { Rates } from '../../core/rates';
import { Session } from '../../core/session';
import { Settings } from '../../core/settings';

// The sheet's periods: a form that adds one, and each period with its dates, due-total (fixed once
// closed) and whether it is closed, with a button that closes it and one that reopens it (a steward only).
@Component({
  selector: 'app-periods-panel',
  template: `
    <section aria-labelledby="periods-heading">
      <h2 id="periods-heading">Periods</h2>
      <form (submit)="submit($event)">
        <label for="period-name">Name</label>
        <input
          id="period-name"
          data-testid="period-form-name"
          [value]="name()"
          (input)="name.set(value($event)); error.set('')"
        />
        <label for="period-from">From</label>
        <input
          id="period-from"
          type="date"
          data-testid="period-form-from"
          [value]="from()"
          (input)="from.set(value($event)); error.set('')"
        />
        <label for="period-to">To</label>
        <input
          id="period-to"
          type="date"
          data-testid="period-form-to"
          [value]="to()"
          (input)="to.set(value($event)); error.set('')"
        />
        <button type="submit" data-testid="period-form-submit">Add period</button>
      </form>
      @if (error()) {
        <p role="alert" data-testid="period-form-error">{{ error() }}</p>
      }
      <ul data-testid="period-list">
        @for (p of periods.sorted(); track p.id) {
          <li [attr.data-testid]="'period-row-' + p.name">
            <span data-testid="period-name">{{ p.name }}</span>:
            <span data-testid="period-from">{{ p.from }}</span> to
            <span data-testid="period-to">{{ p.to }}</span>
            — due <span data-testid="period-due-total">{{ p.closed ? p.closedTotal : money(dueTotals().get(p.id) ?? 0) }}</span>
            — closed <span data-testid="period-closed">{{ p.closed ? 'yes' : 'no' }}</span>
            @if (!p.closed) {
              <button type="button" data-testid="period-close" (click)="close(p)"
                [attr.aria-label]="'Close period ' + p.name">Close</button>
            }
            <button type="button" data-testid="period-reopen" (click)="reopen(p)"
              [attr.aria-label]="'Reopen period ' + p.name">Reopen</button>
            @if (rowError()[p.id]; as message) {
              <p role="alert" data-testid="period-error">{{ message }}</p>
            }
          </li>
        }
      </ul>
    </section>
  `,
})
export class PeriodsPanel {
  protected readonly periods = inject(Periods);
  private readonly claims = inject(Claims);
  private readonly people = inject(People);
  private readonly rates = inject(Rates);
  private readonly session = inject(Session);
  private readonly settings = inject(Settings);
  protected readonly money = money;
  protected readonly name = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal('');
  /** The error of each period's last refused action, by period id. */
  protected readonly rowError = signal<Record<string, string>>({});
  /** A submit is waiting for its answer; another submit meanwhile is ignored. */
  protected readonly busy = signal(false);

  /**
   * Each period's due-total in cents, by period id: the figures of the counted claims (OPEN and
   * SETTLED) whose date falls in it — a settled claim's frozen due, else the figure bound at its
   * person's last statement, else its live due at its person's grade's rate in force on its date
   * (a claim with no figure adds nothing) — with an overdue claim's late charge on the sheet's today on top.
   */
  protected readonly dueTotals = computed(() => {
    const byId = new Map(this.people.list().map((p) => [p.id, p]));
    const today = this.session.sheet()?.today ?? '';
    const terms = this.settings.termsDays();
    const latePct = this.settings.latePctBp();
    const out = new Map<string, number>();
    for (const list of this.claims.countedByPerson().values()) {
      for (const c of list) {
        const period: Period | undefined = this.periods.containing(c.date);
        if (!period) continue;
        const person = byId.get(c.personId);
        const grade = person ? gradeOn(person, c.date) : undefined;
        const fig = figure(c, () => (grade ? this.rates.due(cents(c.amount), grade, c.date) : null));
        const due = dueWithCharge(c, fig, terms, today, latePct) ?? 0;
        out.set(period.id, (out.get(period.id) ?? 0) + due);
      }
    }
    return out;
  });

  /** Closes a period, fixing its due-total; a refusal shows the error on its row. */
  protected async close(p: Period): Promise<void> {
    const sheet = this.session.sheet();
    if (!sheet) return;
    this.rowError.update((m) => ({ ...m, [p.id]: '' }));
    try {
      await this.periods.close(sheet.id, this.session.user() ?? '', p.id);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.rowError.update((m) => ({ ...m, [p.id]: reason || 'The period could not be closed.' }));
    }
  }

  /** Reopens a closed period (a steward only), making its due-total live; a refusal shows the error on its row. */
  protected async reopen(p: Period): Promise<void> {
    const sheet = this.session.sheet();
    if (!sheet) return;
    this.rowError.update((m) => ({ ...m, [p.id]: '' }));
    try {
      await this.periods.reopen(sheet.id, this.session.user() ?? '', p.id);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.rowError.update((m) => ({ ...m, [p.id]: reason || 'The period could not be reopened.' }));
    }
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const name = this.name().trim();
    const from = this.from().trim();
    const to = this.to().trim();
    if (!name) {
      this.error.set('The period needs a name.');
      return;
    }
    if (!DATE_PATTERN.test(from) || !DATE_PATTERN.test(to)) {
      this.error.set('The period needs a from-date and a to-date (yyyy-mm-dd).');
      return;
    }
    if (to < from) {
      this.error.set("The period's to-date must be on or after its from-date.");
      return;
    }
    this.busy.set(true);
    try {
      await this.periods.add(sheet.id, this.session.user() ?? '', name, from, to);
      this.name.set('');
      this.from.set('');
      this.to.set('');
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.error.set(reason || 'The period could not be added.');
    } finally {
      this.busy.set(false);
    }
  }
}
