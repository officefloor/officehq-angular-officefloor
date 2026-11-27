import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, inject, input, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

export interface Claim {
  id: number;
  personId: number;
  /** Two decimals, e.g. "13.50". */
  amount: string;
  /** yyyy-mm-dd. */
  date: string;
  note: string;
}

/** An amount ("13.5", "2.50") in whole cents, so sums never drift. */
export function cents(amount: string): number {
  const [whole, frac = ''] = amount.trim().split('.');
  return Number(whole || '0') * 100 + Number((frac + '00').slice(0, 2));
}

/** Cents shown with two decimals. */
export function money(c: number): string {
  return `${Math.floor(c / 100)}.${String(c % 100).padStart(2, '0')}`;
}

/**
 * What is due on an amount of `c` cents at a percent rate ("12.50"), rounded half up to two
 * decimals; "n/a" when there is no rate. Whole-number math (cents × basis points), so it never drifts.
 */
export function dueCents(c: number, pct: string | null): number | null {
  if (pct === null) return null;
  return Math.floor((c * cents(pct) + 5000) / 10000);
}

/** Due cents shown with two decimals, or "n/a" when there is no rate. */
export function dueText(d: number | null): string {
  return d === null ? 'n/a' : money(d);
}

// One person's claims: a form to add (or edit) a claim, and the claims listed newest first.
@Component({
  selector: 'app-claims',
  template: `
    <form [attr.aria-label]="'Claim for ' + personName()" (submit)="submit($event)">
      <label [for]="'claim-amount-' + personId()">Amount</label>
      <input
        [id]="'claim-amount-' + personId()"
        data-testid="claim-form-amount"
        inputmode="decimal"
        [value]="amount()"
        (input)="amount.set(inputValue($event)); error.set(null)"
      />
      <label [for]="'claim-date-' + personId()">Date</label>
      <input
        [id]="'claim-date-' + personId()"
        type="date"
        data-testid="claim-form-date"
        [value]="date()"
        (input)="date.set(inputValue($event)); error.set(null)"
      />
      <label [for]="'claim-note-' + personId()">Note</label>
      <input
        [id]="'claim-note-' + personId()"
        data-testid="claim-form-note"
        [value]="note()"
        (input)="note.set(inputValue($event)); error.set(null)"
      />
      <button type="submit" data-testid="claim-form-submit" [disabled]="busy()">
        {{ editingId() === null ? 'Add claim' : 'Save claim' }}
      </button>
      @if (error(); as err) {
        <p role="alert" data-testid="claim-form-error">{{ err }}</p>
      }
    </form>
    <ul [attr.aria-label]="'Claims of ' + personName()">
      @for (c of claims(); track c.id) {
        <li [attr.data-testid]="'claim-row-' + c.id">
          <span data-testid="claim-amount">{{ c.amount }}</span>
          on <span data-testid="claim-date">{{ c.date }}</span>
          — due <span data-testid="claim-due">{{ due(c) }}</span>
          <span data-testid="claim-note">{{ c.note }}</span>
          <button type="button" data-testid="claim-edit" [attr.aria-label]="'Edit claim ' + c.id" (click)="edit(c)">
            Edit
          </button>
          @if (editingId() === c.id) {
            <button type="button" data-testid="claim-cancel" (click)="reset()">Cancel</button>
          }
        </li>
      }
    </ul>
  `,
})
export class Claims {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  readonly personId = input.required<number>();
  readonly personName = input.required<string>();
  /** This person's claims, newest first. */
  readonly claims = input.required<Claim[]>();
  /** The rate for this person's grade ("12.50"), or null when the grade has none. */
  readonly rate = input<string | null>(null);
  /** A claim was added or saved. */
  readonly saved = output<Claim>();

  protected readonly amount = signal('');
  protected readonly date = signal('');
  protected readonly note = signal('');
  protected readonly editingId = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected inputValue(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected due(c: Claim): string {
    return dueText(dueCents(cents(c.amount), this.rate()));
  }

  protected edit(c: Claim): void {
    this.error.set(null);
    this.editingId.set(c.id);
    this.amount.set(c.amount);
    this.date.set(c.date);
    this.note.set(c.note);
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
    this.error.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.error.set('Load a sheet first.');
      return;
    }
    const amount = this.amount().trim();
    if (!/^\d+(\.\d{1,2})?$/.test(amount)) {
      this.error.set('Enter an amount of 0.00 or more, with at most two decimals.');
      return;
    }
    const body = { by, personId: this.personId(), amount, date: this.date().trim(), note: this.note().trim() };
    const id = this.editingId();
    const url = `/api/sheets/${encodeURIComponent(sheet)}/claims`;
    this.busy.set(true);
    try {
      const c =
        id === null
          ? await firstValueFrom(this.http.post<Claim>(url, body))
          : await firstValueFrom(this.http.put<Claim>(`${url}/${id}`, body));
      this.reset();
      this.saved.emit(c);
    } catch (err) {
      this.error.set(
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
          ? err.error
          : 'The claim could not be saved.',
      );
    } finally {
      this.busy.set(false);
    }
  }
}
