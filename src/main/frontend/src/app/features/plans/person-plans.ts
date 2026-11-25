import { FigPipe } from '../../core/locale';
import { Component, computed, inject, input, signal } from '@angular/core';
import { errorMessage } from '../../core/session';
import { Plans } from './plans';

/** A person's plans and the form that adds one. */
@Component({
  selector: 'app-person-plans',
  imports: [FigPipe],
  template: `
    <ul [attr.aria-label]="'Plans of ' + personName()">
      @for (p of plans(); track p.id) {
        <li [attr.data-testid]="'plan-row-' + p.id">
          <span data-testid="plan-amount-shown">{{ (p.amount) | fig }}</span>
          from <span data-testid="plan-start">{{ p.start }}</span>
          @if (p.day !== null) {
            monthly on day <span data-testid="plan-day">{{ p.day }}</span>
          } @else {
            every <span data-testid="plan-every">{{ p.every }}</span> days
          }
          to <span data-testid="plan-end">{{ p.end }}</span>;
          @if (p.targetSheet) {
            on sheet <span data-testid="plan-sheet">{{ p.targetSheet }}</span>;
          }
          made <span data-testid="plan-generated">{{ p.generated }}</span>;
          next <span data-testid="plan-next-dates">{{ p.nextDates }}</span>;
          paused <span data-testid="plan-paused">{{ p.paused ? 'yes' : 'no' }}</span>
          <button type="button" data-testid="plan-pause" [disabled]="busy()" (click)="pause(p.id, true)">Pause</button>
          <button type="button" data-testid="plan-resume" [disabled]="busy()" (click)="pause(p.id, false)">Resume</button>
          <label>New amount <input data-testid="plan-amount" inputmode="decimal" [value]="newAmount().get(p.id) ?? ''" (input)="setNewAmount(p.id, v($event))" /></label>
          <button type="button" data-testid="plan-amount-save" [disabled]="busy()" (click)="changeAmount(p.id)">Save amount</button>
          <ul [attr.aria-label]="'Amount changes of the plan from ' + p.start">
            @for (c of p.changes; track $index) {
              <li data-testid="plan-change-line">{{ c }}</li>
            }
          </ul>
          @if (error() && errorPlan() === p.id) {
            <p role="alert" data-testid="plan-error">{{ error() }}</p>
          }
        </li>
      }
    </ul>
    <form (submit)="submit($event)" [attr.aria-label]="'Add a plan for ' + personName()">
      <label>Amount <input data-testid="plan-form-amount" inputmode="decimal" [value]="amount()" (input)="amount.set(v($event)); error.set('')" /></label>
      <label>Start <input data-testid="plan-form-start" type="date" [value]="start()" (input)="start.set(v($event)); error.set('')" /></label>
      <label>Every (days) <input data-testid="plan-form-every" inputmode="numeric" [value]="every()" (input)="every.set(v($event)); error.set('')" /></label>
      <label>Or day of month <input data-testid="plan-form-day" inputmode="numeric" [value]="day()" (input)="day.set(v($event)); error.set('')" /></label>
      <label>Sheet (a descendant, optional) <input data-testid="plan-form-sheet" [value]="sheet()" (input)="sheet.set(v($event)); error.set('')" /></label>
      <label>End <input data-testid="plan-form-end" type="date" [value]="end()" (input)="end.set(v($event)); error.set('')" /></label>
      <button type="submit" data-testid="plan-form-submit" [disabled]="busy()">Add plan</button>
      @if (error() && errorPlan() === null) {
        <p role="alert" data-testid="plan-error">{{ error() }}</p>
      }
    </form>
  `,
})
export class PersonPlans {
  readonly personId = input.required<number>();
  readonly personName = input<string>('');
  private readonly store = inject(Plans);
  protected readonly plans = computed(() => this.store.byPerson().get(this.personId()) ?? []);
  protected readonly amount = signal('');
  protected readonly start = signal('');
  protected readonly every = signal('');
  protected readonly day = signal('');
  protected readonly end = signal('');
  protected readonly sheet = signal('');
  protected readonly error = signal('');
  /** The plan whose pause or resume the error belongs to; null for the add form. */
  protected readonly errorPlan = signal<number | null>(null);
  protected readonly busy = signal(false);
  /** The new amount typed on each plan. */
  protected readonly newAmount = signal<ReadonlyMap<number, string>>(new Map());

  protected setNewAmount(planId: number, value: string): void {
    this.newAmount.update((m) => new Map(m).set(planId, value));
    if (this.errorPlan() === planId) this.error.set('');
  }

  protected async changeAmount(planId: number): Promise<void> {
    if (this.busy()) return;
    this.error.set('');
    this.errorPlan.set(planId);
    this.busy.set(true);
    try {
      await this.store.changeAmount(planId, (this.newAmount().get(planId) ?? '').trim());
      this.setNewAmount(planId, '');
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not change the plan amount.'));
    } finally {
      this.busy.set(false);
    }
  }

  protected v(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    this.errorPlan.set(null);
    this.busy.set(true);
    try {
      await this.store.add(this.personId(), {
        amount: this.amount().trim(),
        start: this.start().trim(),
        every: this.every().trim(),
        day: this.day().trim(),
        end: this.end().trim(),
        sheet: this.sheet().trim(),
      });
      this.amount.set('');
      this.start.set('');
      this.every.set('');
      this.day.set('');
      this.end.set('');
      this.sheet.set('');
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not add the plan.'));
    } finally {
      this.busy.set(false);
    }
  }

  protected async pause(planId: number, paused: boolean): Promise<void> {
    if (this.busy()) return;
    this.error.set('');
    this.errorPlan.set(planId);
    this.busy.set(true);
    try {
      await this.store.pause(planId, paused);
    } catch (err) {
      this.error.set(errorMessage(err, paused ? 'Could not pause the plan.' : 'Could not resume the plan.'));
    } finally {
      this.busy.set(false);
    }
  }
}
