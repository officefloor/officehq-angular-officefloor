import { Component, computed, inject, input, output, signal } from '@angular/core';
import { Session, errorText } from '../../core/session';
import { Claim } from '../claims/claims-api';
import { PlansApi, PlansStore } from './plans-api';

/** A person's plans and the form to add one, on the person's row. */
@Component({
  selector: 'app-person-plans',
  template: `
    @if (plans().length > 0) {
      <ul [attr.aria-label]="'Plans of ' + personName()">
        @for (pl of plans(); track pl.id) {
          <li [attr.data-testid]="'plan-row-' + pl.id">
            {{ pl.amount }} @if (pl.day !== null) { monthly on day {{ pl.day }}, } @else { every {{ pl.every }} days, } {{ pl.start }} to {{ pl.end }};
            @if (pl.sheet !== null) { on sheet <span data-testid="plan-sheet">{{ pl.sheet }}</span>; }
            made: <span data-testid="plan-generated">{{ pl.generated }}</span>;
            next: <span data-testid="plan-next-dates">{{ pl.nextDates.join(', ') }}</span>;
            paused: <span data-testid="plan-paused">{{ pl.paused ? 'yes' : 'no' }}</span>
            <button type="button" data-testid="plan-pause" (click)="setPaused(pl.id, true)">Pause<span class="visually-hidden"> plan from {{ pl.start }}</span></button>
            <button type="button" data-testid="plan-resume" (click)="setPaused(pl.id, false)">Resume<span class="visually-hidden"> plan from {{ pl.start }}</span></button>
            <label [for]="'plan-new-amount-' + pl.id">New amount<span class="visually-hidden"> of plan from {{ pl.start }}</span></label>
            <input [id]="'plan-new-amount-' + pl.id" data-testid="plan-amount" inputmode="decimal"
              [value]="newAmounts()[pl.id] ?? ''" (input)="setNewAmount(pl.id, asValue($event))" />
            <button type="button" data-testid="plan-amount-save" (click)="saveAmount(pl.id)">Save amount<span class="visually-hidden"> of plan from {{ pl.start }}</span></button>
            @if (pl.changes.length > 0) {
              <ol [attr.aria-label]="'Amount changes of plan from ' + pl.start">
                @for (c of pl.changes; track $index) {
                  <li data-testid="plan-change-line">{{ c }}</li>
                }
              </ol>
            }
            @if (rowErrors()[pl.id]; as err) {
              <p role="alert" data-testid="plan-error">{{ err }}</p>
            }
          </li>
        }
      </ul>
    }
    <form [attr.aria-label]="'Add a plan for ' + personName()" (submit)="submit($event)">
      <label [for]="'plan-amount-' + personId()">Plan amount</label>
      <input [id]="'plan-amount-' + personId()" data-testid="plan-form-amount" inputmode="decimal"
        [value]="amount()" (input)="amount.set(asValue($event)); error.set(null)" />
      <label [for]="'plan-start-' + personId()">Start (yyyy-mm-dd; blank: today)</label>
      <input [id]="'plan-start-' + personId()" data-testid="plan-form-start" inputmode="numeric" placeholder="yyyy-mm-dd"
        [value]="start()" (input)="start.set(asValue($event)); error.set(null)" />
      <label [for]="'plan-every-' + personId()">Every (days)</label>
      <input [id]="'plan-every-' + personId()" data-testid="plan-form-every" inputmode="numeric"
        [value]="every()" (input)="every.set(asValue($event)); error.set(null)" />
      <label [for]="'plan-day-' + personId()">Or monthly on day (1 to 31)</label>
      <input [id]="'plan-day-' + personId()" data-testid="plan-form-day" inputmode="numeric"
        [value]="day()" (input)="day.set(asValue($event)); error.set(null)" />
      <label [for]="'plan-end-' + personId()">End (yyyy-mm-dd)</label>
      <input [id]="'plan-end-' + personId()" data-testid="plan-form-end" inputmode="numeric" placeholder="yyyy-mm-dd"
        [value]="end()" (input)="end.set(asValue($event)); error.set(null)" />
      <label [for]="'plan-sheet-' + personId()">On descendant sheet (blank: this sheet)</label>
      <input [id]="'plan-sheet-' + personId()" data-testid="plan-form-sheet"
        [value]="sheetTarget()" (input)="sheetTarget.set(asValue($event)); error.set(null)" />
      <button type="submit" data-testid="plan-form-submit">Add plan<span class="visually-hidden"> for {{ personName() }}</span></button>
      @if (error(); as err) {
        <p role="alert" data-testid="plan-error">{{ err }}</p>
      }
    </form>
  `,
})
export class PersonPlans {
  private readonly session = inject(Session);
  private readonly api = inject(PlansApi);
  private readonly store = inject(PlansStore);

