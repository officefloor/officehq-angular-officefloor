import { FigurePipe } from '../../shared/figure.pipe';
import { Component, computed, inject, input, signal } from '@angular/core';
import { Person, Session } from '../../core/session';

// A person's plans, in the order they were added, each with how many claims it has made, and the form that adds one.
@Component({
  selector: 'app-plans',
  imports: [FigurePipe],
  template: `
    <ul aria-label="Plans">
      @for (pl of plans(); track pl.id) {
        <li [attr.data-testid]="'plan-row-' + pl.id">
          <span data-testid="plan-amount-shown">{{ pl.amount | figure }}</span>
          @if (pl.day !== null) {
            monthly on day <span data-testid="plan-day">{{ pl.day }}</span>
          } @else {
            every <span data-testid="plan-every">{{ pl.every }}</span> days
          }
          from <span data-testid="plan-start">{{ pl.start }}</span>
          to <span data-testid="plan-end">{{ pl.end }}</span>;
          made <span data-testid="plan-generated">{{ pl.generated }}</span>;
          next <span data-testid="plan-next-dates">{{ pl.nextDates }}</span>;
          paused <span data-testid="plan-paused">{{ pl.paused ? 'yes' : 'no' }}</span>
          <button type="button" data-testid="plan-pause" (click)="pause(pl.id, true)">Pause plan</button>
          <button type="button" data-testid="plan-resume" (click)="pause(pl.id, false)">Resume plan</button>
          <label [for]="'plan-new-amount-' + pl.id">New amount</label>
          <input [id]="'plan-new-amount-' + pl.id" data-testid="plan-amount" inputmode="decimal"
            [value]="newAmounts()[pl.id] ?? ''" (input)="typeAmount(pl.id, $any($event.target).value)" />
          <button type="button" data-testid="plan-amount-save" (click)="changeAmount(pl.id)">Save amount</button>
          <ul [attr.aria-label]="'Amount changes'">
            @for (line of pl.changes ?? []; track $index) {
              <li data-testid="plan-change-line">{{ line }}</li>
            }
          </ul>
          @if (rowErrors()[pl.id]; as err) {
            <p role="alert" data-testid="plan-error">{{ err }}</p>
          }
        </li>
      }
    </ul>
    <form (submit)="save($event)" [attr.aria-label]="'Add plan for ' + person().name">
      <label [for]="'plan-amount-' + person().id">Plan amount</label>
      <input [id]="'plan-amount-' + person().id" data-testid="plan-form-amount" inputmode="decimal"
        [value]="amount()" (input)="amount.set($any($event.target).value); error.set(null)" />
      <label [for]="'plan-start-' + person().id">Start</label>
      <input [id]="'plan-start-' + person().id" type="date" data-testid="plan-form-start"
        [value]="start()" (input)="start.set($any($event.target).value); error.set(null)" />
      <label [for]="'plan-every-' + person().id">Every (days)</label>
      <input [id]="'plan-every-' + person().id" data-testid="plan-form-every" inputmode="numeric"
        [value]="every()" (input)="every.set($any($event.target).value); error.set(null)" />
      <label [for]="'plan-day-' + person().id">Or monthly on day</label>
      <input [id]="'plan-day-' + person().id" data-testid="plan-form-day" inputmode="numeric"
        [value]="day()" (input)="day.set($any($event.target).value); error.set(null)" />
      <label [for]="'plan-end-' + person().id">End</label>
      <input [id]="'plan-end-' + person().id" type="date" data-testid="plan-form-end"
        [value]="end()" (input)="end.set($any($event.target).value); error.set(null)" />
      <label [for]="'plan-sheet-' + person().id">On descendant sheet</label>
      <input [id]="'plan-sheet-' + person().id" data-testid="plan-form-sheet"
        [value]="sheet()" (input)="sheet.set($any($event.target).value); error.set(null)" />
      <button type="submit" data-testid="plan-form-submit">Add plan</button>
      @if (error(); as err) {
        <p role="alert" data-testid="plan-error">{{ err }}</p>
      }
    </form>
  `,
})
export class Plans {
  protected readonly session = inject(Session);
  readonly person = input.required<Person>();

  protected readonly plans = computed(() =>
    (this.session.sheet()?.plans ?? []).filter((p) => p.personId === this.person().id),
  );

  protected readonly amount = signal('');
  protected readonly start = signal('');
  protected readonly every = signal('');
  protected readonly day = signal('');
  protected readonly end = signal('');
  protected readonly sheet = signal('');
  protected readonly error = signal<string | null>(null);
  /** The error of the last refused pause or resume, by plan id. */
  protected readonly rowErrors = signal<Record<number, string>>({});
  /** The new amount typed for each plan, by plan id. */
  protected readonly newAmounts = signal<Record<number, string>>({});
  private busy = false;

  protected typeAmount(planId: number, value: string): void {
    this.newAmounts.update((a) => ({ ...a, [planId]: value }));
    this.rowErrors.update(({ [planId]: _, ...rest }) => rest);
  }

  protected async changeAmount(planId: number): Promise<void> {
    if (this.busy) return;
    this.busy = true;
    this.rowErrors.update(({ [planId]: _, ...rest }) => rest);
    try {
      await this.session.changePlanAmount(planId, this.newAmounts()[planId] ?? '');
      this.newAmounts.update(({ [planId]: _, ...rest }) => rest);
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [planId]: message }));
    } finally {
      this.busy = false;
    }
  }

  protected async pause(planId: number, on: boolean): Promise<void> {
    if (this.busy) return;
    this.busy = true;
    this.rowErrors.update(({ [planId]: _, ...rest }) => rest);
    try {
      await this.session.pausePlan(planId, on);
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [planId]: message }));
    } finally {
      this.busy = false;
    }
  }

  protected async save(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.busy = true;
    this.error.set(null);
    try {
      await this.session.addPlan(this.person().id, {
        amount: this.amount(), start: this.start(), every: this.every(), day: this.day(), end: this.end(), sheet: this.sheet(),
      });
      this.amount.set('');
      this.start.set('');
      this.every.set('');
      this.day.set('');
      this.end.set('');
      this.sheet.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.busy = false;
    }
  }
}

// The button that generates every plan's due claims, and how many the last press made.
@Component({
  selector: 'app-plan-generate',
  template: `
    <div>
      <button type="button" data-testid="plan-generate" (click)="generate()">Generate plan claims</button>
      <span role="status">
        @if (made() !== null) {
          Made <span data-testid="plan-generated-count">{{ made() }}</span>
        }
      </span>
      @if (error(); as err) {
        <p role="alert" data-testid="plan-generate-error">{{ err }}</p>
      }
    </div>
  `,
})
export class PlanGenerate {
  private readonly session = inject(Session);
  /** How many claims the last generate made; null while one runs or before any. */
  protected readonly made = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);
  private busy = false;

  protected async generate(): Promise<void> {
    if (this.busy) return;
    this.busy = true;
    this.error.set(null);
    this.made.set(null);
    try {
      this.made.set(await this.session.generatePlans());
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.busy = false;
    }
  }
}
