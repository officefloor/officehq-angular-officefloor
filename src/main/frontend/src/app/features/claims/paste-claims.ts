import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session, errorMessage } from '../../core/session';
import { Claim, Claims } from './claims';

/** Paste box: lines of name,amount,date,note each add an OPEN claim to the named person (or edit and
 *  open the DRAFT the line's date and note match). Every line is checked first; one bad line, or one
 *  claim the open button would refuse, refuses the whole paste. Shows how many lines went through. */
@Component({
  selector: 'app-paste-claims',
  template: `
    <form (submit)="submit($event)" aria-label="Paste claims">
      <label for="paste-claims">Paste claims (name,amount,date,note — one per line; end the note with " #reference" to give a reference)</label>
      <textarea
        id="paste-claims"
        data-testid="paste-claims"
        rows="4"
        [value]="text()"
        (input)="onText($event)"
      ></textarea>
      <button type="submit" data-testid="paste-submit" [disabled]="busy()">Add pasted claims</button>
      @if (added() !== null) {
        <p aria-live="polite">Went through: <span data-testid="paste-added">{{ added() }}</span></p>
      }
      @if (error()) {
        <p role="alert" data-testid="paste-error">{{ error() }}</p>
      }
    </form>
  `,
})
export class PasteClaims {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly claims = inject(Claims);
  protected readonly text = signal('');
  protected readonly error = signal('');
  protected readonly added = signal<number | null>(null);
  protected readonly busy = signal(false);

  protected onText(e: Event): void {
    this.text.set((e.target as HTMLTextAreaElement).value);
    this.error.set('');
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    this.added.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.error.set('Load the sheet first.');
      return;
    }
    this.busy.set(true);
    try {
      const list = await firstValueFrom(
        this.http.post<Claim[]>(`/api/sheets/${encodeURIComponent(sheet)}/claims/paste`, {
          text: this.text(),
          user: this.session.user() ?? '',
        }),
      );
      this.claims.pasted(sheet, list);
      this.added.set(list.length);
      this.text.set('');
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not add the pasted claims.'));
    } finally {
      this.busy.set(false);
    }
  }
}
