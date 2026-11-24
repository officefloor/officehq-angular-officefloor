import { Component, computed, inject, input, signal } from '@angular/core';
import { Session, errorMessage } from '../../core/session';
import { Rates, claimDueCents } from '../rates/rates';
import { Settings } from '../settings/settings';
import { People, Person, gradeOn } from '../people/people';
import { Periods, periodOf } from '../periods/periods';
import { Claim, ClaimAction, Claims, deferred, money, overdue } from './claims';

const AMOUNT = /^-?\d+(\.\d{1,2})?$/;

/** A person's claims, newest first, and the form that adds a claim or edits the one opened. */
@Component({
  selector: 'app-person-claims',
  template: `
    <form
      class="claim-form"
      (submit)="submit($event)"
      [attr.aria-label]="(editing() ? 'Edit claim of ' : 'Add claim for ') + personName()"
    >
      <label>
        Amount
        <input
          data-testid="claim-form-amount"
          inputmode="decimal"
          [value]="amount()"
          (input)="amount.set(value($event)); error.set('')"
        />
      </label>
      <label>
        Date
        <input
          type="date"
          data-testid="claim-form-date"
          [value]="date()"
          (input)="date.set(value($event)); error.set('')"
        />
      </label>
      <label>
        Note
        <input
          data-testid="claim-form-note"
          [value]="note()"
          (input)="note.set(value($event)); error.set('')"
        />
      </label>
      <label>
        Corrects claim no.
        <input
          data-testid="claim-form-corrects"
          inputmode="numeric"
          [value]="corrects()"
          (input)="corrects.set(value($event)); error.set('')"
        />
      </label>
      <button type="submit" data-testid="claim-form-submit" [disabled]="busy()">
        {{ editing() ? 'Save claim' : 'Add claim' }}
      </button>
      @if (error()) {
        <p role="alert" data-testid="claim-form-error">{{ error() }}</p>
      }
    </form>
    <ul class="claims" [attr.aria-label]="'Claims of ' + personName()">
      @for (c of list(); track c.id) {
        <li [attr.data-testid]="'claim-row-' + c.id">
          <label>
            <input
              type="checkbox"
              data-testid="claim-select"
              [checked]="claims.selected().has(c.id)"
              (change)="claims.select(c.id, checked($event))"
            />
            <span class="visually-hidden">Select claim of {{ c.amount }} on {{ c.date }}</span>
          </label>
          <span data-testid="claim-amount">{{ c.amount }}</span>
          <span data-testid="claim-date">{{ c.date }}</span>
          <span data-testid="claim-due">{{ due(c) }}</span>
          <span data-testid="claim-due-by" [attr.aria-label]="'Due by ' + c.dueBy">{{
            c.dueBy
          }}</span>
          <span data-testid="claim-overdue" [attr.aria-label]="isOverdue(c) ? 'Overdue' : 'Not overdue'">{{
            isOverdue(c) ? 'yes' : 'no'
          }}</span>
          <span data-testid="claim-deferred" [attr.aria-label]="isDeferred(c) ? 'Deferred' : 'Not deferred'">{{
            isDeferred(c) ? 'yes' : 'no'
          }}</span>
          <span
            data-testid="claim-deferred-until"
            [attr.aria-label]="c.deferredUntil === null ? 'Never deferred' : 'Last deferred until ' + c.deferredUntil"
            >{{ c.deferredUntil ?? '' }}</span
          >
          <span data-testid="claim-period">{{ period(c) }}</span>
          <span data-testid="claim-note">{{ c.note }}</span>
          <span data-testid="claim-stated" [attr.aria-label]="c.stated ? 'Stated' : 'Not stated'">{{
            c.stated ? 'yes' : 'no'
          }}</span>
          <span data-testid="claim-status">{{ c.status }}</span>
          <span data-testid="claim-proofs" [attr.aria-label]="'Proofs ' + c.proofs">{{ c.proofs }}</span>
          <span data-testid="claim-number" [attr.aria-label]="c.number === null ? 'No number' : 'Number ' + c.number">{{
            c.number ?? ''
          }}</span>
          <span
            data-testid="claim-corrects"
            [attr.aria-label]="c.corrects === null ? 'Not a correction' : 'Corrects claim ' + c.corrects"
            >{{ c.corrects ?? '' }}</span
          >
          <span
            data-testid="claim-split-from"
            [attr.aria-label]="c.splitFrom === null ? 'Not split off a claim' : 'Split from claim ' + c.splitFrom"
            >{{ c.splitFrom ?? '' }}</span
          >
          <span data-testid="claim-opened-by" [attr.aria-label]="c.openedBy ? 'Opened by ' + c.openedBy : 'Not opened'">{{
            c.openedBy ?? ''
          }}</span>
          <ol class="claim-log" [attr.aria-label]="'Status log of claim of ' + c.amount + ' on ' + c.date">
            @for (l of c.log; track $index) {
              <li data-testid="claim-log-line">{{ l.status }} by {{ l.by }} on {{ l.on }} due={{ l.due }}</li>
            }
          </ol>
          <button
            type="button"
            data-testid="claim-open"
            [attr.aria-label]="'Open claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="act(c, 'open')"
          >
            Open
          </button>
          <button
            type="button"
            data-testid="claim-settle"
            [attr.aria-label]="'Settle claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="act(c, 'settle')"
          >
            Settle
          </button>
          <button
            type="button"
            data-testid="claim-approve"
            [attr.aria-label]="'Approve claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="act(c, 'approve')"
          >
            Approve
          </button>
          <button
            type="button"
            data-testid="claim-resettle"
            [attr.aria-label]="'Re-settle claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="act(c, 'resettle')"
          >
            Re-settle
          </button>
          <label>
            <span class="visually-hidden">Reason to reject claim of {{ c.amount }} on {{ c.date }}</span>
            <input
              data-testid="claim-reject-reason"
              placeholder="Reject reason"
              [value]="rejectReasons().get(c.id) ?? ''"
              (input)="setRejectReason(c.id, value($event))"
            />
          </label>
          <button
            type="button"
            data-testid="claim-reject"
            [attr.aria-label]="'Reject claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="act(c, 'reject')"
          >
            Reject
          </button>
          <label>
            <span class="visually-hidden">Date to defer claim of {{ c.amount }} on {{ c.date }} until</span>
            <input
              type="date"
              data-testid="claim-defer-date"
              [value]="deferDates().get(c.id) ?? ''"
              (input)="setDeferDate(c.id, value($event))"
            />
          </label>
          <button
            type="button"
            data-testid="claim-defer"
            [attr.aria-label]="'Defer claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="defer(c)"
          >
            Defer
          </button>
          <label>
            <span class="visually-hidden">New date for claim of {{ c.amount }} on {{ c.date }}</span>
            <input
              type="date"
              data-testid="claim-date-new"
              [value]="redates().get(c.id) ?? ''"
              (input)="setRedate(c.id, value($event))"
            />
          </label>
          <button
            type="button"
            data-testid="claim-redate"
            [attr.aria-label]="'Re-date claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="redate(c)"
          >
            Re-date
          </button>
          <label>
            <span class="visually-hidden">Amount to split off claim of {{ c.amount }} on {{ c.date }}</span>
            <input
              data-testid="claim-split-amount"
              inputmode="decimal"
              placeholder="Split amount"
              [value]="splitAmounts().get(c.id) ?? ''"
              (input)="setSplitAmount(c.id, value($event))"
            />
          </label>
          <button
            type="button"
            data-testid="claim-split"
            [attr.aria-label]="'Split claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="split(c)"
          >
            Split
          </button>
          <button
            type="button"
            data-testid="claim-proof"
            [attr.aria-label]="'Add a proof to claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="addProof(c)"
          >
            Add proof
          </button>
          <button
            type="button"
            data-testid="claim-void"
            [attr.aria-label]="'Void claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="act(c, 'void')"
          >
            Void
          </button>
          <label>
            <span class="visually-hidden">Person to move claim of {{ c.amount }} on {{ c.date }} to</span>
            <select
              data-testid="claim-reassign-to"
              [value]="reassignTo().get(c.id) ?? ''"
              (change)="setReassignTo(c.id, selected($event))"
            >
              <option value="">Move to…</option>
              @for (p of others(); track p.id) {
                <option [value]="p.id">{{ p.name }}</option>
              }
            </select>
          </label>
          <button
            type="button"
            data-testid="claim-reassign"
            [attr.aria-label]="'Move claim of ' + c.amount + ' on ' + c.date + ' to another person'"
            [disabled]="acting() === c.id"
            (click)="reassign(c)"
          >
            Move
          </button>
          <button
            type="button"
            data-testid="claim-edit"
            [attr.aria-label]="'Edit claim of ' + c.amount + ' on ' + c.date"
            (click)="open(c)"
          >
            Edit
          </button>
          @if (editing() === c.id) {
            <button type="button" data-testid="claim-cancel" (click)="reset()">Cancel</button>
          }
          @if (rowError()?.id === c.id) {
            <p role="alert" data-testid="claim-error">{{ rowError()?.message }}</p>
          }
        </li>
      }
    </ul>
  `,
})
export class PersonClaims {
  protected readonly claims = inject(Claims);
  readonly personId = input.required<number>();
  readonly personName = input.required<string>();
  readonly person = input.required<Person>();
  private readonly rates = inject(Rates);
  protected readonly settings = inject(Settings);
  private readonly session = inject(Session);
  private readonly periods = inject(Periods);

