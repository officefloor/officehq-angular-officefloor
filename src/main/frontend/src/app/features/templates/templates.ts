import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { FigurePipe } from '../../core/figure.pipe';
import { ClaimTemplate, Session } from '../../core/session';

// The sheet's claim templates: a name, an amount and a note. Saving a name again replaces that template. A blank
// name, or an amount the claim form would refuse, is refused.
@Component({
  imports: [FigurePipe],
  selector: 'app-templates',
  template: `
    <section aria-labelledby="templates-heading">
      <h2 id="templates-heading">Claim templates</h2>
      <form aria-label="Save a claim template" (submit)="save($event)">
        <label for="template-form-name">Name</label>
        <input id="template-form-name" data-testid="template-form-name" [value]="name()"
          (input)="name.set(value($event)); error.set(null)" />
        <label for="template-form-amount">Amount</label>
        <input id="template-form-amount" data-testid="template-form-amount" inputmode="decimal" [value]="amount()"
          (input)="amount.set(value($event)); error.set(null)" />
        <label for="template-form-note">Note</label>
        <input id="template-form-note" data-testid="template-form-note" [value]="note()"
          (input)="note.set(value($event)); error.set(null)" />
        <button type="submit" data-testid="template-form-submit" [disabled]="saving()">Save template</button>
        @if (error(); as err) {
          <p role="alert" data-testid="template-form-error">{{ err | figure }}</p>
        }
      </form>
      <ul aria-label="Claim templates">
        @for (t of templates(); track t.name) {
          <li [attr.data-testid]="'template-row-' + t.name">
            <span data-testid="template-name">{{ t.name | figure }}</span>
            —
            <span data-testid="template-amount">{{ t.amount | figure }}</span>
            —
            <span data-testid="template-note">{{ t.note | figure }}</span>
          </li>
        } @empty {
          <li>No claim templates.</li>
        }
      </ul>
    </section>
  `,
})
export class Templates {
  private readonly session = inject(Session);
  readonly sheetId = input.required<string>();
  readonly templates = input.required<ClaimTemplate[]>();

  protected readonly name = signal('');
  protected readonly amount = signal('');
  protected readonly note = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly saving = signal(false);

  constructor() {
    // a different sheet clears the form
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.name.set('');
        this.amount.set('');
        this.note.set('');
        this.error.set(null);
      });
    });
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async save(e: Event): Promise<void> {
    e.preventDefault();
    if (this.saving()) return;
    this.error.set(null);
    this.saving.set(true);
    try {
      const err = await this.session.saveTemplate(this.name(), this.amount(), this.note());
      this.error.set(err);
    } finally {
      this.saving.set(false);
    }
  }
}
