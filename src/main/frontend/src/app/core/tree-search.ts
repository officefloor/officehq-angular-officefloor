import { HttpBackend, HttpClient, HttpHeaders } from '@angular/common/http';
import { EnvironmentInjector, Injectable, createEnvironmentInjector, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { AsOf } from './as-of';
import { Preview } from './preview';
import { Claims, money } from './claims';
import { Figures } from './figures';
import { Holidays } from './holidays';
import { People, Person, gradeOn, nameWithGrade } from './people';

type Row<T> = (sheetId: string, p: Person, today: string, due: number | null) => T[];
import { Periods } from './periods';
import { Pools } from './pools';
import { Rates } from './rates';
import { Plans } from './plans';
import { Crews } from './crews';
import { Notes } from './notes';
import { Openings } from './openings';
import { PoolHistory } from './pool-history';
import { Session } from './session';
import { Settings } from './settings';
import { Templates } from './templates';
import { VoidReasons } from './void-reasons';
import { Grades } from './grades';

/** Whether the person's name or one of their aliases contains the text, case ignored. */
function matches(p: Person, text: string): boolean {
  const t = text.toLowerCase();
  return [p.name, ...(p.aliases ?? [])].some((n) => n.toLowerCase().includes(t));
}

/**
 * Searches the active sheet and every other sheet of its tree for people by name or alias: one line per person as
 * "<sheet id> <name> <due-total>", the active sheet's people first in list order (as this screen shows them), then
 * the other sheets' by sheet id, each sheet's in its list order with its due-total as that sheet shows it live.
 */
@Injectable({ providedIn: 'root' })
export class TreeSearch {
  private readonly injector = inject(EnvironmentInjector);
  private readonly session = inject(Session);
  private readonly people = inject(People);
  private readonly figures = inject(Figures);
  private readonly backend = inject(HttpBackend);

  async search(text: string): Promise<string[]> {
    return this.collect((sheetId, p, today, due) =>
      matches(p, text) ? [line(sheetId, p, today, due)] : [],
    );
  }

  /**
   * The people of the whole tree as CSV rows [sheet, name, grade, due-total]: the active sheet's first in list order,
   * then the other sheets' by sheet id, each with its grade in force on that sheet's today and due-total as shown.
   */
  async exportRows(): Promise<string[][]> {
    return this.collect((sheetId, p, today, due) => [
      [sheetId, p.name, gradeOn(p, today), due === null ? 'n/a' : money(due)],
    ]);
  }

  /** Maps every person of the tree — this sheet first, then the others by sheet id — through the row function. */
  private async collect<T>(row: Row<T>): Promise<T[]> {
    const sheet = this.session.sheet();
    if (!sheet) return [];
    const user = this.session.user() ?? '';
    const today = sheet.today ?? '';
    const lines = this.people.list().flatMap((p) => row(sheet.id, p, today, this.figures.personDue(p)));
    const ids = await firstValueFrom(
      new HttpClient(this.backend).get<string[]>(`/api/sheets/${encodeURIComponent(sheet.id)}/tree`, {
        headers: new HttpHeaders({ 'X-User': user }),
      }),
    );
    const others = await Promise.all(ids.map((id) => this.linesOf(id, user, row)));
    return [...lines, ...others.flat()];
  }

  /** The rows of another sheet's people, read live by the same services on a copy of their own. */
  private async linesOf<T>(id: string, user: string, row: Row<T>): Promise<T[]> {
    const child = createEnvironmentInjector(
      [
        { provide: HttpClient, useValue: new HttpClient(this.backend) },
        AsOf,
        Preview,
        People,
        Claims,
        Rates,
        Periods,
        Holidays,
        VoidReasons,
        Grades,
        Pools,
        Templates,
        Settings,
        Session,
        Figures,
        // every per-sheet list Session fills, so loading another sheet here never replaces the active sheet's
        Plans,
        Crews,
        Notes,
        Openings,
        PoolHistory,
      ],
      this.injector,
    );
    try {
      const session = child.get(Session);
      session.user.set(user);
      await session.loadSheet(id);
      const figures = child.get(Figures);
      const today = session.sheet()?.today ?? '';
      return child
        .get(People)
        .list()
        .flatMap((p) => row(id, p, today, figures.personDue(p)));
    } finally {
      child.destroy();
    }
  }
}

function line(sheetId: string, p: Person, today: string, due: number | null): string {
  return `${sheetId} ${nameWithGrade(p, today)} ${due === null ? 'n/a' : money(due)}`;
}
