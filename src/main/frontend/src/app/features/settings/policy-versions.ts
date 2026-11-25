import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session, errorMessage } from '../../core/session';
import { Claims } from '../claims/claims';

/** A policy version as the store holds it: its number, the date it is in force from (null: none),
 *  the policy setting it changed and the value it set. */
interface PolicyVersion {
  version: number;
  from: string | null;
  key: string;
  value: string;
}

/** The sheet's policy versions, shown on request: one line per version, oldest first, as
 *  `<version> <from or start> <key>=<value> <count>`, the count being the claims whose policy
 *  version (the number of versions in force on the claim's date) it is. */
@Component({
  selector: 'app-policy-versions',
  template: `
    <section aria-labelledby="policy-versions-heading">
      <h3 id="policy-versions-heading">Policy versions</h3>
      <button type="button" data-testid="policy-show" [disabled]="busy()" (click)="show()">Show policy versions</button>
      @if (error()) {
        <p role="alert" data-testid="policy-error">{{ error() }}</p>
      }
      <ul aria-labelledby="policy-versions-heading">
        @for (l of lines(); track $index) {
          <li data-testid="policy-line">{{ l }}</li>
        }
      </ul>
    </section>
  `,
})
export class PolicyVersions {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly claims = inject(Claims);
  protected readonly lines = signal<string[]>([]);
  protected readonly busy = signal(false);
  protected readonly error = signal('');

  protected async show(): Promise<void> {
    const sheet = this.session.sheetId();
    this.error.set('');
    this.lines.set([]);
    if (!sheet) {
      this.error.set('Load a sheet first.');
      return;
    }
    this.busy.set(true);
    try {
      const versions = await firstValueFrom(
        this.http.get<PolicyVersion[]>(`/api/sheets/${encodeURIComponent(sheet)}/policy-versions`),
      );
      if (this.session.sheetId() !== sheet) return;
      const froms = versions.map((v) => v.from);
      const versionOn = (date: string) => froms.filter((f) => f === null || f <= date).length;
      const counts = new Map<number, number>();
      for (const c of this.claims.list()) {
        if (c.status === 'DELETED') continue;
        const n = versionOn(c.date);
        counts.set(n, (counts.get(n) ?? 0) + 1);
      }
      this.lines.set(
        versions.map((v) => `${v.version} ${v.from ?? 'start'} ${v.key}=${v.value} ${counts.get(v.version) ?? 0}`),
      );
    } catch (e) {
      this.error.set(errorMessage(e, 'The policy versions could not be read.'));
    } finally {
      this.busy.set(false);
    }
  }
}
