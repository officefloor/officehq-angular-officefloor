import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { EnvironmentInjector, Injectable, createEnvironmentInjector, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { asOfInterceptor } from '../../core/as-of-interceptor';
import { Session } from '../../core/session';
import { ClaimsStore } from '../claims/claims-store';
import { PeopleStore, gradeOn, liveHolds } from '../people/people-store';
import { PeriodsStore } from '../periods/periods-store';
import { PoolsStore } from '../pools/pools-store';
import { NA, RatesStore, fixed2 } from '../rates/rates-store';
import { SettingsStore } from '../settings/settings-store';
import { DueTotals } from '../summary/due-totals';

/** Another sheet of the tree, as the store holds it. */
interface TreeSheet {
  id: string;
  today: string;
}

/** A person as the tree export lists them: name, grade in force on the sheet's today, due-total as shown. */
export interface TreePersonLine {
  sheet: string;
  name: string;
  grade: string;
  due: string;
}

/**
 * Reads the people of the other sheets of the active sheet's tree (its ancestors and descendants, by
 * sheet id), each sheet's people in its list order with their figures as that sheet shows them.
 */
@Injectable({ providedIn: 'root' })
export class TreeExport {
  private readonly http = inject(HttpClient);
  private readonly injector = inject(EnvironmentInjector);
  private readonly session = inject(Session);

  /** The lines of the tree's other sheets, ordered by sheet id. */
  async otherSheets(sheetId: string): Promise<TreePersonLine[]> {
    const sheets = await firstValueFrom(this.http.get<TreeSheet[]>(`/api/sheets/${encodeURIComponent(sheetId)}/tree`));
    const all = await Promise.all(sheets.map((s) => this.linesOf(s)));
    return all.flat();
  }

  /** A sheet's people as that sheet shows them: read into stores of its own and worked out the same way. */
  private async linesOf(sheet: TreeSheet): Promise<TreePersonLine[]> {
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
      const today = session.today();
      claims.held.set(new Map(people.people().map((p) => [p.id, liveHolds(p, today)])));
      const due = injector.get(DueTotals).dueCents();
      return people.people().map((p) => {
        const cents = due.get(p.id);
        return { sheet: sheet.id, name: p.name, grade: gradeOn(p, today ?? ''), due: cents === undefined ? NA : fixed2(cents) };
      });
    } finally {
      injector.destroy();
    }
  }
}
