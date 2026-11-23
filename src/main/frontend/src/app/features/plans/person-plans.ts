import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, input, output, signal } from '@angular/core';
import { Session } from '../../core/session';
import { SheetService } from '../../core/sheet.service';
import { Person } from '../../core/people.service';
import { PlansService } from '../../core/plans.service';

function messageOf(e: unknown): string | null {
  return e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
}

// A person's plans, each with how many claims it has made, and a form to add one.
@Component({
  selector: 'app-person-plans',
  template: `
    @let p = person();
    @if (plans().length > 0) {
      <ul [attr.aria-label]="'Plans of ' + p.name">
        @for (pl of plans(); track pl.id) {
          <li [attr.data-testid]="'plan-row-' + pl.id">
            <span data-testid="plan-amount-shown">{{ pl.amount }}</span>
            from <span data-testid="plan-start">{{ pl.start }}</span>
            @if (pl.day) {
              monthly on day <span data-testid="plan-day">{{ pl.day }}</span>
            } @else {
              every <span data-testid="plan-every">{{ pl.every }}</span> days
            }
            to <span data-testid="plan-end">{{ pl.end }}</span>
            @if (pl.sheet) {
              on sheet <span data-testid="plan-sheet">{{ pl.sheet }}</span>
            }
            · Made: <span data-testid="plan-generated">{{ pl.generated }}</span>
            · Next: <span data-testid="plan-next-dates">{{ pl.nextDates }}</span>
            · Paused: <span data-testid="plan-paused">{{ pl.paused }}</span>
            <button type="button" data-testid="plan-pause" [disabled]="rowBusy() === pl.id" (click)="pause(pl.id, true)">
              Pause
            </button>
            <button type="button" data-testid="plan-resume" [disabled]="rowBusy() === pl.id" (click)="pause(pl.id, false)">
              Resume
            </button>
            <label [for]="'plan-amount-' + pl.id">New amount</label>
            <input [id]="'plan-amount-' + pl.id" data-testid="plan-amount" inputmode="decimal"
              [value]="newAmounts()[pl.id] ?? ''" (input)="setNewAmount(pl.id, value($event))" />
            <button type="button" data-testid="plan-amount-save" [disabled]="rowBusy() === pl.id" (click)="changeAmount(pl.id)">
              Save amount
            </button>
            @if (pl.changes.length > 0) {
              <ul [attr.aria-label]="'Amount changes of the plan from ' + pl.start">
                @for (line of pl.changes; track $index) {
                  <li data-testid="plan-change-line">{{ line }}</li>
                }
              </ul>
            }
            @if (rowErrors()[pl.id]; as err) {
              <span role="alert" data-testid="plan-error">{{ err }}</span>
            }
          </li>
        }
      </ul>
    }
    <form (submit)="add($event)" [attr.aria-label]="'Add a plan for ' + p.name">
      <label [for]="id('amount')">Plan amount</label>
      <input [id]="id('amount')" data-testid="plan-form-amount" inputmode="decimal" [value]="amount()"
        (input)="amount.set(value($event)); error.set(null)" />
      <label [for]="id('start')">Start</label>
      <input [id]="id('start')" type="date" data-testid="plan-form-start" [value]="start()"
        (input)="start.set(value($event)); error.set(null)" />
      <label [for]="id('every')">Every (days)</label>
      <input [id]="id('every')" data-testid="plan-form-every" inputmode="numeric" [value]="every()"
        (input)="every.set(value($event)); error.set(null)" />
      <label [for]="id('day')">Or monthly on day (1–31)</label>
      <input [id]="id('day')" data-testid="plan-form-day" inputmode="numeric" [value]="day()"
        (input)="day.set(value($event)); error.set(null)" />
      <label [for]="id('sheet')">On descendant sheet (optional)</label>
      <input [id]="id('sheet')" data-testid="plan-form-sheet" [value]="sheet()"
        (input)="sheet.set(value($event)); error.set(null)" />
      <label [for]="id('end')">End</label>
      <input [id]="id('end')" type="date" data-testid="plan-form-end" [value]="end()"
        (input)="end.set(value($event)); error.set(null)" />
      <button type="submit" data-testid="plan-form-submit" [disabled]="busy()">Add plan</button>
      @if (error(); as err) {
        <span role="alert" data-testid="plan-error">{{ err }}</span>
      }
    </form>
  `,
})
export class PersonPlans {
  private readonly session = inject(Session);
  private readonly sheets = inject(SheetService);
  private readonly service = inject(PlansService);

  readonly person = input.required<Person>();
  /** A plan's amount changed: its claims still DRAFT were edited to it. */
  readonly amountChanged = output<void>();

  protected readonly plans = computed(() => this.service.plans().filter((pl) => pl.personId === this.person().id));
  protected readonly amount = signal('');
  protected readonly start = signal('');
  protected readonly every = signal('');
  protected readonly day = signal('');
  protected readonly end = signal('');
  protected readonly sheet = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  /** Each plan row's error from its last pause or resume, by plan id. */
  protected readonly rowErrors = signal<Record<string, string>>({});
  protected readonly rowBusy = signal<string | null>(null);
  /** Each plan row's new amount as typed, by plan id. */
  protected readonly newAmounts = signal<Record<string, string>>({});

  protected id(field: string): string {
    return `plan-form-${field}-${this.person().id}`;
  }

  protected value(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  /** Pause (true) or resume (false) the plan. */
  protected async pause(planId: string, on: boolean): Promise<void> {
    if (this.rowBusy() !== null) return;
    this.setRowError(planId, null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.setRowError(planId, 'Load a sheet first.');
      return;
    }
    this.rowBusy.set(planId);
    try {
      await this.service.pause(sheet.id, planId, user, on);
    } catch (e) {
      this.setRowError(planId, messageOf(e) ?? (on ? 'The plan could not be paused.' : 'The plan could not be resumed.'));
    } finally {
      this.rowBusy.set(null);
    }
  }

  protected setNewAmount(planId: string, amount: string): void {
    this.newAmounts.update((all) => ({ ...all, [planId]: amount }));
    this.setRowError(planId, null);
  }

  /** Change the plan's amount to the one typed. */
  protected async changeAmount(planId: string): Promise<void> {
    if (this.rowBusy() !== null) return;
    this.setRowError(planId, null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.setRowError(planId, 'Load a sheet first.');
      return;
    }
    this.rowBusy.set(planId);
    try {
      await this.service.changeAmount(sheet.id, planId, user, this.newAmounts()[planId] ?? '');
      this.newAmounts.update((all) => ({ ...all, [planId]: '' }));
      this.amountChanged.emit();
    } catch (e) {
      this.setRowError(planId, messageOf(e) ?? 'The amount could not be changed.');
    } finally {
      this.rowBusy.set(null);
    }
  }

  private setRowError(planId: string, error: string | null): void {
    this.rowErrors.update((all) => {
      const next = { ...all };
      if (error === null) delete next[planId];
      else next[planId] = error;
      return next;
    });
  }

  protected async add(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.error.set('Load a sheet first.');
      return;
    }
    this.busy.set(true);
    try {
      await this.service.add(sheet.id, this.person().id, user, {
        amount: this.amount(),
        start: this.start(),
        every: this.every(),
        day: this.day(),
        end: this.end(),
        sheet: this.sheet(),
      });
      this.amount.set('');
      this.start.set('');
      this.every.set('');
      this.day.set('');
      this.end.set('');
      this.sheet.set('');
    } catch (e) {
      this.error.set(messageOf(e) ?? 'The plan could not be added.');
    } finally {
      this.busy.set(false);
    }
  }
}
