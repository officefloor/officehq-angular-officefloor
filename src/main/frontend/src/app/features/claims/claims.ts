import { Component, computed, inject, input, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { ClaimAction, ClaimDto, PersonDto, SheetStore } from '../../core/sheet-store';

const AMOUNT = /^-?\d+(\.\d{1,2})?$/;
const CORRECTS = /^(\d+|.+-\d+)$/;
const DATE = /^\d{4}-\d{2}-\d{2}$/;

// A person's claims: a form that adds a claim, or edits one whose editor is open, and the list of
// the person's claims, newest first.
@Component({
  selector: 'app-claims',
  template: `
    <form (submit)="submit($event)" [attr.aria-label]="formLabel()">
      <label [for]="fid('amount')">Amount</label>
      <input
        [id]="fid('amount')"
        data-testid="claim-form-amount"
        inputmode="decimal"
        [value]="amount()"
        (input)="onField(amount, $event)"
      />
      <label [for]="fid('date')">Date</label>
      <input
        [id]="fid('date')"
        type="date"
        data-testid="claim-form-date"
        [value]="date()"
        (input)="onField(date, $event)"
      />
      <label [for]="fid('note')">Note</label>
      <input
        [id]="fid('note')"
        data-testid="claim-form-note"
        [value]="note()"
        (input)="onField(note, $event)"
      />
      <label [for]="fid('corrects')">Corrects claim no.</label>
      <input
        [id]="fid('corrects')"
        data-testid="claim-form-corrects"
        inputmode="numeric"
        [value]="corrects()"
        (input)="onField(corrects, $event)"
      />
      <button type="submit" data-testid="claim-form-submit">
        {{ editingId() === null ? 'Add claim' : 'Save claim' }}
      </button>
      @if (error()) {
        <p role="alert" data-testid="claim-form-error">{{ error() }}</p>
      }
    </form>
    @if (person().claims.length > 0) {
      <ul [attr.aria-label]="'Claims of ' + person().name">
        @for (c of person().claims; track c.id) {
          <li [attr.data-testid]="'claim-row-' + c.id">
            <input
              type="checkbox"
              data-testid="claim-select"
              [attr.aria-label]="'Select claim of ' + c.amount + ' on ' + c.date"
              [checked]="sheets.selectedClaims().has(c.id)"
              (change)="onSelect(c, $event)"
            />
            @if (c.number) {No. }<span data-testid="claim-number">{{ c.number }}</span>
            <span data-testid="claim-amount">{{ c.amount }}</span>
            on <span data-testid="claim-date">{{ c.date }}</span>
            <span data-testid="claim-note">{{ c.note }}</span>
            @if (c.corrects) {— corrects No. }<span data-testid="claim-corrects">{{ c.corrects }}</span>
            — due <span data-testid="claim-due">{{ c.due }}</span>
            <span data-testid="claim-status">{{ c.status }}</span>
            @if (c.openedBy) {opened by }<span data-testid="claim-opened-by">{{ c.openedBy }}</span>
            — stated <span data-testid="claim-stated">{{ c.stated }}</span>
            @if (c.period) {— period }<span data-testid="claim-period">{{ c.period }}</span>
            — due by <span data-testid="claim-due-by">{{ c.dueBy }}</span>
            — overdue <span data-testid="claim-overdue">{{ c.overdue }}</span>
            — deferred <span data-testid="claim-deferred">{{ c.deferred }}</span>
            @if (c.deferredUntil) {until }<span data-testid="claim-deferred-until">{{ c.deferredUntil }}</span>
            — proofs <span data-testid="claim-proofs">{{ c.proofs }}</span>
            @if (c.splitFrom) {— split from No. }<span data-testid="claim-split-from">{{ c.splitFrom }}</span>
            <ol aria-label="Status log">
              @for (line of c.log; track $index) {
                <li data-testid="claim-log-line">{{ line }}</li>
              }
            </ol>
            <label [for]="'claim-reject-reason-' + c.id">Reject reason</label>
            <input
              [id]="'claim-reject-reason-' + c.id"
              data-testid="claim-reject-reason"
              [value]="rejectReasons()[c.id] ?? ''"
              (input)="onRejectReason(c, $event)"
            />
            @for (a of actions; track a.action) {
              <button
                type="button"
                [attr.data-testid]="'claim-' + a.action"
                [attr.aria-label]="a.label + ' claim of ' + c.amount + ' on ' + c.date"
                (click)="act(c, a.action)"
              >
                {{ a.label }}
              </button>
            }
            <label [for]="'claim-defer-date-' + c.id">Defer until</label>
            <input
              [id]="'claim-defer-date-' + c.id"
              type="date"
              data-testid="claim-defer-date"
              [value]="deferDates()[c.id] ?? ''"
              (input)="onDeferDate(c, $event)"
            />
            <button
              type="button"
              data-testid="claim-defer"
              [attr.aria-label]="'Defer claim of ' + c.amount + ' on ' + c.date"
              (click)="defer(c)"
            >
              Defer
            </button>
            <label [for]="'claim-date-new-' + c.id">Re-date to</label>
            <input
              [id]="'claim-date-new-' + c.id"
              type="date"
              data-testid="claim-date-new"
              [value]="redates()[c.id] ?? ''"
              (input)="onRedate(c, $event)"
            />
            <button
              type="button"
              data-testid="claim-redate"
              [attr.aria-label]="'Re-date claim of ' + c.amount + ' on ' + c.date"
              (click)="redate(c)"
            >
              Re-date
            </button>
            <label [for]="'claim-split-amount-' + c.id">Split off amount</label>
            <input
              [id]="'claim-split-amount-' + c.id"
              data-testid="claim-split-amount"
              inputmode="decimal"
              [value]="splitAmounts()[c.id] ?? ''"
              (input)="onSplitAmount(c, $event)"
            />
            <button
              type="button"
              data-testid="claim-split"
              [attr.aria-label]="'Split claim of ' + c.amount + ' on ' + c.date"
              (click)="split(c)"
            >
              Split
            </button>
            <button
              type="button"
              data-testid="claim-proof"
              [attr.aria-label]="'Add proof to claim of ' + c.amount + ' on ' + c.date"
              (click)="addProof(c)"
            >
              Add proof
            </button>
            <button
              type="button"
              data-testid="claim-resettle"
              [attr.aria-label]="'Re-settle claim of ' + c.amount + ' on ' + c.date"
              (click)="resettle(c)"
            >
              Re-settle
            </button>
            <label [for]="'claim-reassign-to-' + c.id">Move to</label>
            <select
              [id]="'claim-reassign-to-' + c.id"
              data-testid="claim-reassign-to"
              (change)="onReassignTo(c, $event)"
            >
              <option value="" [selected]="!reassignTo()[c.id]">Choose a person</option>
              @for (o of others(); track o.id) {
                <option [value]="o.id" [selected]="reassignTo()[c.id] === o.id">{{ o.name }}</option>
              }
            </select>
            <button
              type="button"
              data-testid="claim-reassign"
              [attr.aria-label]="'Move claim of ' + c.amount + ' on ' + c.date + ' to another person'"
              (click)="reassign(c)"
            >
              Move
            </button>
            <button
              type="button"
              data-testid="claim-edit"
              [attr.aria-label]="'Edit claim of ' + c.amount + ' on ' + c.date"
              (click)="openEditor(c)"
            >
              Edit
            </button>
            @if (editingId() === c.id) {
              <button type="button" data-testid="claim-cancel" (click)="reset()">Cancel</button>
            }
            @if (rowErrors()[c.id]; as rowError) {
              <p role="alert" data-testid="claim-error">{{ rowError }}</p>
            }
          </li>
        }
      </ul>
    }
  `,
})
export class Claims {
  protected readonly sheets = inject(SheetStore);
  readonly person = input.required<PersonDto>();
  protected readonly amount = signal('');
  /** A submit is waiting for its answer: another submit meanwhile is ignored. */
  private busy = false;
  protected readonly date = signal('');
  protected readonly note = signal('');
  protected readonly corrects = signal('');
  protected readonly editingId = signal<number | null>(null);
  protected readonly error = signal('');
  /** Each claim row's error from its last refused status change, by claim id. */
  protected readonly rowErrors = signal<Record<number, string>>({});
  /** Each claim row's typed reason for rejecting it, by claim id. */
  protected readonly rejectReasons = signal<Record<number, string>>({});
  /** Each claim row's typed date to defer it until, by claim id. */
  protected readonly deferDates = signal<Record<number, string>>({});
  /** Each claim row's typed new date to re-date it to, by claim id. */
  protected readonly redates = signal<Record<number, string>>({});
  /** Each claim row's typed amount to split off it, by claim id. */
  protected readonly splitAmounts = signal<Record<number, string>>({});
  /** Each claim row's chosen person to move it to, by claim id. */
  protected readonly reassignTo = signal<Record<number, number>>({});
  /** The other people on the sheet a claim of this person can be moved to. */
  protected readonly others = computed(() =>
    (this.sheets.current()?.people ?? []).filter((p) => p.id !== this.person().id),
  );
  protected readonly actions: { action: ClaimAction; label: string }[] = [
    { action: 'open', label: 'Open' },
    { action: 'settle', label: 'Settle' },
    { action: 'approve', label: 'Approve' },
    { action: 'reject', label: 'Reject' },
    { action: 'void', label: 'Void' },
  ];
  protected readonly formLabel = computed(
    () => (this.editingId() === null ? 'Add claim for ' : 'Edit claim of ') + this.person().name,
  );

  protected fid(field: string): string {
    return `claim-form-${field}-${this.person().id}`;
  }

  protected onField(field: ReturnType<typeof signal<string>>, e: Event): void {
    field.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected onSelect(c: ClaimDto, e: Event): void {
    this.sheets.selectClaim(c.id, (e.target as HTMLInputElement).checked);
  }

  protected onRejectReason(c: ClaimDto, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.rejectReasons.update((reasons) => ({ ...reasons, [c.id]: value }));
    this.setRowError(c.id, '');
  }

  private setRowError(id: number, message: string): void {
    this.rowErrors.update((errors) => {
      const next = { ...errors };
      if (message) next[id] = message;
      else delete next[id];
      return next;
    });
  }

  protected async act(c: ClaimDto, action: ClaimAction): Promise<void> {
    this.setRowError(c.id, '');
    try {
      const reason = action === 'reject' ? (this.rejectReasons()[c.id] ?? '').trim() : '';
      await this.sheets.claimAction(c.id, action, reason);
      if (action === 'reject') {
        this.rejectReasons.update((reasons) => {
          const next = { ...reasons };
          delete next[c.id];
          return next;
        });
      }
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(c.id, reason || 'The claim\'s status could not be changed.');
    }
  }

  protected onReassignTo(c: ClaimDto, e: Event): void {
    const value = (e.target as HTMLSelectElement).value;
    this.reassignTo.update((chosen) => {
      const next = { ...chosen };
      if (value) next[c.id] = Number(value);
      else delete next[c.id];
      return next;
    });
    this.setRowError(c.id, '');
  }

  protected async reassign(c: ClaimDto): Promise<void> {
    this.setRowError(c.id, '');
    const to = this.reassignTo()[c.id];
    if (to === undefined) {
      this.setRowError(c.id, 'Choose the person the claim moves to.');
      return;
    }
    try {
      await this.sheets.reassignClaim(c.id, to);
      this.reassignTo.update((chosen) => {
        const next = { ...chosen };
        delete next[c.id];
        return next;
      });
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(c.id, reason || 'The claim could not be moved.');
    }
  }

  protected onDeferDate(c: ClaimDto, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.deferDates.update((dates) => ({ ...dates, [c.id]: value }));
    this.setRowError(c.id, '');
  }

  protected async defer(c: ClaimDto): Promise<void> {
    this.setRowError(c.id, '');
    const until = (this.deferDates()[c.id] ?? '').trim();
    if (!until) {
      this.setRowError(c.id, 'Give the date the claim is deferred until.');
      return;
    }
    try {
      await this.sheets.deferClaim(c.id, until);
      this.deferDates.update((dates) => {
        const next = { ...dates };
        delete next[c.id];
        return next;
      });
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(c.id, reason || 'The claim could not be deferred.');
    }
  }

  protected onRedate(c: ClaimDto, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.redates.update((dates) => ({ ...dates, [c.id]: value }));
    this.setRowError(c.id, '');
  }

  protected async redate(c: ClaimDto): Promise<void> {
    this.setRowError(c.id, '');
    const date = (this.redates()[c.id] ?? '').trim();
    if (!date) {
      this.setRowError(c.id, 'Give the new date of the claim.');
      return;
    }
    try {
      await this.sheets.redateClaim(c.id, date);
      this.redates.update((dates) => {
        const next = { ...dates };
        delete next[c.id];
        return next;
      });
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(c.id, reason || 'The claim could not be re-dated.');
    }
  }

  protected onSplitAmount(c: ClaimDto, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.splitAmounts.update((amounts) => ({ ...amounts, [c.id]: value }));
    this.setRowError(c.id, '');
  }

  protected async split(c: ClaimDto): Promise<void> {
    this.setRowError(c.id, '');
    const amount = (this.splitAmounts()[c.id] ?? '').trim();
    if (!AMOUNT.test(amount) || amount.startsWith('-')) {
      this.setRowError(c.id, 'The amount to split off must be a number with up to two decimals.');
      return;
    }
    try {
      await this.sheets.splitClaim(c.id, amount);
      this.splitAmounts.update((amounts) => {
        const next = { ...amounts };
        delete next[c.id];
        return next;
      });
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(c.id, reason || 'The claim could not be split.');
    }
  }

  protected async addProof(c: ClaimDto): Promise<void> {
    this.setRowError(c.id, '');
    try {
      await this.sheets.addProof(c.id);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(c.id, reason || 'The proof could not be added.');
    }
  }

  protected async resettle(c: ClaimDto): Promise<void> {
    this.setRowError(c.id, '');
    try {
      await this.sheets.resettleClaim(c.id);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(c.id, reason || 'The claim could not be re-settled.');
    }
  }

  protected openEditor(c: ClaimDto): void {
    this.setRowError(c.id, '');
    if (c.status !== 'DRAFT') {
      // only a draft can be edited: to change an open claim, void it and add a new one
      this.setRowError(c.id, 'Only a draft claim can be edited; void it and add a new one.');
      return;
    }
    this.editingId.set(c.id);
    this.amount.set(c.amount);
    this.date.set(c.date);
    this.note.set(c.note);
    this.corrects.set(c.corrects);
    this.error.set('');
  }

  protected reset(): void {
    this.editingId.set(null);
    this.amount.set('');
    this.date.set('');
    this.note.set('');
    this.corrects.set('');
    this.error.set('');
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy) return;
    this.busy = true;
    try {
      await this.save();
    } finally {
      this.busy = false;
    }
  }

  private async save(): Promise<void> {
    this.error.set('');
    const claim = {
      amount: this.amount().trim(),
      date: this.date().trim(),
      note: this.note().trim(),
      corrects: this.corrects().trim(),
    };
    if (!AMOUNT.test(claim.amount)) {
      this.error.set('The amount must be a number with up to two decimals.');
      return;
    }
    if (claim.corrects !== '' && !CORRECTS.test(claim.corrects)) {
      this.error.set('The claim corrected must be given by its number.');
      return;
    }
    if (claim.date !== '' && !DATE.test(claim.date)) {
      this.error.set('The date must be a real date (yyyy-mm-dd).');
      return;
    }
    const id = this.editingId();
    try {
      if (id === null) {
        await this.sheets.addClaim(this.person().id, claim);
      } else {
        await this.sheets.editClaim(id, claim);
      }
      this.reset();
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.error.set(
        reason || (id === null ? 'The claim could not be added.' : 'The claim could not be saved.'),
      );
    }
  }
}
