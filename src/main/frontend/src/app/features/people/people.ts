import { HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { SheetService } from '../../core/sheet.service';
import { GRADES, Grade, PeopleService, Person } from '../../core/people.service';

// The people on the loaded sheet: a form to add a person or edit one, and the list in the order
// they were added. Re-reads the list from the store whenever the sheet is (re)loaded.
@Component({
  selector: 'app-people',
  template: `
    <section aria-labelledby="people-heading">
      <h2 id="people-heading">People</h2>
      <form (submit)="submit($event)" aria-label="Person">
        <label for="person-form-name">Name</label>
        <input
          id="person-form-name"
          data-testid="person-form-name"
          [value]="name()"
          (input)="name.set(value($event)); error.set(null)"
        />
        <label for="person-form-grade">Grade</label>
        <select
          id="person-form-grade"
          data-testid="person-form-grade"
          [value]="grade()"
          (change)="grade.set(asGrade($event)); error.set(null)"
        >
          @for (g of grades; track g) {
            <option [value]="g" [selected]="g === grade()">{{ g }}</option>
          }
        </select>
        <button type="submit" data-testid="person-form-submit">
          {{ editingId() ? 'Save' : 'Add person' }}
        </button>
        @if (editingId()) {
          <button type="button" data-testid="person-form-cancel" (click)="cancel()">Cancel</button>
        }
      </form>
      @if (error(); as err) {
        <p role="alert" data-testid="person-form-error">{{ err }}</p>
      }
      @if (listError(); as err) {
        <p role="alert" data-testid="people-error">{{ err }}</p>
      }
      <table data-testid="people-list">
        <thead>
          <tr>
            <th scope="col">Name</th>
            <th scope="col">Grade</th>
            <th scope="col"><span class="visually-hidden">Actions</span></th>
          </tr>
        </thead>
        <tbody>
          @for (p of people(); track p.id) {
            <tr [attr.data-testid]="'person-row-' + p.id">
              <td data-testid="person-name">{{ p.name }}</td>
              <td data-testid="person-grade">{{ p.grade }}</td>
              <td>
                <button
                  type="button"
                  [attr.data-testid]="'person-edit-' + p.id"
                  [attr.aria-label]="'Edit ' + p.name"
                  (click)="edit(p)"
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
export class People {
  private readonly session = inject(Session);
  private readonly sheets = inject(SheetService);
  private readonly service = inject(PeopleService);
  private loadSeq = 0;

  protected readonly grades = GRADES;
  protected readonly people = signal<Person[]>([]);
  protected readonly name = signal('');
  protected readonly grade = signal<Grade>('A');
  protected readonly editingId = signal<string | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly listError = signal<string | null>(null);

  constructor() {
    effect(() => {
      const sheet = this.sheets.current();
      this.reset();
      this.people.set([]);
      if (sheet) void this.reload(sheet.id);
    });
  }

  protected value(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected asGrade(event: Event): Grade {
    const v = (event.target as HTMLSelectElement).value;
    return (GRADES as readonly string[]).includes(v) ? (v as Grade) : 'A';
  }

  private async reload(sheetId: string): Promise<void> {
    const seq = ++this.loadSeq;
    this.listError.set(null);
    try {
      const list = await this.service.list(sheetId);
      if (seq === this.loadSeq) this.people.set(list);
    } catch {
      if (seq === this.loadSeq) this.listError.set('The people could not be loaded.');
    }
  }

  private reset(): void {
    this.editingId.set(null);
    this.name.set('');
    this.grade.set('A');
    this.error.set(null);
  }

  protected edit(p: Person): void {
    this.editingId.set(p.id);
    this.name.set(p.name);
    this.grade.set(p.grade);
    this.error.set(null);
  }

  protected cancel(): void {
    this.reset();
  }

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    this.error.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    const name = this.name().trim();
    if (!sheet || !user) {
      this.error.set('Load a sheet first.');
      return;
    }
    if (!name) {
      this.error.set('Type a name.');
      return;
    }
    const fields = { name, grade: this.grade() };
    const id = this.editingId();
    try {
      if (id) {
        const saved = await this.service.update(sheet.id, id, user, fields);
        this.people.update((list) => list.map((p) => (p.id === saved.id ? saved : p)));
      } else {
        const added = await this.service.add(sheet.id, user, fields);
        this.people.update((list) => [...list, added]);
      }
      this.reset();
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.error.set(msg ?? (id ? 'The person could not be saved.' : 'The person could not be added.'));
    }
  }
}
