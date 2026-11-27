import { Component, input, signal } from '@angular/core';
import { PolicyVersionLine } from '../../core/session';

const csvField = (v: string): string => (/[",\r\n]/.test(v) ? '"' + v.replace(/"/g, '""') + '"' : v);

/** The sheet's policy versions, oldest first: one line per version with how many claims fall under it; they
 *  download as CSV with each version's claim count and the due of its claims that count, added up. */
@Component({
  selector: 'app-policy-versions',
  template: `
    <section aria-labelledby="policy-versions-heading">
      <h3 id="policy-versions-heading">Policy versions</h3>
      <button type="button" data-testid="policy-show" (click)="shown.set(true)">Show policy versions</button>
      <button type="button" data-testid="export-policy" (click)="exportCsv()">Export policy versions CSV</button>
      @if (shown()) {
        @if (versions().length === 0) {
          <p>No policy versions yet.</p>
        } @else {
          <ul>
            @for (v of versions(); track v.version) {
              <li data-testid="policy-line">{{ line(v) }}</li>
            }
          </ul>
        }
      }
    </section>
  `,
})
export class PolicyVersions {
  readonly sheetId = input('');
  readonly versions = input<PolicyVersionLine[]>([]);
  protected readonly shown = signal(false);

  /** <version> <from or start> <key>=<value> <claim count> */
  protected line(v: PolicyVersionLine): string {
    return `${v.version} ${v.from ?? 'start'} ${v.key}=${v.value ?? ''} ${v.claims}`;
  }

  /** Download the versions as CSV, oldest first: version,from,key,value,claims,due-total. */
  protected exportCsv(): void {
    const lines = ['version,from,key,value,claims,due-total'];
    for (const v of this.versions()) {
      lines.push(
        [String(v.version), v.from ?? '', v.key, v.value ?? '', String(v.claims), v.dueTotal ?? '0.00']
          .map(csvField)
          .join(','),
      );
    }
    const blob = new Blob([lines.join('\n') + '\n'], { type: 'text/csv;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `policy-versions-${this.sheetId()}.csv`;
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }
}
