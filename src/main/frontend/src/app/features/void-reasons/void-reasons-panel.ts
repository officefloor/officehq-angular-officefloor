import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { VoidReasons } from '../../core/void-reasons';

// The sheet's void reasons: a text entry that adds one, and the list of them in the order added.
@Component({
  selector: 'app-void-reasons-panel',
  template: `
    <section aria-labelledby="void-reasons-heading">
      <h2 id="void-reasons-heading">Void reasons</h2>
      <form (submit)="submit($event)">
        <label for="void-reason-text">Void reason</label>
        <input
          id="void-reason-text"
          data-testid="void-reason-text"
          [value]="text()"
          (input)="text.set(value($event)); error.set('')"
        />
        <button type="submit" data-testid="void-reason-add">Add void reason</button>
        @if (error()) {
          <p role="alert" data-testid="void-reason-error">{{ error() }}</p>
        }
      </form>
      <ul data-testid="void-reason-list">
        @for (r of reasons.list(); track r) {
          <li [attr.data-testid]="'void-reason-row-' + r">{{ r }}</li>
        }
      </ul>
    </section>
  `,
})
export class VoidReasonsPanel {
  protected readonly reasons = inject(VoidReasons);
  private readonly session = inject(Session);
  protected readonly text = signal('');
  protected readonly error = signal('');
  /** A submit is waiting for its answer; another submit meanwhile is ignored. */
  protected readonly busy = signal(false);

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const reason = this.text().trim();
    if (!reason) {
      this.error.set('A void reason cannot be blank.');
      return;
    }
    if (this.reasons.list().includes(reason)) {
      this.error.set(`"${reason}" is already a void reason on the sheet.`);
      return;
    }
    this.busy.set(true);
    try {
      await this.reasons.add(sheet.id, this.session.user() ?? '', reason);
      this.text.set('');
    } catch (err) {
      const msg = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.error.set(msg || 'The void reason could not be added.');
    } finally {
      this.busy.set(false);
    }
  }
}
