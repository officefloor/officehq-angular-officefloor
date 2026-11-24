import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session, errorMessage } from '../../core/session';
import { People, Person } from './people';

/** Import box: lines of name,grade,terms,contact each add a person, as the person form would.
 *  Every line is checked first; one bad line refuses the whole import. Shows how many were added. */
@Component({
  selector: 'app-import-people',
  template: `
    <form (submit)="submit($event)" aria-label="Import people">
      <label for="import-people">Import people (name,grade,terms,contact — one per line; terms and contact optional)</label>
      <textarea
        id="import-people"
        data-testid="import-people"
        rows="4"
        [value]="text()"
        (input)="onText($event)"
      ></textarea>
      <button type="submit" data-testid="import-submit" [disabled]="busy()">Import people</button>
      @if (added() !== null) {
        <p aria-live="polite">Added: <span data-testid="import-added">{{ added() }}</span></p>
      }
      @if (error()) {
        <p role="alert" data-testid="import-error">{{ error() }}</p>
      }
    </form>
  `,
})
export class ImportPeople {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly people = inject(People);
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
        this.http.post<Person[]>(`/api/sheets/${encodeURIComponent(sheet)}/people/import`, {
          text: this.text(),
          user: this.session.user() ?? '',
        }),
      );
      if (this.session.sheetId() === sheet) {
        this.people.list.update((l) => [...l, ...list.filter((p) => !l.some((x) => x.id === p.id))]);
      }
      this.added.set(list.length);
      this.text.set('');
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not import the people.'));
    } finally {
      this.busy.set(false);
    }
  }
}