  protected readonly list = computed(() => this.claims.byPerson().get(this.personId()) ?? []);
  protected readonly amount = signal('');
  protected readonly date = signal('');
  protected readonly note = signal('');
  protected readonly corrects = signal('');
  protected readonly editing = signal<number | null>(null);
  protected readonly error = signal('');
  protected readonly busy = signal(false);
  /** The refusal of the last action taken on a claim's row, shown on that row. */
  protected readonly rowError = signal<{ id: number; message: string } | null>(null);
  protected readonly acting = signal<number | null>(null);
  /** The reason typed for rejecting each pending claim, by claim id. */
  protected readonly rejectReasons = signal<ReadonlyMap<number, string>>(new Map());

  private readonly people = inject(People);
  /** The other people on the sheet a claim can be moved to. */
  protected readonly others = computed(() => this.people.list().filter((p) => p.id !== this.personId()));
  /** The person chosen to move each claim to, by claim id. */
  protected readonly reassignTo = signal<ReadonlyMap<number, string>>(new Map());

  protected setReassignTo(id: number, personId: string): void {
    this.rowError.update((e) => (e?.id === id ? null : e));
    this.reassignTo.update((m) => new Map(m).set(id, personId));
  }

  protected selected(e: Event): string {
    return (e.target as HTMLSelectElement).value;
  }

