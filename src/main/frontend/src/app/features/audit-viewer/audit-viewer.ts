import { Component, inject, signal } from '@angular/core';
import { Session } from '../../core/session';

// The audit viewer: the sheet's audit lines as the audit file holds them, newest first, optionally only those about
// one person. It reads the file; it is not a second record.
@Component({
  selector: 'app-audit-viewer',
  template: `
    <section aria-labelledby="audit-viewer-heading">
      <h2 id="audit-viewer-heading">Audit</h2>
      <form (submit)="show($event)" aria-label="Show audit">
        <label for="audit-filter">Person (blank for all)</label>
        <input
          id="audit-filter"
          type="text"
          data-testid="audit-filter"
          [value]="filter()"
          (input)="filter.set($any($event.target).value); error.set(null)"
        />
        <button type="submit" data-testid="audit-show">Show audit</button>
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
  private readonly session = inject(Session);
  protected readonly filter = signal('');
  protected readonly lines = signal<readonly string[]>([]);
  protected readonly error = signal<string | null>(null);
  /** Counts presses so only the latest press's answer is shown. */
  private request = 0;

  protected async show(event: Event): Promise<void> {
    event.preventDefault();
    const mine = ++this.request;
    this.error.set(null);
    this.lines.set([]);
    try {
      const lines = await this.session.auditLines(this.filter());
      if (mine === this.request) this.lines.set(lines);
    } catch (e) {
      if (mine === this.request) this.error.set(e instanceof Error ? e.message : String(e));
    }
  }
}
