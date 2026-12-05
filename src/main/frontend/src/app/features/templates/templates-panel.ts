import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { CLAIM_AMOUNT_PATTERN } from '../../core/claims';
import { Session } from '../../core/session';
import { Templates } from '../../core/templates';

// The sheet's claim templates: a form that saves one (replacing one of the same name), and the list of them.
@Component({
  selector: 'app-templates-panel',
  template: `
    <section aria-labelledby="templates-heading">
      <h2 id="templates-heading">Claim templates</h2>
      <form (submit)="submit($event)">
        <label for="template-name">Name</label>
        <input id="template-name" data-testid="template-form-name" [value]="name()"
          (input)="name.set(value($event)); error.set('')" />
        <label for="template-amount">Amount</label>
        <input id="template-amount" inputmode="decimal" data-testid="template-form-amount" [value]="amount()"
          (input)="amount.set(value($event)); error.set('')" />
        <label for="template-note">Note</label>
        <input id="template-note" data-testid="template-form-note" [value]="note()"
          (input)="note.set(value($event)); error.set('')" />
        <button type="submit" data-testid="template-form-submit">Save template</button>
        @if (error()) {
          <p role="alert" data-testid="template-form-error">{{ error() }}</p>
        }
      </form>
      <ul data-testid="template-list">
        @for (t of templates.list(); track t.name) {
          <li [attr.data-testid]="'template-row-' + t.name">
            <span data-testid="template-name">{{ t.name }}</span>:
            <span data-testid="template-amount">{{ t.amount }}</span>
            <span data-testid="template-note">{{ t.note }}</span>
          </li>
        }
      </ul>
    </section>
  `,
})
export class TemplatesPanel {
  protected readonly templates = inject(Templates);
  private readonly session = inject(Session);
  protected readonly name = signal('');
  protected readonly amount = signal('');
  protected readonly note = signal('');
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
    const name = this.name().trim();
    if (!name) {
      this.error.set("A template's name cannot be blank.");
      return;
    }
    const amount = this.amount().trim();
    if (!CLAIM_AMOUNT_PATTERN.test(amount) || amount.startsWith('-')) {
      this.error.set('The amount must be a number with up to two decimals.');
      return;
    }
    this.busy.set(true);
    try {
      await this.templates.save(sheet.id, this.session.user() ?? '', { name, amount, note: this.note() });
      this.name.set('');
      this.amount.set('');
      this.note.set('');
    } catch (err) {
      const msg = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.error.set(msg || 'The template could not be saved.');
    } finally {
      this.busy.set(false);
    }
  }
}
