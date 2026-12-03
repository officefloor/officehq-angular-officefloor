import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { Session } from '../../core/session';
import { Plans } from './plans.service';

type PlanField = 'amount' | 'start' | 'every' | 'day' | 'end' | 'sheet';

/** A person's plans and the form that adds one. */
@Component({
  selector: 'app-person-plans',
  template: `
    <ul [attr.aria-label]="'Plans of ' + personName()">
      @for (pl of mine(); track pl.id) {
        <li [attr.data-testid]="'plan-row-' + pl.id">
          {{ pl.amount }} from {{ pl.start }}
          @if (pl.day !== null) { monthly on day {{ pl.day }} } @else { every {{ pl.every }} days }
          to {{ pl.end }}
          @if (pl.sheet) { on sheet {{ pl.sheet }} }
          —
          made <span data-testid="plan-generated">{{ pl.generated }}</span>;
          next <span data-testid="plan-next-dates">{{ pl.nextDates.join(', ') }}</span>;
          paused <span data-testid="plan-paused">{{ pl.paused ? 'yes' : 'no' }}</span>
          <button type="button" data-testid="plan-pause" [disabled]="rowBusy() === pl.id" (click)="pause(pl.id, true)">
            Pause<span class="visually-hidden"> plan from {{ pl.start }}</span>
          </button>
          <button type="button" data-testid="plan-resume" [disabled]="rowBusy() === pl.id" (click)="pause(pl.id, false)">
            Resume<span class="visually-hidden"> plan from {{ pl.start }}</span>
          </button>
          <label [attr.for]="'plan-new-amount-' + pl.id">New amount<span class="visually-hidden"> for plan from {{ pl.start }}</span></label>
          <input [id]="'plan-new-amount-' + pl.id" data-testid="plan-amount" inputmode="decimal"
            [value]="amounts()[pl.id] ?? ''" (input)="onAmount(pl.id, $event)" />
          <button type="button" data-testid="plan-amount-save" [disabled]="rowBusy() === pl.id" (click)="saveAmount(pl.id)">
            Save amount<span class="visually-hidden"> of plan from {{ pl.start }}</span>
          </button>
          <ol [attr.aria-label]="'Amount changes of plan from ' + pl.start">
            @for (c of pl.changes; track $index) {
              <li data-testid="plan-change-line">{{ c.date }} amount={{ c.amount }}</li>
            }
          </ol>
          @if (rowErrors()[pl.id]; as err) {
            <span role="alert" data-testid="plan-error">{{ err }}</span>
          }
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
      <label [attr.for]="'plan-sheet-' + personId()">on descendant sheet (optional)</label>
      <input [id]="'plan-sheet-' + personId()" data-testid="plan-form-sheet"
        [value]="form().sheet" (input)="on('sheet', $event)" />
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
  protected readonly form = signal<Record<PlanField, string>>({ amount: '', start: '', every: '', day: '', end: '', sheet: '' });
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly rowErrors = signal<Record<number, string>>({});
  protected readonly rowBusy = signal<number | null>(null);
  protected readonly amounts = signal<Record<number, string>>({});

  constructor() {
    effect(() => {
      this.session.loads();
      untracked(() => {
        this.error.set(null);
        this.rowErrors.set({});
      });
    });
  }

  protected on(field: PlanField, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.form.update((f) => ({ ...f, [field]: value }));
    this.error.set(null);
  }

  protected onAmount(planId: number, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.amounts.update((m) => ({ ...m, [planId]: value }));
    this.rowErrors.update(({ [planId]: _, ...rest }) => rest);
  }

  protected async saveAmount(planId: number): Promise<void> {
    if (this.rowBusy() !== null) return;
    this.rowErrors.update(({ [planId]: _, ...rest }) => rest);
    const amount = (this.amounts()[planId] ?? '').trim();
    if (!amount) {
      this.rowErrors.update((m) => ({ ...m, [planId]: 'Enter the new amount.' }));
      return;
    }
    this.rowBusy.set(planId);
    try {
      await this.plans.setAmount(planId, amount);
      this.amounts.update(({ [planId]: _, ...rest }) => rest);
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error ? err.error : null;
      this.rowErrors.update((m) => ({ ...m, [planId]: refusal ?? 'The amount could not be changed.' }));
    } finally {
      this.rowBusy.set(null);
    }
  }

  protected async pause(planId: number, on: boolean): Promise<void> {
    if (this.rowBusy() !== null) return;
    this.rowErrors.update(({ [planId]: _, ...rest }) => rest);
    this.rowBusy.set(planId);
    try {
      await this.plans.setPaused(planId, on);
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error ? err.error : null;
      const message = refusal ?? (on ? 'The plan could not be paused.' : 'The plan could not be resumed.');
      this.rowErrors.update((m) => ({ ...m, [planId]: message }));
    } finally {
      this.rowBusy.set(null);
    }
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
      this.form.set({ amount: '', start: '', every: '', day: '', end: '', sheet: '' });
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error ? err.error : null;
      this.error.set(refusal ?? 'The plan could not be added.');
    } finally {
      this.busy.set(false);
    }
  }
}
