import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { SheetStore } from '../../core/sheet-store';

// The audit viewer: the sheet's audit lines as the audit file holds them, newest first, optionally only
// the lines about one person (for a person transferred here, followed by the lines about them from the
// sheet they came from, newest first). It reads the file; it records nothing.
@Component({
  selector: 'app-audit-viewer',
  template: `
    <section aria-label="Audit">
      <h2>Audit</h2>
      <form (submit)="show($event)" aria-label="Show audit">
        <label for="audit-filter">Person (blank for all)</label>
        <input id="audit-filter" data-testid="audit-filter" [value]="filter()" (input)="onInput($event)" />
        <button type="submit" data-testid="audit-show">Show audit</button>
        @if (error()) {
          <p role="alert" data-testid="audit-error">{{ error() }}</p>
        }
      </form>
      <ol>
        @for (line of lines(); track $index) {
          <li data-testid="audit-line">{{ line }}</li>
        }
      </ol>
    </section>
  `,
})
export class AuditViewer {
  private readonly sheets = inject(SheetStore);
  protected readonly filter = signal('');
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
        this.filter.set('');
        this.lines.set([]);
        this.error.set('');
      });
    });
  }

  protected onInput(e: Event): void {
    this.filter.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async show(e: Event): Promise<void> {
    e.preventDefault();
    const mine = ++this.seq;
    this.lines.set([]);
    this.error.set('');
    try {
      const lines = await this.sheets.auditLines(this.filter());
      if (mine === this.seq) this.lines.set(lines);
    } catch {
      if (mine === this.seq) this.error.set('The audit could not be read.');
    }
  }
}
