import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { Component, EnvironmentInjector, createEnvironmentInjector, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { asOfInterceptor } from '../../core/as-of-interceptor';
import { Session } from '../../core/session';
import { ClaimsStore } from '../claims/claims-store';
import { Grade, PeopleStore, liveHolds } from '../people/people-store';
import { GradesStore } from '../grades/grades-store';
import { PeriodsStore } from '../periods/periods-store';
import { PoolsStore } from '../pools/pools-store';
import { RatesStore, fixed2 } from '../rates/rates-store';
import { SettingsStore } from '../settings/settings-store';
import { DueTotals } from '../summary/due-totals';

/** A sheet as the store holds it. */
interface FoundSheet {
  id: string;
  today: string;
}

// Compares this sheet with another by id: per grade of this sheet, "<grade> <this> <other>" — each the
// grade's due-total as that sheet's summary shows it (0.00 for a grade the other sheet has no one on).
// A sheet that was never loaded gives no lines.
@Component({
  selector: 'app-sheet-compare',
  template: `
    <section aria-labelledby="sheet-compare-heading">
      <h2 id="sheet-compare-heading">Compare with another sheet</h2>
      <form (submit)="compare($event)" class="inline">
        <label for="compare-sheet">Other sheet id</label>
        <input id="compare-sheet" data-testid="compare-sheet"
          [value]="other()" (input)="other.set($any($event.target).value)" />
        <button type="submit" data-testid="compare">Compare</button>
      </form>
      @if (lines(); as all) {
        <ul aria-label="Sheet comparison">
          @for (line of all; track $index) {
            <li data-testid="compare-line">{{ line }}</li>
          }
        </ul>
      }
    </section>
  `,
})
export class SheetCompare {
  private readonly http = inject(HttpClient);
  private readonly injector = inject(EnvironmentInjector);
  private readonly session = inject(Session);
  private readonly grades = inject(GradesStore);
  private readonly totals = inject(DueTotals);
  protected readonly other = signal('');
  protected readonly lines = signal<string[] | null>(null);
  private reads = 0;

  protected async compare(event: Event): Promise<void> {
    event.preventDefault();
    const read = ++this.reads;
    this.lines.set(null);
    const otherId = this.other().trim();
    if (!this.session.sheetId() || !otherId) {
      this.lines.set([]);
      return;
    }
    const mine = this.totals.gradeDueCents();
    try {
      const found = await firstValueFrom(
        this.http.get<FoundSheet[]>(`/api/sheets/${encodeURIComponent(otherId)}/lookup`),
      );
      if (found.length === 0) {
        if (read === this.reads) this.lines.set([]);
        return;
      }
      const theirs = await this.gradesOf(found[0]);
      if (read === this.reads) {
        // this sheet's grades in order, then any the other sheet has that this one does not
        const grades = [...new Set([...this.grades.codes(), ...mine.keys(), ...theirs.keys()])];
        this.lines.set(grades.map((g) => `${g} ${fixed2(mine.get(g) ?? 0n)} ${fixed2(theirs.get(g) ?? 0n)}`));
      }
    } catch {
      if (read === this.reads) this.lines.set([]);
    }
  }

  /** The other sheet's per-grade due-totals, worked out in stores of its own as that sheet shows them now. */
  private async gradesOf(sheet: FoundSheet): Promise<Map<Grade, bigint>> {
    const injector = createEnvironmentInjector(
      [
        provideHttpClient(withInterceptors([asOfInterceptor])),
        Session, ClaimsStore, PoolsStore, PeopleStore, RatesStore, PeriodsStore, SettingsStore, DueTotals,
      ],
      this.injector,
    );
    try {
      const session = injector.get(Session);
      session.user.set(this.session.user());
      session.sheetId.set(sheet.id);
      session.sheetToday.set(sheet.today);
      const people = injector.get(PeopleStore);
      const claims = injector.get(ClaimsStore);
      await Promise.all([
        people.load(sheet.id),
        claims.load(sheet.id),
        injector.get(RatesStore).load(sheet.id),
        injector.get(PeriodsStore).load(sheet.id),
        injector.get(SettingsStore).load(sheet.id),
        injector.get(PoolsStore).load(sheet.id),
      ]);
      claims.held.set(new Map(people.people().map((p) => [p.id, liveHolds(p, session.today())])));
      return new Map(injector.get(DueTotals).gradeDueCents());
    } finally {
      injector.destroy();
    }
  }
}
