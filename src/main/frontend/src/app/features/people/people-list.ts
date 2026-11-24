import { Component, computed, inject } from '@angular/core';
import { Claims, counts, money } from '../claims/claims';
import { PersonClaims } from '../claims/person-claims';
import { PersonForm } from './person-form';
import { Rates, claimDueCents } from '../rates/rates';
import { People } from './people';

/** The sheet's people in the order they were added, each with an edit button, their claims and
 *  claimed and due-total; and the sheet's claimed-total and due-total. */
@Component({
  selector: 'app-people-list',
  imports: [PersonForm, PersonClaims],
  template: `
    <section aria-labelledby="people-heading">
      <h2 id="people-heading">People</h2>
      <app-person-form #form />
      <table data-testid="people-list">
        <thead>
          <tr>
            <th scope="col">Name</th>
            <th scope="col">Grade</th>
            <th scope="col">Claimed</th>
            <th scope="col">Due</th>
            <th scope="col">Claims</th>
            <th scope="col"><span class="visually-hidden">Actions</span></th>
          </tr>
        </thead>
        <tbody>
          @for (p of people.list(); track p.id) {
            <tr [attr.data-testid]="'person-row-' + p.id">
              <td data-testid="person-name">{{ p.name }}</td>
              <td data-testid="person-grade">{{ p.grade }}</td>
              <td data-testid="person-claimed">{{ claimed(p.id) }}</td>
              <td data-testid="person-due-total">{{ dueTotal(p.id) }}</td>
              <td><app-person-claims [personId]="p.id" [personName]="p.name" [grade]="p.grade" /></td>
              <td>
                <button
                  type="button"
                  [attr.data-testid]="'person-edit-' + p.id"
                  [attr.aria-label]="'Edit ' + p.name"
                  (click)="form.open(p)"
                >
                  Edit
                </button>
              </td>
            </tr>
          }
        </tbody>
      </table>
      <p>Claimed total: <strong data-testid="rollup-claimed-total">{{ total() }}</strong></p>
      <p>Due total: <strong data-testid="rollup-due-total">{{ dueRollup() }}</strong></p>
    </section>
  `,
})
export class PeopleList {
  protected readonly people = inject(People);
  private readonly claims = inject(Claims);
  private readonly rates = inject(Rates);
  protected readonly total = computed(() => money(this.claims.totalCents()));

  /** Each person's due-total in cents: the sum of the due figures of their claims that count
   *  (OPEN and SETTLED), 0 with none; null (n/a) when their grade has no rate today and none of
   *  those claims keeps a settled figure. */
  private readonly dueTotals = computed(() => {
    const rates = this.rates.list();
    const current = this.rates.current();
    const byPerson = this.claims.byPerson();
    const out = new Map<number, number | null>();
    for (const p of this.people.list()) {
      let sum = 0;
      let frozen = false;
      for (const c of byPerson.get(p.id) ?? []) {
        if (!counts(c)) continue;
        const cents = claimDueCents(c, p.grade, rates);
        if (cents === undefined) continue;
        sum += cents;
        if (c.status === 'SETTLED' && c.due !== null) frozen = true;
      }
      out.set(p.id, current.has(p.grade) || frozen ? sum : null);
    }
    return out;
  });

  /** Everyone's due-total added up, skipping those shown as n/a. */
  protected readonly dueRollup = computed(() => {
    let sum = 0;
    for (const v of this.dueTotals().values()) if (v !== null) sum += v;
    return money(sum);
  });

  /** The sum of the person's already-rounded claim due figures; n/a as in dueTotals. */
  protected dueTotal(personId: number): string {
    const v = this.dueTotals().get(personId);
    return v === null || v === undefined ? 'n/a' : money(v);
  }

  protected claimed(personId: number): string {
    return money(this.claims.claimedCents().get(personId) ?? 0);
  }
}
