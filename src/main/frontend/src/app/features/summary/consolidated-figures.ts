import { FigPipe } from '../../core/locale';
import { HttpClient } from '@angular/common/http';
import { Component, computed, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { money } from '../claims/claims';
import { People } from '../people/people';
import { DueTotals } from './due-totals';

/** The figures of the sheet's descendants added up, as the server reports them. */
interface DescendantFigures {
  sheets: number;
  people: number;
  dueTotal: string;
  overdueTotal: string;
  ownPeople: number;
  ownDueTotal: string;
  ownOverdueTotal: string;
}

/** Cents from a two-decimal amount. */
function cents(v: string): number {
  const neg = v.startsWith('-');
  const [w, f = '0'] = (neg ? v.slice(1) : v).split('.');
  const c = Number(w) * 100 + Number((f + '00').slice(0, 2));
  return neg ? -c : c;
}

/** Consolidated figures over the sheet and all its descendants (the sheets naming it as their
 *  parent, theirs, and so on): people, due-total and overdue-total, each sheet's figures as that
 *  sheet shows them, added up. A sheet with no children shows its own figures. */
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
      </dl>
    </section>
  `,
  styles: `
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
  private readonly dueTotals = inject(DueTotals);
  protected readonly money = money;
  private seq = 0;

  private readonly descendants = signal<{ people: number; due: number; overdue: number }>({ people: 0, due: 0, overdue: 0 });
  /** The sheet's own figures as they stand now, as the server reports them: shown while the screen
   *  views the sheet as of a date (consolidated figures are always the live ones). */
  private readonly own = signal<{ people: number; due: number; overdue: number } | null>(null);

  private readonly live = computed(() => !this.session.asOf());

  protected readonly peopleCount = computed(() =>
    (this.live() ? this.people.list().length : (this.own()?.people ?? 0)) + this.descendants().people);
  protected readonly dueCents = computed(() =>
    (this.live() ? this.dueTotals.sheetDueCents() : (this.own()?.due ?? 0)) + this.descendants().due);
  protected readonly overdueCents = computed(() =>
    (this.live() ? this.dueTotals.sheetOverdue().cents : (this.own()?.overdue ?? 0)) + this.descendants().overdue);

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
    this.descendants.set({ people: 0, due: 0, overdue: 0 });
    this.own.set(null);
    if (!sheet) return;
    try {
      const d = await firstValueFrom(
        this.http.get<DescendantFigures>(`/api/sheets/${encodeURIComponent(sheet)}/descendants`),
      );
      if (seq === this.seq) {
        this.descendants.set({ people: d.people, due: cents(d.dueTotal), overdue: cents(d.overdueTotal) });
        this.own.set({ people: d.ownPeople, due: cents(d.ownDueTotal), overdue: cents(d.ownOverdueTotal) });
      }
    } catch {
      /* only the sheet's own figures show; the next load tries again */
    }
  }
}
