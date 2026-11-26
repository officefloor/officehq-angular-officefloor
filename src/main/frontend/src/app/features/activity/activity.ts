import { Component, inject, signal } from '@angular/core';
import { Session } from '../../core/session';

// The sheet's activity: per user and event of its audit lines, one line "<user> <EVENT> <count>", sorted by user then
// event. It reads the audit file; it is not a second record.
@Component({
  selector: 'app-activity',
  template: `
    <section aria-labelledby="activity-heading">
      <h2 id="activity-heading">Activity</h2>
      <button type="button" data-testid="activity-show" (click)="show()">Show activity</button>
      @if (error(); as err) {
        <p role="alert" data-testid="activity-error">{{ err }}</p>
      }
      <ul aria-label="Activity lines">
        @for (line of lines(); track $index) {
          <li data-testid="activity-line">{{ line }}</li>
        }
      </ul>
    </section>
  `,
})
export class Activity {
  private readonly session = inject(Session);
  protected readonly lines = signal<readonly string[]>([]);
  protected readonly error = signal<string | null>(null);
  /** Counts presses so only the latest press's answer is shown. */
  private request = 0;

  protected async show(): Promise<void> {
    const mine = ++this.request;
    this.error.set(null);
    this.lines.set([]);
    try {
      const lines = await this.session.activityLines();
      if (mine === this.request) this.lines.set(lines);
    } catch (e) {
      if (mine === this.request) this.error.set(e instanceof Error ? e.message : String(e));
    }
  }
}
