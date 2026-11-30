import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { Component, EnvironmentInjector, computed, createEnvironmentInjector, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { asOfInterceptor } from '../../core/as-of-interceptor';
import { Session } from '../../core/session';
import { ClaimsStore } from '../claims/claims-store';
import { GRADES, Grade, PeopleStore, liveHolds } from '../people/people-store';
import { PeriodsStore } from '../periods/periods-store';
import { PoolsStore } from '../pools/pools-store';
import { RatesStore, fixed2 } from '../rates/rates-store';
import { SettingsStore } from '../settings/settings-store';
import { DueTotals, STATUSES, trimmedSum } from '../summary/due-totals';
import { FigurePipe } from '../../core/figure';

/** A sheet below the active one, as the store holds it. */
interface DescendantSheet {
  id: string;
  today: string;
}

/** A sheet's figures as that sheet shows them: its people (each by its names), and each person's due and overdue figure in cents. */
interface SheetFigures {
  /** Per person: the name and aliases, as names are compared (trimmed, without regard to case). */
  people: string[][];
  /** Each person's due-total in cents (n/a left out), untrimmed. */
  due: bigint[];
  /** Each person's overdue-total in cents, untrimmed. */
  overdue: bigint[];
  /** Per grade: the due-totals of the people on it (retired people left out), in cents. */
  grades: Map<Grade, bigint>;
  /** Per status: how many claims have it. */
  statuses: Map<string, number>;
}

/** No figures: the start of a sum. */
function emptyFigures(): SheetFigures {
  return {
    people: [], due: [], overdue: [],
    grades: new Map(GRADES.map((g) => [g, 0n])),
    statuses: new Map(STATUSES.map((s) => [s, 0])),
  };
}

/** Adds one sheet's figures into a sum. */
function addInto(sum: SheetFigures, f: SheetFigures): void {
  sum.people.push(...f.people);
  sum.due.push(...f.due);
  sum.overdue.push(...f.overdue);
  for (const [g, c] of f.grades) sum.grades.set(g, (sum.grades.get(g) ?? 0n) + c);
  for (const [s, n] of f.statuses) sum.statuses.set(s, (sum.statuses.get(s) ?? 0) + n);
}

/** A sheet's figures as its stores work them out. */
function figuresFrom(people: PeopleStore, totals: DueTotals): SheetFigures {
  return {
    people: people.people().map((p) => [p.name, ...(people.aliases().get(p.id) ?? [])].map(sameName)),
    due: [...totals.dueCents().values()],
    overdue: [...totals.overdue().values()].map((o) => o.cents),
    grades: new Map(totals.gradeDueCents()),
    statuses: new Map(totals.byStatus().map((s) => [s.status, s.count] as const)),
  };
}

/** A name as names are compared: trimmed, without regard to case. */
function sameName(name: string): string {
  return name.trim().toLowerCase();
}

/** How many people there are across the tree, counting as one those whose names or aliases match (transitively). */
function distinctPeople(people: readonly string[][]): number {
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

// The consolidated figures over the active sheet and all its descendants (its children — the sheets
// naming it as their parent — theirs, and so on). The due-total and overdue-total take every person's figure
// over the whole tree, as each sheet shows it, and leave out the single highest and single lowest when three or
// more have one; the people count counts once those whose names or aliases match (as names are compared). A sheet with no children shows its own figures. While the screen shows
// the sheet as of a date, they are the figures as of that date: the tree as it stood at the end of that day
// and every sheet of it (the active one too, read afresh) as it stood then, with that date as its today.
@Component({
  selector: 'app-consolidated',
  imports: [FigurePipe],
  template: `
    <section aria-label="Consolidated figures" class="consolidated" data-testid="consolidated">
      <span>Consolidated people <strong data-testid="consolidated-people-count">{{ figures()?.people ?? '' }}</strong></span>
      <span>Consolidated due total <strong data-testid="consolidated-due-total">{{ (figures()?.due ?? '') | figure: figLocale() }}</strong></span>
      <span>Consolidated overdue total <strong data-testid="consolidated-overdue-total">{{ (figures()?.overdue ?? '') | figure: figLocale() }}</strong></span>
      @for (g of grades; track g) {
        <span>Consolidated grade {{ g }} due total <strong [attr.data-testid]="'consolidated-grade-' + g + '-due-total'">{{ (figures()?.grades?.get(g) ?? '') | figure: figLocale() }}</strong></span>
      }
      @for (s of statuses; track s) {
        <span>Consolidated {{ s }} claims <strong [attr.data-testid]="'consolidated-status-' + s + '-count'">{{ figures()?.statuses?.get(s) ?? '' }}</strong></span>
      }
    </section>
  `,
  styles: `
    .consolidated { display: flex; gap: 1.25rem; flex-wrap: wrap; padding: 0.5rem 0; border-bottom: 1px solid #ccc; margin-bottom: 0.5rem; }
  `,
})
export class Consolidated {
  /** The signed-in user\'s locale: how figures are shown. */
  protected readonly figLocale = inject(Session).locale;
  private readonly http = inject(HttpClient);
  private readonly injector = inject(EnvironmentInjector);
  private readonly session = inject(Session);
  private readonly people = inject(PeopleStore);
  private readonly claims = inject(ClaimsStore);
  private readonly totals = inject(DueTotals);

  protected readonly grades = GRADES;
  protected readonly statuses = STATUSES;

  /** The descendants' figures added up; null while they are being read. */
  private readonly below = signal<SheetFigures | null>(null);
  /** The active sheet's own figures as of the date, read while an as-of date is shown; null otherwise. */
  private readonly self = signal<SheetFigures | null>(null);
  /** Counts reads, so a slow answer for a sheet loaded before never overwrites a newer one. */
  private reads = 0;

  protected readonly figures = computed(() => {
    const below = this.below();
    if (below === null) return null;
    const self = this.self();
    if (self === null && this.session.asOf() !== null) return null;
    const sum = emptyFigures();
    addInto(sum, self ?? figuresFrom(this.people, this.totals));
    addInto(sum, below);
    return {
      people: distinctPeople(sum.people),
      due: fixed2(trimmedSum(sum.due)),
      overdue: fixed2(trimmedSum(sum.overdue)),
      grades: new Map([...sum.grades].map(([g, c]) => [g, fixed2(c)] as const)),
      statuses: sum.statuses,
    };
  });

  constructor() {
    // re-read the descendants each time the sheet is (re)loaded, or shown as of another date
    effect(() => {
      const sheetId = this.session.sheetId();
      const asOf = this.session.asOf();
      this.claims.loaded();
      untracked(() => void this.read(sheetId, asOf));
    });
  }

  private async read(sheetId: string | null, asOf: string | null): Promise<void> {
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
        asOf !== null ? this.figuresOf({ id: sheetId, today: asOf }, asOf) : Promise.resolve(null),
        ...sheets.map((s) => this.figuresOf(s, asOf)),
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
  private async figuresOf(sheet: DescendantSheet, asOf: string | null): Promise<SheetFigures> {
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
