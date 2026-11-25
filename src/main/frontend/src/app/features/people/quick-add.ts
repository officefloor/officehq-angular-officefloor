import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session, errorMessage } from '../../core/session';
import { Claim, Claims } from '../claims/claims';
import { People, Person } from './people';

interface QuickAdded {
  person: Person;
  personAdded: boolean;
  claim: Claim;
}

/** Quick-add: a name and an amount make a DRAFT claim dated the sheet's today for the named
 *  person, who is first added with grade A when the name is not on the sheet. */
@Component({
  selector: 'app-quick-add',
  template: `
    <form (submit)="submit($event)" aria-label="Quick add claim">
      <label for="quick-name">Name</label>
      <input id="quick-name" data-testid="quick-name" [value]="name()" (input)="onName($event)" />
      <label for="quick-amount">Amount</label>
      <input
        id="quick-amount"
        data-testid="quick-amount"
        inputmode="decimal"
        [value]="amount()"
        (input)="onAmount($event)"
      />
      <button type="submit" data-testid="quick-submit" [disabled]="busy()">Quick add</button>
      @if (error()) {
        <p role="alert" data-testid="quick-error">{{ error() }}</p>
      }
    </form>
  `,
})
export class QuickAdd {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly people = inject(People);
  private readonly claims = inject(Claims);
  protected readonly name = signal('');
  protected readonly amount = signal('');
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  protected onName(e: Event): void {
    this.name.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected onAmount(e: Event): void {
    this.amount.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.error.set('Load the sheet first.');
      return;
    }
    this.busy.set(true);
    try {
      const r = await firstValueFrom(
        this.http.post<QuickAdded>(`/api/sheets/${encodeURIComponent(sheet)}/quick-add`, {
          name: this.name(),
          amount: this.amount(),
          user: this.session.user() ?? '',
        }),
      );
      this.people.stored(sheet, r.person, r.personAdded);
      this.claims.added(sheet, r.claim);
      this.name.set('');
      this.amount.set('');
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not quick-add the claim.'));
    } finally {
      this.busy.set(false);
    }
  }
}