  /** Move a claim to the person chosen for it; a refusal is shown on the row. */
  protected async reassign(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const to = Number(this.reassignTo().get(c.id) ?? '');
    if (!to) {
      this.rowError.set({ id: c.id, message: 'Choose the person to move the claim to.' });
      return;
    }
    this.acting.set(c.id);
    try {
      await this.claims.reassign(c.id, to);
      this.reassignTo.update((m) => {
        const next = new Map(m);
        next.delete(c.id);
        return next;
      });
    } catch (err) {
      this.rowError.set({ id: c.id, message: errorMessage(err, 'Could not move the claim.') });
    } finally {
      this.acting.set(null);
    }
  }

  /** The date typed to defer each claim until, by claim id. */
  protected readonly deferDates = signal<ReadonlyMap<number, string>>(new Map());

  protected setDeferDate(id: number, until: string): void {
    this.rowError.update((e) => (e?.id === id ? null : e));
    this.deferDates.update((m) => new Map(m).set(id, until));
  }

  /** Defer an OPEN claim until the date typed for it; a refusal is shown on the row. */
  protected async defer(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const until = (this.deferDates().get(c.id) ?? '').trim();
    if (!until) {
      this.rowError.set({ id: c.id, message: 'Enter the date to defer the claim until.' });
      return;
    }
    this.acting.set(c.id);
    try {
      await this.claims.defer(c.id, until);
    } catch (err) {
      this.rowError.set({ id: c.id, message: errorMessage(err, 'Could not defer the claim.') });
    } finally {
      this.acting.set(null);
    }
  }

  /** The new date typed for each claim, by claim id. */
  protected readonly redates = signal<ReadonlyMap<number, string>>(new Map());

  protected setRedate(id: number, date: string): void {
    this.rowError.update((e) => (e?.id === id ? null : e));
    this.redates.update((m) => new Map(m).set(id, date));
  }

  /** Re-date an OPEN or PENDING claim to the date typed for it; a refusal is shown on the row. */
  protected async redate(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const date = (this.redates().get(c.id) ?? '').trim();
    if (!date) {
      this.rowError.set({ id: c.id, message: "Enter the claim's new date." });
      return;
    }
    this.acting.set(c.id);
    try {
      await this.claims.redate(c.id, date);
    } catch (err) {
      this.rowError.set({ id: c.id, message: errorMessage(err, 'Could not re-date the claim.') });
    } finally {
      this.acting.set(null);
    }
  }

  /** The amount typed to split off each claim, by claim id. */
  protected readonly splitAmounts = signal<ReadonlyMap<number, string>>(new Map());

