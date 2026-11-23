import { Component, computed, inject, input, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { ClaimDto, PersonDto, SheetStore } from '../../core/sheet-store';

const AMOUNT = /^\d+(\.\d{1,2})?$/;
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
            <span data-testid="claim-amount">{{ c.amount }}</span>
            on <span data-testid="claim-date">{{ c.date }}</span>
            <span data-testid="claim-note">{{ c.note }}</span>
            — due <span data-testid="claim-due">{{ c.due }}</span>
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
          </li>
        }
      </ul>
    }
  `,
})
export class Claims {
  private readonly sheets = inject(SheetStore);
  readonly person = input.required<PersonDto>();
  protected readonly amount = signal('');
  protected readonly date = signal('');
  protected readonly note = signal('');
  protected readonly editingId = signal<number | null>(null);
  protected readonly error = signal('');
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

  protected openEditor(c: ClaimDto): void {
    this.editingId.set(c.id);
    this.amount.set(c.amount);
    this.date.set(c.date);
    this.note.set(c.note);
    this.error.set('');
  }

  protected reset(): void {
    this.editingId.set(null);
    this.amount.set('');
    this.date.set('');
    this.note.set('');
    this.error.set('');
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    this.error.set('');
    const claim = { amount: this.amount().trim(), date: this.date().trim(), note: this.note().trim() };
    if (!AMOUNT.test(claim.amount)) {
      this.error.set('The amount must be a number of 0.00 or more, with up to two decimals.');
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
