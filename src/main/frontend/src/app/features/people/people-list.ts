import { Component, computed, inject } from '@angular/core';
import { Claims, money } from '../claims/claims';
import { PersonClaims } from '../claims/person-claims';
import { PersonForm } from './person-form';
import { Rates, dueCents } from '../rates/rates';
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
              <td data-testid="person-due-total">{{ dueTotal(p.id, p.grade) }}</td>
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

  /** Everyone's due-total added up, skipping people whose grade has no rate. */
  protected readonly dueRollup = computed(() => {
    const rates = this.rates.current();
    const claimed = this.claims.claimedCents();
    let sum = 0;
    for (const p of this.people.list()) {
      const bp = rates.get(p.grade);
      if (bp !== undefined) sum += dueCents(claimed.get(p.id) ?? 0, bp);
    }
    return money(sum);
  });

  /** The person's claimed times their grade's rate in force on the sheet's today / 100, rounded half up; n/a with no rate. */
  protected dueTotal(personId: number, grade: string): string {
    const bp = this.rates.current().get(grade);
    return bp === undefined ? 'n/a' : money(dueCents(this.claims.claimedCents().get(personId) ?? 0, bp));
  }

  protected claimed(personId: number): string {
    return money(this.claims.claimedCents().get(personId) ?? 0);
  }
}
