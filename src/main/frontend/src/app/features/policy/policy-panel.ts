import { Component, inject, signal } from '@angular/core';
import { PolicyVersions } from '../../core/policy-versions';
import { Session } from '../../core/session';

// The sheet's policy versions: a show button and one "<version> <from> <key>=<value> <claims>" line per version,
// and an export button downloading them as CSV (version,from,key,value,claims,due-total).
@Component({
  selector: 'app-policy-panel',
  template: `
    <section aria-labelledby="policy-heading">
      <h2 id="policy-heading">Policy versions</h2>
      <button type="button" data-testid="policy-show" (click)="show()">Show policy versions</button>
      <button type="button" data-testid="export-policy" (click)="exportCsv()">Export policy versions (CSV)</button>
      @if (error()) {
        <p role="alert" data-testid="policy-error">{{ error() }}</p>
      }
      <ul data-testid="policy-list">
        @for (line of lines(); track $index) {
          <li data-testid="policy-line">{{ line }}</li>
        }
      </ul>
    </section>
  `,
})
export class PolicyPanel {
  private readonly versions = inject(PolicyVersions);
  private readonly session = inject(Session);
  protected readonly lines = signal<string[]>([]);
  protected readonly error = signal('');
  /** Counts presses, so only the latest press's answer is shown. */
  private seq = 0;

  protected async show(): Promise<void> {
    this.error.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const mine = ++this.seq;
    this.lines.set([]);
    try {
      const versions = await this.versions.fetch(sheet.id, this.session.user() ?? '');
      if (mine === this.seq) {
        this.lines.set(versions.map((v) => `${v.version} ${v.from} ${v.key}=${v.value} ${v.claims}`));
      }
    } catch {
      if (mine === this.seq) this.error.set('The policy versions could not be read.');
    }
  }

  /** Downloads the policy versions as CSV: a header line, then one line per version. */
  protected async exportCsv(): Promise<void> {
    this.error.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    try {
      const versions = await this.versions.fetch(sheet.id, this.session.user() ?? '');
      const rows = [['version', 'from', 'key', 'value', 'claims', 'due-total']].concat(
        versions.map((v) => [String(v.version), v.from, v.key, v.value, String(v.claims), v.dueTotal]),
      );
      const text = rows.map((r) => r.map(csvValue).join(',') + '\n').join('');
      const url = URL.createObjectURL(new Blob([text], { type: 'text/csv;charset=utf-8' }));
      const a = document.createElement('a');
      a.href = url;
      a.download = `policy-${sheet.id}.csv`;
      document.body.appendChild(a);
      a.click();
      a.remove();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch {
      this.error.set('The policy versions could not be read.');
    }
  }
}

/** A CSV field, quoted when it holds a comma, quote or line break. */
function csvValue(v: string): string {
  return /[",\r\n]/.test(v) ? `"${v.replace(/"/g, '""')}"` : v;
}
