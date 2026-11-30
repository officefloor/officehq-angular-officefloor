import { Component, computed, inject, input, signal } from '@angular/core';
import { PlansStore } from './plans-store';
import { FigurePipe } from '../../core/figure';
import { Session } from '../../core/session';

// One person's plans: a form that adds a plan (every N days, or monthly on a day of the month) and the person's plans in the order they were added,
// each with how many claims it has made so far and its next five dates after the sheet's today.
@Component({
  selector: 'app-person-plans',
  imports: [FigurePipe],
  template: `
    <form (submit)="submit($event)" class="inline" [attr.aria-label]="'Add plan for ' + personName()">
      <label [for]="ids.amount">Plan amount</label>
      <input [id]="ids.amount" data-testid="plan-form-amount" inputmode="decimal" size="8"
        [value]="amount()" (input)="amount.set($any($event.target).value); error.set(null)" />
      <label [for]="ids.start">Start</label>
      <input [id]="ids.start" data-testid="plan-form-start" size="10" placeholder="yyyy-mm-dd"
        [value]="start()" (input)="start.set($any($event.target).value); error.set(null)" />
      <label [for]="ids.every">Every (days)</label>
      <input [id]="ids.every" data-testid="plan-form-every" inputmode="numeric" size="4"
        [value]="every()" (input)="every.set($any($event.target).value); error.set(null)" />
      <label [for]="ids.day">or monthly on day</label>
      <input [id]="ids.day" data-testid="plan-form-day" inputmode="numeric" size="3"
        [value]="day()" (input)="day.set($any($event.target).value); error.set(null)" />
      <label [for]="ids.end">End</label>
      <input [id]="ids.end" data-testid="plan-form-end" size="10" placeholder="yyyy-mm-dd"
        [value]="end()" (input)="end.set($any($event.target).value); error.set(null)" />
      <label [for]="ids.sheet">On sheet</label>
      <input [id]="ids.sheet" data-testid="plan-form-sheet" size="12" placeholder="this sheet"
        [value]="sheet()" (input)="sheet.set($any($event.target).value); error.set(null)" />
      <button type="submit" data-testid="plan-form-submit" [disabled]="busy()">Add plan</button>
    </form>
    @if (error(); as err) {
      <p role="alert" class="error" data-testid="plan-error">{{ err }}</p>
    }
    @if (plans().length) {
      <ul class="plans" [attr.aria-label]="'Plans of ' + personName()">
        @for (p of plans(); track p.id) {
          <li [attr.data-testid]="'plan-row-' + p.id">
            <span data-testid="plan-value">{{ (p.amount) | figure: figLocale() }}</span> from
            <span data-testid="plan-start">{{ p.start }}</span>
            @if (p.day !== null) {
              monthly on day <span data-testid="plan-day">{{ p.day }}</span> to
            } @else {
              every <span data-testid="plan-every">{{ p.every }}</span> days to
            }
            <span data-testid="plan-end">{{ p.end }}</span>@if (p.sheet) {
              on sheet <span data-testid="plan-sheet">{{ p.sheet }}</span>}; made
            <span data-testid="plan-generated">{{ p.generated }}</span>; next
            <span data-testid="plan-next-dates">{{ p.next.join(', ') }}</span>; paused
            <span data-testid="plan-paused">{{ p.paused ? 'yes' : 'no' }}</span>
            <button type="button" data-testid="plan-pause" [disabled]="busy()" (click)="pause(p.id, true)"
              [attr.aria-label]="'Pause plan from ' + p.start">Pause</button>
            <button type="button" data-testid="plan-resume" [disabled]="busy()" (click)="pause(p.id, false)"
              [attr.aria-label]="'Resume plan from ' + p.start">Resume</button>
            <label [for]="ids.change + '-' + p.id">New amount</label>
            <input [id]="ids.change + '-' + p.id" data-testid="plan-amount" inputmode="decimal" size="8"
              [value]="newAmount()[p.id] ?? ''" (input)="setNewAmount(p.id, $any($event.target).value)" />
            <button type="button" data-testid="plan-amount-save" [disabled]="busy()" (click)="changeAmount(p.id)"
              [attr.aria-label]="'Save amount of plan from ' + p.start">Save amount</button>
            @if (p.changes.length) {
              <ul class="changes" [attr.aria-label]="'Amount changes of plan from ' + p.start">
                @for (c of p.changes; track $index) {
                  <li data-testid="plan-change-line">{{ c }}</li>
                }
              </ul>
            }
            @if (rowError()?.id === p.id) {
              <p role="alert" class="error" data-testid="plan-error">{{ rowError()?.message }}</p>
            }
          </li>
        }
      </ul>
    }
  `,
  styles: `
    .inline { display: flex; gap: 0.25rem; align-items: center; flex-wrap: wrap; }
    .error { color: #b00020; margin: 0; }
    .changes { margin: 0; padding-left: 1rem; }
    .plans { margin: 0.25rem 0 0; padding-left: 1rem; }
  `,
})
export class PersonPlans {
  /** The signed-in user\'s locale: how figures are shown. */
  protected readonly figLocale = inject(Session).locale;
  private readonly store = inject(PlansStore);
  readonly personId = input.required<number>();
  readonly personName = input.required<string>();

