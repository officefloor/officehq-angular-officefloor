import { FigurePipe } from '../../shared/figure.pipe';
import { Component, computed, inject } from '@angular/core';
import { Session, statusCounts } from '../../core/session';

// The header's counters, shown at all times: people on the sheet (retired included), claims per status
// (the summary's counts), the sheet's due-total and overdue-total, and the signed-in user's own figures (blank when no
// person on the sheet has their name or alias). Derived from the loaded sheet only.
@Component({
  selector: 'app-header',
  imports: [FigurePipe],
  template: `
    <header aria-label="Sheet counters">
      <dl class="counters">
        <div><dt>People</dt><dd data-testid="header-people-count">{{ peopleCount() }}</dd></div>
        @for (s of statuses(); track s.status) {
          <div><dt>{{ s.status }}</dt><dd [attr.data-testid]="'header-claims-' + s.status + '-count'">{{ s.count }}</dd></div>
        }
        <div><dt>Due total</dt><dd data-testid="header-due-total">{{ dueTotal() | figure }}</dd></div>
        <div><dt>Overdue total</dt><dd data-testid="header-overdue-total">{{ overdueTotal() | figure }}</dd></div>
        <div><dt>My due total</dt><dd data-testid="my-due-total">{{ me()?.dueTotal ?? '' | figure }}</dd></div>
        <div><dt>My overdue total</dt><dd data-testid="my-overdue-total">{{ me()?.overdueTotal ?? '' | figure }}</dd></div>
      </dl>
    </header>
  `,
  styles: `
    .counters { display: flex; flex-wrap: wrap; gap: 1rem; margin: 0; }
    .counters dd { margin: 0; font-weight: bold; }
  `,
})
export class Header {
  private readonly session = inject(Session);
  private readonly sheet = this.session.sheet;

  protected readonly peopleCount = computed(() => this.sheet()?.people.length ?? 0);
  protected readonly statuses = computed(() => statusCounts(this.sheet()));
  protected readonly dueTotal = computed(() => this.sheet()?.dueTotal ?? '0.00');
  protected readonly overdueTotal = computed(() => this.sheet()?.overdueTotal ?? '0.00');
  /** The person on the sheet with the signed-in user's name (by name or alias, case and surrounding spaces ignored). */
  protected readonly me = computed(() => {
    const user = this.session.user();
    const people = this.sheet()?.people;
    if (!user || !people) return null;
    const key = foldName(user);
    if (!key) return null;
    return people.find((p) => foldName(p.name) === key)
      ?? people.find((p) => (p.aliases ?? []).some((a) => foldName(a) === key))
      ?? null;
  });
}

/** A name as names are compared: case and surrounding spaces ignored. */
function foldName(name: string): string {
  return name.trim().toLowerCase();
}
