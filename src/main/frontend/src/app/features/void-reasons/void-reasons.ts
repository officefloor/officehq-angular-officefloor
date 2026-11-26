import { Component, computed, inject, signal } from '@angular/core';
import { Session } from '../../core/session';

// The sheet's void reasons and the entry that adds one. While the list is not empty, a void needs one of them.
@Component({
  selector: 'app-void-reasons',
  template: `
    <section aria-labelledby="void-reasons-heading">
      <h2 id="void-reasons-heading">Void reasons</h2>
      <form (submit)="save($event)" aria-label="Add void reason">
        <label for="void-reason-text">Reason</label>
        <input
          id="void-reason-text"
          type="text"
          data-testid="void-reason-text"
          [value]="reason()"
          (input)="reason.set($any($event.target).value); error.set(null)"
        />
        <button type="submit" data-testid="void-reason-add">Add void reason</button>
        @if (error(); as err) {
          <p role="alert" data-testid="void-reason-error">{{ err }}</p>
        }
      </form>
      <ul aria-label="All void reasons">
        @for (r of reasons(); track r) {
          <li [attr.data-testid]="'void-reason-row-' + r">{{ r }}</li>
        }
      </ul>
    </section>
  `,
})
export class VoidReasons {
  private readonly session = inject(Session);
  protected readonly reasons = computed(() => this.session.sheet()?.voidReasons ?? []);
  protected readonly reason = signal('');
  protected readonly error = signal<string | null>(null);
  /** A submit is waiting for its answer; a second submit meanwhile is ignored. */
  private busy = false;

  protected async save(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.busy = true;
    this.error.set(null);
    try {
      await this.session.addVoidReason(this.reason());
      this.reason.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.busy = false;
    }
  }
}
