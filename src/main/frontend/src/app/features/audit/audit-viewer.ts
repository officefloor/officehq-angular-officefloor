import { HttpClient } from '@angular/common/http';
import { Component, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { SheetService } from '../../core/sheet.service';

// The audit viewer: the sheet's audit lines exactly as the audit file holds them, newest first; filtered by a
// transferred person's name, followed by the lines about them from the sheet they came from.
// A name in the filter shows only the lines about that person (name= or person=). It reads the
// file; it is not a second record.
@Component({
  selector: 'app-audit-viewer',
  template: `
    <section aria-labelledby="audit-heading">
      <h2 id="audit-heading">Audit</h2>
      <form (submit)="show($event)" aria-labelledby="audit-heading">
        <label for="audit-filter">Person name (blank: every line)</label>
        <input
          id="audit-filter"
          data-testid="audit-filter"
          [value]="filter()"
          (input)="filter.set(value($event)); error.set(null)"
        />
        <button type="submit" data-testid="audit-show">Show</button>
      </form>
      @if (error(); as err) {
        <p role="alert" data-testid="audit-error">{{ err }}</p>
      }
      <ol data-testid="audit-list" aria-label="Audit lines">
        @for (line of lines(); track $index) {
          <li data-testid="audit-line">{{ line }}</li>
        }
      </ol>
    </section>
  `,
})
export class AuditViewer {
  private readonly http = inject(HttpClient);
  private readonly sheets = inject(SheetService);
  private seq = 0;

  protected readonly filter = signal('');
  protected readonly lines = signal<string[]>([]);
  protected readonly error = signal<string | null>(null);

  constructor() {
    // A different sheet: the lines shown belong to the old one.
    effect(() => {
      this.sheets.current()?.id;
      this.seq++;
      this.lines.set([]);
    });
  }

  protected value(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected async show(event: Event): Promise<void> {
    event.preventDefault();
    const seq = ++this.seq;
    this.lines.set([]);
    this.error.set(null);
    const sheet = this.sheets.current();
    if (!sheet) return;
    try {
      const lines = await firstValueFrom(
        this.http.get<string[]>(`/api/sheets/${encodeURIComponent(sheet.id)}/audit`, {
          params: { name: this.filter().trim() },
        }),
      );
      if (seq === this.seq) this.lines.set(lines);
    } catch {
      if (seq === this.seq) this.error.set('The audit could not be read.');
    }
  }
}
