import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { SheetStore } from '../../core/sheet-store';

// The sheet's activity: one line "<user> <EVENT> <count>" for every user and event in the sheet's
// audit lines, sorted by user then event. It reads the audit file; it records nothing.
@Component({
  selector: 'app-activity-viewer',
  template: `
    <section aria-label="Activity">
      <h2>Activity</h2>
      <button type="button" data-testid="activity-show" (click)="show()">Show activity</button>
      @if (error()) {
        <p role="alert" data-testid="activity-error">{{ error() }}</p>
      }
      <ol>
        @for (line of lines(); track $index) {
          <li data-testid="activity-line">{{ line }}</li>
        }
      </ol>
    </section>
  `,
})
export class ActivityViewer {
  private readonly sheets = inject(SheetStore);
  protected readonly lines = signal<string[]>([]);
  protected readonly error = signal('');
  private readonly sheetId = computed(() => this.sheets.current()?.id ?? '');
  private seq = 0;

  constructor() {
    // A different sheet empties the viewer.
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.seq++;
        this.lines.set([]);
        this.error.set('');
      });
    });
  }

  protected async show(): Promise<void> {
    const mine = ++this.seq;
    this.lines.set([]);
    this.error.set('');
    try {
      const lines = await this.sheets.activityLines();
      if (mine === this.seq) this.lines.set(lines);
    } catch {
      if (mine === this.seq) this.error.set('The activity could not be read.');
    }
  }
}
