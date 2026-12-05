import { HttpClient, HttpHeaders } from '@angular/common/http';
import { EnvironmentInjector, Injectable, computed, createEnvironmentInjector, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { AsOf } from './as-of';
import { Claims } from './claims';
import { Figures } from './figures';
import { Holidays } from './holidays';
import { People } from './people';
import { Periods } from './periods';
import { Pools } from './pools';
import { Rates } from './rates';
import { Session } from './session';
import { Settings } from './settings';
import { Templates } from './templates';
import { VoidReasons } from './void-reasons';

/** One sheet's figures as its own screen shows them: people, due-total and overdue-total (cents). */
interface SheetFigures {
  people: number;
  due: number;
  overdue: number;
}

/**
 * The consolidated figures over the active sheet and all its descendants (its children — the sheets naming it as
 * their parent — theirs, and so on): the number of people, and each sheet's due-total and overdue-total as that
 * sheet shows them, added up. The active sheet counts live; its descendants as read when the sheet was loaded.
 */
@Injectable({ providedIn: 'root' })
export class Consolidated {
  private readonly http = inject(HttpClient);
  private readonly injector = inject(EnvironmentInjector);
  private readonly session = inject(Session);
  private readonly people = inject(People);
  private readonly figures = inject(Figures);
  private readonly asOf = inject(AsOf);

  /** The descendants' figures added up. */
  private readonly descendants = signal<SheetFigures>({ people: 0, due: 0, overdue: 0 });
  private run = 0;

  readonly peopleCount = computed(() => this.people.list().length + this.descendants().people);
  readonly dueTotal = computed(() => this.figures.dueTotal() + this.descendants().due);
  readonly overdueTotal = computed(() => this.figures.sheetOverdue().total + this.descendants().overdue);

  constructor() {
    effect(() => {
      const sheet = this.session.sheet();
      const user = this.session.user() ?? '';
      untracked(() => void this.refresh(sheet?.id ?? null, user));
    });
  }

  /** Re-reads the descendants of the sheet and adds up their figures. */
  private async refresh(sheetId: string | null, user: string): Promise<void> {
    const run = ++this.run;
    this.descendants.set({ people: 0, due: 0, overdue: 0 });
    if (!sheetId) return;
    try {
      const ids = await firstValueFrom(
        this.http.get<string[]>(`/api/sheets/${encodeURIComponent(sheetId)}/descendants`, {
          headers: new HttpHeaders({ 'X-User': user }),
        }),
      );
      const all = await Promise.all(ids.map((id) => this.figuresOf(id, user)));
      if (run !== this.run) return;
      this.descendants.set(
        all.reduce((s, f) => ({ people: s.people + f.people, due: s.due + f.due, overdue: s.overdue + f.overdue }), {
          people: 0,
          due: 0,
          overdue: 0,
        }),
      );
    } catch {
      // the descendants could not be read: the active sheet's own figures stand
    }
  }

  /** A sheet's figures as its own screen shows them, worked out by the same services on a copy of their own. */
  private async figuresOf(id: string, user: string): Promise<SheetFigures> {
    const child = createEnvironmentInjector(
      [AsOf, People, Claims, Rates, Periods, Holidays, VoidReasons, Pools, Templates, Settings, Session, Figures],
      this.injector,
    );
    try {
      child.get(AsOf).date.set(this.asOf.date());
      const session = child.get(Session);
      session.user.set(user);
      await session.loadSheet(id);
      const figures = child.get(Figures);
      return {
        people: child.get(People).list().length,
        due: figures.dueTotal(),
        overdue: figures.sheetOverdue().total,
      };
    } catch {
      return { people: 0, due: 0, overdue: 0 };
    } finally {
      child.destroy();
    }
  }
}
