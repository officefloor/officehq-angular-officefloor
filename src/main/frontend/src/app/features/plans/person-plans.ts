import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, input, signal } from '@angular/core';
import { Plans } from '../../core/plans';
import { Session } from '../../core/session';

// One person's plans: a form that adds one (an amount, a start, every N days or monthly on a day
// of the month, an end, and optionally a descendant sheet to make its claims on) and the list, in the
// order they were added, each with how many claims it has made so far and its next five dates.
@Component({
  selector: 'app-person-plans',
  template: `
    <form (submit)="submit($event)" [attr.aria-label]="'Plan for ' + personName()">
      <label [for]="'plan-amount-' + personId()">Plan amount</label>
      <input
        [id]="'plan-amount-' + personId()"
        inputmode="decimal"
        data-testid="plan-form-amount"
        [value]="amount()"
        (input)="amount.set(value($event)); clearErrors()"
      />
      <label [for]="'plan-start-' + personId()">Start</label>
      <input
        [id]="'plan-start-' + personId()"
        type="date"
        data-testid="plan-form-start"
        [value]="start()"
        (input)="start.set(value($event)); clearErrors()"
      />
      <label [for]="'plan-every-' + personId()">Every (days)</label>
      <input
        [id]="'plan-every-' + personId()"
        inputmode="numeric"
        data-testid="plan-form-every"
        [value]="every()"
        (input)="every.set(value($event)); clearErrors()"
      />
      <label [for]="'plan-day-' + personId()">Or monthly on day</label>
      <input
        [id]="'plan-day-' + personId()"
        inputmode="numeric"
        data-testid="plan-form-day"
        [value]="day()"
        (input)="day.set(value($event)); clearErrors()"
      />
      <label [for]="'plan-end-' + personId()">End</label>
      <input
        [id]="'plan-end-' + personId()"
        type="date"
        data-testid="plan-form-end"
        [value]="end()"
        (input)="end.set(value($event)); clearErrors()"
      />
      <label [for]="'plan-sheet-' + personId()">On sheet (a descendant, blank for this one)</label>
      <input
        [id]="'plan-sheet-' + personId()"
        data-testid="plan-form-sheet"
        [value]="sheetId()"
        (input)="sheetId.set(value($event)); clearErrors()"
      />
      <button type="submit" data-testid="plan-form-submit" [attr.aria-busy]="busy()">Add plan</button>
    </form>
    @if (error()) {
      <p role="alert" data-testid="plan-error">{{ error() }}</p>
    }
    @if (mine().length > 0) {
      <ul [attr.aria-label]="'Plans for ' + personName()">
        @for (pl of mine(); track pl.id) {
          <li [attr.data-testid]="'plan-row-' + pl.id">
            <label [for]="'plan-row-amount-' + pl.id">Amount</label>
            <input
              [id]="'plan-row-amount-' + pl.id"
              inputmode="decimal"
              data-testid="plan-amount"
              [value]="pl.amount"
              (input)="clearErrors()"
              #amountInput
            />
            <button type="button" data-testid="plan-amount-save" (click)="changeAmount(pl.id, amountInput.value)">
              Save amount
            </button>
            from <span data-testid="plan-start">{{ pl.start }}</span>
            @if (pl.day != null) {
              monthly on day <span data-testid="plan-day">{{ pl.day }}</span>
            } @else {
              every <span data-testid="plan-every">{{ pl.every }}</span> days
            }
            to <span data-testid="plan-end">{{ pl.end }}</span>
            @if (pl.sheet) {
              on sheet <span data-testid="plan-sheet">{{ pl.sheet }}</span>
            }
            — made <span data-testid="plan-generated">{{ pl.generated }}</span>
            — next <span data-testid="plan-next-dates">{{ pl.nextDates }}</span>
            — paused <span data-testid="plan-paused">{{ pl.paused ? 'yes' : 'no' }}</span>
            <button type="button" data-testid="plan-pause" (click)="setPaused(pl.id, true)">Pause</button>
            <button type="button" data-testid="plan-resume" (click)="setPaused(pl.id, false)">Resume</button>
            @if (pl.changes.length > 0) {
              <ul [attr.aria-label]="'Amount changes'">
                @for (c of pl.changes; track $index) {
                  <li data-testid="plan-change-line">{{ c }}</li>
                }
              </ul>
            }
            @if (rowError()?.id === pl.id) {
              <p role="alert" data-testid="plan-error">{{ rowError()?.message }}</p>
            }
          </li>
        }
      </ul>
    }
  `,
})
export class PersonPlans {
  private readonly plans = inject(Plans);
  private readonly session = inject(Session);

  readonly personId = input.required<string>();
  readonly personName = input.required<string>();

  protected readonly mine = computed(() => this.plans.list().filter((p) => p.personId === this.personId()));
  protected readonly amount = signal('');
  protected readonly start = signal('');
  protected readonly every = signal('');
  protected readonly day = signal('');
  protected readonly end = signal('');
  protected readonly sheetId = signal('');
  /** A submit is waiting for its answer; another submit meanwhile is ignored. */
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  /** A refused pause or resume: the plan it was on and why. */
  protected readonly rowError = signal<{ id: string; message: string } | null>(null);

  protected clearErrors(): void {
    this.error.set('');
    this.rowError.set(null);
  }

  /** Pauses (true) or resumes (false) a plan; a refusal shows on the plan's row. */
  protected async setPaused(planId: string, paused: boolean): Promise<void> {
    this.clearErrors();
    const sheet = this.session.sheet();
    if (!sheet) return;
    try {
      await this.plans.setPaused(sheet.id, this.session.user() ?? '', planId, paused);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.rowError.set({ id: planId, message: reason || (paused ? 'The plan could not be paused.' : 'The plan could not be resumed.') });
    }
  }

  /** Changes a plan's amount; a refusal shows on the plan's row. */
  protected async changeAmount(planId: string, amount: string): Promise<void> {
    this.clearErrors();
    const sheet = this.session.sheet();
    if (!sheet) return;
    try {
      await this.plans.changeAmount(sheet.id, this.session.user() ?? '', planId, amount);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.rowError.set({ id: planId, message: reason || 'The plan amount could not be changed.' });
    }
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.clearErrors();
    const sheet = this.session.sheet();
    if (!sheet) return;
    this.busy.set(true);
    try {
      await this.plans.add(sheet.id, this.session.user() ?? '', this.personId(), {
        amount: this.amount(),
        start: this.start(),
        every: this.every(),
        day: this.day(),
        end: this.end(),
        sheet: this.sheetId(),
      });
      this.amount.set('');
      this.start.set('');
      this.every.set('');
      this.day.set('');
      this.end.set('');
      this.sheetId.set('');
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.error.set(reason || 'The plan could not be added.');
    } finally {
      this.busy.set(false);
    }
  }
}
