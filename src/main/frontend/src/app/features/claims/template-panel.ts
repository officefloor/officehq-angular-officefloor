import { FigPipe } from '../../core/locale';
import { Component, inject, signal } from '@angular/core';
import { errorMessage } from '../../core/session';
import { Templates } from './templates';

const AMOUNT = /^\d+(\.\d{1,2})?$/;

/** The sheet's claim templates: a form that saves one (by name) and the list. */
@Component({
  selector: 'app-template-panel',
  imports: [FigPipe],
  template: `
    <section aria-labelledby="templates-heading">
      <h2 id="templates-heading">Claim templates</h2>
      <form (submit)="save($event)" aria-label="Save a claim template">
        <label>
          Name
          <input data-testid="template-form-name" [value]="name()" (input)="name.set(value($event)); error.set('')" />
        </label>
        <label>
          Amount
          <input
            data-testid="template-form-amount"
            inputmode="decimal"
            [value]="amount()"
            (input)="amount.set(value($event)); error.set('')"
          />
        </label>
        <label>
          Note
          <input data-testid="template-form-note" [value]="note()" (input)="note.set(value($event)); error.set('')" />
        </label>
        <button type="submit" data-testid="template-form-submit" [disabled]="busy()">Save template</button>
        @if (error()) {
          <p role="alert" data-testid="template-form-error">{{ error() }}</p>
        }
      </form>
      <table aria-labelledby="templates-heading">
        <thead>
          <tr><th scope="col">Name</th><th scope="col">Amount</th><th scope="col">Note</th></tr>
        </thead>
        <tbody>
          @for (t of templates.list(); track t.name) {
            <tr [attr.data-testid]="'template-row-' + t.name">
              <td data-testid="template-name">{{ t.name }}</td>
              <td data-testid="template-amount">{{ (t.amount) | fig }}</td>
              <td data-testid="template-note">{{ t.note }}</td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
})
export class TemplatePanel {
  protected readonly templates = inject(Templates);
  protected readonly name = signal('');
  protected readonly amount = signal('');
  protected readonly note = signal('');
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async save(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const name = this.name().trim();
    const amount = this.amount().trim();
    if (!name) {
      this.error.set('Enter a template name.');
      return;
    }
    if (!amount) {
      this.error.set('Enter an amount.');
      return;
    }
    if (!AMOUNT.test(amount)) {
      this.error.set(amount.startsWith('-')
        ? 'A negative amount is a correction; name the settled claim it corrects.'
        : 'Enter an amount with up to two decimals.');
      return;
    }
    this.busy.set(true);
    try {
      await this.templates.save({ name, amount, note: this.note().trim() });
      this.name.set('');
      this.amount.set('');
      this.note.set('');
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not save the template.'));
    } finally {
      this.busy.set(false);
    }
  }
}
