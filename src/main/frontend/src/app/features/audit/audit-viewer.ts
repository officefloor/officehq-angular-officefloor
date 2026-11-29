import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

// The audit viewer: the sheet's audit lines as the audit file holds them, newest first,
// optionally only those about one person (name=<it> or person=<it>); filtered by a name, the
// matching lines of the sheet's descendants (sheets by id) and of the sheet the person came from follow.
@Component({
  selector: 'app-audit-viewer',
  template: `
    <section aria-labelledby="audit-heading">
      <h2 id="audit-heading">Audit</h2>
      <form (submit)="show($event)" class="inline" aria-label="Show audit lines">
        <label for="audit-filter">Person name (blank for all)</label>
        <input
          id="audit-filter"
          data-testid="audit-filter"
          [value]="filter()"
          (input)="filter.set($any($event.target).value); error.set(null)"
        />
        <button type="submit" data-testid="audit-show" [disabled]="busy()">Show audit</button>
        @if (error(); as err) {
          <p role="alert" class="error" data-testid="audit-error">{{ err }}</p>
        }
      </form>
      <ol aria-label="Audit lines, newest first" class="lines">
        @for (line of lines(); track $index) {
          <li data-testid="audit-line">{{ line }}</li>
        }
      </ol>
    </section>
  `,
  styles: `
    .inline { display: flex; gap: 0.5rem; align-items: center; flex-wrap: wrap; }
    .error { color: #b00020; margin: 0; }
    .lines { font-family: monospace; }
  `,
})
export class AuditViewer {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  protected readonly filter = signal('');
  protected readonly lines = signal<string[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  private shows = 0;

  protected async show(event: Event): Promise<void> {
    event.preventDefault();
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
        this.http.get<string[]>(`/api/sheets/${encodeURIComponent(sheetId)}/audit`, {
          params: { name: this.filter() },
        }),
      );
      if (show === this.shows) this.lines.set(lines);
    } catch (e) {
      if (show === this.shows) {
        const reason = e instanceof HttpErrorResponse ? (e.error as { error?: unknown } | null)?.error : null;
        this.error.set(typeof reason === 'string' ? reason : 'The audit lines could not be shown.');
      }
    } finally {
      if (show === this.shows) this.busy.set(false);
    }
  }
}