  protected readonly plans = computed(() => this.store.byPerson().get(this.personId()) ?? []);
  protected readonly amount = signal('');
  protected readonly start = signal('');
  protected readonly every = signal('');
  protected readonly day = signal('');
  protected readonly end = signal('');
  protected readonly sheet = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  /** A refused pause or resume, shown on its plan's row. */
  protected readonly rowError = signal<{ id: number; message: string } | null>(null);
  /** The new amount typed on each plan's row, by the plan's id. */
  protected readonly newAmount = signal<Record<number, string>>({});

  private static next = 0;
  protected readonly ids = (() => {
    const n = PersonPlans.next++;
    return { amount: `plan-amount-${n}`, start: `plan-start-${n}`, every: `plan-every-${n}`, day: `plan-day-${n}`, end: `plan-end-${n}`, sheet: `plan-sheet-${n}`, change: `plan-change-${n}` };
  })();

  protected async pause(planId: number, paused: boolean): Promise<void> {
    if (this.busy()) return;
    this.error.set(null);
    this.rowError.set(null);
    this.busy.set(true);
    try {
      await this.store.pause(planId, paused);
    } catch (e) {
      this.rowError.set({ id: planId, message: e instanceof Error ? e.message : 'The plan could not be changed.' });
    } finally {
      this.busy.set(false);
    }
  }

  protected setNewAmount(planId: number, value: string): void {
    this.newAmount.update((m) => ({ ...m, [planId]: value }));
    if (this.rowError()?.id === planId) this.rowError.set(null);
  }

  protected async changeAmount(planId: number): Promise<void> {
    if (this.busy()) return;
    this.error.set(null);
    this.rowError.set(null);
    this.busy.set(true);
    try {
      await this.store.changeAmount(planId, this.newAmount()[planId] ?? '');
      this.newAmount.update((m) => ({ ...m, [planId]: '' }));
    } catch (e) {
      this.rowError.set({ id: planId, message: e instanceof Error ? e.message : 'The plan could not be changed.' });
    } finally {
      this.busy.set(false);
    }
  }

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    this.rowError.set(null);
    this.busy.set(true);
    try {
      await this.store.add(this.personId(), { amount: this.amount(), start: this.start(), every: this.every(), day: this.day(), end: this.end(), sheet: this.sheet() });
      this.amount.set('');
      this.start.set('');
      this.every.set('');
      this.day.set('');
      this.end.set('');
      this.sheet.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : 'The plan could not be added.');
    } finally {
      this.busy.set(false);
    }
  }
}
