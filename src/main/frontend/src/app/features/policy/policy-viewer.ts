import { HttpClient } from '@angular/common/http';
import { Component, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { SheetService } from '../../core/sheet.service';

interface PolicyExportLine {
  version: number;
  from: string;
  key: string;
  value: string;
  claims: number;
  dueTotal: string;
}

function csvField(value: string): string {
  return /[",\r\n]/.test(value) ? '"' + value.replace(/"/g, '""') + '"' : value;
}

// The policy viewer: the sheet's policy versions, oldest first, one line each —
// "<version> <from-date or start> <key>=<value> <count of claims whose policy version it is>".
@Component({
  selector: 'app-policy-viewer',
  template: `
    <section aria-labelledby="policy-heading">
      <h2 id="policy-heading">Policy versions</h2>
      <button type="button" data-testid="policy-show" (click)="show()">Show policy versions</button>
      @if (error(); as err) {
        <p role="alert" data-testid="policy-error">{{ err }}</p>
      }
      <button type="button" data-testid="export-policy" (click)="exportCsv()">Export policy versions (CSV)</button>
      @if (exportError(); as err) {
        <p role="alert" data-testid="export-policy-error">{{ err }}</p>
      }
      <ol data-testid="policy-list" aria-label="Policy versions">
        @for (line of lines(); track $index) {
          <li data-testid="policy-line">{{ line }}</li>
        }
      </ol>
    </section>
  `,
})
export class PolicyViewer {
  private readonly http = inject(HttpClient);
  private readonly sheets = inject(SheetService);
  private seq = 0;

  protected readonly lines = signal<string[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly exportError = signal<string | null>(null);

  constructor() {
    // A different sheet: the lines shown belong to the old one.
    effect(() => {
      this.sheets.current()?.id;
      this.seq++;
      this.lines.set([]);
      this.error.set(null);
      this.exportError.set(null);
    });
  }

  protected async show(): Promise<void> {
    const seq = ++this.seq;
    this.lines.set([]);
    this.error.set(null);
    const sheet = this.sheets.current();
    if (!sheet) return;
    try {
      const lines = await firstValueFrom(
        this.http.get<string[]>(`/api/sheets/${encodeURIComponent(sheet.id)}/policy-versions`),
      );
      if (seq === this.seq) this.lines.set(lines);
    } catch {
      if (seq === this.seq) this.error.set('The policy versions could not be read.');
    }
  }

  /** Download the policy versions as CSV: each with its claims' count and the due of those that count, added up. */
  protected async exportCsv(): Promise<void> {
    this.exportError.set(null);
    const sheet = this.sheets.current();
    if (!sheet) {
      this.exportError.set('Load a sheet first.');
      return;
    }
    try {
      const versions = await firstValueFrom(
        this.http.get<PolicyExportLine[]>(`/api/sheets/${encodeURIComponent(sheet.id)}/policy-export`),
      );
      const lines = ['version,from,key,value,claims,due-total'];
      for (const v of versions) {
        lines.push([String(v.version), v.from, v.key, v.value, String(v.claims), v.dueTotal].map(csvField).join(','));
      }
      const blob = new Blob([lines.map((l) => l + '\n').join('')], { type: 'text/csv;charset=utf-8' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = 'policy-versions.csv';
      document.body.appendChild(a);
      a.click();
      a.remove();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch {
      this.exportError.set('The policy versions could not be exported.');
    }
  }
}
