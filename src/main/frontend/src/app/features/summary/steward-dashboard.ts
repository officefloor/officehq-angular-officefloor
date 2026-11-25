import { HttpClient } from '@angular/common/http';
import { Component, computed, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { Settings } from '../settings/settings';
import { DueTotals } from './due-totals';

/** The counts of the sheet's descendants (the sheet itself left out), as the server reports them. */
interface DescendantCounts {
  descendantStatusCounts?: Record<string, number>;
  descendantOverdueCount?: number;
}

/** The steward's dashboard: over the sheet and all its descendants, the count of PENDING claims, of REVIEW claims and of
 *  overdue claims that count. Shown only to a user who is a steward on the sheet's today (the role
 *  set, or a delegation covering that day); the cells are empty for anyone else. Under an as-of
 *  date the counts and the role are as they stood then. */
@Component({
  selector: 'app-steward-dashboard',
  template: `
    <section aria-label="Steward dashboard" data-testid="dash">
      <dl class="counters">
        <div>
          <dt>Pending</dt>
          <dd data-testid="dash-pending-count">{{ counts()?.pending ?? '' }}</dd>
        </div>
        <div>
          <dt>In review</dt>
          <dd data-testid="dash-review-count">{{ counts()?.review ?? '' }}</dd>
        </div>
        <div>
          <dt>Overdue</dt>
          <dd data-testid="dash-overdue-count">{{ counts()?.overdue ?? '' }}</dd>
        </div>
      </dl>
    </section>
  `,
  styles: `
    .counters { display: flex; flex-wrap: wrap; gap: 0.5rem 1.5rem; margin: 0; }
    .counters div { display: flex; gap: 0.4rem; }
    dt { font-weight: normal; }
    dd { margin: 0; font-weight: bold; min-width: 1ch; }
  `,
})
export class StewardDashboard {
  private readonly session = inject(Session);
  private readonly settings = inject(Settings);
  private readonly dueTotals = inject(DueTotals);
  private readonly http = inject(HttpClient);
  private seq = 0;

  /** The descendants' counts; null until they are loaded. */
  private readonly below = signal<{ pending: number; review: number; overdue: number } | null>(null);

  constructor() {
    effect(() => {
      const id = this.session.sheetId();
      this.session.loads();
      this.session.sheetToday();
      const asOf = this.session.asOf();
      void this.reload(id, asOf);
    });
  }

  private async reload(sheet: string | null, asOf: string | null): Promise<void> {
    const seq = ++this.seq;
    this.below.set(null);
    if (!sheet) return;
    try {
      const params: Record<string, string> = asOf ? { asOf } : {};
      const d = await firstValueFrom(
        this.http.get<DescendantCounts>(`/api/sheets/${encodeURIComponent(sheet)}/descendants`, { params }),
      );
      if (seq !== this.seq) return;
      const st = d.descendantStatusCounts ?? {};
      this.below.set({ pending: st['PENDING'] ?? 0, review: st['REVIEW'] ?? 0, overdue: d.descendantOverdueCount ?? 0 });
    } catch {
      /* the counts stay empty; the next load tries again */
    }
  }

  /** Whether the signed-in user is a steward on the sheet's today (or the as-of date). */
  private readonly steward = computed(() => {
    const user = this.session.user();
    const today = this.session.today();
    if (!user) return false;
    if (today && this.settings.delegations().some((d) => d.user === user && d.from <= today && d.to >= today))
      return true;
    return this.settings.roles().some((r) => r.user === user && r.role === 'steward');
  });

  /** The three counts; null when the user is not a steward. */
  protected readonly counts = computed(() => {
    if (!this.steward()) return null;
    const below = this.below();
    if (!below) return null;
    const byStatus = this.dueTotals.byStatus();
    const of = (s: string) => byStatus.find((x) => x.status === s)?.count ?? 0;
    return {
      pending: of('PENDING') + below.pending,
      review: of('REVIEW') + below.review,
      overdue: this.dueTotals.sheetOverdue().count + below.overdue,
    };
  });
}
