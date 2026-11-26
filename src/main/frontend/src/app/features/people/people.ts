import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { Person, Session } from '../../core/session';
import { Claims } from './claims';
import { QuickAdd } from './quick-add';

// The sheet's people: one form adds a person, or saves the person whose editor is open.
@Component({
  selector: 'app-people',
  imports: [Claims, QuickAdd],
  template: `
    <section aria-labelledby="people-heading">
      <h2 id="people-heading">People</h2>

      <app-quick-add [sheetId]="sheetId()" />

      <form [attr.aria-label]="editingId() === null ? 'Add person' : 'Edit person'" (submit)="submit($event)">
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
          (change)="grade.set(value($event)); error.set(null)"
        >
          @for (g of grades; track g) {
            <option [value]="g" [selected]="g === grade()">{{ g }}</option>
          }
        </select>
        <button type="submit" data-testid="person-form-submit" [disabled]="saving()">
          {{ editingId() === null ? 'Add person' : 'Save person' }}
        </button>
        @if (editingId() !== null) {
          <button type="button" data-testid="person-form-cancel" (click)="reset()">Cancel</button>
        }
        @if (error(); as err) {
          <p role="alert" data-testid="person-form-error">{{ err }}</p>
        }
      </form>

      <table>
        <thead>
          <tr>
            <th scope="col">Name</th>
            <th scope="col">Grade</th>
            <th scope="col">Claimed</th>
            <th scope="col">Due total</th>
            <th scope="col">Statements</th>
            <th scope="col">Claims</th>
            <th scope="col"><span class="visually-hidden">Actions</span></th>
          </tr>
        </thead>
        <tbody>
          @for (p of people(); track p.id) {
            <tr [attr.data-testid]="'person-row-' + p.id">
              <td data-testid="person-name">{{ p.name }}</td>
              <td data-testid="person-grade">{{ p.grade }}</td>
              <td data-testid="person-claimed">{{ p.claimed }}</td>
              <td data-testid="person-due-total">{{ p.dueTotal ?? 'n/a' }}</td>
              <td>
                <span data-testid="person-statement-count">{{ p.statementCount }}</span>
                — last
                <span data-testid="person-stated-total">{{
                  p.statementCount > 0 ? (p.statedTotal ?? 'n/a') : ''
                }}</span>
                on
                <span data-testid="person-statement-date">{{ p.statementDate ?? '' }}</span>
              </td>
              <td><app-claims [person]="p" /></td>
              <td>
                <button
                  type="button"
                  [attr.data-testid]="'person-edit-' + p.id"
                  [attr.aria-label]="'Edit ' + p.name"
                  (click)="personError.set(null); edit(p)"
                >
                  Edit
                </button>
                <button
                  type="button"
                  data-testid="person-statement"
                  [attr.aria-label]="'Take statement of ' + p.name"
                  [disabled]="statingId() === p.id"
                  (click)="takeStatement(p)"
                >
                  Statement
                </button>
                @if (personError(); as pe) {
                  @if (pe.id === p.id) {
                    <p role="alert" data-testid="person-error">{{ pe.message }}</p>
                  }
                }
              </td>
            </tr>
          }
        </tbody>
        <tfoot>
          <tr>
            <th scope="row" colspan="2">Claimed total</th>
            <td data-testid="rollup-claimed-total">{{ claimedTotal() }}</td>
            <td data-testid="rollup-due-total">{{ dueTotal() }}</td>
            <td colspan="3"></td>
          </tr>
        </tfoot>
      </table>
    </section>
  `,
})
export class People {
  private readonly session = inject(Session);
  readonly sheetId = input.required<string>();
  readonly people = input.required<Person[]>();
  readonly claimedTotal = input.required<string>();
  readonly dueTotal = input.required<string>();

  protected readonly grades = ['A', 'B', 'C'] as const;
  protected readonly name = signal('');
  protected readonly grade = signal<string>('A');
  protected readonly editingId = signal<number | null>(null);
  /** The version of the person the open editor loaded. */
  private readonly editingVersion = signal(0);
  protected readonly error = signal<string | null>(null);
  protected readonly saving = signal(false);
  /** The refusal of the last action taken on a person's row; cleared by the next action on a row. */
  protected readonly personError = signal<{ id: number; message: string } | null>(null);
  protected readonly statingId = signal<number | null>(null);

  protected async takeStatement(p: Person): Promise<void> {
    if (this.statingId() !== null) return;
    this.personError.set(null);
    this.statingId.set(p.id);
    try {
      const err = await this.session.takeStatement(p.id);
      if (err) this.personError.set({ id: p.id, message: err });
    } finally {
      this.statingId.set(null);
    }
  }

  constructor() {
    // a different sheet closes any open editor and clears the form
    effect(() => {
      this.sheetId();
      untracked(() => this.reset());
    });
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement | HTMLSelectElement).value;
  }

  protected edit(p: Person): void {
    this.editingId.set(p.id);
    this.editingVersion.set(p.version);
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

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.saving()) return;
    this.error.set(null);
    this.saving.set(true);
    try {
      const id = this.editingId();
      const input = { name: this.name(), grade: this.grade() };
      const err =
        id === null
          ? await this.session.addPerson(input)
          : await this.session.updatePerson(id, input, this.editingVersion());
      if (err) {
        // a stale editor shows the person as they are now (the sheet was re-loaded), keeping the error
        const current = id === null ? undefined : this.session.sheet()?.people.find((x) => x.id === id);
        if (current && current.version !== this.editingVersion()) {
          this.edit(current);
        }
        this.error.set(err);
      } else this.reset();
    } finally {
      this.saving.set(false);
    }
  }
}
