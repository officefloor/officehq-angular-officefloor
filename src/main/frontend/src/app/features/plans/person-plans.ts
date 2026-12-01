import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { Session } from '../../core/session';
import { Plans } from './plans.service';

type PlanField = 'amount' | 'start' | 'every' | 'day' | 'end';

/** A person's plans and the form that adds one. */
@Component({
  selector: 'app-person-plans',
  template: `
    <ul [attr.aria-label]="'Plans of ' + personName()">
      @for (pl of mine(); track pl.id) {
        <li [attr.data-testid]="'plan-row-' + pl.id">
          {{ pl.amount }} from {{ pl.start }}
          @if (pl.day !== null) { monthly on day {{ pl.day }} } @else { every {{ pl.every }} days }
          to {{ pl.end }} —
          made <span data-testid="plan-generated">{{ pl.generated }}</span>;
          next <span data-testid="plan-next-dates">{{ pl.nextDates.join(', ') }}</span>
        </li>
      }
    </ul>
    <form (submit)="add($event)" [attr.aria-label]="'Add a plan for ' + personName()">
      <label [attr.for]="'plan-amount-' + personId()">Plan amount</label>
      <input [id]="'plan-amount-' + personId()" data-testid="plan-form-amount" inputmode="decimal"
        [value]="form().amount" (input)="on('amount', $event)" />
      <label [attr.for]="'plan-start-' + personId()">start</label>
      <input [id]="'plan-start-' + personId()" type="date" data-testid="plan-form-start"
        [value]="form().start" (input)="on('start', $event)" />
      <label [attr.for]="'plan-every-' + personId()">every (days)</label>
      <input [id]="'plan-every-' + personId()" data-testid="plan-form-every" inputmode="numeric"
        [value]="form().every" (input)="on('every', $event)" />
      <label [attr.for]="'plan-day-' + personId()">or monthly on day</label>
      <input [id]="'plan-day-' + personId()" data-testid="plan-form-day" inputmode="numeric"
        [value]="form().day" (input)="on('day', $event)" />
      <label [attr.for]="'plan-end-' + personId()">end</label>
      <input [id]="'plan-end-' + personId()" type="date" data-testid="plan-form-end"
        [value]="form().end" (input)="on('end', $event)" />
      <button type="submit" data-testid="plan-form-submit" [disabled]="busy()">
        Add plan<span class="visually-hidden"> for {{ personName() }}</span>
      </button>
      @if (error(); as err) {
        <span role="alert" data-testid="plan-error">{{ err }}</span>
      }
    </form>
  `,
  styles: `
    .visually-hidden {
      position: absolute;
      width: 1px;
      height: 1px;
      overflow: hidden;
      clip: rect(0 0 0 0);
      white-space: nowrap;
    }
  `,
})
export class PersonPlans {
  readonly personId = input.required<number>();
  readonly personName = input.required<string>();
  private readonly plans = inject(Plans);
  private readonly session = inject(Session);
  protected readonly mine = computed(() => this.plans.list().filter((p) => p.personId === this.personId()));
  protected readonly form = signal<Record<PlanField, string>>({ amount: '', start: '', every: '', day: '', end: '' });
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  constructor() {
    effect(() => {
      this.session.loads();
      untracked(() => this.error.set(null));
    });
  }

  protected on(field: PlanField, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.form.update((f) => ({ ...f, [field]: value }));
    this.error.set(null);
  }

  protected async add(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const f = this.form();
    if (!f.amount.trim()) {
      this.error.set('A plan needs an amount.');
      return;
    }
    if (!f.end.trim()) {
      this.error.set('A plan needs an end date.');
      return;
    }
    this.busy.set(true);
    try {
      await this.plans.add(this.personId(), f);
      this.form.set({ amount: '', start: '', every: '', day: '', end: '' });
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error ? err.error : null;
      this.error.set(refusal ?? 'The plan could not be added.');
    } finally {
      this.busy.set(false);
    }
  }
}
