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
          made <span data-testid="plan-generated">{{ p.generated }}</span>;
          next <span data-testid="plan-next-dates">{{ p.nextDates }}</span>
        </li>
      }
    </ul>
    <form (submit)="submit($event)" [attr.aria-label]="'Add a plan for ' + personName()">
      <label>Amount <input data-testid="plan-form-amount" inputmode="decimal" [value]="amount()" (input)="amount.set(v($event)); error.set('')" /></label>
      <label>Start <input data-testid="plan-form-start" type="date" [value]="start()" (input)="start.set(v($event)); error.set('')" /></label>
      <label>Every (days) <input data-testid="plan-form-every" inputmode="numeric" [value]="every()" (input)="every.set(v($event)); error.set('')" /></label>
      <label>Or day of month <input data-testid="plan-form-day" inputmode="numeric" [value]="day()" (input)="day.set(v($event)); error.set('')" /></label>
      <label>End <input data-testid="plan-form-end" type="date" [value]="end()" (input)="end.set(v($event)); error.set('')" /></label>
      <button type="submit" data-testid="plan-form-submit" [disabled]="busy()">Add plan</button>
      @if (error()) {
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
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  protected v(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    this.busy.set(true);
    try {
      await this.store.add(this.personId(), {
        amount: this.amount().trim(),
        start: this.start().trim(),
        every: this.every().trim(),
        day: this.day().trim(),
        end: this.end().trim(),
      });
      this.amount.set('');
      this.start.set('');
      this.every.set('');
      this.day.set('');
      this.end.set('');
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not add the plan.'));
    } finally {
      this.busy.set(false);
    }
  }
}
