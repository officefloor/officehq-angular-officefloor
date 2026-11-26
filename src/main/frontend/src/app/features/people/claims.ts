import { Component, inject, input, signal } from '@angular/core';
import { Claim, Person, Session } from '../../core/session';

// A person's claims, newest first, and the one form that adds a claim or saves the claim whose
// editor is open.
@Component({
  selector: 'app-claims',
  template: `
    <form
      [attr.aria-label]="(editingId() === null ? 'Add claim for ' : 'Edit claim for ') + person().name"
      (submit)="submit($event)"
    >
      <label [for]="fieldId('amount')">Amount</label>
      <input
        [id]="fieldId('amount')"
        data-testid="claim-form-amount"
        inputmode="decimal"
        [value]="amount()"
        (input)="amount.set(value($event)); error.set(null)"
      />
      <label [for]="fieldId('date')">Date</label>
      <input
        [id]="fieldId('date')"
        type="date"
        data-testid="claim-form-date"
        [value]="date()"
        (input)="date.set(value($event)); error.set(null)"
      />
      <label [for]="fieldId('note')">Note</label>
      <input
        [id]="fieldId('note')"
        data-testid="claim-form-note"
        [value]="note()"
        (input)="note.set(value($event)); error.set(null)"
      />
      <button type="submit" data-testid="claim-form-submit" [disabled]="saving()">
        {{ editingId() === null ? 'Add claim' : 'Save claim' }}
      </button>
      @if (error(); as err) {
        <p role="alert" data-testid="claim-form-error">{{ err }}</p>
      }
    </form>

    @if (person().claims.length > 0) {
      <ul [attr.aria-label]="'Claims of ' + person().name">
        @for (c of person().claims; track c.id) {
          <li [attr.data-testid]="'claim-row-' + c.id">
            <span data-testid="claim-amount">{{ c.amount }}</span>
            —
            <span data-testid="claim-date">{{ c.date }}</span>
            —
            <span data-testid="claim-note">{{ c.note }}</span>
            — due
            <span data-testid="claim-due">{{ c.due ?? 'n/a' }}</span>
            @if (editingId() === c.id) {
              <button type="button" data-testid="claim-cancel" (click)="reset()">Cancel</button>
            } @else {
              <button
                type="button"
                data-testid="claim-edit"
                [attr.aria-label]="'Edit claim of ' + c.amount + ' on ' + c.date"
                (click)="edit(c)"
              >
                Edit
              </button>
            }
          </li>
        }
      </ul>
    }
  `,
})
export class Claims {
  private readonly session = inject(Session);
  readonly person = input.required<Person>();

  protected readonly amount = signal('');
  protected readonly date = signal('');
  protected readonly note = signal('');
  protected readonly editingId = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly saving = signal(false);

  protected fieldId(field: string): string {
    return `claim-form-${field}-${this.person().id}`;
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected edit(c: Claim): void {
    this.editingId.set(c.id);
    this.amount.set(c.amount);
    this.date.set(c.date);
    this.note.set(c.note);
    this.error.set(null);
  }

  protected reset(): void {
    this.editingId.set(null);
    this.amount.set('');
    this.date.set('');
    this.note.set('');
    this.error.set(null);
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.saving()) return;
    this.error.set(null);
    this.saving.set(true);
    try {
      const id = this.editingId();
      const input = { amount: this.amount(), date: this.date(), note: this.note() };
      const err =
        id === null
          ? await this.session.addClaim(this.person().id, input)
          : await this.session.updateClaim(id, input);
      if (err) this.error.set(err);
      else this.reset();
    } finally {
      this.saving.set(false);
    }
  }
}
