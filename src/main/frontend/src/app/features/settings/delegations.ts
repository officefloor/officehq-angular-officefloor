import { HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { SheetService } from '../../core/sheet.service';
import { DATE_PATTERN, SettingsService } from '../../core/settings.service';

function messageOf(e: unknown): string | null {
  return e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
}

// A steward delegates the steward role to a user for an inclusive from/to range of the sheet's today,
// and the delegations made on the loaded sheet are listed in the order made. The store refuses anyone
// but a steward, and a to-date before the from-date.
@Component({
  selector: 'app-delegations',
  template: `
    <h3 id="delegate-heading">Delegate the steward role</h3>
    <form (submit)="delegate($event)" aria-labelledby="delegate-heading">
      <label for="delegate-user">User name</label>
      <input
        id="delegate-user"
        data-testid="delegate-user"
        [value]="user()"
        (input)="user.set(value($event)); error.set(null)"
      />
      <label for="delegate-from">From (yyyy-mm-dd; blank: the sheet's today)</label>
      <input
        id="delegate-from"
        data-testid="delegate-from"
        placeholder="yyyy-mm-dd"
        [value]="from()"
        (input)="from.set(value($event)); error.set(null)"
      />
      <label for="delegate-to">To (yyyy-mm-dd, inclusive; blank: the from-date)</label>
      <input
        id="delegate-to"
        data-testid="delegate-to"
        placeholder="yyyy-mm-dd"
        [value]="to()"
        (input)="to.set(value($event)); error.set(null)"
      />
      <button type="submit" data-testid="delegate-submit">Delegate</button>
    </form>
    @if (error(); as err) {
      <p role="alert" data-testid="delegate-error">{{ err }}</p>
    }
    <ul data-testid="delegate-list" aria-label="Delegations of the steward role">
      @for (d of service.delegations(); track $index) {
        <li data-testid="delegate-line">{{ d.delegator }} delegated to {{ d.user }} from {{ d.from }} to {{ d.to }}</li>
      }
    </ul>
  `,
})
export class Delegations {
  private readonly session = inject(Session);
  private readonly sheets = inject(SheetService);
  protected readonly service = inject(SettingsService);

  protected readonly user = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal<string | null>(null);
  private busy = false;

  constructor() {
    effect(() => {
      this.sheets.current();
      this.error.set(null);
    });
  }

  protected value(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected async delegate(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.error.set(null);
    const sheet = this.sheets.current();
    const actor = this.session.user();
    if (!sheet || !actor) {
      this.error.set('Load a sheet first.');
      return;
    }
    const name = this.user().trim();
    if (!name) {
      this.error.set('Type a user name.');
      return;
    }
    const from = this.from().trim();
    const to = this.to().trim();
    if ((from && !DATE_PATTERN.test(from)) || (to && !DATE_PATTERN.test(to))) {
      this.error.set('A date must be yyyy-mm-dd.');
      return;
    }
    if (from && to && to < from) {
      this.error.set('The to-date cannot be before the from-date.');
      return;
    }
    this.busy = true;
    try {
      await this.service.delegate(sheet.id, actor, name, from, to);
      this.user.set('');
      this.from.set('');
      this.to.set('');
    } catch (e) {
      this.error.set(messageOf(e) ?? 'The steward role could not be delegated.');
    } finally {
      this.busy = false;
    }
  }
}
