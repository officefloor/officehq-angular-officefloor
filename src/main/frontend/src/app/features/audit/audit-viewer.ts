import { HttpClient } from '@angular/common/http';
import { Component, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

interface AuditLines {
  lines: string[];
}

/** The audit viewer: the sheet's audit lines as the audit file holds them, newest first; with a
 *  name in the filter, only the lines about that person, followed by those on each of the sheet's
 *  descendants (sheets by id) and on the sheet they came from. It reads the file; it is not a second record. */
@Component({
  selector: 'app-audit-viewer',
  template: `
    <section aria-labelledby="audit-heading">
      <h2 id="audit-heading">Audit</h2>
      <form (submit)="show($event)" aria-label="Show audit lines">
        <label for="audit-filter">Person (blank: every line)</label>
        <input id="audit-filter" data-testid="audit-filter" [value]="filter()" (input)="onInput($event)" />
        <button type="submit" data-testid="audit-show" [disabled]="busy()">Show audit</button>
        @if (error(); as err) {
          <p role="alert" data-testid="audit-error">{{ err }}</p>
        }
      </form>
      <ol aria-label="Audit lines, newest first">
        @for (line of lines(); track $index) {
          <li data-testid="audit-line">{{ line }}</li>
        }
      </ol>
    </section>
  `,
})
export class AuditViewerSection {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  protected readonly filter = signal('');
  protected readonly lines = signal<string[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  constructor() {
    // A newly loaded sheet starts with an empty viewer.
    effect(() => {
      this.session.loads();
      untracked(() => {
        this.lines.set([]);
        this.error.set(null);
      });
    });
  }

  protected onInput(e: Event): void {
    this.filter.set((e.target as HTMLInputElement).value);
    this.error.set(null);
  }

  protected async show(e: Event): Promise<void> {
    e.preventDefault();
    const sheet = this.session.sheet();
    if (!sheet || this.busy()) return;
    this.error.set(null);
    this.lines.set([]);
    this.busy.set(true);
    try {
      const name = this.filter().trim();
      const params: Record<string, string> = name ? { name } : {};
      const res = await firstValueFrom(
        this.http.get<AuditLines>(`/api/sheets/${encodeURIComponent(sheet.id)}/audit`, { params }),
      );
      this.lines.set(res.lines);
    } catch {
      this.error.set('The audit lines could not be read.');
    } finally {
      this.busy.set(false);
    }
  }
}
