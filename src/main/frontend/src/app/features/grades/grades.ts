import { Component, effect, inject, signal } from '@angular/core';
import { Session, errorText } from '../../core/session';
import { GRADES } from '../people/people-api';
import { Grade, GradesApi } from './grades-api';

// The sheet's grades, whether each is retired, and a select and button to retire one.
@Component({
  selector: 'app-grades',
  template: `
    <section aria-labelledby="grades-heading">
      <h2 id="grades-heading">Grades</h2>
      <form data-testid="grade-retire-form" (submit)="submit($event)">
        <label for="grade-retire-select">Grade to retire</label>
        <select
          id="grade-retire-select"
          data-testid="grade-retire-select"
          [value]="grade()"
          (change)="grade.set(asValue($event)); error.set(null)"
        >
          @for (g of grades; track g) {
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
          @for (g of grades; track g) {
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
          @for (g of grades; track g) {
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
  protected readonly grades = GRADES;

  protected readonly list = signal<readonly Grade[]>([]);
  protected readonly grade = signal<string>('A');
  protected readonly error = signal<string | null>(null);
  protected readonly mergeFrom = signal<string>('A');
  protected readonly mergeInto = signal<string>('B');
  /** How many people the last merge changed; null while none was made or one is running. */
  protected readonly merged = signal<number | null>(null);
  private mergeBusy = false;
  /** A retire is waiting for its answer: a second press is ignored until it comes. */
  private busy = false;
  private listSeq = 0;

  constructor() {
    // Re-read the grades every time a sheet is (re-)loaded.
    effect(() => {
      this.session.loads();
      const sheet = this.session.sheetId();
      this.list.set([]);
      this.error.set(null);
      this.merged.set(null);
      const seq = ++this.listSeq;
      if (!sheet) return;
      this.api.list(sheet).subscribe({
        next: (list) => {
          if (seq === this.listSeq && this.session.sheetId() === sheet) this.list.set(list);
        },
        error: () => undefined,
      });
    });
  }

  protected asValue(event: Event): string {
    return (event.target as HTMLSelectElement).value;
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
        this.list.update((list) => {
          const others = list.filter((g) => g.grade !== retired.grade);
          return [...others, retired].sort((a, b) => a.grade.localeCompare(b.grade));
        });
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
