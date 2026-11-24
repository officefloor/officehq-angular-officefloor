import { Component, computed, inject } from '@angular/core';
import { Claims, money } from '../claims/claims';
import { PersonClaims } from '../claims/person-claims';
import { PersonForm } from './person-form';
import { People } from './people';

/** The sheet's people in the order they were added, each with an edit button, their claims and
 *  claimed; and the sheet's claimed-total. */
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
              <td><app-person-claims [personId]="p.id" [personName]="p.name" /></td>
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
    </section>
  `,
})
export class PeopleList {
  protected readonly people = inject(People);
  private readonly claims = inject(Claims);
  protected readonly total = computed(() => money(this.claims.totalCents()));

  protected claimed(personId: number): string {
    return money(this.claims.claimedCents().get(personId) ?? 0);
  }
}
