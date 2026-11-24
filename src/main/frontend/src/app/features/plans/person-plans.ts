import { Component, computed, effect, inject, input, signal, untracked, WritableSignal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { PersonDto, SheetStore } from '../../core/sheet-store';

// A person's plans: each with how many claims it has made so far, and a form that adds one.
@Component({
  selector: 'app-person-plans',
  template: `
    <div role="group" [attr.aria-label]="'Plans of ' + person().name">
      @if (plans().length > 0) {
        <ul aria-label="Plans">
          @for (pl of plans(); track pl.id) {
            <li [attr.data-testid]="'plan-row-' + pl.id">
              Plan <span data-testid="plan-amount-shown">{{ pl.amount }}</span>
              from <span data-testid="plan-start">{{ pl.start }}</span>
              @if (pl.day !== null) {
                monthly on day <span data-testid="plan-day">{{ pl.day }}</span>
              } @else {
                every <span data-testid="plan-every">{{ pl.every }}</span> days
              }
              to <span data-testid="plan-end">{{ pl.end }}</span>
              @if (pl.sheet) {
                on sheet <span data-testid="plan-sheet">{{ pl.sheet }}</span>
              }
              — made <span data-testid="plan-generated">{{ pl.generated }}</span>
              — next <span data-testid="plan-next-dates">{{ pl.nextDates.join(', ') }}</span>
              — paused <span data-testid="plan-paused">{{ pl.paused ? 'yes' : 'no' }}</span>
              <button type="button" data-testid="plan-pause" (click)="setPaused(pl.id, true)">Pause plan</button>
              <button type="button" data-testid="plan-resume" (click)="setPaused(pl.id, false)">Resume plan</button>
              <label [for]="'plan-amount-' + pl.id">New amount</label>
              <input
                [id]="'plan-amount-' + pl.id"
                data-testid="plan-amount"
                inputmode="decimal"
                [value]="newAmounts()[pl.id] ?? ''"
                (input)="onNewAmount(pl.id, $event)"
              />
              <button type="button" data-testid="plan-amount-save" (click)="saveAmount(pl.id)">Save amount</button>
              <ul aria-label="Amount changes">
                @for (line of pl.changes; track $index) {
                  <li data-testid="plan-change-line">{{ line }}</li>
                }
              </ul>
              @if (error() && errorPlan() === pl.id) {
                <p role="alert" data-testid="plan-error">{{ error() }}</p>
              }
            </li>
          }
        </ul>
      }
      <form (submit)="add($event)" [attr.aria-label]="'Add a plan for ' + person().name">
        <label [for]="'plan-form-amount-' + person().id">Plan amount</label>
        <input
          [id]="'plan-form-amount-' + person().id"
          data-testid="plan-form-amount"
          inputmode="decimal"
          [value]="amount()"
          (input)="onField(amount, $event)"
        />
        <label [for]="'plan-form-start-' + person().id">Start</label>
        <input
          [id]="'plan-form-start-' + person().id"
          data-testid="plan-form-start"
          placeholder="yyyy-mm-dd"
          [value]="start()"
          (input)="onField(start, $event)"
        />
        <label [for]="'plan-form-every-' + person().id">Every (days)</label>
        <input
          [id]="'plan-form-every-' + person().id"
          data-testid="plan-form-every"
          inputmode="numeric"
          [value]="every()"
          (input)="onField(every, $event)"
        />
        <label [for]="'plan-form-day-' + person().id">Or monthly on day (1–31)</label>
        <input
          [id]="'plan-form-day-' + person().id"
          data-testid="plan-form-day"
          inputmode="numeric"
          [value]="day()"
          (input)="onField(day, $event)"
        />
        <label [for]="'plan-form-sheet-' + person().id">On sheet (a descendant; blank for this sheet)</label>
        <input
          [id]="'plan-form-sheet-' + person().id"
          data-testid="plan-form-sheet"
          [value]="sheet()"
          (input)="onField(sheet, $event)"
        />
        <label [for]="'plan-form-end-' + person().id">End</label>
        <input
          [id]="'plan-form-end-' + person().id"
          data-testid="plan-form-end"
          placeholder="yyyy-mm-dd"
          [value]="end()"
          (input)="onField(end, $event)"
        />
        <button type="submit" data-testid="plan-form-submit">Add plan</button>
      </form>
      @if (error() && errorPlan() === null) {
        <p role="alert" data-testid="plan-error">{{ error() }}</p>
      }
    </div>
  `,
})
export class PersonPlans {
  private readonly sheets = inject(SheetStore);
  readonly person = input.required<PersonDto>();
  protected readonly plans = computed(() =>
    (this.sheets.current()?.plans ?? []).filter((pl) => pl.personId === this.person().id),
  );
  protected readonly amount = signal('');
  protected readonly start = signal('');
  protected readonly every = signal('');
  protected readonly day = signal('');
  protected readonly end = signal('');
  protected readonly sheet = signal('');
  protected readonly error = signal('');
  /** The plan the shown error belongs to (a pause or resume); null for the add form's error. */
  protected readonly errorPlan = signal<number | null>(null);
  /** The new amounts typed on each plan, by plan id. */
  protected readonly newAmounts = signal<Record<number, string>>({});
  /** An add is waiting for its answer: another submit meanwhile is ignored. */
  private busy = false;
  private readonly sheetId = computed(() => this.sheets.current()?.id ?? '');

  constructor() {
    // A different sheet empties the form.
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.amount.set('');
        this.start.set('');
        this.every.set('');
        this.day.set('');
        this.end.set('');
        this.sheet.set('');
        this.newAmounts.set({});
        this.error.set('');
      });
    });
  }

  protected onField(field: WritableSignal<string>, e: Event): void {
    field.set((e.target as HTMLInputElement).value);
    this.error.set('');
    this.errorPlan.set(null);
  }

  protected onNewAmount(planId: number, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.newAmounts.update((m) => ({ ...m, [planId]: value }));
    if (this.errorPlan() === planId) {
      this.error.set('');
    }
  }

  protected async saveAmount(planId: number): Promise<void> {
    this.error.set('');
    this.errorPlan.set(planId);
    try {
      await this.sheets.setPlanAmount(planId, (this.newAmounts()[planId] ?? '').trim());
      this.newAmounts.update((m) => ({ ...m, [planId]: '' }));
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.error.set(reason || 'The amount could not be changed.');
    }
  }

  protected async setPaused(planId: number, paused: boolean): Promise<void> {
    this.error.set('');
    this.errorPlan.set(planId);
    try {
      await this.sheets.setPlanPaused(planId, paused);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.error.set(reason || (paused ? 'The plan could not be paused.' : 'The plan could not be resumed.'));
    }
  }

  protected async add(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy) return;
    this.busy = true;
    this.error.set('');
    this.errorPlan.set(null);
    try {
      await this.sheets.addPlan(this.person().id, {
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
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.error.set(reason || 'The plan could not be added.');
    } finally {
      this.busy = false;
    }
  }
}
