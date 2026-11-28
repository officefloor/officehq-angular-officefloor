import { Component, inject, signal } from '@angular/core';
import { VoidReasons } from '../../core/void-reasons';

// The sheet's void reasons: while the list is not empty, voiding a claim needs one of them.
@Component({
  selector: 'app-void-reasons',
  template: `
    <section aria-labelledby="void-reasons-heading">
      <h2 id="void-reasons-heading">Void reasons</h2>
      <form aria-label="Add a void reason" (submit)="submit($event)">
        <label for="void-reason-text">Void reason</label>
        <input id="void-reason-text" data-testid="void-reason-text" [value]="text()"
          (input)="text.set(inputValue($event)); error.set(null)" />
        <button type="submit" data-testid="void-reason-add" [disabled]="busy()">Add void reason</button>
        @if (error(); as err) {
          <p role="alert" data-testid="void-reason-error">{{ err }}</p>
        }
      </form>
      <ul aria-label="Void reasons">
        @for (r of store.reasons(); track r) {
          <li [attr.data-testid]="'void-reason-row-' + r">{{ r }}</li>
        }
      </ul>
    </section>
  `,
})
export class VoidReasonsList {
  protected readonly store = inject(VoidReasons);
  protected readonly text = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected inputValue(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const reason = this.text().trim();
    if (reason === '') {
      this.error.set('Enter a void reason.');
      return;
    }
    if (this.store.reasons().includes(reason)) {
      this.error.set('That void reason is already on the list.');
      return;
    }
    this.busy.set(true);
    try {
      const err = await this.store.add(reason);
      if (err === null) this.text.set('');
      else this.error.set(err);
    } finally {
      this.busy.set(false);
    }
  }
}
