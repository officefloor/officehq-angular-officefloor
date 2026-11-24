import { Component, computed, inject } from '@angular/core';
import { Session } from '../../core/session';
import { PersonDto, SheetStore } from '../../core/sheet-store';
import { statusCounts } from '../summary/summary';

// Counters shown at all times: the people on the sheet (retired included), the claims in each
// status (the same figures as the summary) and the sheet's due- and overdue-totals; and the
// signed-in user's own due- and overdue-totals when a person on the sheet has the user's name (by
// name or alias, as names are compared), blank when none does; and, when that person leads a crew,
// the due-totals of the crews they lead added up, blank otherwise; and the count of REVIEW claims a
// steward assigned to the signed-in user; and the due-totals of the people the signed-in user
// watches, added up (0.00 when watching no one).
@Component({
  selector: 'app-header',
  template: `
    <header aria-label="Sheet counters">
      <ul>
        <li>People: <strong data-testid="header-people-count">{{ peopleCount() }}</strong></li>
        @for (s of statuses(); track s.status) {
          <li>
            {{ s.status }}:
            <strong [attr.data-testid]="'header-claims-' + s.status + '-count'">{{ s.count }}</strong>
          </li>
        }
        <li>Due total: <strong data-testid="header-due-total">{{ dueTotal() }}</strong></li>
        <li>Overdue total: <strong data-testid="header-overdue-total">{{ overdueTotal() }}</strong></li>
        <li>My due total: <strong data-testid="my-due-total">{{ me()?.dueTotal ?? '' }}</strong></li>
        <li>My overdue total: <strong data-testid="my-overdue-total">{{ me()?.overdueTotal ?? '' }}</strong></li>
        <li>My crew due total: <strong data-testid="my-crew-due-total">{{ myCrewDueTotal() }}</strong></li>
        <li>Watched due total: <strong data-testid="watched-due-total">{{ watchedDueTotal() }}</strong></li>
        <li>My reviews: <strong data-testid="my-reviews-count">{{ myReviewsCount() }}</strong></li>
      </ul>
    </header>
  `,
})
export class Header {
  private readonly sheets = inject(SheetStore);
  private readonly session = inject(Session);
  private readonly people = computed(() => this.sheets.current()?.people ?? []);
  protected readonly peopleCount = computed(() => this.people().length);
  protected readonly statuses = computed(() => statusCounts(this.people()));
  protected readonly dueTotal = computed(() => this.sheets.current()?.dueTotal ?? '0.00');
  protected readonly overdueTotal = computed(() => this.sheets.current()?.overdueTotal ?? '0.00');
  /** The person on the sheet whose name or an alias is the signed-in user's, if any. */
  protected readonly me = computed<PersonDto | undefined>(() => {
    const key = nameKey(this.session.user());
    if (key === '') {
      return undefined;
    }
    return this.people().find(
      (p) => nameKey(p.name) === key || (p.aliases !== '' && p.aliases.split(', ').some((a) => nameKey(a) === key)),
    );
  });
  /** The REVIEW claims assigned to the signed-in user (names compared trimmed and lower-cased). */
  protected readonly myReviewsCount = computed(() => {
    const key = nameKey(this.session.user());
    if (key === '') {
      return 0;
    }
    return this.people()
      .flatMap((p) => p.claims)
      .filter((c) => c.status === 'REVIEW' && nameKey(c.reviewAssigned ?? '') === key).length;
  });
  /** The due-totals of the people the signed-in user watches, added up; '0.00' when none. */
  protected readonly watchedDueTotal = computed(() => {
    const watched = new Set(this.sheets.current()?.watched ?? []);
    const cents = this.people()
      .filter((p) => watched.has(p.id))
      .reduce((sum, p) => sum + toCents(p.dueTotal), 0);
    return fromCents(cents);
  });
  /** The due-totals of the crews the signed-in user's person leads, added up; '' when none. */
  protected readonly myCrewDueTotal = computed(() => {
    const me = this.me();
    if (me === undefined) {
      return '';
    }
    const led = (this.sheets.current()?.crews ?? []).filter((c) => c.leadId === me.id);
    if (led.length === 0) {
      return '';
    }
    const cents = led.reduce((sum, c) => sum + toCents(c.dueTotal), 0);
    return fromCents(cents);
  });
}

/** A two-decimal amount as whole cents. */
function toCents(amount: string): number {
  const n = Number(amount);
  return Number.isFinite(n) ? Math.round(n * 100) : 0;
}

/** Whole cents as a two-decimal amount. */
function fromCents(cents: number): string {
  const sign = cents < 0 ? '-' : '';
  const abs = Math.abs(cents);
  return `${sign}${Math.floor(abs / 100)}.${String(abs % 100).padStart(2, '0')}`;
}

/** The key two names are compared by: trimmed and lower-cased (as the server compares them). */
function nameKey(name: string): string {
  return name.trim().toLowerCase();
}
