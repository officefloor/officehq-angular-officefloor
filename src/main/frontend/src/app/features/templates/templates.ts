import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { SheetStore } from '../../core/sheet-store';

const AMOUNT = /^-?\d+(\.\d{1,2})?$/;

/** The reason a 400 gave, or `fallback`. */
function reasonOf(err: unknown, fallback: string): string {
  const reason =
    err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' ? err.error : '';
  return reason || fallback;
}

// The sheet's claim templates, and a form that saves one (a name saved again replaces its template).
// Each person's row adds a claim from a template.
@Component({
  selector: 'app-templates',
  template: `
    <section aria-label="Claim templates">
      <h2>Claim templates</h2>
      <ul>
        @for (t of templates(); track t.name) {
          <li [attr.data-testid]="'template-row-' + t.name">
            <span data-testid="template-name">{{ t.name }}</span>:
            <span data-testid="template-amount">{{ t.amount }}</span>
            <span data-testid="template-note">{{ t.note }}</span>
          </li>
        } @empty {
          <li>No claim templates.</li>
        }
      </ul>
      <form (submit)="save($event)" aria-label="Save claim template">
        <label for="template-form-name">Name</label>
        <input id="template-form-name" data-testid="template-form-name" [value]="name()" (input)="onField(name, $event)" />
        <label for="template-form-amount">Amount</label>
        <input
          id="template-form-amount"
          data-testid="template-form-amount"
          inputmode="decimal"
          [value]="amount()"
          (input)="onField(amount, $event)"
        />
        <label for="template-form-note">Note</label>
        <input id="template-form-note" data-testid="template-form-note" [value]="note()" (input)="onField(note, $event)" />
        <button type="submit" data-testid="template-form-submit">Save template</button>
        @if (error()) {
          <p role="alert" data-testid="template-form-error">{{ error() }}</p>
        }
      </form>
    </section>
  `,
})
export class Templates {
  private readonly sheets = inject(SheetStore);
  protected readonly templates = computed(() => this.sheets.current()?.templates ?? []);
  protected readonly name = signal('');
  protected readonly amount = signal('');
  protected readonly note = signal('');
  protected readonly error = signal('');
  private readonly sheetId = computed(() => this.sheets.current()?.id ?? '');
  private busy = false;

  constructor() {
    // A different sheet empties the form.
    effect(() => {
      this.sheetId();
      untracked(() => this.clear());
    });
  }

  private clear(): void {
    this.name.set('');
    this.amount.set('');
    this.note.set('');
    this.error.set('');
  }

  protected onField(field: ReturnType<typeof signal<string>>, e: Event): void {
    field.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async save(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy) return;
    this.busy = true;
    try {
      this.error.set('');
      const template = { name: this.name().trim(), amount: this.amount().trim(), note: this.note().trim() };
      if (!template.name) {
        this.error.set('Give the template a name.');
        return;
      }
      if (!AMOUNT.test(template.amount)) {
        this.error.set('The amount must be a number with up to two decimals.');
        return;
      }
      try {
        await this.sheets.saveTemplate(template);
        this.clear();
      } catch (err) {
        this.error.set(reasonOf(err, 'The template could not be saved.'));
      }
    } finally {
      this.busy = false;
    }
  }
}