  readonly personId = input.required<number>();
  readonly personName = input.required<string>();
  /** Each DRAFT claim a plan amount change edited to the new amount. */
  readonly editedClaim = output<Claim>();

  protected readonly plans = computed(() => this.store.plans().filter((p) => p.personId === this.personId()));
  protected readonly amount = signal('');
  protected readonly start = signal('');
  protected readonly every = signal('');
  protected readonly day = signal('');
  protected readonly end = signal('');
  protected readonly sheetTarget = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly newAmounts = signal<Readonly<Record<number, string>>>({});
  protected readonly rowErrors = signal<Readonly<Record<number, string>>>({});
  private busy = false;
  private readonly rowBusy = new Set<number>();

  protected setPaused(planId: number, paused: boolean): void {
    if (this.rowBusy.has(planId)) return;
    this.setRowError(planId, null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.setRowError(planId, 'Load a sheet first.');
      return;
    }
    this.rowBusy.add(planId);
    this.api.setPaused(sheet, planId, paused).subscribe({
      next: (plan) => {
        this.rowBusy.delete(planId);
        if (this.session.sheetId() !== sheet) return;
        this.store.changed(plan);
      },
      error: (e: unknown) => {
        this.rowBusy.delete(planId);
        if (this.session.sheetId() !== sheet) return;
        this.setRowError(planId, errorText(e));
      },
    });
  }

  protected setNewAmount(planId: number, value: string): void {
    this.newAmounts.update((m) => ({ ...m, [planId]: value }));
    this.setRowError(planId, null);
  }

  protected saveAmount(planId: number): void {
    if (this.rowBusy.has(planId)) return;
    this.setRowError(planId, null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.setRowError(planId, 'Load a sheet first.');
      return;
    }
    this.rowBusy.add(planId);
    this.api.changeAmount(sheet, planId, (this.newAmounts()[planId] ?? '').trim()).subscribe({
      next: (r) => {
        this.rowBusy.delete(planId);
        if (this.session.sheetId() !== sheet) return;
        this.store.changed(r.plan);
        for (const c of r.claims) this.editedClaim.emit(c);
        this.newAmounts.update((m) => ({ ...m, [planId]: '' }));
      },
      error: (e: unknown) => {
        this.rowBusy.delete(planId);
        if (this.session.sheetId() !== sheet) return;
        this.setRowError(planId, errorText(e));
      },
    });
  }

  private setRowError(planId: number, err: string | null): void {
    this.rowErrors.update((m) => {
      const next = { ...m };
      if (err === null) delete next[planId];
      else next[planId] = err;
      return next;
    });
  }

  protected asValue(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected submit(event: Event): void {
    event.preventDefault();
    if (this.busy) return;
    this.error.set(null);
    this.rowErrors.set({});
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.error.set('Load a sheet first.');
      return;
    }
    this.busy = true;
    const body = { amount: this.amount().trim(), start: this.start().trim(), every: this.every().trim(), day: this.day().trim(), end: this.end().trim(), sheet: this.sheetTarget().trim() };
    this.api.add(sheet, this.personId(), body).subscribe({
      next: (plan) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        this.store.added(plan);
        this.amount.set('');
        this.start.set('');
        this.every.set('');
        this.day.set('');
        this.end.set('');
        this.sheetTarget.set('');
      },
      error: (e: unknown) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        this.error.set(errorText(e));
      },
    });
  }
}

/** The button that makes every plan's due DRAFT claims, and how many the last press made. */
@Component({
  selector: 'app-plan-generate',
  template: `
    <section aria-labelledby="plan-generate-heading">
      <h2 id="plan-generate-heading">Plans</h2>
      <button type="button" data-testid="plan-generate" (click)="generate()">Generate plan claims</button>
      @if (made() !== null) {
        <span role="status">Made: <strong data-testid="plan-generated-count">{{ made() }}</strong></span>
      }
      @if (error(); as err) {
        <p role="alert" data-testid="plan-generate-error">{{ err }}</p>
      }
    </section>
  `,
})
export class PlanGenerate {
  private readonly session = inject(Session);
  private readonly api = inject(PlansApi);
  private readonly store = inject(PlansStore);

  /** Each claim made, in the order made. */
  readonly madeClaim = output<Claim>();

  protected readonly made = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);
  private busy = false;

  protected generate(): void {
    if (this.busy) return;
    this.made.set(null);
    this.error.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.error.set('Load a sheet first.');
      return;
    }
    this.busy = true;
    this.api.generate(sheet).subscribe({
      next: (r) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        for (const c of r.claims) this.madeClaim.emit(c);
        this.store.replace(r.plans);
        this.made.set(r.made);
      },
      error: (e: unknown) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        this.error.set(errorText(e));
      },
    });
  }
}
