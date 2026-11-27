import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { Session } from '../../core/session';

// The sheet's activity: for every user and every event in the sheet's audit file, one line
// <user> <EVENT> <count>, sorted by user then event. It reads the file each time Show is pressed.
@Component({
  selector: 'app-activity-viewer',
  template: `
    <section aria-labelledby="activity-heading">
      <h2 id="activity-heading">Activity</h2>
      <button type="button" data-testid="activity-show" [disabled]="loading()" (click)="show()">Show activity</button>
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
export class ActivityViewer {
  private readonly session = inject(Session);
  readonly sheetId = input.required<string>();

  protected readonly lines = signal<string[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly loading = signal(false);

  constructor() {
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.lines.set([]);
        this.error.set(null);
      });
    });
  }

  protected async show(): Promise<void> {
    if (this.loading()) return;
    this.error.set(null);
    this.lines.set([]);
    this.loading.set(true);
    try {
      const res = await this.session.activityLines();
      if (typeof res === 'string') this.error.set(res);
      else this.lines.set(res);
    } finally {
      this.loading.set(false);
    }
  }
}
