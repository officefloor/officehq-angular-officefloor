import { Component, effect, inject, signal } from '@angular/core';
import { Session, errorText } from '../../core/session';
import { VoidReasons } from './void-reasons-api';

// The sheet's void reasons and an entry to add one. While the list is not empty a void needs one of them.
@Component({
  selector: 'app-void-reasons',
  template: `
    <section aria-labelledby="void-reasons-heading">
      <h2 id="void-reasons-heading">Void reasons</h2>
      <form data-testid="void-reason-form" (submit)="submit($event)">
        <label for="void-reason-text">Void reason</label>
        <input
          id="void-reason-text"
          data-testid="void-reason-text"
          [value]="text()"
          (input)="text.set(asValue($event)); error.set(null)"
        />
        <button type="submit" data-testid="void-reason-add">Add void reason</button>
        @if (error(); as err) {
          <p role="alert" data-testid="void-reason-error">{{ err }}</p>
        }
      </form>
      <ul data-testid="void-reason-list">
        @for (r of reasons.list(); track r.reason) {
          <li [attr.data-testid]="'void-reason-row-' + r.reason">{{ r.reason }}</li>
        }
      </ul>
    </section>
  `,
})
export class VoidReasonsList {
  private readonly session = inject(Session);
  protected readonly reasons = inject(VoidReasons);

  protected readonly text = signal('');
  protected readonly error = signal<string | null>(null);
  /** An add is waiting for its answer: a second submit is ignored until it comes. */
  private busy = false;

  constructor() {
    effect(() => {
      this.session.loads();
      this.session.sheetId();
      this.error.set(null);
    });
  }

  protected asValue(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected submit(event: Event): void {
    event.preventDefault();
    if (this.busy) return;
    this.error.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.error.set('Load a sheet first.');
      return;
    }
    const reason = this.text().trim();
    if (!reason) {
      this.error.set('Enter a void reason.');
      return;
    }
    if (this.reasons.list().some((r) => r.reason === reason)) {
      this.error.set(`"${reason}" is already a void reason.`);
      return;
    }
    this.busy = true;
    this.reasons.add(sheet, reason).subscribe({
      next: () => {
        this.busy = false;
      },
      error: (e: unknown) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        this.error.set(errorText(e));
      },
    });
  }
}
