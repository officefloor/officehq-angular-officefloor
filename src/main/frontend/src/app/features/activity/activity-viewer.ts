import { HttpClient } from '@angular/common/http';
import { Component, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { SheetService } from '../../core/sheet.service';

// The sheet's activity: for every user and event in its audit file, "<user> <EVENT> <count>",
// sorted by user then event. Read from the audit file on each Show.
@Component({
  selector: 'app-activity-viewer',
  template: `
    <section aria-labelledby="activity-heading">
      <h2 id="activity-heading">Activity</h2>
      <button type="button" data-testid="activity-show" (click)="show()">Show activity</button>
      @if (error(); as err) {
        <p role="alert" data-testid="activity-error">{{ err }}</p>
      }
      <ul data-testid="activity-list" aria-label="Activity counts">
        @for (line of lines(); track $index) {
          <li data-testid="activity-line">{{ line }}</li>
        }
      </ul>
    </section>
  `,
})
export class ActivityViewer {
  private readonly http = inject(HttpClient);
  private readonly sheets = inject(SheetService);
  private seq = 0;

  protected readonly lines = signal<string[]>([]);
  protected readonly error = signal<string | null>(null);

  constructor() {
    effect(() => {
      this.sheets.current()?.id;
      this.seq++;
      this.lines.set([]);
      this.error.set(null);
    });
  }

  protected async show(): Promise<void> {
    const seq = ++this.seq;
    this.lines.set([]);
    this.error.set(null);
    const sheet = this.sheets.current();
    if (!sheet) return;
    try {
      const lines = await firstValueFrom(
        this.http.get<string[]>(`/api/sheets/${encodeURIComponent(sheet.id)}/activity`),
      );
      if (seq === this.seq) this.lines.set(lines);
    } catch {
      if (seq === this.seq) this.error.set('The activity could not be read.');
    }
  }
}
