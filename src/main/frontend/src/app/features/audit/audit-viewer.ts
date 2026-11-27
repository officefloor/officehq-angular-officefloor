import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { FigurePipe } from '../../core/figure.pipe';
import { Session } from '../../core/session';

// The audit viewer: the sheet's audit lines exactly as the audit file holds them, newest first. A name in the
// filter shows only the lines about that person (name=<name> or person=<name>), followed, for a person transferred
// in, by the lines about them on the sheet they came from. It reads the file each time
// Show is pressed; it keeps no record of its own.
@Component({
  imports: [FigurePipe],
  selector: 'app-audit-viewer',
  template: `
    <section aria-labelledby="audit-heading">
      <h2 id="audit-heading">Audit</h2>
      <form aria-label="Show audit" (submit)="show($event)">
        <label for="audit-filter">Person name (blank for all)</label>
        <input id="audit-filter" data-testid="audit-filter" [value]="filter()"
          (input)="filter.set(value($event)); error.set(null)" />
        <button type="submit" data-testid="audit-show" [disabled]="loading()">Show</button>
        @if (error(); as err) {
          <p role="alert" data-testid="audit-error">{{ err | figure }}</p>
        }
      </form>
      <ol aria-label="Audit lines">
        @for (line of lines(); track $index) {
          <li data-testid="audit-line">{{ line | figure }}</li>
        }
      </ol>
    </section>
  `,
})
export class AuditViewer {
  private readonly session = inject(Session);
  readonly sheetId = input.required<string>();

  protected readonly filter = signal('');
  protected readonly lines = signal<string[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly loading = signal(false);

  constructor() {
    // a different sheet clears the viewer
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.filter.set('');
        this.lines.set([]);
        this.error.set(null);
      });
    });
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async show(e: Event): Promise<void> {
    e.preventDefault();
    if (this.loading()) return;
    this.error.set(null);
    this.lines.set([]);
    this.loading.set(true);
    try {
      const res = await this.session.auditLines(this.filter());
      if (typeof res === 'string') this.error.set(res);
      else this.lines.set(res);
    } finally {
      this.loading.set(false);
    }
  }
}
