import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { Component, EnvironmentInjector, createEnvironmentInjector, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { asOfInterceptor } from '../../core/as-of-interceptor';
import { Session } from '../../core/session';
import { ClaimsStore } from '../claims/claims-store';
import { PeopleStore, liveHolds, nameWithGrade } from '../people/people-store';
import { PeriodsStore } from '../periods/periods-store';
import { PoolsStore } from '../pools/pools-store';
import { NA, RatesStore, fixed2 } from '../rates/rates-store';
import { SettingsStore } from '../settings/settings-store';
import { DueTotals } from '../summary/due-totals';

/** A sheet of the tree, as the store holds it. */
interface TreeSheet {
  id: string;
  today: string;
}

// Searches the active sheet and every other sheet of its tree (its ancestors and descendants) for the
// people whose name or an alias contains the typed text, case ignored: one line per person, as
// "<sheet id> <name> <due-total>", the active sheet's people first in list order, then the other sheets'
// by sheet id. Each sheet is read afresh as it stands now and its due-totals worked out as it shows them.
@Component({
  selector: 'app-tree-search',
  template: `
    <section aria-label="Tree search" class="tree-search">
      <form (submit)="search($event)" class="inline">
        <label for="search-name">Search the tree for a name or alias</label>
        <input id="search-name" data-testid="search-name" [value]="text()" (input)="text.set($any($event.target).value)" />
        <button type="submit" data-testid="search" [disabled]="searching()">Search</button>
        <span>Found <strong data-testid="search-count">{{ lines()?.length ?? '' }}</strong></span>
      </form>
      @if (error(); as err) {
        <p role="alert" class="error" data-testid="search-error">{{ err }}</p>
      }
      <ul>
        @for (line of lines() ?? []; track $index) {
          <li data-testid="search-line">{{ line }}</li>
        }
      </ul>
    </section>
  `,
})
export class TreeSearch {
  private readonly http = inject(HttpClient);
  private readonly injector = inject(EnvironmentInjector);
  private readonly session = inject(Session);

  protected readonly text = signal('');
  protected readonly searching = signal(false);
  /** The lines of the last search; null while one runs or before the first. */
  protected readonly lines = signal<string[] | null>(null);
  protected readonly error = signal<string | null>(null);
  private searches = 0;

  protected async search(event: Event): Promise<void> {
    event.preventDefault();
    const sheetId = this.session.sheetId();
    const today = this.session.sheetToday();
    if (!sheetId || today === null) return;
    const run = ++this.searches;
    this.lines.set(null);
    this.error.set(null);
    this.searching.set(true);
    const needle = this.text().trim().toLowerCase();
    try {
      const others = await firstValueFrom(
        this.http.get<TreeSheet[]>(`/api/sheets/${encodeURIComponent(sheetId)}/tree`),
      );
      const sheets: TreeSheet[] = [{ id: sheetId, today }, ...others];
      const found = await Promise.all(sheets.map((s) => this.linesOf(s, needle)));
      if (run === this.searches) this.lines.set(found.flat());
    } catch {
      if (run === this.searches) this.error.set('The tree could not be searched.');
    } finally {
      if (run === this.searches) this.searching.set(false);
    }
  }

  /** The sheet's matching people as lines, in list order, read into stores of their own. */
  private async linesOf(sheet: TreeSheet, needle: string): Promise<string[]> {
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
      session.asOf.set(null);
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
      const day = session.today();
      claims.held.set(new Map(people.people().map((p) => [p.id, liveHolds(p, day)])));
      const due = injector.get(DueTotals).dueCents();
      const aliases = people.aliases();
      const matches = (s: string) => s.toLowerCase().includes(needle);
      return people
        .people()
        .filter((p) => matches(p.name) || (aliases.get(p.id) ?? []).some(matches))
        .map((p) => {
          const d = due.get(p.id);
          return `${sheet.id} ${nameWithGrade(p, day ?? '')} ${d === undefined ? NA : fixed2(d)}`;
        });
    } finally {
      injector.destroy();
    }
  }
}
