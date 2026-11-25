import { Component, computed, inject, input, signal } from '@angular/core';
import { Claim, ClaimAction, Person, Session } from '../../core/session';

// A person's claims, newest first, and the one form that adds a claim to them or, once a claim's
// editor is opened, edits it.
@Component({
  selector: 'app-claims',
  template: `
    <form (submit)="save($event)" [attr.aria-label]="(editingId() === null ? 'Add claim for ' : 'Edit claim of ') + person().name">
      <label [for]="'claim-amount-' + person().id">Amount</label>
      <input
        [id]="'claim-amount-' + person().id"
        data-testid="claim-form-amount"
        inputmode="decimal"
        [value]="amount()"
        (input)="amount.set($any($event.target).value); error.set(null)"
      />
      <label [for]="'claim-date-' + person().id">Date</label>
      <input
        [id]="'claim-date-' + person().id"
        type="date"
        data-testid="claim-form-date"
        [value]="date()"
        (input)="date.set($any($event.target).value); error.set(null)"
      />
      <label [for]="'claim-note-' + person().id">Note</label>
      <input
        [id]="'claim-note-' + person().id"
        data-testid="claim-form-note"
        [value]="note()"
        (input)="note.set($any($event.target).value); error.set(null)"
      />
      <label [for]="'claim-corrects-' + person().id">Corrects claim no.</label>
      <input
        [id]="'claim-corrects-' + person().id"
        data-testid="claim-form-corrects"
        [value]="corrects()"
        (input)="corrects.set($any($event.target).value); error.set(null)"
      />
      <button type="submit" data-testid="claim-form-submit">
        {{ editingId() === null ? 'Add claim' : 'Save claim' }}
      </button>
      @if (error(); as err) {
        <p role="alert" data-testid="claim-form-error">{{ err }}</p>
      }
    </form>
    @if (person().claims.length) {
      <ul [attr.aria-label]="'Claims of ' + person().name">
        @for (c of person().claims; track c.id) {
          <li [attr.data-testid]="'claim-row-' + c.id">
            <input type="checkbox" data-testid="claim-select"
              [checked]="session.selectedClaims().has(c.id)"
              (change)="session.selectClaim(c.id, $any($event.target).checked)"
              [attr.aria-label]="'Select claim of ' + c.amount + ' on ' + c.date" />
            <span>No. <span data-testid="claim-number">{{ c.number ?? '' }}</span></span>
            <span data-testid="claim-amount">{{ c.amount }}</span>
            <span data-testid="claim-date">{{ c.date }}</span>
            <span data-testid="claim-note">{{ c.note }}</span>
            <span>Corrects <span data-testid="claim-corrects">{{ c.corrects ?? '' }}</span></span>
            <span>Due <span data-testid="claim-due">{{ c.due }}</span></span>
            <span>Due by <span data-testid="claim-due-by">{{ c.dueBy }}</span></span>
            <span>Overdue <span data-testid="claim-overdue">{{ c.overdue ? 'yes' : 'no' }}</span></span>
            <span>Opened by <span data-testid="claim-opened-by">{{ c.openedBy ?? '' }}</span></span>
            <span>Period <span data-testid="claim-period">{{ c.period ?? '' }}</span></span>
            <span>Stated <span data-testid="claim-stated">{{ c.stated ? 'yes' : 'no' }}</span></span>
            <span>Status <span data-testid="claim-status">{{ c.status }}</span></span>
            <span>Deferred <span data-testid="claim-deferred">{{ c.deferred ? 'yes' : 'no' }}</span></span>
            <span>Until <span data-testid="claim-deferred-until">{{ c.deferredUntil ?? '' }}</span></span>
            <span>Proofs <span data-testid="claim-proofs">{{ c.proofs }}</span></span>
            <span>Split from <span data-testid="claim-split-from">{{ c.splitFrom ?? '' }}</span></span>
            @if (c.log.length) {
              <ol data-testid="claim-log" [attr.aria-label]="'Status log of claim of ' + c.amount + ' on ' + c.date">
                @for (line of c.log; track $index) {
                  <li data-testid="claim-log-line">{{ line }}</li>
                }
              </ol>
            }
            <button type="button" data-testid="claim-open" (click)="act(c, 'open')"
              [attr.aria-label]="'Open claim of ' + c.amount + ' on ' + c.date">Open</button>
            <button type="button" data-testid="claim-settle" (click)="act(c, 'settle')"
              [attr.aria-label]="'Settle claim of ' + c.amount + ' on ' + c.date">Settle</button>
            <button type="button" data-testid="claim-void" (click)="act(c, 'void')"
              [attr.aria-label]="'Void claim of ' + c.amount + ' on ' + c.date">Void</button>
            <button type="button" data-testid="claim-approve" (click)="act(c, 'approve')"
              [attr.aria-label]="'Approve claim of ' + c.amount + ' on ' + c.date">Approve</button>
            <button type="button" data-testid="claim-resettle" (click)="act(c, 'resettle')"
              [attr.aria-label]="'Re-settle claim of ' + c.amount + ' on ' + c.date">Re-settle</button>
            <input type="text" data-testid="claim-reject-reason" [value]="reasons()[c.id] ?? ''"
              (input)="setReason(c.id, $any($event.target).value)"
              [attr.aria-label]="'Reason to reject claim of ' + c.amount + ' on ' + c.date" />
            <button type="button" data-testid="claim-reject" (click)="act(c, 'reject')"
              [attr.aria-label]="'Reject claim of ' + c.amount + ' on ' + c.date">Reject</button>
            <button type="button" data-testid="claim-proof" (click)="addProof(c)"
              [attr.aria-label]="'Add a proof to claim of ' + c.amount + ' on ' + c.date">Add proof</button>
            <label [for]="'claim-defer-date-' + c.id">Defer until</label>
            <input type="date" [id]="'claim-defer-date-' + c.id" data-testid="claim-defer-date"
              [value]="deferDates()[c.id] ?? ''"
              (input)="setDeferDate(c.id, $any($event.target).value)" />
            <button type="button" data-testid="claim-defer" (click)="defer(c)"
              [attr.aria-label]="'Defer claim of ' + c.amount + ' on ' + c.date">Defer</button>
            <label [for]="'claim-date-new-' + c.id">New date</label>
            <input type="date" [id]="'claim-date-new-' + c.id" data-testid="claim-date-new"
              [value]="newDates()[c.id] ?? ''"
              (input)="setNewDate(c.id, $any($event.target).value)" />
            <button type="button" data-testid="claim-redate" (click)="redate(c)"
              [attr.aria-label]="'Re-date claim of ' + c.amount + ' on ' + c.date">Re-date</button>
            <label [for]="'claim-split-amount-' + c.id">Split off</label>
            <input type="text" inputmode="decimal" [id]="'claim-split-amount-' + c.id" data-testid="claim-split-amount"
              [value]="splitAmounts()[c.id] ?? ''"
              (input)="setSplitAmount(c.id, $any($event.target).value)" />
            <button type="button" data-testid="claim-split" (click)="split(c)"
              [attr.aria-label]="'Split claim of ' + c.amount + ' on ' + c.date">Split</button>
            <label [for]="'claim-reassign-to-' + c.id">Move to</label>
            <select [id]="'claim-reassign-to-' + c.id" data-testid="claim-reassign-to"
              (change)="setTarget(c.id, $any($event.target).value)">
              <option value="" [selected]="!targets()[c.id]">Choose a person</option>
              @for (o of others(); track o.id) {
                <option [value]="o.id" [selected]="targets()[c.id] === o.id">{{ o.name }}</option>
              }
            </select>
            <button type="button" data-testid="claim-reassign" (click)="reassign(c)"
              [attr.aria-label]="'Move claim of ' + c.amount + ' on ' + c.date + ' to another person'">Move</button>
            <button type="button" data-testid="claim-edit" (click)="edit(c)"
              [attr.aria-label]="'Edit claim of ' + c.amount + ' on ' + c.date">Edit</button>
            @if (editingId() === c.id) {
              <button type="button" data-testid="claim-cancel" (click)="reset()">Cancel</button>
            }
            @if (rowErrors()[c.id]; as err) {
              <p role="alert" data-testid="claim-error">{{ err }}</p>
            }
          </li>
        }
      </ul>
    }
  `,
})
export class Claims {
  protected readonly session = inject(Session);
  readonly person = input.required<Person>();
  /** The claim whose editor is open. */
  protected readonly editingId = signal<number | null>(null);
  protected readonly amount = signal('');
  protected readonly date = signal('');
  protected readonly note = signal('');
  protected readonly corrects = signal('');
  protected readonly error = signal<string | null>(null);
  /** The error of the last refused status change on each claim, by claim id. */
  protected readonly rowErrors = signal<Record<number, string>>({});
  /** The reason typed to reject each claim, by claim id. */
  protected readonly reasons = signal<Record<number, string>>({});
  /** The date typed to defer each claim until, by claim id. */
  protected readonly deferDates = signal<Record<number, string>>({});
  /** The new date typed to re-date each claim, by claim id. */
  protected readonly newDates = signal<Record<number, string>>({});
  /** The amount typed to split off each claim, by claim id. */
  protected readonly splitAmounts = signal<Record<number, string>>({});
  /** The person chosen to move each claim to, by claim id. */
  protected readonly targets = signal<Record<number, number>>({});
  /** The other people of the sheet a claim of this person can be moved to. */
  protected readonly others = computed(() =>
    (this.session.sheet()?.people ?? []).filter((p) => p.id !== this.person().id));
  /** A submit is waiting for its answer; a second submit meanwhile is ignored. */
  private busy = false;

