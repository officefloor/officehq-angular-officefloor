import { Component, computed, input } from '@angular/core';
import { FigurePipe } from '../../core/figure.pipe';
import { Crew, Person } from '../../core/session';
import { addMoney, countByStatus } from '../summary/summary';

// Counters shown at all times: people on the sheet (retired included), claims per status (the
// summary's counts), and the sheet's due-total and overdue-total (the sheet's totals). Also the signed-in user's
// own figures (and the count of REVIEW claims assigned to them): the due-total and overdue-total of the person whose name or alias is the user's name (as names
// are compared: trimmed, ignoring case); blank when no person has it. And the user's crew total: the due-totals of
// the crews that person leads, added up; blank when the person leads no crew. And the watched total: the
// due-totals of the people the user watches, added up (0.00 when watching no one).
@Component({
  imports: [FigurePipe],
  selector: 'app-header',
  template: `
    <header aria-label="Sheet counters">
      <dl class="counters">
        <div>
          <dt>People</dt>
          <dd data-testid="header-people-count">{{ people().length | figure }}</dd>
        </div>
        @for (s of byStatus(); track s.status) {
          <div>
            <dt>{{ s.status | figure }}</dt>
            <dd [attr.data-testid]="'header-claims-' + s.status + '-count'">{{ s.count | figure }}</dd>
          </div>
        }
        <div>
          <dt>Due-total</dt>
          <dd data-testid="header-due-total">{{ dueTotal() | figure }}</dd>
        </div>
        <div>
          <dt>Overdue-total</dt>
          <dd data-testid="header-overdue-total">{{ overdueTotal() | figure }}</dd>
        </div>
        <div>
          <dt>My due-total</dt>
          <dd data-testid="my-due-total">{{ (me() ? (me()!.dueTotal ?? 'n/a') : '') | figure }}</dd>
        </div>
        <div>
          <dt>My overdue-total</dt>
          <dd data-testid="my-overdue-total">{{ (me()?.overdueTotal ?? '') | figure }}</dd>
        </div>
        <div>
          <dt>My crew due-total</dt>
          <dd data-testid="my-crew-due-total">{{ myCrewDueTotal() | figure }}</dd>
        </div>
        <div>
          <dt>My reviews</dt>
          <dd data-testid="my-reviews-count">{{ myReviews() | figure }}</dd>
        </div>
        <div>
          <dt>Watched due-total</dt>
          <dd data-testid="watched-due-total">{{ watchedDueTotal() | figure }}</dd>
        </div>
      </dl>
    </header>
  `,
  styles: `
    .counters { display: flex; flex-wrap: wrap; gap: 1rem; margin: 0; }
    .counters div { display: flex; gap: 0.25rem; }
    .counters dd { margin: 0; font-weight: bold; }
  `,
})
export class Header {
  readonly people = input.required<Person[]>();
  readonly user = input<string | null>(null);
  readonly crews = input<Crew[]>([]);
  readonly dueTotal = input.required<string>();
  readonly overdueTotal = input.required<string>();

  /** The person on the sheet who is the signed-in user, by name or alias; null when there is none. */
  protected readonly me = computed<Person | null>(() => {
    const user = this.user();
    if (user === null) return null;
    const key = nameKey(user);
    if (key === '') return null;
    return this.people().find((p) => nameKey(p.name) === key || p.aliases.some((a) => nameKey(a) === key)) ?? null;
  });

  /** The due-totals of the crews the user's person leads, added up; blank when they lead none. */
  protected readonly myCrewDueTotal = computed(() => {
    const me = this.me();
    if (me === null) return '';
    const led = this.crews().filter((c) => c.leadId === me.id);
    return led.length === 0 ? '' : addMoney(led.map((c) => (/^-?\d+\.\d{2}$/.test(c.dueTotal) ? c.dueTotal : null)));
  });

  /** The REVIEW claims assigned to the signed-in user (names trimmed); blank when no one is signed in. */
  protected readonly myReviews = computed(() => {
    const user = (this.user() ?? '').trim();
    if (user === '') return '';
    let n = 0;
    for (const p of this.people()) {
      for (const c of p.claims ?? []) {
        if (c.status === 'REVIEW' && (c.reviewAssignee ?? '').trim() === user) n++;
      }
    }
    return String(n);
  });

  /** The due-totals of the people the signed-in user watches, added up; 0.00 when watching no one. */
  protected readonly watchedDueTotal = computed(() => {
    const user = (this.user() ?? '').trim();
    if (user === '') return addMoney([]);
    return addMoney(this.people().filter((p) => p.watchers.includes(user)).map((p) => p.dueTotal));
  });

  protected readonly byStatus = computed(() => countByStatus(this.people()));
}

/** A name as names are compared: trimmed, ignoring case. */
function nameKey(name: string): string {
  return name.trim().toLowerCase();
}
