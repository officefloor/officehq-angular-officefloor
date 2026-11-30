import { Component, computed, inject, signal } from '@angular/core';
import { ClaimsStore } from '../claims/claims-store';
import { Session } from '../../core/session';
import { fixed2 } from '../rates/rates-store';
import { DueTotals } from '../summary/due-totals';
import { SettingsStore } from './settings-store';

/** A CSV field: quoted, with its quotes doubled, when it holds a comma, quote or line break. */
function csvField(v: string): string {
  return /[",\r\n]/.test(v) ? '"' + v.replace(/"/g, '""') + '"' : v;
}

/** One policy version as shown: its number, from-date (or start), the setting it changed and its claims. */
export interface PolicyLine {
  version: number;
  from: string;
  key: string;
  value: string;
  claims: number;
}

// The sheet's policy versions, oldest first: each with its from-date (start when it counts always),
// the policy setting it changed and how many claims have it as their policy version.
@Component({
  selector: 'app-policy-versions',
  template: `
    <section aria-labelledby="policy-versions-heading">
      <h2 id="policy-versions-heading">Policy versions</h2>
      <button type="button" data-testid="policy-show" (click)="shown.set(true)">Show policy versions</button>
      <button type="button" data-testid="export-policy" (click)="exportCsv()">Export policy versions (CSV)</button>
      @if (shown()) {
        <ol aria-label="Policy versions, oldest first">
          @for (l of lines(); track l.version) {
            <li data-testid="policy-line">{{ l.version }} {{ l.from }} {{ l.key }}={{ l.value }} {{ l.claims }}</li>
          } @empty {
            <li>No policy versions.</li>
          }
        </ol>
      }
    </section>
  `,
})
export class PolicyVersions {
  private readonly settings = inject(SettingsStore);
  private readonly claims = inject(ClaimsStore);
  private readonly dueTotals = inject(DueTotals);
  private readonly session = inject(Session);

  /** Whether the list is shown. */
  readonly shown = signal(false);

  /** A line per policy version, oldest first, with the count of claims whose policy version it is. */
  readonly lines = computed<PolicyLine[]>(() => {
    const counts = new Map<number, number>();
    for (const c of this.claims.claims()) {
      const v = this.settings.policyVersionOn(c.date);
      counts.set(v, (counts.get(v) ?? 0) + 1);
    }
    return this.settings.policyVersions().map((p) => ({
      version: p.version,
      from: p.from ?? 'start',
      key: p.key,
      value: p.value ?? '',
      claims: counts.get(p.version) ?? 0,
    }));
  });

  /**
   * Downloads the policy versions as CSV, oldest first: version, from-date, key, value, how many claims
   * have it as their policy version and the due of those of them that count, added up.
   */
  protected exportCsv(): void {
    const due = this.dueTotals.byPolicyVersion();
    const rows = ['version,from,key,value,claims,due-total'];
    for (const l of this.lines()) {
      rows.push([String(l.version), l.from, l.key, l.value, String(l.claims), fixed2(due.get(l.version) ?? 0n)].map(csvField).join(','));
    }
    const blob = new Blob([rows.join('\n') + '\n'], { type: 'text/csv;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `policy-${this.session.sheetId() ?? 'sheet'}.csv`;
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 0);
  }
}
