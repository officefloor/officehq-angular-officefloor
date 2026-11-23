import { Component, WritableSignal, computed, effect, inject, signal, untracked } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { SheetStore } from '../../core/sheet-store';

const DATE = /^\d{4}-\d{2}-\d{2}$/;

/** The reason a 400 gave, or `fallback`. */
function reasonOf(err: unknown, fallback: string): string {
  const reason =
    err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' ? err.error : '';
  return reason || fallback;
}

// The sheet's delegations of the steward role, and a form with which a steward delegates it to a user
// from a from-date to a to-date, inclusive, by the sheet's today (blank from: the sheet's today; blank
// to: the from-date). While the sheet's today is inside the range the user acts as a steward.
@Component({
  selector: 'app-delegations',
  template: `
    <section aria-label="Delegations">
      <h2>Delegations</h2>
      <ul>
        @for (d of delegations(); track d.id) {
          <li data-testid="delegate-line">
            <span data-testid="delegate-line-user">{{ d.user }}</span> acts as steward for
            <span data-testid="delegate-line-by">{{ d.by }}</span> from
            <span data-testid="delegate-line-from">{{ d.from }}</span> to
            <span data-testid="delegate-line-to">{{ d.to }}</span>
          </li>
        } @empty {
          <li>No delegations.</li>
        }
      </ul>
      <form (submit)="save($event)" aria-label="Delegate steward role">
        <label for="delegate-user">User</label>
        <input id="delegate-user" data-testid="delegate-user" [value]="user()" (input)="onInput(user, $event)" />
        <label for="delegate-from">From (yyyy-mm-dd; blank: today)</label>
        <input id="delegate-from" data-testid="delegate-from" [value]="from()" (input)="onInput(from, $event)" />
        <label for="delegate-to">To (yyyy-mm-dd; blank: the from-date)</label>
        <input id="delegate-to" data-testid="delegate-to" [value]="to()" (input)="onInput(to, $event)" />
        <button type="submit" data-testid="delegate-submit">Delegate</button>
        @if (error()) {
          <p role="alert" data-testid="delegate-error">{{ error() }}</p>
        }
      </form>
    </section>
  `,
})
export class Delegations {
  private readonly sheets = inject(SheetStore);
  protected readonly delegations = computed(() => this.sheets.current()?.delegations ?? []);
  protected readonly user = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal('');
  private readonly sheetId = computed(() => this.sheets.current()?.id ?? '');
  private busy = false;

  constructor() {
    // A different sheet empties the form.
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.user.set('');
        this.from.set('');
        this.to.set('');
        this.error.set('');
      });
    });
  }

  protected onInput(field: WritableSignal<string>, e: Event): void {
    field.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async save(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy) return;
    this.busy = true;
    try {
      this.error.set('');
      const user = this.user().trim();
      const from = this.from().trim();
      const to = this.to().trim();
      if (user === '') {
        this.error.set('Give the user name the steward role is delegated to.');
        return;
      }
      if ((from !== '' && !DATE.test(from)) || (to !== '' && !DATE.test(to))) {
        this.error.set('The dates must be real dates (yyyy-mm-dd).');
        return;
      }
      try {
        await this.sheets.delegate(user, from, to);
        this.user.set('');
        this.from.set('');
        this.to.set('');
      } catch (err) {
        this.error.set(reasonOf(err, 'The steward role could not be delegated.'));
      }
    } finally {
      this.busy = false;
    }
  }
}
