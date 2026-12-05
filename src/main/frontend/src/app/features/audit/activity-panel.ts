import { Component, inject, signal } from '@angular/core';
import { AuditLog } from '../../core/audit-log';
import { Session } from '../../core/session';

// The sheet's activity: a show button and one "<user> <EVENT> <count>" line per user and event.
@Component({
  selector: 'app-activity-panel',
  template: `
    <section aria-labelledby="activity-heading">
      <h2 id="activity-heading">Activity</h2>
      <button type="button" data-testid="activity-show" (click)="show()">Show activity</button>
      @if (error()) {
        <p role="alert" data-testid="activity-error">{{ error() }}</p>
      }
      <ul data-testid="activity-list">
        @for (line of lines(); track $index) {
          <li data-testid="activity-line">{{ line }}</li>
        }
      </ul>
    </section>
  `,
})
export class ActivityPanel {
  private readonly audit = inject(AuditLog);
  private readonly session = inject(Session);
  protected readonly lines = signal<string[]>([]);
  protected readonly error = signal('');
  /** Counts presses, so only the latest press's answer is shown. */
  private seq = 0;

  protected async show(): Promise<void> {
    this.error.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const mine = ++this.seq;
    this.lines.set([]);
    try {
      const lines = await this.audit.activity(sheet.id, this.session.user() ?? '');
      if (mine === this.seq) this.lines.set(lines);
    } catch {
      if (mine === this.seq) this.error.set('The activity could not be read.');
    }
  }
}
