import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { Claims, money } from '../../core/claims';
import { GRADES, Grade, People, Person } from '../../core/people';
import { Session } from '../../core/session';
import { PersonClaims } from '../claims/person-claims';

// The people on the sheet: a form that adds a person or edits the one opened, and the list.
@Component({
  selector: 'app-people-panel',
  imports: [PersonClaims],
  template: `
    <section aria-labelledby="people-heading">
      <h2 id="people-heading">People</h2>
      <p>Claimed total <strong data-testid="rollup-claimed-total">{{ money(claims.total()) }}</strong></p>
      <form (submit)="submit($event)">
        <label for="person-name">Name</label>
        <input
          id="person-name"
          data-testid="person-form-name"
          [value]="name()"
          (input)="name.set(value($event)); error.set('')"
        />
        <label for="person-grade">Grade</label>
        <select
          id="person-grade"
          data-testid="person-form-grade"
          [value]="grade()"
          (change)="grade.set(gradeOf($event)); error.set('')"
        >
          @for (g of grades; track g) {
            <option [value]="g" [selected]="g === grade()">{{ g }}</option>
          }
        </select>
        <button type="submit" data-testid="person-form-submit">
          {{ editing() ? 'Save person' : 'Add person' }}
        </button>
        @if (editing()) {
          <button type="button" data-testid="person-form-cancel" (click)="reset()">Cancel</button>
        }
      </form>
      @if (error()) {
        <p role="alert" data-testid="person-form-error">{{ error() }}</p>
      }
      <ul data-testid="person-list">
        @for (p of people.list(); track p.id) {
          <li [attr.data-testid]="'person-row-' + p.id">
            <span data-testid="person-name">{{ p.name }}</span>
            — grade <span data-testid="person-grade">{{ p.grade }}</span>
            <button
              type="button"
              [attr.data-testid]="'person-edit-' + p.id"
              [attr.aria-label]="'Edit ' + p.name"
              (click)="open(p)"
            >
              Edit
            </button>
            — claimed
            <span data-testid="person-claimed">{{ money(claims.claimedByPerson().get(p.id) ?? 0) }}</span>
            <app-person-claims [personId]="p.id" [personName]="p.name" />
          </li>
        }
      </ul>
    </section>
  `,
})
export class PeoplePanel {
  protected readonly people = inject(People);
  protected readonly claims = inject(Claims);
  protected readonly money = money;
  private readonly session = inject(Session);
  protected readonly grades = GRADES;
  protected readonly name = signal('');
  protected readonly grade = signal<Grade>('A');
  protected readonly editing = signal<string | null>(null);
  protected readonly error = signal('');

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected gradeOf(e: Event): Grade {
    return (e.target as HTMLSelectElement).value as Grade;
  }

  protected open(p: Person): void {
    this.editing.set(p.id);
    this.name.set(p.name);
    this.grade.set(p.grade);
    this.error.set('');
  }

  protected reset(): void {
    this.editing.set(null);
    this.name.set('');
    this.grade.set('A');
    this.error.set('');
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    this.error.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    if (!this.name().trim()) {
      this.error.set('A name is required.');
      return;
    }
    const fields = { name: this.name(), grade: this.grade() };
    const user = this.session.user() ?? '';
    const id = this.editing();
    try {
      if (id) await this.people.edit(sheet.id, user, id, fields);
      else await this.people.add(sheet.id, user, fields);
      this.reset();
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.error.set(
        reason ||
          (id ? 'The person could not be saved.' : 'The person could not be added: a name and a grade A, B or C are required.'),
      );
    }
  }
}
