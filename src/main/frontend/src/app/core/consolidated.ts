import { HttpBackend, HttpClient, HttpHeaders } from '@angular/common/http';
import { EnvironmentInjector, Injectable, computed, createEnvironmentInjector, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { AsOf } from './as-of';
import { Preview } from './preview';
import { Claims } from './claims';
import { Figures, trimmedSum } from './figures';
import { Holidays } from './holidays';
import { People } from './people';
import { Periods } from './periods';
import { Pools } from './pools';
import { Rates } from './rates';
import { Plans } from './plans';
import { Crews } from './crews';
import { Notes } from './notes';
import { Openings } from './openings';
import { PoolHistory } from './pool-history';
import { PoolCuts } from './pool-cuts';
import { Session } from './session';
import { Settings } from './settings';
import { Templates } from './templates';
import { VoidReasons } from './void-reasons';
import { Grades } from './grades';

/**
 * One sheet's figures as its own screen shows them: each person's names (their name and aliases), each person's
 * due-total (cents; the n/a ones left out) and overdue-total (cents), untrimmed, per grade the due-totals of the
 * people on it not retired (cents), and per status the number of claims in it.
 */
interface SheetFigures {
  names: string[][];
  dues: number[];
  overdues: number[];
  grades: Record<string, number>;
  statuses: Record<string, number>;
  /** How many counted claims are overdue. */
  overdueCount: number;
  /** Each person's settled-total, open-total and cut total (cents), untrimmed. */
  settleds: number[];
  opens: number[];
  cuts: number[];
}

const NONE: SheetFigures = { names: [], dues: [], overdues: [], grades: {}, statuses: {}, overdueCount: 0, settleds: [], opens: [], cuts: [] };

/** A name as names are compared: surrounding spaces and case ignored. */
function nameKey(n: string): string {
  return n.trim().toLowerCase();
}

/**
 * How many distinct people the lists of names make: two whose names or aliases match (as names are compared) are one
 * person, and so on transitively.
 */
function distinctPeople(people: string[][]): number {
  const parent = people.map((_, i) => i);
  const find = (i: number): number => {
    while (parent[i] !== i) i = parent[i] = parent[parent[i]];
    return i;
  };
  const owner = new Map<string, number>();
  people.forEach((names, i) => {
    for (const n of names) {
      const k = nameKey(n);
      if (!k) continue;
      const o = owner.get(k);
      if (o === undefined) owner.set(k, i);
      else parent[find(i)] = find(o);
    }
  });
  return people.filter((_, i) => find(i) === i).length;
}

function add(a: Record<string, number>, b: Record<string, number>): Record<string, number> {
  const out = { ...a };
  for (const [k, v] of Object.entries(b)) out[k] = (out[k] ?? 0) + v;
  return out;
}

function sumOf(a: SheetFigures, b: SheetFigures): SheetFigures {
  return {
    names: [...a.names, ...b.names],
    dues: [...a.dues, ...b.dues],
    overdues: [...a.overdues, ...b.overdues],
    grades: add(a.grades, b.grades),
    statuses: add(a.statuses, b.statuses),
    overdueCount: a.overdueCount + b.overdueCount,
    settleds: [...a.settleds, ...b.settleds],
    opens: [...a.opens, ...b.opens],
    cuts: [...a.cuts, ...b.cuts],
  };
}

/**
 * The consolidated figures over the active sheet and all its descendants (its children — the sheets naming it as
 * their parent — theirs, and so on): the number of people, each counted once across the tree (people whose names or
 * aliases match, as names are compared, are one person), and the due-total, overdue-total, settled-total, open-total
 * and cut total trimmed once over the
 * whole tree: every person's figure on every sheet, leaving out the single highest and lowest when three or more
 * people have one (see trimmedSum). They are shown at the screen's as-of date: with none, the active sheet counts live
 * from this screen and its descendants as read live when the sheet was loaded; while one is set, every sheet of the
 * tree counts as it stood at the end of that date, with that date as its today — the active sheet from this screen
 * (which shows it so), its descendants as read as of that date when the sheet was loaded.
 */
/** Each person's due-total on a sheet (cents), the n/a ones left out, untrimmed. */
function dueFigures(people: People, figures: Figures): number[] {
  return people.list().map((p) => figures.personDue(p)).filter((d): d is number => d !== null);
}

/** Each person's overdue-total on a sheet (cents), untrimmed. */
function overdueFigures(figures: Figures): number[] {
  return [...figures.overdueByPerson().values()].map((o) => o.total);
}

/** Each person's settled-total on a sheet (cents), untrimmed. */
function settledFigures(figures: Figures): number[] {
  return [...figures.splitByPerson().values()].map((s) => s.settled);
}

/** Each person's open-total on a sheet (cents), untrimmed. */
function openFigures(figures: Figures): number[] {
  return [...figures.splitByPerson().values()].map((s) => s.open);
}

/** Each person's cut total on a sheet (cents), untrimmed; 0 for a person with no cut. */
function cutFigures(poolCuts: PoolCuts): number[] {
  return poolCuts.everyPerson().map((c) => Number(c));
}

@Injectable({ providedIn: 'root' })
export class Consolidated {
  private readonly injector = inject(EnvironmentInjector);
  private readonly session = inject(Session);
  private readonly people = inject(People);
  private readonly figures = inject(Figures);
  private readonly poolCuts = inject(PoolCuts);
  private readonly asOf = inject(AsOf);
  private readonly preview = inject(Preview);

  /** Reads the store directly, with the as-of date given for each read (none: live). */
  private readonly backend = inject(HttpBackend);

  /** The descendants' figures added up. */
  private readonly descendants = signal<SheetFigures>(NONE);
  private run = 0;

  readonly peopleCount = computed(() =>
    distinctPeople([...this.people.list().map((p) => [p.name, ...p.aliases]), ...this.descendants().names]),
  );
  readonly dueTotal = computed(() => trimmedSum([...dueFigures(this.people, this.figures), ...this.descendants().dues]));
  readonly overdueTotal = computed(() =>
    trimmedSum([...overdueFigures(this.figures), ...this.descendants().overdues]),
  );
  /** The settled-total, open-total and cut total trimmed once over the tree (see trimmedSum). */
  readonly settledTotal = computed(() => trimmedSum([...settledFigures(this.figures), ...this.descendants().settleds]));
  readonly openTotal = computed(() => trimmedSum([...openFigures(this.figures), ...this.descendants().opens]));
  readonly cutTotal = computed(() => trimmedSum([...cutFigures(this.poolCuts), ...this.descendants().cuts]));
  /** Per grade: the due-totals (cents) of the people on it, retired people left out, added up over the tree. */
  readonly gradeDues = computed(() => {
    const desc = this.descendants().grades;
    return this.figures.gradeDues().map((g) => ({ grade: g.grade, due: g.due + (desc[g.grade] ?? 0) }));
  });
  /** Per status: the number of claims in it over the tree. */
  readonly statusCounts = computed(() => {
    const desc = this.descendants().statuses;
    return this.figures.statusCounts().map((s) => ({ status: s.status, count: s.count + (desc[s.status] ?? 0) }));
  });
  /** How many counted claims are overdue over the tree. */
  readonly overdueCount = computed(() => this.figures.sheetOverdue().count + this.descendants().overdueCount);

  constructor() {
    effect(() => {
      const sheet = this.session.sheet();
      const user = this.session.user() ?? '';
      untracked(() => void this.refresh(sheet?.id ?? null, user, this.asOf.date(), this.preview.date()));
    });
  }

  /** Re-reads the descendants of the sheet (as of the date; "" for live) and adds up their figures. */
  private async refresh(sheetId: string | null, user: string, asOf: string, preview = ''): Promise<void> {
    const run = ++this.run;
    this.descendants.set(NONE);
    if (!sheetId) return;
    try {
      const ids = await firstValueFrom(
        new HttpClient(this.backend).get<string[]>(`/api/sheets/${encodeURIComponent(sheetId)}/descendants`, {
          headers: new HttpHeaders({ 'X-User': user }),
        }),
      );
      const all = await Promise.all(ids.map((id) => this.figuresOf(id, user, asOf, preview)));
      if (run !== this.run) return;
      this.descendants.set(all.reduce(sumOf, NONE));
    } catch {
      // the descendants could not be read: the active sheet's own figures stand
    }
  }

  /**
   * Per grade: another sheet's summary due-totals (cents) as its own screen shows them at the as-of date ("" for
   * live); null when no sheet with that id exists (it is not created by asking).
   */
  async gradeDuesOf(id: string, user: string, asOf: string): Promise<Record<string, number> | null> {
    const exists = await firstValueFrom(
      new HttpClient(this.backend).get<boolean>(`/api/sheets/${encodeURIComponent(id.trim())}/exists`, {
        headers: new HttpHeaders({ 'X-User': user }),
      }),
    );
    if (!exists) return null;
    return (await this.figuresOf(id.trim(), user, asOf)).grades;
  }

  /**
   * A sheet's figures as its own screen shows them at the as-of date ("" for live), worked out by the same services
   * on a copy of their own that reads the store as of that date.
   */
  private async figuresOf(id: string, user: string, asOf: string, preview = ''): Promise<SheetFigures> {
    const backend = this.backend;
    const http = new HttpClient({
      handle: (req) => {
        let sent = asOf ? req.clone({ setHeaders: { 'X-As-Of': asOf } }) : req;
        if (preview && sent.method === 'GET') sent = sent.clone({ setHeaders: { 'X-Preview': preview } });
        return backend.handle(sent);
      },
    });
    const child = createEnvironmentInjector(
      [
        { provide: HttpClient, useValue: http },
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
        PoolCuts,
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
      child.get(AsOf).date.set(asOf);
      child.get(Preview).date.set(preview);
      await session.loadSheet(id);
      const figures = child.get(Figures);
      return {
        names: child.get(People).list().map((p) => [p.name, ...p.aliases]),
        dues: dueFigures(child.get(People), figures),
        overdues: overdueFigures(figures),
        grades: Object.fromEntries(figures.gradeDues().map((g) => [g.grade, g.due])),
        statuses: Object.fromEntries(figures.statusCounts().map((s) => [s.status, s.count])),
        overdueCount: figures.sheetOverdue().count,
        settleds: settledFigures(figures),
        opens: openFigures(figures),
        cuts: cutFigures(child.get(PoolCuts)),
      };
    } catch {
      return NONE;
    } finally {
      child.destroy();
    }
  }
}
