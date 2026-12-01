import { HttpErrorResponse } from '@angular/common/http';
import { Component, WritableSignal, effect, inject, signal, untracked } from '@angular/core';
import { Session } from '../../core/session';
import { FigurePipe } from '../../core/locale';
import { AMOUNT_PATTERN } from '../claims/money';
import { Settings } from './settings.service';

/** The sheet's claim templates: a name, an amount and a note; saving a name again replaces it. */
@Component({
  selector: 'app-templates',
  imports: [FigurePipe],
  template: `
    <section aria-labelledby="templates-heading">
      <h2 id="templates-heading">Claim templates</h2>
      <form (submit)="submit($event)" aria-label="Save a claim template">
        <label for="template-form-name">Name</label>
        <input id="template-form-name" data-testid="template-form-name" [value]="name()" (input)="onField($event, name)" />
        <label for="template-form-amount">Amount</label>
        <input
          id="template-form-amount"
          data-testid="template-form-amount"
          inputmode="decimal"
          [value]="amount()"
          (input)="onField($event, amount)"
        />
        <label for="template-form-note">Note</label>
        <input id="template-form-note" data-testid="template-form-note" [value]="note()" (input)="onField($event, note)" />
        <button type="submit" data-testid="template-form-submit" [disabled]="busy()">Save template</button>
        @if (error(); as err) {
          <p role="alert" data-testid="template-form-error">{{ err }}</p>
        }
      </form>
      <ul aria-label="Claim templates">
        @for (t of settings.templates(); track t.name) {
          <li [attr.data-testid]="'template-row-' + t.name">
            <span data-testid="template-name">{{ t.name }}</span>:
            <span data-testid="template-amount">{{ t.amount | fig }}</span>
            — <span data-testid="template-note">{{ t.note }}</span>
          </li>
        }
      </ul>
    </section>
  `,
})
export class TemplatesSection {
  protected readonly settings = inject(Settings);
  private readonly session = inject(Session);
  protected readonly name = signal('');
  protected readonly amount = signal('');
  protected readonly note = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  constructor() {
    // A newly loaded sheet starts with an empty form.
    effect(() => {
      this.session.loads();
      untracked(() => this.clear());
    });
  }

  protected onField(e: Event, field: WritableSignal<string>): void {
    field.set((e.target as HTMLInputElement).value);
    this.error.set(null);
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const name = this.name().trim();
    const amount = this.amount().trim();
    const note = this.note();
    if (!name) {
      this.error.set('Give the template a name.');
      return;
    }
    if (!amount) {
      this.error.set('Type an amount for the template.');
      return;
    }
    if (!AMOUNT_PATTERN.test(amount)) {
      this.error.set('The amount must be a number of 0.00 or more with up to two decimals.');
      return;
    }
    this.busy.set(true);
    try {
      await this.settings.saveTemplate(name, amount, note);
      this.clear();
    } catch (err: unknown) {
      this.error.set(
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : 'The template could not be saved.',
      );
    } finally {
      this.busy.set(false);
    }
  }

  private clear(): void {
    this.name.set('');
    this.amount.set('');
    this.note.set('');
    this.error.set(null);
  }
}
