import { Component, computed, inject, signal } from '@angular/core';
import { Session } from '../../core/session';

// The sheet's claim templates and the form that saves one (saving a name again replaces that template).
@Component({
  selector: 'app-templates',
  template: `
    <section aria-labelledby="templates-heading">
      <h2 id="templates-heading">Claim templates</h2>
      <form (submit)="save($event)" aria-label="Save claim template">
        <label for="template-form-name">Name</label>
        <input id="template-form-name" type="text" data-testid="template-form-name" [value]="name()"
          (input)="name.set($any($event.target).value); error.set(null)" />
        <label for="template-form-amount">Amount</label>
        <input id="template-form-amount" inputmode="decimal" data-testid="template-form-amount" [value]="amount()"
          (input)="amount.set($any($event.target).value); error.set(null)" />
        <label for="template-form-note">Note</label>
        <input id="template-form-note" type="text" data-testid="template-form-note" [value]="note()"
          (input)="note.set($any($event.target).value); error.set(null)" />
        <button type="submit" data-testid="template-form-submit">Save template</button>
        @if (error(); as err) {
          <p role="alert" data-testid="template-form-error">{{ err }}</p>
        }
      </form>
      <ul aria-label="All claim templates">
        @for (t of templates(); track t.name) {
          <li [attr.data-testid]="'template-row-' + t.name">
            {{ t.name }}: <span data-testid="template-amount">{{ t.amount }}</span>
            <span data-testid="template-note">{{ t.note }}</span>
          </li>
        }
      </ul>
    </section>
  `,
})
export class Templates {
  private readonly session = inject(Session);
  protected readonly templates = computed(() => this.session.sheet()?.templates ?? []);
  protected readonly name = signal('');
  protected readonly amount = signal('');
  protected readonly note = signal('');
  protected readonly error = signal<string | null>(null);
  /** A submit is waiting for its answer; a second submit meanwhile is ignored. */
  private busy = false;

  protected async save(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.busy = true;
    this.error.set(null);
    try {
      await this.session.saveTemplate(this.name(), this.amount(), this.note());
      this.name.set('');
      this.amount.set('');
      this.note.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.busy = false;
    }
  }
}
