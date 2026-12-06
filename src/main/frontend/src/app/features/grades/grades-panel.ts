import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { Grades } from '../../core/grades';
import { GRADES } from '../../core/people';
import { Session } from '../../core/session';

// The sheet's grades: whether each is retired, and a select and button that retire one.
@Component({
  selector: 'app-grades-panel',
  template: `
    <section aria-labelledby="grades-heading">
      <h2 id="grades-heading">Grades</h2>
      <form (submit)="submit($event)">
        <label for="grade-retire-select">Grade to retire</label>
        <select
          id="grade-retire-select"
          data-testid="grade-retire-select"
          [value]="choice()"
          (change)="choice.set(value($event)); error.set('')"
        >
          @for (g of grades; track g) {
            <option [value]="g">{{ g }}</option>
          }
        </select>
        <button type="submit" data-testid="grade-retire">Retire grade</button>
        @if (error()) {
          <p role="alert" data-testid="grade-error">{{ error() }}</p>
        }
      </form>
      <table>
        <thead>
          <tr><th scope="col">Grade</th><th scope="col">Retired</th></tr>
        </thead>
        <tbody>
          @for (g of store.list(); track g.grade) {
            <tr [attr.data-testid]="'grade-row-' + g.grade">
              <td data-testid="grade-code">{{ g.grade }}</td>
              <td data-testid="grade-retired">{{ g.retired ? 'yes' : 'no' }}</td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
})
export class GradesPanel {
  protected readonly store = inject(Grades);
  private readonly session = inject(Session);
  protected readonly grades = GRADES;
  protected readonly choice = signal<string>(GRADES[0]);
  protected readonly error = signal('');
  /** A retire is waiting for its answer; another meanwhile is ignored. */
  protected readonly busy = signal(false);

  protected value(e: Event): string {
    return (e.target as HTMLSelectElement).value;
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const grade = this.choice();
    this.busy.set(true);
    try {
      await this.store.retire(sheet.id, this.session.user() ?? '', grade);
    } catch (err) {
      const msg = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.error.set(msg || 'The grade could not be retired.');
    } finally {
      this.busy.set(false);
    }
  }
}
