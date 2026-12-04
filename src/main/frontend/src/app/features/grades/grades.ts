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
}
