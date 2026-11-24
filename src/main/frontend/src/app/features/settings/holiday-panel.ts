import { HttpClient } from '@angular/common/http';
import { Component, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session, errorMessage } from '../../core/session';

const ISO_DATE = /^\d{4}-\d{2}-\d{2}$/;

/** The sheet's holidays: a claim's due-by, fixed when it is created, counts its terms in business
 *  days, skipping Saturdays, Sundays and these holidays; adding one re-fixes the due-by of every claim
 *  not SETTLED or VOID due on or after it. Re-read on every sheet load. */
@Component({
  selector: 'app-holiday-panel',
  template: `
    <section aria-labelledby="holidays-heading">
      <h2 id="holidays-heading">Holidays</h2>
      <form (submit)="add($event)" aria-label="Add a holiday">
        <label for="holiday-date">Date (yyyy-mm-dd)</label>
        <input id="holiday-date" data-testid="holiday-date" [value]="date()" (input)="onDate($event)" />
        <button type="submit" data-testid="holiday-add" [disabled]="busy()">Add holiday</button>
        @if (error()) {
          <p role="alert" data-testid="holiday-error">{{ error() }}</p>
        }
      </form>
      <ul aria-labelledby="holidays-heading" data-testid="holiday-list">
        @for (h of holidays(); track h) {
          <li [attr.data-testid]="'holiday-row-' + h">{{ h }}</li>
        }
      </ul>
    </section>
  `,
})
export class HolidayPanel {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private seq = 0;

  protected readonly holidays = signal<string[]>([]);
  protected readonly date = signal('');
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  constructor() {
    effect(() => {
      const id = this.session.sheetId();
      this.session.loads();
      void this.reload(id);
    });
  }

  private url(sheet: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}/holidays`;
  }

  private async reload(sheet: string | null): Promise<void> {
    const seq = ++this.seq;
    this.holidays.set([]);
    if (!sheet) return;
    try {
      const list = await firstValueFrom(this.http.get<string[]>(this.url(sheet)));
      if (seq === this.seq) this.holidays.set(list);
    } catch {
      /* stays empty; the next load tries again */
    }
  }

  protected onDate(e: Event): void {
    this.date.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async add(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const sheet = this.session.sheetId();
    const date = this.date().trim();
    if (!sheet) return;
    if (!ISO_DATE.test(date)) {
      this.error.set('Enter a holiday as yyyy-mm-dd.');
      return;
    }
    if (this.holidays().includes(date)) {
      this.error.set(`${date} is already a holiday.`);
      return;
    }
    this.busy.set(true);
    const seq = ++this.seq;
    try {
      const list = await firstValueFrom(
        this.http.post<string[]>(this.url(sheet), { date, user: this.session.user() ?? '' }),
      );
      if (seq === this.seq && this.session.sheetId() === sheet) {
        this.holidays.set(list);
        // a new holiday can re-fix claims' due-bys: re-read the sheet's lists and figures
        this.session.loads.update((n) => n + 1);
      }
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not add the holiday.'));
    } finally {
      this.busy.set(false);
    }
  }
}
