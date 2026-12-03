import { Component, effect, inject, signal } from '@angular/core';
import { Session, errorText } from '../../core/session';
import { GRADES, PeopleApi, Person } from './people-api';

// The sheet's people, in the order they were added, with one form to add a person or edit one.
@Component({
  selector: 'app-people',
  template: `
    <section aria-labelledby="people-heading">
      <h2 id="people-heading">People</h2>
      <form data-testid="person-form" (submit)="submit($event)">
        <label for="person-form-name">Name</label>
        <input
          id="person-form-name"
          data-testid="person-form-name"
          [value]="name()"
          (input)="name.set(asValue($event)); error.set(null)"
        />
        <label for="person-form-grade">Grade</label>
        <select
          id="person-form-grade"
          data-testid="person-form-grade"
          [value]="grade()"
          (change)="grade.set(asValue($event)); error.set(null)"
        >
          @for (g of grades; track g) {
            <option [value]="g" [selected]="g === grade()">{{ g }}</option>
          }
        </select>
        <button type="submit" data-testid="person-form-submit">
          {{ editingId() === null ? 'Add person' : 'Save person' }}
        </button>
        @if (editingId() !== null) {
          <button type="button" data-testid="person-form-cancel" (click)="reset()">Cancel</button>
        }
        @if (error(); as err) {
          <p role="alert" data-testid="person-form-error">{{ err }}</p>
        }
      </form>
      <table data-testid="people-list">
        <thead>
          <tr><th scope="col">Name</th><th scope="col">Grade</th><th scope="col"><span class="visually-hidden">Actions</span></th></tr>
        </thead>
        <tbody>
          @for (p of people(); track p.id) {
            <tr [attr.data-testid]="'person-row-' + p.id">
              <td data-testid="person-name">{{ p.name }}</td>
              <td data-testid="person-grade">{{ p.grade }}</td>
              <td>
                <button type="button" [attr.data-testid]="'person-edit-' + p.id" (click)="edit(p)">
                  Edit<span class="visually-hidden"> {{ p.name }}</span>
                </button>
              </td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
})
export class People {
  private readonly session = inject(Session);
  private readonly api = inject(PeopleApi);
  protected readonly grades = GRADES;
  protected readonly people = signal<Person[]>([]);
  protected readonly name = signal('');
  protected readonly grade = signal<string>('A');
  protected readonly editingId = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);
  private listSeq = 0;

  constructor() {
    // Re-read the people every time a sheet is (re-)loaded.
    effect(() => {
      this.session.loads();
      const id = this.session.sheetId();
      this.people.set([]);
      this.reset();
      if (id) this.reload(id);
    });
  }

  protected asValue(event: Event): string {
    return (event.target as HTMLInputElement | HTMLSelectElement).value;
  }

  protected edit(p: Person): void {
    this.editingId.set(p.id);
    this.name.set(p.name);
    this.grade.set(p.grade);
    this.error.set(null);
  }

  protected reset(): void {
    this.editingId.set(null);
    this.name.set('');
    this.grade.set('A');
    this.error.set(null);
  }

  protected submit(event: Event): void {
    event.preventDefault();
    this.error.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.error.set('Load a sheet first.');
      return;
    }
    const input = { name: this.name(), grade: this.grade() };
    if (!input.name.trim()) {
      this.error.set('Enter a name.');
      return;
    }
    const editing = this.editingId();
    const call = editing === null ? this.api.add(sheet, input) : this.api.update(sheet, editing, input);
    call.subscribe({
      next: (saved) => {
        if (this.session.sheetId() !== sheet) return;
        this.people.update((list) =>
          editing === null ? [...list, saved] : list.map((p) => (p.id === saved.id ? saved : p)),
        );
        this.reset();
      },
      error: (e: unknown) => this.error.set(errorText(e)),
    });
  }

  private reload(sheet: string): void {
    const seq = ++this.listSeq;
    this.api.list(sheet).subscribe({
      next: (list) => {
        if (seq === this.listSeq) this.people.set(list);
      },
      error: (e: unknown) => {
        if (seq === this.listSeq) this.error.set(errorText(e));
      },
    });
  }
}
