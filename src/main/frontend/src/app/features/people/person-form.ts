import { Component, inject, signal } from '@angular/core';
import { errorMessage } from '../../core/session';
import { GRADES, People, Person } from './people';

/** Adds a person, or edits the one whose editor was opened (the form is filled with their values). */
@Component({
  selector: 'app-person-form',
  template: `
    <form (submit)="submit($event)" [attr.aria-label]="editing() ? 'Edit person' : 'Add person'">
      <label for="person-form-name">Name</label>
      <input
        id="person-form-name"
        data-testid="person-form-name"
        [value]="name()"
        (input)="onName($event)"
      />
      <label for="person-form-grade">Grade</label>
      <select
        id="person-form-grade"
        data-testid="person-form-grade"
        [value]="grade()"
        (change)="onGrade($event)"
      >
        @for (g of grades; track g) {
          <option [value]="g" [selected]="g === grade()">{{ g }}</option>
        }
      </select>
      <button type="submit" data-testid="person-form-submit" [disabled]="busy()">
        {{ editing() ? 'Save' : 'Add' }}
      </button>
      @if (editing()) {
        <button type="button" data-testid="person-form-cancel" (click)="reset()">Cancel</button>
      }
      @if (error()) {
        <p role="alert" data-testid="person-form-error">{{ error() }}</p>
      }
    </form>
  `,
})
export class PersonForm {
  private readonly people = inject(People);
  protected readonly grades = GRADES;
  protected readonly name = signal('');
  protected readonly grade = signal<string>('A');
  protected readonly editing = signal<number | null>(null);
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  /** Open a person's editor: fill the form with their values. */
  open(p: Person): void {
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

  protected onName(e: Event): void {
    this.name.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected onGrade(e: Event): void {
    this.grade.set((e.target as HTMLSelectElement).value);
    this.error.set('');
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    this.error.set('');
    const name = this.name().trim();
    if (!name) {
      this.error.set('Enter a name.');
      return;
    }
    const id = this.editing();
    this.busy.set(true);
    try {
      if (id === null) await this.people.add(name, this.grade());
      else await this.people.edit(id, name, this.grade());
      this.reset();
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not save the person.'));
    } finally {
      this.busy.set(false);
    }
  }
}
