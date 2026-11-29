import { Component, computed, inject, signal } from '@angular/core';
import { ClaimsStore, counts } from '../claims/claims-store';
import { PersonClaims } from '../claims/person-claims';
import { QuickAdd } from './quick-add';
import { GRADES, PeopleStore, Person, PersonConflict } from './people-store';
import { NA, RatesStore, dueCents, fixed2, hundredths } from '../rates/rates-store';

// The people on the sheet: one form that adds a person, or edits one when its editor is open,
// and the list of everyone in the order they were added.
@Component({
  selector: 'app-people',
  imports: [PersonClaims, QuickAdd],
  template: `
    <section aria-labelledby="people-heading">
      <h2 id="people-heading">People</h2>
      <form (submit)="submit($event)" class="inline" [attr.aria-label]="editing() ? 'Edit person' : 'Add person'">
        <label for="person-form-name">Name</label>
        <input
          id="person-form-name"
          data-testid="person-form-name"
          [value]="name()"
          (input)="name.set($any($event.target).value); error.set(null)"
        />
        <label for="person-form-grade">Grade</label>
        <select
          id="person-form-grade"
          data-testid="person-form-grade"
          [value]="grade()"
          (change)="grade.set($any($event.target).value); error.set(null)"
        >
          @for (g of grades; track g) {
            <option [value]="g" [selected]="g === grade()">{{ g }}</option>
          }
        </select>
        <button type="submit" data-testid="person-form-submit" [disabled]="busy()">
          {{ editing() ? 'Save person' : 'Add person' }}
        </button>
        @if (editing()) {
          <button type="button" data-testid="person-form-cancel" (click)="cancel()">Cancel</button>
        }
      </form>
      @if (error(); as err) {
        <p role="alert" class="error" data-testid="person-form-error">{{ err }}</p>
      }
      <app-quick-add />
      <p>Claimed total <strong data-testid="rollup-claimed-total">{{ claims.total() }}</strong></p>
      <p>Due total <strong data-testid="rollup-due-total">{{ dueTotal() }}</strong></p>
      @if (store.people().length) {
        <table data-testid="people-list">
          <thead>
            <tr><th scope="col">Name</th><th scope="col">Grade</th><th scope="col">Claimed</th><th scope="col">Due</th><th scope="col">Statements</th><th scope="col">Last stated</th><th scope="col">Stated on</th><th scope="col"><span class="sr-only">Actions</span></th><th scope="col">Claims</th></tr>
          </thead>
          <tbody>
            @for (p of store.people(); track p.id) {
              <tr [attr.data-testid]="'person-row-' + p.id" [class.editing]="p.id === editing()?.id">
                <td data-testid="person-name">{{ p.name }}</td>
                <td data-testid="person-grade">{{ p.grade }}</td>
                <td data-testid="person-claimed" class="num">{{ claims.claimed(p.id) }}</td>
                <td data-testid="person-due-total" class="num">{{ dueOf(p) }}</td>
                <td data-testid="person-statement-count" class="num">{{ p.statementCount }}</td>
                <td data-testid="person-stated-total" class="num">{{ p.statedTotal ?? '' }}</td>
                <td data-testid="person-statement-date">{{ p.statementDate ?? '' }}</td>
                <td>
                  <button type="button" [attr.data-testid]="'person-edit-' + p.id" (click)="open(p)"
                    [attr.aria-label]="'Edit ' + p.name">Edit</button>
                  <button type="button" data-testid="person-statement" (click)="statement(p)"
                    [disabled]="stating() === p.id" [attr.aria-label]="'Take statement of ' + p.name">Statement</button>
                  @if (rowErrors().get(p.id); as err) {
                    <p role="alert" class="error" data-testid="person-error">{{ err }}</p>
                  }
                </td>
                <td><app-person-claims [personId]="p.id" [personName]="p.name" [grade]="p.grade" /></td>
              </tr>
            }
          </tbody>
        </table>
      } @else {
        <p data-testid="people-none">No one on this sheet yet.</p>
      }
    </section>
  `,
  styles: `
    .inline { display: flex; gap: 0.5rem; align-items: center; flex-wrap: wrap; }
    .error { color: #b00020; }
    table { border-collapse: collapse; margin-top: 1rem; }
    th, td { text-align: left; vertical-align: top; padding: 0.25rem 0.75rem; border-bottom: 1px solid #ccc; }
    td.num { text-align: right; }
    td[data-testid='person-name'] { white-space: pre; }
    tr.editing { background: #fff8d6; }
    .sr-only { position: absolute; width: 1px; height: 1px; overflow: hidden; clip: rect(0 0 0 0); white-space: nowrap; }
  `,
})
export class People {
  protected readonly store = inject(PeopleStore);
  protected readonly claims = inject(ClaimsStore);
  protected readonly rates = inject(RatesStore);
  protected readonly grades = GRADES;
  protected readonly name = signal('');
  protected readonly grade = signal<string>('A');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  private readonly editingId = signal<number | null>(null);
  /** The version of the person the open editor loaded; a save is made from it. */
  private readonly editingVersion = signal(0);
  /** The refusal of the last action on each person's row, until the next action on that row. */
  protected readonly rowErrors = signal<ReadonlyMap<number, string>>(new Map());
  /** The person whose statement is being taken. */
  protected readonly stating = signal<number | null>(null);
  /** The person whose editor is open, while they are still on the sheet. */
  protected readonly editing = computed(() => {
    const id = this.editingId();
    return id === null ? null : (this.store.people().find((p) => p.id === id) ?? null);
  });

