import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, input, signal } from '@angular/core';
import { AMOUNT_PATTERN, Claim, Claims, cents, money } from '../../core/claims';
import { Grade } from '../../core/people';
import { Rates } from '../../core/rates';
import { Session } from '../../core/session';

// One person's claims: a form that adds a claim or edits the one opened, and the list, newest first.
@Component({
  selector: 'app-person-claims',
  template: `
    <form (submit)="submit($event)" [attr.aria-label]="'Claim for ' + personName()">
      <label [for]="'claim-amount-' + personId()">Amount</label>
      <input
        [id]="'claim-amount-' + personId()"
        inputmode="decimal"
        data-testid="claim-form-amount"
        [value]="amount()"
        (input)="amount.set(value($event)); error.set('')"
      />
      <label [for]="'claim-date-' + personId()">Date</label>
      <input
        [id]="'claim-date-' + personId()"
        type="date"
        data-testid="claim-form-date"
        [value]="date()"
        (input)="date.set(value($event)); error.set('')"
      />
      <label [for]="'claim-note-' + personId()">Note</label>
      <input
        [id]="'claim-note-' + personId()"
        data-testid="claim-form-note"
        [value]="note()"
        (input)="note.set(value($event)); error.set('')"
      />
      <button type="submit" data-testid="claim-form-submit">
        {{ editing() ? 'Save claim' : 'Add claim' }}
      </button>
      @if (editing()) {
        <button type="button" data-testid="claim-form-cancel" (click)="reset()">Cancel</button>
      }
    </form>
    @if (error()) {
      <p role="alert" data-testid="claim-form-error">{{ error() }}</p>
    }
    <ul data-testid="claim-list">
      @for (c of claims(); track c.id) {
        <li [attr.data-testid]="'claim-row-' + c.id">
          <span data-testid="claim-amount">{{ c.amount }}</span>
          on <span data-testid="claim-date">{{ c.date }}</span>
          <span data-testid="claim-note">{{ c.note }}</span>
          — due <span data-testid="claim-due">{{ due(c) }}</span>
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
        </li>
      }
    </ul>
  `,
})
export class PersonClaims {
  readonly personId = input.required<string>();
  readonly personName = input.required<string>();
  readonly grade = input.required<Grade>();

  private readonly store = inject(Claims);
  private readonly session = inject(Session);
  private readonly rates = inject(Rates);

  protected readonly claims = computed(() => this.store.list().filter((c) => c.personId === this.personId()));
  protected readonly amount = signal('');
  protected readonly date = signal('');
  protected readonly note = signal('');
  protected readonly editing = signal<string | null>(null);
  protected readonly error = signal('');

  /** The claim's due at its person's grade's rate, or n/a when the grade has no rate. */
  protected due(c: Claim): string {
    const d = this.rates.due(cents(c.amount), this.grade());
    return d === null ? 'n/a' : money(d);
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected open(c: Claim): void {
    this.editing.set(c.id);
    this.amount.set(c.amount);
    this.date.set(c.date);
    this.note.set(c.note);
    this.error.set('');
  }

  protected reset(): void {
    this.editing.set(null);
    this.amount.set('');
    this.date.set('');
    this.note.set('');
    this.error.set('');
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    this.error.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    if (!AMOUNT_PATTERN.test(this.amount().trim())) {
      this.error.set('The amount must be a number of 0.00 or more, with up to two decimals.');
      return;
    }
    const fields = { amount: this.amount().trim(), date: this.date().trim(), note: this.note() };
    const user = this.session.user() ?? '';
    const id = this.editing();
    try {
      if (id) await this.store.edit(sheet.id, user, id, fields);
      else await this.store.add(sheet.id, user, this.personId(), fields);
      this.reset();
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.error.set(reason || (id ? 'The claim could not be saved.' : 'The claim could not be added.'));
    }
  }
}
