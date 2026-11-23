import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { Grade, PersonDto, SheetStore } from '../../core/sheet-store';
import { Claims } from '../claims/claims';
import { QuickAdd } from './quick-add';

// The sheet's people: a form that adds a person, or edits one whose editor is open, and the list
// of everyone in the order they were added.
@Component({
  selector: 'app-people',
  imports: [Claims, QuickAdd],
  template: `
    <section aria-label="People">
      <h2>People</h2>
      <p>Claimed total: <strong data-testid="rollup-claimed-total">{{ claimedTotal() }}</strong></p>
      <p>Due total: <strong data-testid="rollup-due-total">{{ dueTotal() }}</strong></p>
      <form (submit)="submit($event)" [attr.aria-label]="editingId() === null ? 'Add person' : 'Edit person'">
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
        <button type="submit" data-testid="person-form-submit">
          {{ editingId() === null ? 'Add person' : 'Save person' }}
        </button>
        @if (editingId() !== null) {
          <button type="button" data-testid="person-form-cancel" (click)="reset()">Cancel</button>
        }
        @if (error()) {
          <p role="alert" data-testid="person-form-error">{{ error() }}</p>
        }
      </form>
      <app-quick-add />
      @if (people().length === 0) {
        <p data-testid="people-empty">No people yet.</p>
      } @else {
        <ul data-testid="people-list">
          @for (p of people(); track p.id) {
            <li [attr.data-testid]="'person-row-' + p.id">
              <span data-testid="person-name">{{ p.name }}</span>
              — grade <span data-testid="person-grade">{{ p.grade }}</span>
              <button
                type="button"
                [attr.data-testid]="'person-edit-' + p.id"
                [attr.aria-label]="'Edit ' + p.name"
                (click)="openEditor(p)"
              >
                Edit
              </button>
              — claimed <span data-testid="person-claimed">{{ p.claimed }}</span>
              — due <span data-testid="person-due-total">{{ p.dueTotal }}</span>
              — statements <span data-testid="person-statement-count">{{ p.statementCount }}</span>
              @if (p.statementCount > 0) {— last }<span data-testid="person-stated-total">{{ p.statedTotal }}</span>
              @if (p.statementCount > 0) {on }<span data-testid="person-statement-date">{{ p.statementDate }}</span>
              <button
                type="button"
                data-testid="person-statement"
                [attr.aria-label]="'Take statement of ' + p.name"
                (click)="takeStatement(p)"
              >
                Statement
              </button>
              @if (rowErrors()[p.id]; as rowError) {
                <p role="alert" data-testid="person-error">{{ rowError }}</p>
              }
              <app-claims [person]="p" />
            </li>
          }
        </ul>
      }
    </section>
  `,
})
export class People {
  private readonly sheets = inject(SheetStore);
  protected readonly grades: Grade[] = ['A', 'B', 'C'];
  protected readonly people = computed(() => this.sheets.current()?.people ?? []);
  protected readonly claimedTotal = computed(() => this.sheets.current()?.claimedTotal ?? '0.00');
  protected readonly dueTotal = computed(() => this.sheets.current()?.dueTotal ?? '0.00');
  protected readonly name = signal('');
  protected readonly grade = signal<Grade>('A');
  protected readonly editingId = signal<number | null>(null);
  protected readonly error = signal('');
  /** Each person row's error from its last refused action, by person id. */
  protected readonly rowErrors = signal<Record<number, string>>({});
  /** The version of the person the open editor loaded. */
  private readonly version = signal(0);
  /** A submit is waiting for its answer: another submit meanwhile is ignored. */
  private busy = false;
  private readonly sheetId = computed(() => this.sheets.current()?.id ?? '');

  constructor() {
    // A different sheet closes any open editor and empties the form.
    effect(() => {
      this.sheetId();
      untracked(() => this.reset());
    });
  }

  private setRowError(id: number, message: string): void {
    this.rowErrors.update((errors) => {
      const next = { ...errors };
      if (message) next[id] = message;
      else delete next[id];
      return next;
    });
  }

  protected async takeStatement(p: PersonDto): Promise<void> {
    this.setRowError(p.id, '');
    try {
      await this.sheets.takeStatement(p.id);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(p.id, reason || 'The statement could not be taken.');
    }
  }

  protected onName(e: Event): void {
    this.name.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected onGrade(e: Event): void {
    this.grade.set((e.target as HTMLSelectElement).value as Grade);
    this.error.set('');
  }

  protected openEditor(p: PersonDto): void {
    this.editingId.set(p.id);
    this.name.set(p.name);
    this.grade.set(p.grade);
    this.version.set(p.version);
    this.error.set('');
  }

  /** After an edit conflict: re-read the sheet and fill the open editor with the person as stored. */
  private async showCurrent(id: number | null): Promise<void> {
    const sheet = this.sheets.current();
    if (sheet === null || id === null) return;
    try {
      await this.sheets.load(sheet.id);
    } catch {
      return;
    }
    const p = this.people().find((x) => x.id === id);
    if (p && this.editingId() === id) {
      this.name.set(p.name);
      this.grade.set(p.grade);
      this.version.set(p.version);
    }
  }

  protected reset(): void {
    this.editingId.set(null);
    this.name.set('');
    this.grade.set('A');
    this.error.set('');
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy) return;
    this.busy = true;
    try {
      await this.save();
    } finally {
      this.busy = false;
    }
  }

  private async save(): Promise<void> {
    this.error.set('');
    const person = { name: this.name().trim(), grade: this.grade() };
    if (person.name.trim() === '') {
      this.error.set('Type a name for the person.');
      return;
    }
    const id = this.editingId();
    try {
      if (id === null) {
        await this.sheets.addPerson(person);
      } else {
        await this.sheets.editPerson(id, { ...person, version: this.version() });
      }
      this.reset();
    } catch (err) {
      if (err instanceof HttpErrorResponse && err.status === 409) {
        await this.showCurrent(id);
        this.error.set(
          typeof err.error === 'string' && err.error
            ? err.error
            : 'Someone else saved this person since you opened it.',
        );
        return;
      }
      // A refusal (400) carries its reason, e.g. a name already in use on the sheet.
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.error.set(
        reason || (id === null ? 'The person could not be added.' : 'The person could not be saved.'),
      );
    }
  }
}
