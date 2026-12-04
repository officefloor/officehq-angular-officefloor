import { Component, effect, inject, signal } from '@angular/core';
import { Session, errorText } from '../../core/session';
import { AuditApi } from './audit-api';

// The sheet's activity: how many of each event every user has in the sheet's audit file.
@Component({
  selector: 'app-activity',
  template: `
    <section aria-labelledby="activity-heading">
      <h2 id="activity-heading">Activity</h2>
      <button type="button" data-testid="activity-show" (click)="show()">Show activity</button>
      @if (error(); as err) {
        <p role="alert" data-testid="activity-error">{{ err }}</p>
      }
      <ul data-testid="activity-list">
        @for (line of lines(); track $index) {
          <li data-testid="activity-line">{{ line }}</li>
        }
      </ul>
    </section>
  `,
})
export class ActivityView {
  private readonly session = inject(Session);
  private readonly api = inject(AuditApi);

  protected readonly lines = signal<readonly string[]>([]);
  protected readonly error = signal<string | null>(null);
  private seq = 0;

  constructor() {
    // A (re-)loaded sheet starts with no activity shown.
    effect(() => {
      this.session.loads();
      this.session.sheetId();
      this.seq++;
      this.lines.set([]);
      this.error.set(null);
    });
  }

  protected show(): void {
    this.error.set(null);
    this.lines.set([]);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.error.set('Load a sheet first.');
      return;
    }
    const seq = ++this.seq;
    this.api.activity(sheet).subscribe({
      next: (list) => {
        if (seq === this.seq) this.lines.set(list);
      },
      error: (e: unknown) => {
        if (seq === this.seq) this.error.set(errorText(e));
      },
    });
  }
}
