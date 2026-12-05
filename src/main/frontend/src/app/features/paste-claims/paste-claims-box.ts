import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { Claims } from '../../core/claims';
import { Session } from '../../core/session';

// The paste box: lines of name,amount,date,note (the note may hold commas; a blank date is the sheet's
// entry date while set, else its today) each add a claim for the named person and open it — or, when the person
// already has a DRAFT with that date and note, update its amount and open it. Every line is checked first; if any
// fails, or any opening is refused, nothing changes and the box shows why. It shows how many lines went through.
@Component({
  selector: 'app-paste-claims-box',
  template: `
    <form (submit)="submit($event)" aria-label="Paste claims">
      <label for="paste-claims">Paste claims (name,amount,date,note — one per line; end the note with " #ref" to give a reference)</label>
      <textarea
        id="paste-claims"
        data-testid="paste-claims"
        rows="4"
        [value]="text()"
        (input)="text.set(value($event)); error.set('')"
      ></textarea>
      <button type="submit" data-testid="paste-submit" [attr.aria-busy]="busy()">Add and open pasted claims</button>
      <span aria-live="polite">
        @if (added() !== null) {
          went through <strong data-testid="paste-added">{{ added() }}</strong>
        }
      </span>
    </form>
    @if (error()) {
      <p role="alert" data-testid="paste-error">{{ error() }}</p>
    }
  `,
})
export class PasteClaimsBox {
  private readonly claims = inject(Claims);
  private readonly session = inject(Session);
  protected readonly text = signal('');
  /** How many lines the last paste put through; null while a paste runs or before any. */
  protected readonly added = signal<number | null>(null);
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
      this.error.set('Paste at least one line of name,amount,date,note.');
      return;
    }
    this.busy.set(true);
    try {
      this.added.set(await this.claims.paste(sheet.id, this.session.user() ?? '', this.text()));
      this.text.set('');
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.error.set(reason || 'The claims could not be added.');
    } finally {
      this.busy.set(false);
    }
  }
}
