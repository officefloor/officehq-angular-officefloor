import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

const DATE = /^\d{4}-\d{2}-\d{2}$/;

function errorText(err: unknown, fallback: string): string {
  return err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== '' ? err.error : fallback;
}

// The sheet's holidays: a claim's due-by counts business days, skipping them. Adding one re-fixes the due-by of
// every claim not SETTLED or VOID due on or after it, so the sheet is re-read afterwards.
@Component({
  selector: 'app-holidays',
  template: `
    <section aria-labelledby="holidays-heading">
      <h2 id="holidays-heading">Holidays</h2>
      <form aria-label="Add a holiday" (submit)="submit($event)">
        <label for="holiday-date">Holiday (yyyy-mm-dd)</label>
        <input id="holiday-date" data-testid="holiday-date" [value]="date()"
          (input)="date.set(inputValue($event)); error.set(null)" />
        <button type="submit" data-testid="holiday-add" [disabled]="busy()">Add holiday</button>
        @if (error(); as err) {
          <p role="alert" data-testid="holiday-error">{{ err }}</p>
        }
      </form>
      <ul aria-label="Holidays">
        @for (h of holidays(); track h) {
          <li [attr.data-testid]="'holiday-row-' + h">{{ h }}</li>
        }
      </ul>
    </section>
  `,
})
export class Holidays {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  protected readonly holidays = signal<string[]>([]);
  protected readonly date = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  private fetches = 0;

  constructor() {
    // Re-read the holidays whenever a sheet is (re-)loaded.
    effect(() => {
      const sheet = this.session.sheet();
      this.session.loads();
      untracked(() => {
        this.holidays.set([]);
        this.error.set(null);
        if (sheet !== null) void this.fetch(sheet);
      });
    });
  }

  protected inputValue(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  private url(sheet: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}/holidays`;
  }

  private async fetch(sheet: string): Promise<void> {
    const n = ++this.fetches;
    try {
      const res = await firstValueFrom(this.http.get<{ holidays: string[] }>(this.url(sheet)));
      if (n === this.fetches && this.session.sheet() === sheet) this.holidays.set(res.holidays ?? []);
    } catch {
      // stays as it is; the next load re-reads it
    }
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.error.set('Load a sheet first.');
      return;
    }
    const date = this.date().trim();
    if (!DATE.test(date)) {
      this.error.set('Enter the holiday as yyyy-mm-dd.');
      return;
    }
    this.busy.set(true);
    try {
      const res = await firstValueFrom(this.http.post<{ holidays: string[] }>(this.url(sheet), { by, date }));
      this.fetches++;
      if (this.session.sheet() === sheet) this.holidays.set(res.holidays ?? []);
      this.date.set('');
      if (this.session.sheet() === sheet) await this.session.loadSheet(sheet);
    } catch (err) {
      this.error.set(errorText(err, 'The holiday could not be added.'));
    } finally {
      this.busy.set(false);
    }
  }
}
