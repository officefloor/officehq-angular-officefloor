import { Component, inject, signal } from '@angular/core';
import { AuditLog } from '../../core/audit-log';
import { Session } from '../../core/session';

// The audit viewer: a name filter, a show button and the sheet's audit lines, newest first.
@Component({
  selector: 'app-audit-viewer',
  template: `
    <section aria-labelledby="audit-heading">
      <h2 id="audit-heading">Audit</h2>
      <form (submit)="show($event)">
        <label for="audit-filter">Person name (blank for every line)</label>
        <input
          id="audit-filter"
          data-testid="audit-filter"
          [value]="filter()"
          (input)="filter.set(value($event)); error.set('')"
        />
        <button type="submit" data-testid="audit-show">Show audit</button>
        @if (error()) {
          <p role="alert" data-testid="audit-error">{{ error() }}</p>
        }
      </form>
      <ol data-testid="audit-list">
        @for (line of lines(); track $index) {
          <li data-testid="audit-line">{{ line }}</li>
        }
      </ol>
    </section>
  `,
})
export class AuditViewer {
  private readonly audit = inject(AuditLog);
  private readonly session = inject(Session);
  protected readonly filter = signal('');
  protected readonly lines = signal<string[]>([]);
  protected readonly error = signal('');
  /** Counts presses, so only the latest press's answer is shown. */
  private seq = 0;

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async show(e: Event): Promise<void> {
    e.preventDefault();
    this.error.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const mine = ++this.seq;
    this.lines.set([]);
    try {
      const lines = await this.audit.fetch(sheet.id, this.session.user() ?? '', this.filter());
      if (mine === this.seq) this.lines.set(lines);
    } catch {
      if (mine === this.seq) this.error.set('The audit could not be read.');
    }
  }
}
