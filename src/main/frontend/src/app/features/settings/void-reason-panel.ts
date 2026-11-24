import { Component, inject, signal } from '@angular/core';
import { errorMessage } from '../../core/session';
import { VoidReasons } from './void-reasons';

/** The sheet's void reasons: a text entry and an add button, and the list. */
@Component({
  selector: 'app-void-reason-panel',
  template: `
    <section aria-labelledby="void-reasons-heading">
      <h2 id="void-reasons-heading">Void reasons</h2>
      <form (submit)="add($event)" aria-label="Add a void reason">
        <label for="void-reason-text">Reason</label>
        <input id="void-reason-text" data-testid="void-reason-text" [value]="text()" (input)="onText($event)" />
        <button type="submit" data-testid="void-reason-add" [disabled]="busy()">Add reason</button>
        @if (error()) {
          <p role="alert" data-testid="void-reason-error">{{ error() }}</p>
        }
      </form>
      <ul aria-labelledby="void-reasons-heading" data-testid="void-reason-list">
        @for (r of voidReasons.list(); track r.reason) {
          <li [attr.data-testid]="'void-reason-row-' + r.reason">{{ r.reason }}</li>
        }
      </ul>
    </section>
  `,
})
export class VoidReasonPanel {
  protected readonly voidReasons = inject(VoidReasons);
  protected readonly text = signal('');
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  protected onText(e: Event): void {
    this.text.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async add(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const reason = this.text().trim();
    if (!reason) {
      this.error.set('Enter a void reason.');
      return;
    }
    if (this.voidReasons.reasons().includes(reason)) {
      this.error.set(`${reason} is already a void reason.`);
      return;
    }
    this.busy.set(true);
    try {
      await this.voidReasons.add(reason);
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not add the void reason.'));
    } finally {
      this.busy.set(false);
    }
  }
}
