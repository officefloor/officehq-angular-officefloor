import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { EnvironmentInjector, Injectable, computed, createEnvironmentInjector, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { asOfInterceptor } from '../../core/as-of-interceptor';
import { Session } from '../../core/session';
import { ClaimsStore } from '../claims/claims-store';
import { GRADES, Grade, PeopleStore, liveHolds } from '../people/people-store';
import { PeriodsStore } from '../periods/periods-store';
import { PoolsStore } from '../pools/pools-store';
import { RatesStore } from '../rates/rates-store';
import { SettingsStore } from '../settings/settings-store';
import { DueTotals, STATUSES } from '../summary/due-totals';

/** A sheet below the active one, as the store holds it. */
interface DescendantSheet {
  id: string;
  today: string;
}

/** A sheet's figures as that sheet shows them: its people (each by its names), and each person's due and overdue figure in cents. */
export interface SheetFigures {
  /** Per person: the name and aliases, as names are compared (trimmed, without regard to case). */
  people: string[][];
  /** Each person's due-total in cents (n/a left out), untrimmed. */
  due: bigint[];
  /** Each person's overdue-total in cents, untrimmed. */
  overdue: bigint[];
  /** Each person's settled-total in cents, untrimmed. */
  settled: bigint[];
  /** Each person's open-total in cents, untrimmed. */
  open: bigint[];
  /** Each person's cut total in cents, untrimmed. */
  cut: bigint[];
  /** Per grade: the due-totals of the people on it (retired people left out), in cents. */
  grades: Map<Grade, bigint>;
  /** Per status: how many claims have it. */
  statuses: Map<string, number>;
  /** How many overdue claims count. */
  overdueCount: number;
}

/** No figures: the start of a sum. */
export function emptyFigures(): SheetFigures {
  return {
    people: [], due: [], overdue: [], settled: [], open: [], cut: [],
    grades: new Map(GRADES.map((g) => [g, 0n])),
    statuses: new Map(STATUSES.map((s) => [s, 0])),
    overdueCount: 0,
  };
}

/** Adds one sheet's figures into a sum. */
export function addInto(sum: SheetFigures, f: SheetFigures): void {
  sum.people.push(...f.people);
  sum.due.push(...f.due);
  sum.overdue.push(...f.overdue);
  sum.settled.push(...f.settled);
  sum.open.push(...f.open);
  sum.cut.push(...f.cut);
  for (const [g, c] of f.grades) sum.grades.set(g, (sum.grades.get(g) ?? 0n) + c);
  for (const [s, n] of f.statuses) sum.statuses.set(s, (sum.statuses.get(s) ?? 0) + n);
  sum.overdueCount += f.overdueCount;
}

/** A sheet's figures as its stores work them out. */
export function figuresFrom(people: PeopleStore, totals: DueTotals): SheetFigures {
  return {
    people: people.people().map((p) => [p.name, ...(people.aliases().get(p.id) ?? [])].map(sameName)),
    due: [...totals.dueCents().values()],
    overdue: [...totals.overdue().values()].map((o) => o.cents),
    settled: totals.settledCents(),
    open: totals.openCents(),
    cut: totals.cutCents(),
    grades: new Map(totals.gradeDueCents()),
    statuses: new Map(totals.byStatus().map((s) => [s.status, s.count] as const)),
    overdueCount: totals.overdueTotals().count,
  };
}

/** A name as names are compared: trimmed, without regard to case. */
export function sameName(name: string): string {
  return name.trim().toLowerCase();
}

/** How many people there are across the tree, counting as one those whose names or aliases match (transitively). */
export function distinctPeople(people: readonly string[][]): number {
  const parent = people.map((_, i) => i);
  const find = (i: number): number => {
    while (parent[i] !== i) i = parent[i] = parent[parent[i]];
    return i;
  };
  const byName = new Map<string, number>();
  people.forEach((names, i) => {
    for (const n of names) {
      const j = byName.get(n);
      if (j === undefined) byName.set(n, i);
      else parent[find(i)] = find(j);
    }
  });
  return people.filter((_, i) => find(i) === i).length;
}

/**
 * The figures over the active sheet and all its descendants (its children — the sheets naming it as their
 * parent — theirs, and so on), each sheet's figures as that sheet shows them, added up. While the screen
 * shows the sheet as of a date, they are the figures as of that date: the tree as it stood at the end of
 * that day and every sheet of it (the active one too, read afresh) as it stood then.
 */
@Injectable({ providedIn: 'root' })
export class TreeFigures {
  private readonly http = inject(HttpClient);
  private readonly injector = inject(EnvironmentInjector);
  private readonly session = inject(Session);
  private readonly people = inject(PeopleStore);
  private readonly claims = inject(ClaimsStore);
  private readonly totals = inject(DueTotals);

  /** The descendants' figures added up; null while they are being read. */
  private readonly below = signal<SheetFigures | null>(null);
  /** The active sheet's own figures as of the date, read while an as-of date is shown; null otherwise. */
  private readonly self = signal<SheetFigures | null>(null);
  /** Counts reads, so a slow answer for a sheet loaded before never overwrites a newer one. */
  private reads = 0;

  /** The figures of the active sheet and all its descendants, added up; null while they are being read. */
  readonly figures = computed(() => {
    const below = this.below();
    if (below === null) return null;
    const self = this.self();
    if (self === null && this.session.asOf() !== null) return null;
    const sum = emptyFigures();
    addInto(sum, self ?? figuresFrom(this.people, this.totals));
    addInto(sum, below);
    return sum;
  });

  constructor() {
    // re-read the descendants each time the sheet is (re)loaded, or shown as of another date
    effect(() => {
      const sheetId = this.session.sheetId();
      const asOf = this.session.asOf();
      const preview = this.session.preview();
      this.claims.loaded();
      untracked(() => void this.read(sheetId, asOf, preview));
    });
  }

  private async read(sheetId: string | null, asOf: string | null, preview: string | null): Promise<void> {
    const read = ++this.reads;
    this.below.set(null);
    this.self.set(null);
    if (!sheetId) return;
    try {
      // the screen's client asks for the tree as of the date shown, if any
      const sheets = await firstValueFrom(
        this.http.get<DescendantSheet[]>(`/api/sheets/${encodeURIComponent(sheetId)}/descendants`),
      );
      const [self, ...all] = await Promise.all([
        asOf !== null ? this.figuresOf({ id: sheetId, today: asOf }, asOf, preview) : Promise.resolve(null),
        ...sheets.map((s) => this.figuresOf(s, asOf, preview)),
      ]);
      const sum = emptyFigures();
      for (const f of all) addInto(sum, f);
      if (read === this.reads) {
        this.self.set(self);
        this.below.set(sum);
      }
    } catch {
      if (read === this.reads) this.below.set(null);
    }
  }

  /**
   * A sheet's figures as that sheet shows them now, or as of the date (with that date as its today) when
   * one is given: read into stores of its own (with an HTTP client and session of its own) and worked out
   * the same way.
   */
  private async figuresOf(sheet: DescendantSheet, asOf: string | null, preview: string | null): Promise<SheetFigures> {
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
      session.sheetToday.set(asOf ?? sheet.today);
      session.asOf.set(asOf);
      session.preview.set(preview);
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
      return figuresFrom(people, injector.get(DueTotals));
    } finally {
      injector.destroy();
    }
  }
}
