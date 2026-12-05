import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { People } from '../../core/people';
import { Session } from '../../core/session';

// The import box: lines of name,grade,terms,contact (the last two may be absent or blank) each add a person, as
// the person form would — or, when the name matches a person on the sheet (by name or alias), update them. Every line is checked first; if any fails, no one is added and the box shows why.
@Component({
  selector: 'app-import-people-box',
  template: `
    <form (submit)="submit($event)" aria-label="Import people">
      <label for="import-people">Import people (name,grade,terms,contact — one per line)</label>
      <textarea
        id="import-people"
        data-testid="import-people"
        rows="4"
        [value]="text()"
        (input)="text.set(value($event)); error.set('')"
      ></textarea>
      <button type="submit" data-testid="import-submit" [attr.aria-busy]="busy()">Import people</button>
      <span aria-live="polite">
        @if (added() !== null) {
          added <strong data-testid="import-added">{{ added() }}</strong>,
          updated <strong data-testid="import-updated">{{ updated() }}</strong>
        }
      </span>
    </form>
    @if (error()) {
      <p role="alert" data-testid="import-error">{{ error() }}</p>
    }
  `,
})
export class ImportPeopleBox {
  private readonly people = inject(People);
  private readonly session = inject(Session);
  protected readonly text = signal('');
  /** How many the last import added; null while an import runs or before any. */
  protected readonly added = signal<number | null>(null);
  /** How many the last import updated (shown with how many it added). */
  protected readonly updated = signal(0);
  /** A submit is waiting for its answer; another submit meanwhile is ignored. */
  protected readonly busy = signal(false);
  protected readonly error = signal('');

  protected value(e: Event): string {
    return (e.target as HTMLTextAreaElement).value;
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    this.added.set(null);
    const sheet = this.session.sheet();
    if (!sheet) return;
    if (!this.text().trim()) {
      this.error.set('Paste at least one line of name,grade,terms,contact.');
      return;
    }
    this.busy.set(true);
    try {
      const result = await this.people.importPeople(sheet.id, this.session.user() ?? '', this.text());
      this.updated.set(result.updated);
      this.added.set(result.added);
      this.text.set('');
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.error.set(reason || 'The people could not be imported.');
    } finally {
      this.busy.set(false);
    }
  }
}
