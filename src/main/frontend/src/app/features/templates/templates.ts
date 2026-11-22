import { HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { SheetService } from '../../core/sheet.service';
import { AMOUNT_PATTERN, toCents } from '../../core/claims.service';
import { TemplatesService } from '../../core/templates.service';

function messageOf(e: unknown): string | null {
  return e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
}

// The sheet's claim templates: a name, an amount and a note. Saving a name again replaces it; a claim
// made from a template copies its amount and note at that moment.
@Component({
  selector: 'app-templates',
  template: `
    <section aria-labelledby="template-heading">
      <h2 id="template-heading">Claim templates</h2>
      <form (submit)="save($event)" aria-labelledby="template-heading">
        <label for="template-form-name">Name</label>
        <input id="template-form-name" data-testid="template-form-name" [value]="name()"
          (input)="name.set(value($event)); error.set(null)" />
        <label for="template-form-amount">Amount</label>
        <input id="template-form-amount" data-testid="template-form-amount" inputmode="decimal" [value]="amount()"
          (input)="amount.set(value($event)); error.set(null)" />
        <label for="template-form-note">Note</label>
        <input id="template-form-note" data-testid="template-form-note" [value]="note()"
          (input)="note.set(value($event)); error.set(null)" />
        <button type="submit" data-testid="template-form-submit">Save template</button>
        @if (error(); as err) {
          <p role="alert" data-testid="template-form-error">{{ err }}</p>
        }
      </form>
      <table aria-label="Claim templates">
        <thead>
          <tr><th scope="col">Name</th><th scope="col">Amount</th><th scope="col">Note</th></tr>
        </thead>
        <tbody>
          @for (t of service.templates(); track t.name) {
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
  private readonly sheets = inject(SheetService);
  protected readonly service = inject(TemplatesService);

  protected readonly name = signal('');
  protected readonly amount = signal('');
  protected readonly note = signal('');
  protected readonly error = signal<string | null>(null);
  private busy = false;

  constructor() {
    effect(() => {
      const sheet = this.sheets.current();
      this.error.set(null);
      if (sheet) {
        this.service.reload(sheet.id).catch(() => this.error.set('The templates could not be loaded.'));
      }
    });
  }

  protected value(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected async save(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.error.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.error.set('Load a sheet first.');
      return;
    }
    const name = this.name().trim();
    const amount = this.amount().trim();
    if (!name) {
      this.error.set('A template needs a name.');
      return;
    }
    if (!amount) {
      this.error.set('Type an amount.');
      return;
    }
    if (!AMOUNT_PATTERN.test(amount)) {
      this.error.set('The amount must be a number with at most two decimals.');
      return;
    }
    if (toCents(amount) < 0) {
      this.error.set('A template amount cannot be negative.');
      return;
    }
    this.busy = true;
    try {
      await this.service.save(sheet.id, user, { name, amount, note: this.note().trim() });
    } catch (e) {
      this.error.set(messageOf(e) ?? 'The template could not be saved.');
    } finally {
      this.busy = false;
    }
  }
}