  /**
   * Each person's due-total in cents: the sum of the rounded figures of their claims that count (a
   * settled claim's frozen figure, else the figure a statement bound it to, otherwise its live due;
   * a claim with no figure is skipped). Absent (n/a) when the grade has no rate today, unless a
   * settled or stated claim keeps a figure.
   */
  private readonly dueCents = computed(() => {
    const map = new Map<number, bigint>();
    const rates = this.rates.byGrade();
    const byPerson = this.claims.byPerson();
    for (const p of this.store.people()) {
      let total = 0n;
      let frozen = false;
      for (const c of byPerson.get(p.id) ?? []) {
        if (!counts(c.status)) continue;
        if (c.settledDue !== null) {
          frozen = true;
          total += hundredths(c.settledDue);
          continue;
        }
        if (c.stated) {
          if (c.statedDue !== null) {
            frozen = true;
            total += hundredths(c.statedDue);
          }
          continue;
        }
        const rate = this.rates.rateOn(p.grade, c.date);
        if (rate !== null) total += dueCents(hundredths(c.amount), rate);
      }
      if (rates.has(p.grade) || frozen) map.set(p.id, total);
    }
    return map;
  });

  /** Everyone's due-total added up, skipping those that are n/a. */
  protected readonly dueTotal = computed(() => fixed2([...this.dueCents().values()].reduce((a, b) => a + b, 0n)));

  protected dueOf(person: Person): string {
    const due = this.dueCents().get(person.id);
    return due === undefined ? NA : fixed2(due);
  }

  /** Takes a statement of the person; a refusal shows on their row. */
  protected async statement(person: Person): Promise<void> {
    if (this.stating() === person.id) return;
    this.setRowError(person.id, null);
    this.stating.set(person.id);
    try {
      await this.store.statement(person.id);
    } catch (e) {
      this.setRowError(person.id, e instanceof Error ? e.message : 'The statement could not be taken.');
    } finally {
      this.stating.set(null);
    }
  }

  private setRowError(id: number, error: string | null): void {
    this.rowErrors.update((errors) => {
      const next = new Map(errors);
      if (error === null) next.delete(id);
      else next.set(id, error);
      return next;
    });
  }

  protected open(person: Person): void {
    this.setRowError(person.id, null);
    this.editingId.set(person.id);
    this.editingVersion.set(person.version);
    this.name.set(person.name);
    this.grade.set(person.grade);
    this.error.set(null);
  }

  protected cancel(): void {
    this.reset();
  }

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const values = { name: this.name().trim(), grade: this.grade() };
    if (!values.name.trim()) {
      this.error.set('Enter a name.');
      return;
    }
    this.busy.set(true);
    try {
      const editing = this.editing();
      if (editing) await this.store.edit(editing.id, this.editingVersion(), values);
      else await this.store.add(values);
      this.reset();
    } catch (e) {
      if (e instanceof PersonConflict) {
        // the form shows the stored values; opening the editor again edits from them
        this.name.set(e.current.name);
        this.grade.set(e.current.grade);
      }
      this.error.set(e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.busy.set(false);
    }
  }

  private reset(): void {
    this.editingId.set(null);
    this.name.set('');
    this.grade.set('A');
    this.error.set(null);
  }
}
