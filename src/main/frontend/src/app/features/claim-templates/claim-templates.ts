import { Component, inject, signal } from '@angular/core';
import { ClaimTemplates } from '../../core/claim-templates';

// The sheet's claim templates: save one (a name, an amount and a note); each person's row adds a claim from one.
@Component({
  selector: 'app-claim-templates',
  template: `
    <section aria-labelledby="claim-templates-heading">
      <h2 id="claim-templates-heading">Claim templates</h2>
      <form aria-label="Save a claim template" (submit)="submit($event)">
        <label for="template-form-name">Template name</label>
        <input id="template-form-name" data-testid="template-form-name" [value]="name()"
          (input)="name.set(inputValue($event)); error.set(null)" />
        <label for="template-form-amount">Amount</label>
        <input id="template-form-amount" data-testid="template-form-amount" inputmode="decimal" [value]="amount()"
          (input)="amount.set(inputValue($event)); error.set(null)" />
        <label for="template-form-note">Note</label>
        <input id="template-form-note" data-testid="template-form-note" [value]="note()"
          (input)="note.set(inputValue($event)); error.set(null)" />
        <button type="submit" data-testid="template-form-submit" [disabled]="busy()">Save template</button>
        @if (error(); as err) {
          <p role="alert" data-testid="template-form-error">{{ err }}</p>
        }
      </form>
      <ul aria-label="Claim templates">
        @for (t of store.templates(); track t.name) {
          <li [attr.data-testid]="'template-row-' + t.name">
            <span data-testid="template-name">{{ t.name }}</span>:
            <span data-testid="template-amount">{{ t.amount }}</span> —
            <span data-testid="template-note">{{ t.note }}</span>
          </li>
        }
      </ul>
    </section>
  `,
})
export class ClaimTemplatesList {
  protected readonly store = inject(ClaimTemplates);
  protected readonly name = signal('');
  protected readonly amount = signal('');
  protected readonly note = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected inputValue(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const name = this.name().trim();
    if (name === '') {
      this.error.set('Enter a template name.');
      return;
    }
    const amount = this.amount().trim();
    if (!/^\d+(\.\d{1,2})?$/.test(amount)) {
      this.error.set('Enter an amount of 0.00 or more, with at most two decimals.');
      return;
    }
    this.busy.set(true);
    try {
      const err = await this.store.save(name, amount, this.note().trim());
      if (err === null) {
        this.name.set('');
        this.amount.set('');
        this.note.set('');
      } else this.error.set(err);
    } finally {
      this.busy.set(false);
    }
  }
}
