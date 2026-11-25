import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { csvField, downloadCsv } from '../../core/csv';
import { Session, errorMessage } from '../../core/session';
import { SheetReads } from '../../core/sheet-reads';
import { Claims, counts, money } from '../claims/claims';
import { People, gradeOn } from '../people/people';
import { Rates, claimDueCents } from '../rates/rates';
import { Settings } from './settings';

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
      <button type="button" data-testid="export-policy" [disabled]="busy()" (click)="exportCsv()">Export policy versions (CSV)</button>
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
  private readonly people = inject(People);
  private readonly rates = inject(Rates);
  private readonly settings = inject(Settings);
  private readonly reads = inject(SheetReads);

  private fetch(sheet: string): Promise<PolicyVersion[]> {
    return firstValueFrom(this.http.get<PolicyVersion[]>(`/api/sheets/${encodeURIComponent(sheet)}/policy-versions`));
  }

  /** Download the policy versions as CSV: a version,from,key,value,claims,due-total header, then
   *  one line per version (oldest first) with the count of the claims that count whose policy
   *  version it is, and the due figures of those claims added up. */
  protected async exportCsv(): Promise<void> {
    const sheet = this.session.sheetId();
    this.error.set('');
    if (!sheet) {
      this.error.set('Load a sheet first.');
      return;
    }
    this.busy.set(true);
    try {
      await this.reads.settled();
      const versions = await this.fetch(sheet);
      if (this.session.sheetId() !== sheet) return;
      const froms = versions.map((v) => v.from);
      const versionOn = (date: string) => froms.filter((f) => f === null || f <= date).length;
      const rates = this.rates.chain();
      const floor = this.settings.floorOn();
      const late = this.settings.late();
      const today = this.session.today();
      const held = this.people.holdsById();
      const retired = this.people.retiredById();
      const people = new Map(this.people.list().map((p) => [p.id, p]));
      const tally = new Map<number, { count: number; cents: number }>();
      for (const c of this.claims.list()) {
        const p = people.get(c.personId);
        if (!p || !c.date || !counts(c, held, today, retired)) continue;
        const n = versionOn(c.date);
        const t = tally.get(n) ?? { count: 0, cents: 0 };
        t.count += 1;
        t.cents += claimDueCents(c, gradeOn(p, c.date), rates, floor, late) ?? 0;
        tally.set(n, t);
      }
      const lines = ['version,from,key,value,claims,due-total'];
      for (const v of versions) {
        const t = tally.get(v.version) ?? { count: 0, cents: 0 };
        lines.push([String(v.version), v.from ?? '', v.key, v.value, String(t.count), money(t.cents)].map(csvField).join(','));
      }
      downloadCsv(lines, 'policy-versions.csv');
    } catch (e) {
      this.error.set(errorMessage(e, 'The policy versions could not be read.'));
    } finally {
      this.busy.set(false);
    }
  }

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
      const versions = await this.fetch(sheet);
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
