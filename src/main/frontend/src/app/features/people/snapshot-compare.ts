import { Component, computed, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { UserLocale, showFigure } from '../../core/locale';
import { money } from '../claims/claims';
import { DueTotals } from '../summary/due-totals';
import { People, PersonSnapshot } from './people';

/** What a compare was asked for: the two dates and the snapshot lines read for it. */
interface Compared {
  from: string;
  to: string;
  snapshots: ReadonlyMap<number, PersonSnapshot[]>;
}

/** Compares two snapshot dates: per person in list order, the due-total of the SNAPSHOT written when
 *  the sheet's today was changed away from the from-date, and that of the to-date (or the person's
 *  due-total now when the to-date is blank). A missing figure is left out. */
@Component({
  selector: 'app-snapshot-compare',
  template: `
    <div role="group" aria-labelledby="snapshot-compare-heading">
      <h3 id="snapshot-compare-heading">Compare snapshots</h3>
      <label>
        From
        <input type="date" data-testid="snapshot-from" #from />
      </label>
      <label>
        To
        <input type="date" data-testid="snapshot-to" #to />
      </label>
      <button type="button" data-testid="snapshot-compare" (click)="compare(from.value, to.value)">Compare</button>
      @if (lines().length) {
        <ul class="snapshot-compare">
          @for (l of lines(); track $index) {
            <li data-testid="snapshot-line">{{ l }}</li>
          }
        </ul>
      }
    </div>
  `,
})
export class SnapshotCompare {
  private readonly people = inject(People);
  private readonly session = inject(Session);
  private readonly dueTotals = inject(DueTotals).byPerson;
  private readonly locale = inject(UserLocale).locale;
  private readonly compared = signal<Compared | null>(null);
  private seq = 0;

  protected readonly lines = computed(() => {
    const c = this.compared();
    if (!c) return [];
    const loc = this.locale();
    const fig = (v: string | null) => (v === null ? '' : showFigure(v, loc));
    return this.people.list().map((p) => {
      const then = fig(dayFigure(c.snapshots.get(p.id), c.from));
      const now = fig(c.to ? dayFigure(c.snapshots.get(p.id), c.to) : this.dueNow(p.id));
      return [p.name, then, now].join(' ').trim();
    });
  });

  protected async compare(from: string, to: string): Promise<void> {
    const mine = ++this.seq;
    this.compared.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) return;
    try {
      const snapshots = await this.people.snapshotsOf(sheet);
      if (mine === this.seq && this.session.sheetId() === sheet) {
        this.compared.set({ from: from.trim(), to: to.trim(), snapshots });
      }
    } catch {
      /* nothing is shown; pressing again tries again */
    }
  }

  private dueNow(personId: number): string {
    const v = this.dueTotals().get(personId);
    return v === null || v === undefined ? 'n/a' : money(v);
  }
}

/** The due-total of the latest snapshot written for the day, or null when there is none. */
function dayFigure(lines: PersonSnapshot[] | undefined, day: string): string | null {
  if (!day) return null;
  let found: string | null = null;
  for (const s of lines ?? []) if (s.day === day) found = s.dueTotal;
  return found;
}
