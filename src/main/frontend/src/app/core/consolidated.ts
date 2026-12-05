import { HttpBackend, HttpClient, HttpHeaders } from '@angular/common/http';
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
 * sheet shows them, added up. The figures are always the live ones, whatever as-of date the screen is shown at:
 * the active sheet counts live from this screen (or, while an as-of date is set, as read live when it was set);
 * its descendants as read live when the sheet was loaded.
 */
@Injectable({ providedIn: 'root' })
export class Consolidated {
  private readonly injector = inject(EnvironmentInjector);
  private readonly session = inject(Session);
  private readonly people = inject(People);
  private readonly figures = inject(Figures);
  private readonly asOf = inject(AsOf);

  /** Reads the store with no as-of date, so the sheets read here are always live. */
  private readonly backend = inject(HttpBackend);

  /** The descendants' figures added up. */
  private readonly descendants = signal<SheetFigures>({ people: 0, due: 0, overdue: 0 });
  /** The active sheet's live figures, read while an as-of date is set (null: count it from this screen). */
  private readonly active = signal<SheetFigures | null>(null);
  private run = 0;

  readonly peopleCount = computed(() => (this.active()?.people ?? this.people.list().length) + this.descendants().people);
  readonly dueTotal = computed(() => (this.active()?.due ?? this.figures.dueTotal()) + this.descendants().due);
  readonly overdueTotal = computed(
    () => (this.active()?.overdue ?? this.figures.sheetOverdue().total) + this.descendants().overdue,
  );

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
    this.active.set(null);
    if (!sheetId) return;
    if (this.asOf.date()) {
      const live = await this.figuresOf(sheetId, user);
      if (run !== this.run) return;
      this.active.set(live);
    }
    try {
      const ids = await firstValueFrom(
        new HttpClient(this.backend).get<string[]>(`/api/sheets/${encodeURIComponent(sheetId)}/descendants`, {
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

  /**
   * A sheet's live figures as its own screen shows them, worked out by the same services on a copy of their own
   * that reads the store with no as-of date.
   */
  private async figuresOf(id: string, user: string): Promise<SheetFigures> {
    const child = createEnvironmentInjector(
      [
        { provide: HttpClient, useValue: new HttpClient(this.backend) },
        AsOf,
        People,
        Claims,
        Rates,
        Periods,
        Holidays,
        VoidReasons,
        Pools,
        Templates,
        Settings,
        Session,
        Figures,
      ],
      this.injector,
    );
    try {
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
