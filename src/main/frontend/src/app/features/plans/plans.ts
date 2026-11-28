import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject, input, output, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

/** A person's plan: a claim of the amount every N days from the start to the end. */
export interface Plan {
  id: number;
  personId: number;
  /** Two decimals. */
  amount: string;
  /** yyyy-mm-dd. */
  start: string;
  every: number;
  /** The day of the month (1 to 31) for a monthly plan; null when it runs every N days. */
  day: number | null;
  /** yyyy-mm-dd. */
  end: string;
  /** How many claims the plan has made so far. */
  generated: number;
  /** The first five plan dates after the sheet's today and on or before the end, comma and space separated. */
  nextDates: string;
  /** Whether the plan is paused (no next dates while paused). */
  paused: boolean;
  /** The plan's amount changes, oldest first, each as "<date> amount=<amount>". */
  changes: string[];
  /** The descendant sheet the plan generates its claims on; null for its own sheet. */
  sheet: string | null;
}

function errorText(err: unknown, fallback: string): string {
  return err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== '' ? err.error : fallback;
}

// A person's plans, and a form on the person's row to add one.
@Component({
  selector: 'app-person-plans',
  template: `
    <div role="group" [attr.aria-label]="'Plans of ' + personName()">
      <ul>
        @for (pl of plans(); track pl.id) {
          <li [attr.data-testid]="'plan-row-' + pl.id">
            Plan <span data-testid="plan-amount-shown">{{ pl.amount }}</span>
            from <span data-testid="plan-start">{{ pl.start }}</span>
            @if (pl.day === null) {
              every <span data-testid="plan-every">{{ pl.every }}</span> days
            } @else {
              monthly on day <span data-testid="plan-day">{{ pl.day }}</span>
            }
            to <span data-testid="plan-end">{{ pl.end }}</span>
            @if (pl.sheet) {
              on sheet <span data-testid="plan-sheet">{{ pl.sheet }}</span>
            }
            — made <span data-testid="plan-generated">{{ pl.generated }}</span>
            — next <span data-testid="plan-next-dates">{{ pl.nextDates }}</span>
            — paused <span data-testid="plan-paused">{{ pl.paused ? 'yes' : 'no' }}</span>
            <button type="button" data-testid="plan-pause" [disabled]="busy() === pl.id"
              (click)="setPaused(pl, true)">Pause plan</button>
            <button type="button" data-testid="plan-resume" [disabled]="busy() === pl.id"
              (click)="setPaused(pl, false)">Resume plan</button>
            <label [attr.for]="'plan-amount-' + pl.id">New amount</label>
            <input [id]="'plan-amount-' + pl.id" data-testid="plan-amount" inputmode="decimal"
              [value]="newAmounts()[pl.id] ?? ''" (input)="setNewAmount(pl.id, value($event))" />
            <button type="button" data-testid="plan-amount-save" [disabled]="busy() === pl.id"
              (click)="changeAmount(pl)">Save amount</button>
            @if (pl.changes.length > 0) {
              <ul [attr.aria-label]="'Amount changes of plan from ' + pl.start">
                @for (line of pl.changes; track $index) {
                  <li data-testid="plan-change-line">{{ line }}</li>
                }
              </ul>
            }
            @if (rowError()?.planId === pl.id) {
              <p role="alert" data-testid="plan-error">{{ rowError()?.message }}</p>
            }
          </li>
        }
      </ul>
      <form [attr.aria-label]="'Add plan for ' + personName()" (submit)="submit($event)">
        <label [attr.for]="'plan-form-amount-' + personId()">Plan amount</label>
        <input [id]="'plan-form-amount-' + personId()" data-testid="plan-form-amount" inputmode="decimal"
          [value]="amount()" (input)="amount.set(value($event)); error.set(null)" />
        <label [attr.for]="'plan-form-start-' + personId()">start</label>
        <input [id]="'plan-form-start-' + personId()" type="date" data-testid="plan-form-start"
          [value]="start()" (input)="start.set(value($event)); error.set(null)" />
        <label [attr.for]="'plan-form-every-' + personId()">every (days)</label>
        <input [id]="'plan-form-every-' + personId()" data-testid="plan-form-every" inputmode="numeric"
          [value]="every()" (input)="every.set(value($event)); error.set(null)" />
        <label [attr.for]="'plan-form-day-' + personId()">or monthly on day</label>
        <input [id]="'plan-form-day-' + personId()" data-testid="plan-form-day" inputmode="numeric"
          [value]="day()" (input)="day.set(value($event)); error.set(null)" />
        <label [attr.for]="'plan-form-end-' + personId()">end</label>
        <input [id]="'plan-form-end-' + personId()" type="date" data-testid="plan-form-end"
          [value]="end()" (input)="end.set(value($event)); error.set(null)" />
        <label [attr.for]="'plan-form-sheet-' + personId()">on descendant sheet (optional)</label>
        <input [id]="'plan-form-sheet-' + personId()" data-testid="plan-form-sheet"
          [value]="targetSheet()" (input)="targetSheet.set(value($event)); error.set(null)" />
        <button type="submit" data-testid="plan-form-submit" [disabled]="saving()">Add plan</button>
        @if (error(); as err) {
          <p role="alert" data-testid="plan-error">{{ err }}</p>
        }
      </form>
    </div>
  `,
})
export class PersonPlans {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  readonly personId = input.required<number>();
  readonly personName = input.required<string>();
  readonly plans = input.required<Plan[]>();
  /** The sheet's plans once one is added. */
  readonly added = output<Plan[]>();

