import { Component, effect, inject, signal } from '@angular/core';
import { Session, errorText } from '../../core/session';
import { GradesApi } from './grades-api';
import { SheetGrades } from './sheet-grades';

// The sheet's grades, whether each is retired, and a select and button to retire one.
@Component({
  selector: 'app-grades',
  template: `
    <section aria-labelledby="grades-heading">
      <h2 id="grades-heading">Grades</h2>
      <form data-testid="grade-add-form" (submit)="add($event)">
        <label for="grade-add-code">New grade (one to three capital letters)</label>
        <input
          id="grade-add-code"
          data-testid="grade-add-code"
          maxlength="10"
          [value]="newCode()"
          (input)="newCode.set(asValue($event)); error.set(null)"
        />
        <button type="submit" data-testid="grade-add">Add grade</button>
      </form>
      <form data-testid="grade-retire-form" (submit)="submit($event)">
        <label for="grade-retire-select">Grade to retire</label>
        <select
          id="grade-retire-select"
          data-testid="grade-retire-select"
          [value]="grade()"
          (change)="grade.set(asValue($event)); error.set(null)"
        >
          @for (g of grades(); track g) {
            <option [value]="g" [selected]="g === grade()">{{ g }}</option>
          }
        </select>
        <button type="submit" data-testid="grade-retire">Retire grade</button>
        @if (error(); as err) {
          <p role="alert" data-testid="grade-error">{{ err }}</p>
        }
      </form>
      <form data-testid="grade-merge-form" (submit)="merge($event)">
        <label for="grade-merge-from">Merge grade</label>
        <select
          id="grade-merge-from"
          data-testid="grade-merge-from"
          [value]="mergeFrom()"
          (change)="mergeFrom.set(asValue($event)); error.set(null)"
        >
          @for (g of grades(); track g) {
            <option [value]="g" [selected]="g === mergeFrom()">{{ g }}</option>
          }
        </select>
        <label for="grade-merge-into">into</label>
        <select
          id="grade-merge-into"
          data-testid="grade-merge-into"
          [value]="mergeInto()"
          (change)="mergeInto.set(asValue($event)); error.set(null)"
        >
          @for (g of grades(); track g) {
            <option [value]="g" [selected]="g === mergeInto()">{{ g }}</option>
          }
        </select>
        <button type="submit" data-testid="grade-merge">Merge grades</button>
        @if (merged() !== null) {
          <span role="status">Changed: <strong data-testid="grade-merged">{{ merged() }}</strong></span>
        }
      </form>
      <table data-testid="grade-list">
        <caption>Grades</caption>
        <thead>
          <tr><th scope="col">Grade</th><th scope="col">Retired</th></tr>
        </thead>
        <tbody>
          @for (g of list(); track g.grade) {
            <tr [attr.data-testid]="'grade-row-' + g.grade">
              <th scope="row">{{ g.grade }}</th>
              <td data-testid="grade-retired">{{ g.retired ? 'yes' : 'no' }}</td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
})
export class Grades {
  private readonly session = inject(Session);
  private readonly api = inject(GradesApi);
  private readonly sheetGrades = inject(SheetGrades);
  protected readonly grades = this.sheetGrades.codes;
  protected readonly list = this.sheetGrades.list;
  protected readonly newCode = signal('');
  private addBusy = false;
  protected readonly grade = signal<string>('A');
  protected readonly error = signal<string | null>(null);
  protected readonly mergeFrom = signal<string>('A');
  protected readonly mergeInto = signal<string>('B');
  /** How many people the last merge changed; null while none was made or one is running. */
  protected readonly merged = signal<number | null>(null);
  private mergeBusy = false;
  /** A retire is waiting for its answer: a second press is ignored until it comes. */
  private busy = false;

  constructor() {
    // A (re-)loaded sheet starts with no error and no merge count shown.
    effect(() => {
      this.session.loads();
      this.session.sheetId();
      this.error.set(null);
      this.merged.set(null);
    });
  }

  /** Add a grade: one to three capital letters (surrounding spaces dropped) not yet a grade of the sheet. */
  protected add(event: Event): void {
    event.preventDefault();
    if (this.addBusy) return;
    this.error.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.error.set('Load a sheet first.');
      return;
    }
    const code = this.newCode().trim();
    if (!/^[A-Z]{1,3}$/.test(code)) {
      this.error.set('Enter a grade of one to three capital letters.');
      return;
    }
    if (this.grades().includes(code)) {
      this.error.set(`Grade ${code} already exists.`);
      return;
    }
    this.addBusy = true;
    this.api.add(sheet, code).subscribe({
      next: (added) => {
        this.addBusy = false;
        if (this.session.sheetId() !== sheet) return;
        this.sheetGrades.put(added);
        this.newCode.set('');
      },
      error: (e: unknown) => {
        this.addBusy = false;
        if (this.session.sheetId() !== sheet) return;
        this.error.set(errorText(e));
      },
    });
  }

  protected asValue(event: Event): string {
    return (event.target as HTMLInputElement | HTMLSelectElement).value;
  }

  protected submit(event: Event): void {
    event.preventDefault();
    if (this.busy) return;
    this.error.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.error.set('Load a sheet first.');
      return;
    }
    const grade = this.grade();
    if (this.list().some((g) => g.grade === grade && g.retired)) {
      this.error.set(`Grade ${grade} is already retired.`);
      return;
    }
    this.busy = true;
    this.api.retire(sheet, grade).subscribe({
      next: (retired) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        this.sheetGrades.put(retired);
      },
      error: (e: unknown) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        this.error.set(errorText(e));
      },
    });
  }

  protected merge(event: Event): void {
    event.preventDefault();
    if (this.mergeBusy) return;
    this.error.set(null);
    this.merged.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.error.set('Load a sheet first.');
      return;
    }
    const from = this.mergeFrom();
    const into = this.mergeInto();
    if (from === into) {
      this.error.set('Choose two different grades to merge.');
      return;
    }
    this.mergeBusy = true;
    this.api.merge(sheet, from, into).subscribe({
      next: (r) => {
        this.mergeBusy = false;
        if (this.session.sheetId() !== sheet) return;
        this.merged.set(r.merged);
      },
      error: (e: unknown) => {
        this.mergeBusy = false;
        if (this.session.sheetId() !== sheet) return;
        this.error.set(errorText(e));
      },
    });
  }
}
