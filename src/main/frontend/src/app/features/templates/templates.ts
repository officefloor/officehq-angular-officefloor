import { Component, effect, inject, signal } from '@angular/core';
import { Session, errorText } from '../../core/session';
import { validAmount } from '../claims/claims-api';
import { ClaimTemplates } from './templates-api';

// The sheet's claim templates and a form to save one (saving a name again replaces it).
@Component({
  selector: 'app-templates',
  template: `
    <section aria-labelledby="templates-heading">
      <h2 id="templates-heading">Claim templates</h2>
      <form data-testid="template-form" (submit)="submit($event)">
        <label for="template-form-name">Template name</label>
        <input id="template-form-name" data-testid="template-form-name" [value]="name()"
          (input)="name.set(asValue($event)); error.set(null)" />
        <label for="template-form-amount">Amount</label>
        <input id="template-form-amount" data-testid="template-form-amount" inputmode="decimal" [value]="amount()"
          (input)="amount.set(asValue($event)); error.set(null)" />
        <label for="template-form-note">Note</label>
        <input id="template-form-note" data-testid="template-form-note" [value]="note()"
          (input)="note.set(asValue($event)); error.set(null)" />
        <button type="submit" data-testid="template-form-submit">Save template</button>
        @if (error(); as err) {
          <p role="alert" data-testid="template-form-error">{{ err }}</p>
        }
      </form>
      <table data-testid="template-list">
        <thead>
          <tr><th scope="col">Name</th><th scope="col">Amount</th><th scope="col">Note</th></tr>
        </thead>
        <tbody>
          @for (t of templates.list(); track t.name) {
            <tr [attr.data-testid]="'template-row-' + t.name">
              <td data-testid="template-name">{{ t.name }}</td>
              <td data-testid="template-amount">{{ t.amount }}</td>
              <td data-testid="template-note">{{ t.note }}</td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
})
export class Templates {
  private readonly session = inject(Session);
  protected readonly templates = inject(ClaimTemplates);

  protected readonly name = signal('');
  protected readonly amount = signal('');
  protected readonly note = signal('');
  protected readonly error = signal<string | null>(null);
  /** A save is waiting for its answer: a second submit is ignored until it comes. */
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
    if (!validAmount(amount)) {
      this.error.set('Enter an amount with up to two decimals (negative for a correction).');
      return;
    }
    if (Number(amount) < 0) {
      this.error.set('A negative amount is a correction: enter the number of the settled claim it corrects.');
      return;
    }
    this.busy = true;
    this.templates.save(sheet, { name, amount, note: this.note() }).subscribe({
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
