import { Component, effect, inject, signal } from '@angular/core';
import { Session, errorText } from '../../core/session';
import { AuditApi } from './audit-api';

// The audit viewer: the sheet's audit lines as the file holds them, newest first, optionally only
// those about one person.
@Component({
  selector: 'app-audit-viewer',
  template: `
    <section aria-labelledby="audit-heading">
      <h2 id="audit-heading">Audit</h2>
      <form data-testid="audit-form" (submit)="show($event)">
        <label for="audit-filter">Person name (blank for all)</label>
        <input
          id="audit-filter"
          data-testid="audit-filter"
          [value]="filter()"
          (input)="filter.set(asValue($event)); error.set(null)"
        />
        <button type="submit" data-testid="audit-show">Show audit</button>
        @if (error(); as err) {
          <p role="alert" data-testid="audit-error">{{ err }}</p>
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
  private readonly session = inject(Session);
  private readonly api = inject(AuditApi);

  protected readonly filter = signal('');
  protected readonly lines = signal<readonly string[]>([]);
  protected readonly error = signal<string | null>(null);
  private seq = 0;

  constructor() {
    // A (re-)loaded sheet starts with an empty viewer.
    effect(() => {
      this.session.loads();
      this.session.sheetId();
      this.seq++;
      this.lines.set([]);
      this.error.set(null);
    });
  }

  protected asValue(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected show(event: Event): void {
    event.preventDefault();
    this.error.set(null);
    this.lines.set([]);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.error.set('Load a sheet first.');
      return;
    }
    const seq = ++this.seq;
    this.api.lines(sheet, this.filter()).subscribe({
      next: (list) => {
        if (seq === this.seq) this.lines.set(list);
      },
      error: (e: unknown) => {
        if (seq === this.seq) this.error.set(errorText(e));
      },
    });
  }
}
