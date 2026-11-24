import { Component, computed, effect, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { ConsolidatedDto, SheetStore } from '../../core/sheet-store';

// The steward's dashboard: the count of PENDING claims, of REVIEW claims and of overdue claims that
// count, over the sheet and all its descendants (the sheets naming it as their parent, and theirs),
// read from the server's consolidated figures each time the sheet is shown afresh. The signed-in user's role is the one they hold on the sheet's today (a
// delegation covering it makes them a steward, else the role assigned); a user who is not a
// steward sees the three cells empty. Under an as-of date the sheet, its roles and delegations are
// as they stood then (every sheet of the tree likewise), so the counts and the role are those of that day.
@Component({
  selector: 'app-dashboard',
  template: `
    <section aria-label="Steward dashboard">
      <ul>
        <li>Pending: <strong data-testid="dash-pending-count">{{ counts()?.pending ?? '' }}</strong></li>
        <li>In review: <strong data-testid="dash-review-count">{{ counts()?.review ?? '' }}</strong></li>
        <li>Overdue: <strong data-testid="dash-overdue-count">{{ counts()?.overdue ?? '' }}</strong></li>
      </ul>
    </section>
  `,
})
export class Dashboard {
  private readonly sheets = inject(SheetStore);
  private readonly session = inject(Session);

  /** Whether the signed-in user is a steward on the shown sheet's today. */
  private readonly steward = computed(() => {
    const sheet = this.sheets.current();
    const user = this.session.user().trim();
    if (!sheet || user === '') {
      return false;
    }
    const today = sheet.today;
    const delegated = (sheet.delegations ?? []).some((d) => d.user === user && d.from <= today && today <= d.to);
    if (delegated) {
      return true;
    }
    return (sheet.roles ?? []).some((r) => r.user === user && r.role === 'steward');
  });

  /** The consolidated figures over the sheet's tree, as last read from the server. */
  private readonly figures = signal<ConsolidatedDto | null>(null);
  private seq = 0;

  constructor() {
    effect(() => {
      const sheet = this.sheets.current();
      const asOf = this.sheets.asOf();
      if (!sheet) return;
      void this.fetch(sheet.id, asOf);
    });
  }

  protected readonly counts = computed(() => {
    const figures = this.figures();
    if (!figures || !this.steward()) {
      return undefined;
    }
    const of = (s: string) => figures.statusCounts?.[s] ?? 0;
    return { pending: of('PENDING'), review: of('REVIEW'), overdue: figures.overdueCount };
  });

  private async fetch(id: string, asOf: string): Promise<void> {
    const mine = ++this.seq;
    this.figures.set(null);
    try {
      const got = await this.sheets.consolidated(id, asOf);
      if (mine === this.seq) this.figures.set(got);
    } catch {
      // left blank: the counts are read again when the sheet next changes
    }
  }
}
