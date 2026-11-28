import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

function errorText(err: unknown, fallback: string): string {
  return err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== '' ? err.error : fallback;
}

// The sheet's activity: for every user and event in its audit file, "<user> <EVENT> <count>",
// sorted by user then event. It only reads the file.
@Component({
  selector: 'app-activity',
  template: `
    <section aria-labelledby="activity-heading">
      <h2 id="activity-heading">Activity</h2>
      <button type="button" data-testid="activity-show" [disabled]="busy()" (click)="show()">Show activity</button>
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
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  protected readonly lines = signal<string[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  private fetches = 0;

  constructor() {
    // A different sheet's lines never linger.
    effect(() => {
      this.session.sheet();
      untracked(() => {
        this.fetches++;
        this.lines.set([]);
        this.error.set(null);
      });
    });
  }

  protected async show(): Promise<void> {
    this.error.set(null);
    this.lines.set([]);
    const sheet = this.session.sheet();
    if (sheet === null) {
      this.error.set('Load a sheet first.');
      return;
    }
    const n = ++this.fetches;
    this.busy.set(true);
    try {
      const res = await firstValueFrom(
        this.http.get<{ lines: string[] }>(`/api/sheets/${encodeURIComponent(sheet)}/activity`),
      );
      if (n === this.fetches && this.session.sheet() === sheet) this.lines.set(res.lines ?? []);
    } catch (err) {
      if (n === this.fetches) this.error.set(errorText(err, 'The activity could not be read.'));
    } finally {
      this.busy.set(false);
    }
  }
}
