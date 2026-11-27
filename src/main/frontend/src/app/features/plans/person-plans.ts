import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { FigurePipe } from '../../core/figure.pipe';
import { Person, Session } from '../../core/session';

// A person's plans, each with how many claims it has made, and the form that adds one.
@Component({
  imports: [FigurePipe],
  selector: 'app-person-plans',
  template: `
    @if (plans().length > 0) {
      <ul [attr.aria-label]="'Plans of ' + person().name">
        @for (pl of plans(); track pl.id) {
          <li [attr.data-testid]="'plan-row-' + pl.id">
            <span data-testid="plan-amount-shown">{{ pl.amount | figure }}</span>
            from <span data-testid="plan-start">{{ pl.start | figure }}</span>
            @if (pl.day) {
              monthly on day <span data-testid="plan-day">{{ pl.day | figure }}</span>
            } @else {
              every <span data-testid="plan-every">{{ pl.every | figure }}</span> days
            }
            to <span data-testid="plan-end">{{ pl.end | figure }}</span>
            @if (pl.sheet) {
              on sheet <span data-testid="plan-sheet">{{ pl.sheet | figure }}</span>
            }
            — made <span data-testid="plan-generated">{{ pl.generated | figure }}</span>
            — next <span data-testid="plan-next-dates">{{ ((pl.nextDates ?? []).join(', ')) | figure }}</span>
            — paused <span data-testid="plan-paused">{{ pl.paused ? 'yes' : 'no' }}</span>
            <button type="button" data-testid="plan-pause" [disabled]="busy() === pl.id"
              (click)="pause(pl.id, true)">Pause</button>
            <button type="button" data-testid="plan-resume" [disabled]="busy() === pl.id"
              (click)="pause(pl.id, false)">Resume</button>
            <label [for]="'plan-amount-' + pl.id">New amount</label>
            <input [id]="'plan-amount-' + pl.id" data-testid="plan-amount" [value]="newAmounts()[pl.id] ?? ''"
              (input)="setNewAmount(pl.id, value($event))" />
            <button type="button" data-testid="plan-amount-save" [disabled]="busy() === pl.id"
              (click)="changeAmount(pl.id)">Save amount</button>
            @if ((pl.changes ?? []).length > 0) {
              <ul [attr.aria-label]="'Amount changes of plan ' + pl.id">
                @for (c of pl.changes ?? []; track $index) {
                  <li data-testid="plan-change-line">{{ c | figure }}</li>
                }
              </ul>
            }
            @if (rowErrors()[pl.id]; as err) {
              <p role="alert" data-testid="plan-error">{{ err | figure }}</p>
            }
          </li>
        }
      </ul>
    }
    <form [attr.aria-label]="'Add plan for ' + person().name" (submit)="submit($event)">
      <label [for]="fieldId('amount')">Plan amount</label>
      <input [id]="fieldId('amount')" data-testid="plan-form-amount" [value]="amount()"
        (input)="amount.set(value($event)); error.set(null)" />
      <label [for]="fieldId('start')">Start (yyyy-mm-dd)</label>
      <input [id]="fieldId('start')" data-testid="plan-form-start" placeholder="yyyy-mm-dd" [value]="start()"
        (input)="start.set(value($event)); error.set(null)" />
      <label [for]="fieldId('every')">Every (days)</label>
      <input [id]="fieldId('every')" data-testid="plan-form-every" inputmode="numeric" [value]="every()"
        (input)="every.set(value($event)); error.set(null)" />
      <label [for]="fieldId('day')">Or day of month (1-31)</label>
      <input [id]="fieldId('day')" data-testid="plan-form-day" inputmode="numeric" [value]="day()"
        (input)="day.set(value($event)); error.set(null)" />
      <label [for]="fieldId('end')">End (yyyy-mm-dd)</label>
      <input [id]="fieldId('end')" data-testid="plan-form-end" placeholder="yyyy-mm-dd" [value]="end()"
        (input)="end.set(value($event)); error.set(null)" />
      <label [for]="fieldId('sheet')">For descendant sheet (optional)</label>
      <input [id]="fieldId('sheet')" data-testid="plan-form-sheet" [value]="sheet()"
        (input)="sheet.set(value($event)); error.set(null)" />
      <button type="submit" data-testid="plan-form-submit" [disabled]="saving()">Add plan</button>
      @if (error(); as err) {
        <p role="alert" data-testid="plan-error">{{ err | figure }}</p>
      }
    </form>
  `,
})
export class PersonPlans {
  private readonly session = inject(Session);

  readonly person = input.required<Person>();

  protected readonly plans = computed(() =>
    (this.session.sheet()?.plans ?? []).filter((pl) => pl.personId === this.person().id),
  );

  protected readonly amount = signal('');
  protected readonly start = signal('');
  protected readonly every = signal('');
  protected readonly day = signal('');
  protected readonly end = signal('');
  protected readonly sheet = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly saving = signal(false);
  protected readonly rowErrors = signal<Record<number, string>>({});
  protected readonly busy = signal<number | null>(null);
  protected readonly newAmounts = signal<Record<number, string>>({});

  constructor() {
    // a different sheet clears the form
    effect(() => {
      this.session.sheet()?.id;
      untracked(() => {
        this.amount.set('');
        this.start.set('');
        this.every.set('');
        this.day.set('');
        this.end.set('');
        this.sheet.set('');
        this.error.set(null);
        this.rowErrors.set({});
        this.newAmounts.set({});
      });
    });
  }

  protected fieldId(name: string): string {
    return `plan-form-${name}-${this.person().id}`;
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async pause(planId: number, on: boolean): Promise<void> {
    if (this.busy() !== null) return;
    this.setRowError(planId, null);
    this.busy.set(planId);
    try {
      const err = await this.session.pausePlan(planId, on);
      this.setRowError(planId, err);
    } finally {
      this.busy.set(null);
    }
  }

  protected setNewAmount(planId: number, amount: string): void {
    this.newAmounts.update((m) => ({ ...m, [planId]: amount }));
    this.setRowError(planId, null);
  }

  protected async changeAmount(planId: number): Promise<void> {
    if (this.busy() !== null) return;
    this.setRowError(planId, null);
    this.busy.set(planId);
    try {
      const err = await this.session.changePlanAmount(planId, this.newAmounts()[planId] ?? '');
      this.setRowError(planId, err);
      if (!err) this.setNewAmount(planId, '');
    } finally {
      this.busy.set(null);
    }
  }

  private setRowError(planId: number, err: string | null): void {
    this.rowErrors.update((m) => {
      const next = { ...m };
      if (err) next[planId] = err;
      else delete next[planId];
      return next;
    });
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.saving()) return;
    this.error.set(null);
    this.saving.set(true);
    try {
      const err = await this.session.addPlan(this.person().id, {
        amount: this.amount(),
        start: this.start(),
        every: this.every(),
        day: this.day(),
        end: this.end(),
        sheet: this.sheet(),
      });
      if (err) {
        this.error.set(err);
      } else {
        this.amount.set('');
        this.start.set('');
        this.every.set('');
        this.day.set('');
        this.end.set('');
        this.sheet.set('');
      }
    } finally {
      this.saving.set(false);
    }
  }
}
