import { HttpClient } from '@angular/common/http';
import { Component, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

interface ActivityLines {
  lines: string[];
}

/** The sheet's activity: for every user and every event in the sheet's audit lines, one line
 *  `<user> <EVENT> <count>`, sorted by user then event. It reads the file; it is not a second record. */
@Component({
  selector: 'app-activity',
  template: `
    <section aria-labelledby="activity-heading">
      <h2 id="activity-heading">Activity</h2>
      <button type="button" data-testid="activity-show" [disabled]="busy()" (click)="show()">Show activity</button>
      @if (error(); as err) {
        <p role="alert" data-testid="activity-error">{{ err }}</p>
      }
      <ul aria-label="Activity by user and event">
        @for (line of lines(); track $index) {
          <li data-testid="activity-line">{{ line }}</li>
        }
      </ul>
    </section>
  `,
})
export class ActivitySection {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  protected readonly lines = signal<string[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  constructor() {
    // A newly loaded sheet starts with no activity shown.
    effect(() => {
      this.session.loads();
      untracked(() => {
        this.lines.set([]);
        this.error.set(null);
      });
    });
  }

  protected async show(): Promise<void> {
    const sheet = this.session.sheet();
    if (!sheet || this.busy()) return;
    this.error.set(null);
    this.lines.set([]);
    this.busy.set(true);
    try {
      const res = await firstValueFrom(
        this.http.get<ActivityLines>(`/api/sheets/${encodeURIComponent(sheet.id)}/activity`),
      );
      this.lines.set(res.lines);
    } catch {
      this.error.set('The activity could not be read.');
    } finally {
      this.busy.set(false);
    }
  }
}
