import { HttpClient } from '@angular/common/http';
import { Component, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session, errorMessage } from '../../core/session';

/** The audit viewer: the sheet's audit lines exactly as the audit file holds them, newest first;
 *  with a name in the filter, only the lines about that person (name= or person=), followed, for a
 *  transferred person, by their lines from the sheet they came from. It reads the
 *  file on each show — it keeps no record of its own. */
@Component({
  selector: 'app-audit-panel',
  template: `
    <section aria-labelledby="audit-heading">
      <h2 id="audit-heading">Audit</h2>
      <form (submit)="show($event)" aria-label="Show audit lines">
        <label for="audit-filter">Person (blank for all)</label>
        <input id="audit-filter" data-testid="audit-filter" [value]="filter()" (input)="onFilter($event)" />
        <button type="submit" data-testid="audit-show" [disabled]="busy()">Show</button>
        @if (error()) {
          <p role="alert" data-testid="audit-error">{{ error() }}</p>
        }
      </form>
      <ol aria-labelledby="audit-heading" data-testid="audit-list">
        @for (line of lines(); track $index) {
          <li data-testid="audit-line">{{ line }}</li>
        }
      </ol>
    </section>
  `,
})
export class AuditPanel {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private seq = 0;

  protected readonly filter = signal('');
  protected readonly lines = signal<string[]>([]);
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  constructor() {
    effect(() => {
      this.session.sheetId();
      this.session.loads();
      ++this.seq;
      this.lines.set([]);
      this.error.set('');
    });
  }

  protected onFilter(e: Event): void {
    this.filter.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async show(e: Event): Promise<void> {
    e.preventDefault();
    const sheet = this.session.sheetId();
    if (!sheet) return;
    const seq = ++this.seq;
    this.error.set('');
    this.lines.set([]);
    this.busy.set(true);
    try {
      const name = this.filter().trim();
      const list = await firstValueFrom(
        this.http.get<string[]>(`/api/sheets/${encodeURIComponent(sheet)}/audit`, { params: name ? { name } : {} }),
      );
      if (seq === this.seq) this.lines.set(list);
    } catch (err) {
      if (seq === this.seq) this.error.set(errorMessage(err, 'Could not read the audit lines.'));
    } finally {
      this.busy.set(false);
    }
  }
}
