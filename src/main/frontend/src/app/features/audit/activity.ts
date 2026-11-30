import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

// The sheet's activity: for every user and every event in its audit lines, "<user> <EVENT> <count>",
// sorted by user then event.
@Component({
  selector: 'app-activity',
  template: `
    <section aria-labelledby="activity-heading">
      <h2 id="activity-heading">Activity</h2>
      <button type="button" data-testid="activity-show" [disabled]="busy()" (click)="show()">Show activity</button>
      @if (error(); as err) {
        <p role="alert" class="error" data-testid="activity-error">{{ err }}</p>
      }
      <ul aria-label="Activity by user and event" class="lines">
        @for (line of lines(); track $index) {
          <li data-testid="activity-line">{{ line }}</li>
        }
      </ul>
    </section>
  `,
  styles: `
    .error { color: #b00020; margin: 0; }
    .lines { font-family: monospace; }
  `,
})
export class Activity {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  protected readonly lines = signal<string[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  private shows = 0;

  protected async show(): Promise<void> {
    const sheetId = this.session.sheetId();
    this.error.set(null);
    this.lines.set([]);
    if (!sheetId) {
      this.error.set('Load a sheet first.');
      return;
    }
    const show = ++this.shows;
    this.busy.set(true);
    try {
      const lines = await firstValueFrom(
        this.http.get<string[]>(`/api/sheets/${encodeURIComponent(sheetId)}/activity`),
      );
      if (show === this.shows) this.lines.set(lines);
    } catch (e) {
      if (show === this.shows) {
        const reason = e instanceof HttpErrorResponse ? (e.error as { error?: unknown } | null)?.error : null;
        this.error.set(typeof reason === 'string' ? reason : 'The activity could not be shown.');
      }
    } finally {
      if (show === this.shows) this.busy.set(false);
    }
  }
}
