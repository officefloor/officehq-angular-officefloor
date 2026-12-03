import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { GRADES } from '../people/people.service';
import { Grades } from './grades.service';

function refusal(err: unknown, fallback: string): string {
  return err instanceof HttpErrorResponse && (err.status === 400 || err.status === 403 || err.status === 409)
    && typeof err.error === 'string' && err.error
    ? err.error
    : fallback;
}

/** The sheet's grades, each with whether it is retired, and retiring one. */
@Component({
  selector: 'app-grades',
  template: `
    <section aria-labelledby="grades-heading">
      <h2 id="grades-heading">Grades</h2>
      <ul aria-label="Grades">
        @for (g of grades.list(); track g.grade) {
          <li [attr.data-testid]="'grade-row-' + g.grade">
            Grade {{ g.grade }} — retired <span data-testid="grade-retired">{{ g.retired ? 'yes' : 'no' }}</span>
          </li>
        }
      </ul>
      <form (submit)="submit($event)" aria-label="Retire a grade">
        <label for="grade-retire-select">Grade to retire</label>
        <select id="grade-retire-select" data-testid="grade-retire-select" (change)="onGrade($event)">
          @for (g of choices; track g) {
            <option [value]="g" [selected]="g === grade()">{{ g }}</option>
          }
        </select>
        <button type="submit" data-testid="grade-retire" [disabled]="busy()">Retire grade</button>
        @if (error(); as err) {
          <p role="alert" data-testid="grade-error">{{ err }}</p>
        }
      </form>
    </section>
  `,
})
export class GradesSection {
  protected readonly grades = inject(Grades);
  protected readonly choices = GRADES;
  protected readonly grade = signal<string>(GRADES[0]);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected onGrade(e: Event): void {
    this.grade.set((e.target as HTMLSelectElement).value);
    this.error.set(null);
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    this.busy.set(true);
    try {
      await this.grades.retire(this.grade());
    } catch (err: unknown) {
      this.error.set(refusal(err, 'The grade could not be retired.'));
    } finally {
      this.busy.set(false);
    }
  }
}
