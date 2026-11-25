import { Grades } from '../grades/grades';
import { FigPipe } from '../../core/locale';
import { HttpClient } from '@angular/common/http';
import { Component, computed, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { money } from '../claims/claims';
import { People } from '../people/people';
import { DueTotals, trimmedSum } from './due-totals';

/** The figures of the sheet's descendants added up, as the server reports them. */
interface DescendantFigures {
  sheets: number;
  people: number;
  dueTotal: string;
  overdueTotal: string;
  ownPeople: number;
  ownDueTotal: string;
  ownOverdueTotal: string;
  /** Over the whole tree (the sheet included): per grade, the due-totals of the people on it
   *  (retired people left out) added up. */
  gradeDueTotals?: Record<string, string>;
  /** Over the whole tree (the sheet included): per status, how many claims have it. */
  statusCounts?: Record<string, number>;
  /** Each person of the descendants, with their names and figures (due-total null when n/a). */
  descendantPeople?: PersonFigures[];
  /** Each person of the sheet itself, as the server reports them. */
  ownPeopleFigures?: PersonFigures[];
}

interface PersonFigures {
  name: string;
  aliases: string[];
  dueTotal: string | null;
  overdueTotal: string;
  settledTotal?: string;
  openTotal?: string;
  cutTotal?: string;
}

/** One person of the tree: their names, due figure in cents (null when n/a) and overdue figure. */
interface TreePerson {
  names: string[];
  due: number | null;
  overdue: number;
  settled: number;
  open: number;
  cut: number;
}

function treePerson(p: PersonFigures): TreePerson {
  return {
    names: [p.name, ...(p.aliases ?? [])],
    due: p.dueTotal === null ? null : cents(p.dueTotal),
    overdue: cents(p.overdueTotal),
    settled: cents(p.settledTotal ?? '0.00'),
    open: cents(p.openTotal ?? '0.00'),
    cut: cents(p.cutTotal ?? '0.00'),
  };
}

/** How many distinct people there are: people whose names or aliases match (compared ignoring
 *  case, as names are compared) are one person, and so is anyone matching through a chain. */
function distinctPeople(people: readonly TreePerson[]): number {
  const parent = people.map((_, i) => i);
  const find = (i: number): number => {
    while (parent[i] !== i) i = parent[i] = parent[parent[i]];
    return i;
  };
  const byName = new Map<string, number>();
  people.forEach((p, i) => {
    for (const n of p.names) {
      const k = n.trim().toLowerCase();
      const j = byName.get(k);
      if (j === undefined) byName.set(k, i);
      else parent[find(i)] = find(j);
    }
  });
  let count = 0;
  parent.forEach((_, i) => { if (find(i) === i) count++; });
  return count;
}

const STATUSES = ['DRAFT', 'OPEN', 'PENDING', 'SETTLED', 'VOID', 'REVIEW'] as const;

/** Cents from a two-decimal amount. */
function cents(v: string): number {
  const neg = v.startsWith('-');
  const [w, f = '0'] = (neg ? v.slice(1) : v).split('.');
  const c = Number(w) * 100 + Number((f + '00').slice(0, 2));
  return neg ? -c : c;
}

/** Consolidated figures over the sheet and all its descendants (the sheets naming it as their
 *  parent, theirs, and so on): the people counted once each across the tree (matching names or
 *  aliases are one person); the due-total, overdue-total, settled-total, open-total and cut total trimmed once over every person of the
 *  tree (see {@link trimmedSum}). */
@Component({
  selector: 'app-consolidated-figures',
  imports: [FigPipe],
  template: `
    <section aria-label="Consolidated figures" data-testid="consolidated">
      <dl class="counters">
        <div>
          <dt>Consolidated people</dt>
          <dd data-testid="consolidated-people-count">{{ peopleCount() }}</dd>
        </div>
        <div>
          <dt>Consolidated due total</dt>
          <dd data-testid="consolidated-due-total">{{ (money(dueCents())) | fig }}</dd>
        </div>
        <div>
          <dt>Consolidated overdue total</dt>
          <dd data-testid="consolidated-overdue-total">{{ (money(overdueCents())) | fig }}</dd>
        </div>
        <div>
          <dt>Consolidated settled total</dt>
          <dd data-testid="consolidated-settled-total">{{ (money(settledCents())) | fig }}</dd>
        </div>
        <div>
          <dt>Consolidated open total</dt>
          <dd data-testid="consolidated-open-total">{{ (money(openCents())) | fig }}</dd>
        </div>
        <div>
          <dt>Consolidated cut total</dt>
          <dd data-testid="consolidated-cut-total">{{ (money(cutCents())) | fig }}</dd>
        </div>
      </dl>
      <dl class="counters">
        @for (g of byGrade(); track g.grade) {
          <div>
            <dt>Consolidated grade {{ g.grade }} due total</dt>
            <dd [attr.data-testid]="'consolidated-grade-' + g.grade + '-due-total'">{{ (money(g.cents)) | fig }}</dd>
          </div>
        }
      </dl>
      <dl class="counters">
        @for (s of byStatus(); track s.status) {
          <div>
            <dt>Consolidated {{ s.status }} claims</dt>
            <dd [attr.data-testid]="'consolidated-status-' + s.status + '-count'">{{ s.count }}</dd>
          </div>
        }
      </dl>
    </section>
  `,
  styles: `
    .counters + .counters { margin-top: 0.4rem; }
    .counters { display: flex; flex-wrap: wrap; gap: 0.5rem 1.5rem; margin: 0; }
    .counters div { display: flex; gap: 0.4rem; }
    dt { font-weight: normal; }
    dd { margin: 0; font-weight: bold; }
  `,
})
export class ConsolidatedFigures {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly people = inject(People);
  private readonly grades = inject(Grades);
  private readonly dueTotals = inject(DueTotals);
  protected readonly money = money;
  private seq = 0;

  private readonly descendants = signal<TreePerson[]>([]);
  /** The sheet's own people as the server reports them: used while the screen views the sheet as
   *  of a date (the whole tree is then taken as it stood at the end of that day). */
  private readonly own = signal<TreePerson[]>([]);

  private readonly tree = signal<{ grades: Record<string, string>; statuses: Record<string, number> }>({ grades: {}, statuses: {} });

  protected readonly byGrade = computed(() => {
    const g = this.tree().grades;
    const codes = [...this.grades.codes()];
    for (const k of Object.keys(g)) if (!codes.includes(k)) codes.push(k);
    return codes.map((grade) => ({ grade, cents: g[grade] ? cents(g[grade]) : 0 }));
  });
  protected readonly byStatus = computed(() => {
    const st = this.tree().statuses;
    return STATUSES.map((status) => ({ status, count: st[status] ?? 0 }));
  });

  private readonly live = computed(() => !this.session.asOf());

  /** The sheet's own people: live as the screen shows them, or as the server reports them as of a date. */
  private readonly ownPeople = computed<TreePerson[]>(() => {
    if (!this.live()) return this.own();
    const due = this.dueTotals.byPerson();
    const overdue = this.dueTotals.overdueByPerson();
    const split = this.dueTotals.splitByPerson();
    const cut = this.dueTotals.cutByPerson();
    return this.people.list().map((p) => ({
      names: [p.name, ...(p.aliases ?? [])],
      due: due.get(p.id) ?? null,
      overdue: overdue.get(p.id)?.cents ?? 0,
      settled: split.get(p.id)?.settled ?? 0,
      open: split.get(p.id)?.open ?? 0,
      cut: cut.get(p.id) ?? 0,
    }));
  });

  private readonly treePeople = computed(() => [...this.ownPeople(), ...this.descendants()]);

  protected readonly peopleCount = computed(() => distinctPeople(this.treePeople()));
  protected readonly dueCents = computed(() =>
    trimmedSum(this.treePeople().flatMap((p) => (p.due === null ? [] : [p.due]))));
  protected readonly overdueCents = computed(() => trimmedSum(this.treePeople().map((p) => p.overdue)));
  protected readonly settledCents = computed(() => trimmedSum(this.treePeople().map((p) => p.settled)));
  protected readonly openCents = computed(() => trimmedSum(this.treePeople().map((p) => p.open)));
  protected readonly cutCents = computed(() => trimmedSum(this.treePeople().map((p) => p.cut)));

  constructor() {
    effect(() => {
      const id = this.session.sheetId();
      this.session.loads();
      this.session.sheetToday();
      this.session.asOf();
      void this.reload(id);
    });
  }

  private async reload(sheet: string | null): Promise<void> {
    const seq = ++this.seq;
    this.descendants.set([]);
    this.own.set([]);
    this.tree.set({ grades: {}, statuses: {} });
    if (!sheet) return;
    try {
      const d = await firstValueFrom(
        this.http.get<DescendantFigures>(`/api/sheets/${encodeURIComponent(sheet)}/descendants`),
      );
      if (seq === this.seq) {
        this.descendants.set((d.descendantPeople ?? []).map(treePerson));
        this.tree.set({ grades: d.gradeDueTotals ?? {}, statuses: d.statusCounts ?? {} });
        this.own.set((d.ownPeopleFigures ?? []).map(treePerson));
      }
    } catch {
      /* only the sheet's own figures show; the next load tries again */
    }
  }
}
