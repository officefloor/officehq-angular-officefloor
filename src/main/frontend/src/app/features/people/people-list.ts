import { Component, inject } from '@angular/core';
import { PersonForm } from './person-form';
import { People } from './people';

/** The sheet's people in the order they were added, each with an edit button. */
@Component({
  selector: 'app-people-list',
  imports: [PersonForm],
  template: `
    <section aria-labelledby="people-heading">
      <h2 id="people-heading">People</h2>
      <app-person-form #form />
      <table data-testid="people-list">
        <thead>
          <tr>
            <th scope="col">Name</th>
            <th scope="col">Grade</th>
            <th scope="col"><span class="visually-hidden">Actions</span></th>
          </tr>
        </thead>
        <tbody>
          @for (p of people.list(); track p.id) {
            <tr [attr.data-testid]="'person-row-' + p.id">
              <td data-testid="person-name">{{ p.name }}</td>
              <td data-testid="person-grade">{{ p.grade }}</td>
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
    </section>
  `,
})
export class PeopleList {
  protected readonly people = inject(People);
}
