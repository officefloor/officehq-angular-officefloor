import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Component, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

function errorText(err: unknown, fallback: string): string {
  return err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== '' ? err.error : fallback;
}

// The audit viewer: the sheet's audit lines, newest first, exactly as the audit file holds them. A name in
// the filter keeps only the lines about that person (name=<name> or person=<name>), then adds those of the
// sheet's descendants and of the sheet a transferred person came from. It only reads the file.
@Component({
  selector: 'app-audit-viewer',
  template: `
    <section aria-labelledby="audit-heading">
      <h2 id="audit-heading">Audit</h2>
      <form aria-label="Audit viewer" (submit)="show($event)">
        <label for="audit-filter">Person (blank for every line)</label>
        <input id="audit-filter" data-testid="audit-filter" [value]="filter()"
          (input)="filter.set(inputValue($event)); error.set(null)" />
        <button type="submit" data-testid="audit-show" [disabled]="busy()">Show audit</button>
        @if (error(); as err) {
          <p role="alert" data-testid="audit-error">{{ err }}</p>
        }
      </form>
      <ol aria-label="Audit lines">
        @for (line of lines(); track $index) {
          <li data-testid="audit-line">{{ line }}</li>
        }
      </ol>
    </section>
  `,
})
export class AuditViewer {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  protected readonly filter = signal('');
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

  protected inputValue(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async show(e: Event): Promise<void> {
    e.preventDefault();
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
      const params = new HttpParams().set('name', this.filter().trim());
      const res = await firstValueFrom(
        this.http.get<{ lines: string[] }>(`/api/sheets/${encodeURIComponent(sheet)}/audit`, { params }),
      );
      if (n === this.fetches && this.session.sheet() === sheet) this.lines.set(res.lines ?? []);
    } catch (err) {
      if (n === this.fetches) this.error.set(errorText(err, 'The audit could not be read.'));
    } finally {
      this.busy.set(false);
    }
  }
}
