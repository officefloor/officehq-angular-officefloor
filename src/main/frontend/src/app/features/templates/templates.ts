import { Component, inject, signal } from '@angular/core';
import { TemplatesStore } from './templates-store';
import { FigurePipe } from '../../core/figure';
import { Session } from '../../core/session';

// The sheet's claim templates: a form that saves one (a name saved again replaces it) and the list.
@Component({
  selector: 'app-templates',
  imports: [FigurePipe],
  template: `
    <section aria-labelledby="templates-heading">
      <h2 id="templates-heading">Claim templates</h2>
      <form (submit)="submit($event)" class="inline" aria-label="Save claim template">
        <label for="template-form-name">Name</label>
        <input id="template-form-name" data-testid="template-form-name" size="12" [value]="name()"
          (input)="name.set($any($event.target).value); error.set(null)" />
        <label for="template-form-amount">Amount</label>
        <input id="template-form-amount" data-testid="template-form-amount" inputmode="decimal" size="8" [value]="amount()"
          (input)="amount.set($any($event.target).value); error.set(null)" />
        <label for="template-form-note">Note</label>
        <input id="template-form-note" data-testid="template-form-note" [value]="note()"
          (input)="note.set($any($event.target).value); error.set(null)" />
        <button type="submit" data-testid="template-form-submit" [disabled]="busy()">Save template</button>
        @if (error(); as err) {
          <p role="alert" class="error" data-testid="template-form-error">{{ err }}</p>
        }
      </form>
      @if (store.templates().length) {
        <table aria-label="Claim templates on the sheet">
          <thead>
            <tr><th scope="col">Name</th><th scope="col">Amount</th><th scope="col">Note</th></tr>
          </thead>
          <tbody>
            @for (t of store.templates(); track t.name) {
              <tr [attr.data-testid]="'template-row-' + t.name">
                <td data-testid="template-name">{{ t.name }}</td>
                <td data-testid="template-amount" class="num">{{ (t.amount) | figure: figLocale() }}</td>
                <td data-testid="template-note">{{ t.note }}</td>
              </tr>
            }
          </tbody>
        </table>
      }
    </section>
  `,
  styles: `
    .inline { display: flex; gap: 0.5rem; align-items: center; flex-wrap: wrap; }
    .error { color: #b00020; margin: 0; }
    table { border-collapse: collapse; margin-top: 0.5rem; }
    th, td { text-align: left; padding: 0.15rem 0.5rem; border-bottom: 1px solid #ddd; }
    td.num { text-align: right; }
  `,
})
export class Templates {
  /** The signed-in user\'s locale: how figures are shown. */
  protected readonly figLocale = inject(Session).locale;
  protected readonly store = inject(TemplatesStore);
  protected readonly name = signal('');
  protected readonly amount = signal('');
  protected readonly note = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    this.busy.set(true);
    try {
      await this.store.save(this.name(), this.amount(), this.note());
      this.name.set('');
      this.amount.set('');
      this.note.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : 'The template could not be saved.');
    } finally {
      this.busy.set(false);
    }
  }
}
