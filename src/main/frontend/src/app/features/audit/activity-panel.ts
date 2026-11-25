import { HttpClient } from '@angular/common/http';
import { Component, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session, errorMessage } from '../../core/session';

/** The sheet's activity: for every user and every event in the sheet's audit lines, one line
 *  "<user> <EVENT> <count>", sorted by user then event. Read from the audit file on each show. */
@Component({
  selector: 'app-activity-panel',
  template: `
    <section aria-labelledby="activity-heading">
      <h2 id="activity-heading">Activity</h2>
      <button type="button" data-testid="activity-show" [disabled]="busy()" (click)="show()">Show activity</button>
      @if (error()) {
        <p role="alert" data-testid="activity-error">{{ error() }}</p>
      }
      <ul aria-labelledby="activity-heading" data-testid="activity-list">
        @for (line of lines(); track $index) {
          <li data-testid="activity-line">{{ line }}</li>
        }
      </ul>
    </section>
  `,
})
export class ActivityPanel {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private seq = 0;

  protected readonly lines = signal<string[]>([]);
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  constructor() {
    effect(() => {
      this.session.sheetId();
      this.session.loads();
      ++this.seq;
      this.lines.set([]);
      this.error.set('');
    });
  }

  protected async show(): Promise<void> {
    const sheet = this.session.sheetId();
    if (!sheet) return;
    const seq = ++this.seq;
    this.error.set('');
    this.lines.set([]);
    this.busy.set(true);
    try {
      const list = await firstValueFrom(
        this.http.get<string[]>(`/api/sheets/${encodeURIComponent(sheet)}/activity`),
      );
      if (seq === this.seq) this.lines.set(list);
    } catch (err) {
      if (seq === this.seq) this.error.set(errorMessage(err, 'Could not read the activity.'));
    } finally {
      this.busy.set(false);
    }
  }
}
