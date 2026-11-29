import { Component, inject, signal } from '@angular/core';
import { VoidReasonsStore } from './void-reasons-store';

// The sheet's void reasons: a form that adds one and the list. While the list is not empty, voiding a
// claim needs a reason chosen from it.
@Component({
  selector: 'app-void-reasons',
  template: `
    <section aria-labelledby="void-reasons-heading">
      <h2 id="void-reasons-heading">Void reasons</h2>
      <form (submit)="submit($event)" class="inline" aria-label="Add void reason">
        <label for="void-reason-text">Reason</label>
        <input
          id="void-reason-text"
          data-testid="void-reason-text"
          size="20"
          [value]="text()"
          (input)="text.set($any($event.target).value); error.set(null)"
        />
        <button type="submit" data-testid="void-reason-add" [disabled]="busy()">Add void reason</button>
        @if (error(); as err) {
          <p role="alert" class="error" data-testid="void-reason-error">{{ err }}</p>
        }
      </form>
      <ul aria-label="Void reasons on the sheet">
        @for (r of store.reasons(); track r.reason) {
          <li [attr.data-testid]="'void-reason-row-' + r.reason">{{ r.reason }}</li>
        }
      </ul>
    </section>
  `,
  styles: `
    .inline { display: flex; gap: 0.5rem; align-items: center; flex-wrap: wrap; }
    .error { color: #b00020; margin: 0; }
  `,
})
export class VoidReasons {
  protected readonly store = inject(VoidReasonsStore);
  protected readonly text = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const reason = this.text().trim();
    if (!reason) {
      this.error.set('Enter a void reason.');
      return;
    }
    this.busy.set(true);
    try {
      await this.store.add(reason);
      this.text.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : 'The void reason could not be added.');
    } finally {
      this.busy.set(false);
    }
  }
}
