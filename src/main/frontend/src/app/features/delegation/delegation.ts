import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

/** A delegation of the steward role: to a user, by a steward, from a date to a date (yyyy-mm-dd), inclusive. */
interface DelegationLine {
  id: number;
  user: string;
  by: string;
  from: string;
  to: string;
}

const DATE = /^\d{4}-\d{2}-\d{2}$/;

function errorText(err: unknown, fallback: string): string {
  return err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== '' ? err.error : fallback;
}

// A steward delegates the steward role to a user for a from-date to a to-date, inclusive (by the sheet's today).
@Component({
  selector: 'app-delegation',
  template: `
    <section aria-labelledby="delegation-heading">
      <h2 id="delegation-heading">Delegate the steward role</h2>
      <form aria-label="Delegate the steward role" (submit)="submit($event)">
        <label for="delegate-user">User name</label>
        <input id="delegate-user" data-testid="delegate-user" [value]="user()"
          (input)="user.set(inputValue($event)); error.set(null)" />
        <label for="delegate-from">From (yyyy-mm-dd; blank: today)</label>
        <input id="delegate-from" data-testid="delegate-from" [value]="from()"
          (input)="from.set(inputValue($event)); error.set(null)" />
        <label for="delegate-to">To (yyyy-mm-dd)</label>
        <input id="delegate-to" data-testid="delegate-to" [value]="to()"
          (input)="to.set(inputValue($event)); error.set(null)" />
        <button type="submit" data-testid="delegate-submit" [disabled]="busy()">Delegate</button>
        @if (error(); as err) {
          <p role="alert" data-testid="delegate-error">{{ err }}</p>
        }
      </form>
      <ul aria-label="Delegations">
        @for (d of lines(); track d.id) {
          <li data-testid="delegate-line">{{ d.user }} acts as a steward for {{ d.by }} from {{ d.from }} to {{ d.to }}</li>
        }
      </ul>
    </section>
  `,
})
export class Delegation {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  protected readonly lines = signal<DelegationLine[]>([]);
  protected readonly user = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  private fetches = 0;

  constructor() {
    // Re-read the delegations whenever a sheet is (re-)loaded.
    effect(() => {
      const sheet = this.session.sheet();
      this.session.loads();
      untracked(() => {
        this.lines.set([]);
        this.error.set(null);
        if (sheet !== null) void this.fetch(sheet);
      });
    });
  }

  protected inputValue(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  private url(sheet: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}`;
  }

  private async fetch(sheet: string): Promise<void> {
    const n = ++this.fetches;
    try {
      const s = await firstValueFrom(this.http.get<{ delegations: DelegationLine[] }>(`${this.url(sheet)}/settings`));
      if (n === this.fetches && this.session.sheet() === sheet) this.lines.set(s.delegations ?? []);
    } catch {
      // stays as it is; the next load re-reads it
    }
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.error.set('Load a sheet first.');
      return;
    }
    const user = this.user().trim();
    const from = this.from().trim();
    const to = this.to().trim();
    if (user === '' || /\s/.test(user)) {
      this.error.set('Enter a user name (no spaces).');
      return;
    }
    if (from !== '' && !DATE.test(from)) {
      this.error.set('Enter the from-date as yyyy-mm-dd.');
      return;
    }
    if (!DATE.test(to)) {
      this.error.set('Enter the to-date as yyyy-mm-dd.');
      return;
    }
    this.busy.set(true);
    try {
      const list = await firstValueFrom(
        this.http.post<DelegationLine[]>(`${this.url(sheet)}/delegations`, { by, user, from, to }),
      );
      this.fetches++;
      if (this.session.sheet() === sheet) this.lines.set(list);
      this.user.set('');
      this.from.set('');
      this.to.set('');
    } catch (err) {
      this.error.set(errorText(err, 'The steward role could not be delegated.'));
    } finally {
      this.busy.set(false);
    }
  }
}
