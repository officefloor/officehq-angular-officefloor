import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { FigurePipe } from '../../core/figure.pipe';
import { Delegation, Session } from '../../core/session';

// A steward delegates the steward role to a user for a from-date (blank = the sheet's today) to a to-date,
// inclusive: while the sheet's today is inside the range the user acts as a steward.
@Component({
  imports: [FigurePipe],
  selector: 'app-delegations',
  template: `
    <section aria-labelledby="delegations-heading">
      <h2 id="delegations-heading">Delegations</h2>
      <form aria-label="Delegate the steward role" (submit)="save($event)">
        <label for="delegate-user">User name</label>
        <input id="delegate-user" data-testid="delegate-user" [value]="user()"
          (input)="user.set(value($event)); error.set(null)" />
        <label for="delegate-from">From (yyyy-mm-dd; blank = today)</label>
        <input id="delegate-from" data-testid="delegate-from" [value]="from()"
          (input)="from.set(value($event)); error.set(null)" />
        <label for="delegate-to">To (yyyy-mm-dd)</label>
        <input id="delegate-to" data-testid="delegate-to" [value]="to()"
          (input)="to.set(value($event)); error.set(null)" />
        <button type="submit" data-testid="delegate-submit" [disabled]="saving()">Delegate</button>
        @if (error(); as err) {
          <p role="alert" data-testid="delegate-error">{{ err | figure }}</p>
        }
      </form>
      <ul aria-label="Delegations of the steward role">
        @for (d of delegations(); track $index) {
          <li data-testid="delegate-line">
            {{ d.user }} acts as a steward for {{ d.steward }} from {{ d.from }} to {{ d.to }}
          </li>
        } @empty {
          <li>No delegations.</li>
        }
      </ul>
    </section>
  `,
})
export class Delegations {
  private readonly session = inject(Session);
  readonly sheetId = input.required<string>();
  readonly delegations = input.required<Delegation[]>();

  protected readonly user = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly saving = signal(false);

  constructor() {
    // a different sheet clears the form
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.user.set('');
        this.from.set('');
        this.to.set('');
        this.error.set(null);
      });
    });
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async save(e: Event): Promise<void> {
    e.preventDefault();
    if (this.saving()) return;
    this.error.set(null);
    this.saving.set(true);
    try {
      this.error.set(await this.session.delegate(this.user(), this.from(), this.to()));
    } finally {
      this.saving.set(false);
    }
  }
}