  protected readonly amount = signal('');
  protected readonly start = signal('');
  protected readonly every = signal('');
  protected readonly day = signal('');
  protected readonly end = signal('');
  protected readonly targetSheet = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly saving = signal(false);
  /** The last refused pause or resume, on its plan's row. */
  protected readonly rowError = signal<{ planId: number; message: string } | null>(null);
  /** The plan whose pause or resume is running. */
  protected readonly busy = signal<number | null>(null);

  /** The new amount typed on each plan's row. */
  protected readonly newAmounts = signal<Record<number, string>>({});

  constructor() {
    effect(() => {
      this.session.sheet();
      this.session.loads();
      untracked(() => {
        this.error.set(null);
        this.rowError.set(null);
      });
    });
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected setNewAmount(planId: number, text: string): void {
    this.newAmounts.update((m) => ({ ...m, [planId]: text }));
    if (this.rowError()?.planId === planId) this.rowError.set(null);
  }

  /** Change the plan's amount for the claims generated from the sheet's today on. */
  protected async changeAmount(plan: Plan): Promise<void> {
    if (this.busy() !== null) return;
    this.rowError.set(null);
    this.error.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ planId: plan.id, message: 'Load a sheet first.' });
      return;
    }
    this.busy.set(plan.id);
    try {
      const plans = await firstValueFrom(
        this.http.post<Plan[]>(`/api/sheets/${encodeURIComponent(sheet)}/plans/${plan.id}/amount`, {
          by,
          amount: this.newAmounts()[plan.id] ?? '',
        }),
      );
      if (this.session.sheet() !== sheet) return;
      this.newAmounts.update((m) => ({ ...m, [plan.id]: '' }));
      this.added.emit(plans);
    } catch (err) {
      this.rowError.set({ planId: plan.id, message: errorText(err, 'The plan amount could not be changed.') });
    } finally {
      this.busy.set(null);
    }
  }

  /** Pause (true) or resume (false) a plan on the sheet's today. */
  protected async setPaused(plan: Plan, paused: boolean): Promise<void> {
    if (this.busy() !== null) return;
    this.rowError.set(null);
    this.error.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ planId: plan.id, message: 'Load a sheet first.' });
      return;
    }
    this.busy.set(plan.id);
    try {
      const plans = await firstValueFrom(
        this.http.post<Plan[]>(`/api/sheets/${encodeURIComponent(sheet)}/plans/${plan.id}/pause`, { by, paused }),
      );
      if (this.session.sheet() !== sheet) return;
      this.added.emit(plans);
    } catch (err) {
      this.rowError.set({
        planId: plan.id,
        message: errorText(err, paused ? 'The plan could not be paused.' : 'The plan could not be resumed.'),
      });
    } finally {
      this.busy.set(null);
    }
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.saving()) return;
    this.error.set(null);
    this.rowError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.error.set('Load a sheet first.');
      return;
    }
    this.saving.set(true);
    try {
      const plans = await firstValueFrom(
        this.http.post<Plan[]>(`/api/sheets/${encodeURIComponent(sheet)}/plans`, {
          by,
          personId: this.personId(),
          amount: this.amount(),
          start: this.start(),
          every: this.every(),
          day: this.day(),
          end: this.end(),
          sheet: this.targetSheet(),
        }),
      );
      if (this.session.sheet() !== sheet) return;
      this.amount.set('');
      this.start.set('');
      this.every.set('');
      this.day.set('');
      this.end.set('');
      this.targetSheet.set('');
      this.added.emit(plans);
    } catch (err) {
      this.error.set(errorText(err, 'The plan could not be added.'));
    } finally {
      this.saving.set(false);
    }
  }
}