  protected async act(c: Claim, action: ClaimAction): Promise<void> {
    this.clearRowError(c.id);
    try {
      await this.session.changeClaimStatus(c.id, action, action === 'reject' ? (this.reasons()[c.id] ?? '') : '');
      if (action === 'reject') this.setReason(c.id, '');
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [c.id]: message }));
    }
  }

  protected setTarget(id: number, value: string): void {
    this.clearRowError(id);
    this.targets.update((t) => {
      const { [id]: _, ...rest } = t;
      return value ? { ...rest, [id]: Number(value) } : rest;
    });
  }

  protected async reassign(c: Claim): Promise<void> {
    this.clearRowError(c.id);
    try {
      await this.session.reassignClaim(c.id, this.targets()[c.id] ?? null);
      this.setTarget(c.id, '');
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [c.id]: message }));
    }
  }

  protected setDeferDate(id: number, value: string): void {
    this.clearRowError(id);
    this.deferDates.update((d) => ({ ...d, [id]: value }));
  }

  protected async defer(c: Claim): Promise<void> {
    this.clearRowError(c.id);
    try {
      await this.session.deferClaim(c.id, this.deferDates()[c.id] ?? '');
      this.setDeferDate(c.id, '');
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [c.id]: message }));
    }
  }

  protected setNewDate(id: number, value: string): void {
    this.clearRowError(id);
    this.newDates.update((d) => ({ ...d, [id]: value }));
  }

  protected async redate(c: Claim): Promise<void> {
    this.clearRowError(c.id);
    try {
      await this.session.redateClaim(c.id, this.newDates()[c.id] ?? '');
      this.setNewDate(c.id, '');
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [c.id]: message }));
    }
  }

  protected setSplitAmount(id: number, value: string): void {
    this.clearRowError(id);
    this.splitAmounts.update((a) => ({ ...a, [id]: value }));
  }

  protected async split(c: Claim): Promise<void> {
    this.clearRowError(c.id);
    try {
      await this.session.splitClaim(c.id, this.splitAmounts()[c.id] ?? '');
      this.setSplitAmount(c.id, '');
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [c.id]: message }));
    }
  }

  protected async addProof(c: Claim): Promise<void> {
    this.clearRowError(c.id);
    try {
      await this.session.addProof(c.id);
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [c.id]: message }));
    }
  }

  protected setReason(id: number, reason: string): void {
    this.clearRowError(id);
    this.reasons.update((r) => ({ ...r, [id]: reason }));
  }

  private clearRowError(id: number): void {
    this.rowErrors.update((errs) => {
      const { [id]: _, ...rest } = errs;
      return rest;
    });
  }

  protected edit(c: Claim): void {
    this.clearRowError(c.id);
    if (c.status !== 'DRAFT') {
      // Only a DRAFT can be edited; to change an open claim, void it and add a new one.
      this.rowErrors.update((errs) => ({
        ...errs,
        [c.id]: `A ${c.status} claim cannot be edited; void it and add a new one`,
      }));
      return;
    }
    this.editingId.set(c.id);
    this.amount.set(c.amount);
    this.date.set(c.date);
    this.note.set(c.note);
    this.corrects.set(c.corrects === null ? '' : String(c.corrects));
    this.error.set(null);
  }

  protected reset(): void {
    this.editingId.set(null);
    this.amount.set('');
    this.date.set('');
    this.note.set('');
    this.corrects.set('');
    this.error.set(null);
  }

  protected async save(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.busy = true;
    this.error.set(null);
    const id = this.editingId();
    const claim = { amount: this.amount(), date: this.date(), note: this.note(), corrects: this.corrects() };
    try {
      if (id === null) await this.session.addClaim(this.person().id, claim);
      else await this.session.updateClaim(id, claim);
      this.reset();
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.busy = false;
    }
  }
}
