import { FigurePipe } from '../../shared/figure.pipe';
import { Component, computed, inject } from '@angular/core';
import { Session, statusCounts } from '../../core/session';

// The header's counters, shown at all times: people on the sheet (retired included), claims per status
// (the summary's counts), the sheet's due-total and overdue-total, and the signed-in user's own figures (blank when no
// person on the sheet has their name or alias), their crew total, and how many REVIEW claims are assigned to them — the due-totals of the crews that person leads,
// added up (blank when they lead none) — and the due-totals of the people the signed-in user watches, added up (0.00 when
// watching no one). Derived from the loaded sheet only.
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
        <div><dt>My crew due total</dt><dd data-testid="my-crew-due-total">{{ myCrewDueTotal() | figure }}</dd></div>
        <div><dt>My reviews</dt><dd data-testid="my-reviews-count">{{ myReviewsCount() }}</dd></div>
        <div><dt>Watched due total</dt><dd data-testid="watched-due-total">{{ watchedDueTotal() | figure }}</dd></div>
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
  /** How many REVIEW claims on the sheet are assigned to the signed-in user (case and surrounding spaces ignored). */
  protected readonly myReviewsCount = computed(() => {
    const key = foldName(this.session.user() ?? '');
    if (!key) return 0;
    return (this.sheet()?.people ?? []).reduce((n, p) => n + p.claims.filter(
      (c) => c.status === 'REVIEW' && foldName(c.reviewAssigned ?? '') === key).length, 0);
  });
  /** The due-totals of the crews led by the signed-in user's person, added up; '' when they lead no crew. */
  protected readonly myCrewDueTotal = computed(() => {
    const me = this.me();
    if (!me) return '';
    const led = (this.sheet()?.crews ?? []).filter((c) => c.leadId === me.id);
    if (led.length === 0) return '';
    const cents = led.reduce((sum, c) => sum + toCents(c.dueTotal), 0);
    return (cents / 100).toFixed(2);
  });
  /** The due-totals of the people the signed-in user watches, added up; '0.00' when watching no one. */
  protected readonly watchedDueTotal = computed(() => {
    const cents = (this.sheet()?.people ?? [])
      .filter((p) => this.session.isWatching(p.id))
      .reduce((sum, p) => sum + toCents(p.dueTotal), 0);
    return (cents / 100).toFixed(2);
  });
}

/** A two-decimal figure in whole cents; text that is not a number counts as nothing. */
function toCents(figure: string): number {
  const n = Number(figure);
  return Number.isFinite(n) ? Math.round(n * 100) : 0;
}

/** A name as names are compared: case and surrounding spaces ignored. */
function foldName(name: string): string {
  return name.trim().toLowerCase();
}