  protected setSplitAmount(id: number, amount: string): void {
    this.rowError.update((e) => (e?.id === id ? null : e));
    this.splitAmounts.update((m) => new Map(m).set(id, amount));
  }

  /** Split the amount typed off an OPEN claim; a refusal is shown on the row. */
  protected async split(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const amount = (this.splitAmounts().get(c.id) ?? '').trim();
    if (!amount) {
      this.rowError.set({ id: c.id, message: 'Enter the amount to split off.' });
      return;
    }
    if (!AMOUNT.test(amount)) {
      this.rowError.set({ id: c.id, message: 'Enter an amount with up to two decimals.' });
      return;
    }
    this.acting.set(c.id);
    try {
      await this.claims.split(c.id, amount);
      this.splitAmounts.update((m) => {
        const next = new Map(m);
        next.delete(c.id);
        return next;
      });
    } catch (err) {
      this.rowError.set({ id: c.id, message: errorMessage(err, 'Could not split the claim.') });
    } finally {
      this.acting.set(null);
    }
  }

  /** Add one proof to the claim; a refusal is shown on the row. */
  protected async addProof(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    this.acting.set(c.id);
    try {
      await this.claims.addProof(c.id);
    } catch (err) {
      this.rowError.set({ id: c.id, message: errorMessage(err, 'Could not add a proof.') });
    } finally {
      this.acting.set(null);
    }
  }

  /** True when the claim is OPEN and deferred until after the sheet's today. */
  protected isDeferred(c: Claim): boolean {
    return deferred(c, this.session.today());
  }

  protected setRejectReason(id: number, reason: string): void {
    this.rejectReasons.update((m) => new Map(m).set(id, reason));
  }

  /** Open, settle, re-settle, approve, reject or void a claim; a change its status does not allow is refused on the row. */
  protected async act(c: Claim, action: ClaimAction): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    this.acting.set(c.id);
    try {
      const reason = action === 'reject' ? (this.rejectReasons().get(c.id) ?? '').trim() : '';
      await this.claims.changeStatus(c.id, action, reason);
      if (action === 'reject') this.setRejectReason(c.id, '');
    } catch (err) {
      this.rowError.set({ id: c.id, message: errorMessage(err, 'Could not change the claim.') });
    } finally {
      this.acting.set(null);
    }
  }

  /** A settled claim's due as fixed when it was settled; otherwise the claim's amount times its
   *  person's rate for the grade in force on the claim's date, in force on that date / 100, rounded half to even; n/a when none applies. */
  protected due(c: Claim): string {
    const cents = claimDueCents(c, gradeOn(this.person(), c.date), this.rates.list(), this.settings.floorOn(), this.settings.late());
    return cents === undefined ? 'n/a' : money(cents);
  }

  /** True when the claim is OPEN or PENDING and past its due-by on the sheet's today. */
  protected isOverdue(c: Claim): boolean {
    return overdue(c, this.session.today());
  }

  /** The name of the period whose dates contain the claim's date; empty when none does. */
  protected period(c: Claim): string {
    return periodOf(this.periods.list(), c.date)?.name ?? '';
  }

  protected checked(e: Event): boolean {
    return (e.target as HTMLInputElement).checked;
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected open(c: Claim): void {
    this.rowError.set(null);
    if (c.status !== 'DRAFT') {
      // Only a draft can change; an open claim is voided and a new one added instead.
      this.rowError.set({ id: c.id, message: 'Only a draft claim can be edited; void it and add a new one.' });
      return;
    }
    this.editing.set(c.id);
    this.amount.set(c.amount);
    this.date.set(c.date);
    this.note.set(c.note);
    this.corrects.set(c.corrects ?? '');
    this.error.set('');
  }

  protected reset(): void {
    this.editing.set(null);
    this.amount.set('');
    this.date.set('');
    this.note.set('');
    this.corrects.set('');
    this.error.set('');
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const amount = this.amount().trim();
    if (!amount) {
      this.error.set('Enter an amount.');
      return;
    }
    if (!AMOUNT.test(amount)) {
      this.error.set('Enter an amount with up to two decimals.');
      return;
    }
    const values = { amount, date: this.date().trim(), note: this.note().trim(), corrects: this.corrects().trim() };
    const id = this.editing();
    this.busy.set(true);
    try {
      if (id === null) await this.claims.add(this.personId(), values);
      else await this.claims.edit(id, values);
      this.reset();
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not save the claim.'));
    } finally {
      this.busy.set(false);
    }
  }
}
