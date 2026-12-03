import { HttpClient } from '@angular/common/http';
import { Component, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

/** A policy version as the server reports it. */
interface PolicyVersion {
  version: number;
  /** yyyy-mm-dd; null: none (counts from the start). */
  from: string | null;
  key: string;
  value: string | null;
  /** The number of the sheet's claims under this version. */
  claims: number;
  /** The due of this version's claims that count, added up (two decimals). */
  dueTotal: string;
}

/** Shows the sheet's policy versions on request: one line per version, oldest first. */
@Component({
  selector: 'app-policy-versions',
  template: `
    <button type="button" data-testid="policy-show" (click)="show()">Show policy versions</button>
    <button type="button" data-testid="export-policy" (click)="exportCsv()">Export policy versions as CSV</button>
    @if (error()) {
      <p role="alert" data-testid="policy-error">{{ error() }}</p>
    }
    <ul aria-label="Policy versions">
      @for (v of versions(); track v.version) {
        <li data-testid="policy-line">{{ v.version }} {{ v.from ?? 'start' }} {{ v.key }}={{ v.value ?? '' }} {{ v.claims }}</li>
      }
    </ul>
  `,
})
export class PolicyVersions {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  protected readonly versions = signal<PolicyVersion[]>([]);
  protected readonly error = signal('');
  private request = 0;

  constructor() {
    // a sheet (re-)load drops the lines shown for the one before
    effect(() => {
      this.session.loads();
      untracked(() => {
        this.request++;
        this.versions.set([]);
        this.error.set('');
      });
    });
  }

  protected async show(): Promise<void> {
    const token = ++this.request;
    this.error.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    try {
      const res = await firstValueFrom(
        this.http.get<{ versions: PolicyVersion[] }>(`/api/sheets/${encodeURIComponent(sheet.id)}/policy-versions`),
      );
      if (token === this.request) this.versions.set(res.versions);
    } catch {
      if (token === this.request) this.error.set('The policy versions could not be read.');
    }
  }

  /** Downloads the policy versions as CSV: version,from,key,value,claims,due-total, oldest first. */
  protected async exportCsv(): Promise<void> {
    this.error.set('');
    await this.session.settled();
    const sheet = this.session.sheet();
    if (!sheet) return;
    let versions: PolicyVersion[];
    try {
      const res = await firstValueFrom(
        this.http.get<{ versions: PolicyVersion[] }>(`/api/sheets/${encodeURIComponent(sheet.id)}/policy-versions`),
      );
      versions = res.versions;
    } catch {
      this.error.set('The policy versions could not be read.');
      return;
    }
    const lines = [['version', 'from', 'key', 'value', 'claims', 'due-total']];
    for (const v of versions) {
      lines.push([String(v.version), v.from ?? '', v.key, v.value ?? '', String(v.claims), v.dueTotal]);
    }
    const field = (v: string) => (/[",\r\n]/.test(v) ? `"${v.replace(/"/g, '""')}"` : v);
    const csv = lines.map((l) => l.map(field).join(',') + '\n').join('');
    const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }));
    const a = document.createElement('a');
    a.href = url;
    a.download = `policy-versions-${sheet.id}.csv`;
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }
}
