import { HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject, signal, untracked } from '@angular/core';
import { Session } from '../../core/session';
import { Grade, People } from '../people/people.service';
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
      <form (submit)="add($event)" aria-label="Add a grade">
        <label for="grade-add-code">New grade (one to three capital letters)</label>
        <input
          id="grade-add-code"
          data-testid="grade-add-code"
          autocomplete="off"
          [value]="code()"
          (input)="onCode($event)"
        />
        <button type="submit" data-testid="grade-add" [disabled]="busy()">Add grade</button>
      </form>
      <form (submit)="submit($event)" aria-label="Retire a grade">
        <label for="grade-retire-select">Grade to retire</label>
        <select id="grade-retire-select" data-testid="grade-retire-select" (change)="onGrade($event)">
          @for (g of choices(); track g) {
            <option [value]="g" [selected]="g === grade()">{{ g }}</option>
          }
        </select>
        <button type="submit" data-testid="grade-retire" [disabled]="busy()">Retire grade</button>
      </form>
      <form (submit)="merge($event)" aria-label="Merge a grade into another">
        <label for="grade-merge-from">Grade to merge</label>
        <select id="grade-merge-from" data-testid="grade-merge-from" (change)="onMergeFrom($event)">
          @for (g of choices(); track g) {
            <option [value]="g" [selected]="g === mergeFrom()">{{ g }}</option>
          }
        </select>
        <label for="grade-merge-into">Into grade</label>
        <select id="grade-merge-into" data-testid="grade-merge-into" (change)="onMergeInto($event)">
          @for (g of choices(); track g) {
            <option [value]="g" [selected]="g === mergeInto()">{{ g }}</option>
          }
        </select>
        <button type="submit" data-testid="grade-merge" [disabled]="busy()">Merge grade</button>
        @if (merged() !== null) {
          <span role="status">Moved <strong data-testid="grade-merged">{{ merged() }}</strong></span>
        }
      </form>
      @if (error(); as err) {
        <p role="alert" data-testid="grade-error">{{ err }}</p>
      }
    </section>
  `,
})
export class GradesSection {
  protected readonly grades = inject(Grades);
  protected readonly choices = this.grades.codes;
  protected readonly grade = signal<string>('A');
  /** The code typed for a new grade. */
  protected readonly code = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  private readonly people = inject(People);
  private readonly session = inject(Session);
  protected readonly mergeFrom = signal<Grade>('A');
  protected readonly mergeInto = signal<Grade>('B');
  /** How many people the last merge moved; null while one runs or before any. */
  protected readonly merged = signal<number | null>(null);

  constructor() {
    effect(() => {
      this.session.loads();
      untracked(() => {
        this.merged.set(null);
        this.error.set(null);
      });
    });
  }

  protected onMergeFrom(e: Event): void {
    this.mergeFrom.set((e.target as HTMLSelectElement).value as Grade);
    this.error.set(null);
  }

  protected onMergeInto(e: Event): void {
    this.mergeInto.set((e.target as HTMLSelectElement).value as Grade);
    this.error.set(null);
  }

  protected async merge(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    this.merged.set(null);
    this.busy.set(true);
    try {
      this.merged.set(await this.people.mergeGrade(this.mergeFrom(), this.mergeInto()));
    } catch (err: unknown) {
      this.error.set(refusal(err, 'The grade could not be merged.'));
    } finally {
      this.busy.set(false);
    }
  }

  protected onCode(e: Event): void {
    this.code.set((e.target as HTMLInputElement).value);
    this.error.set(null);
  }

  /** Add the typed code as a grade (GRADE_ADDED); one to three capital letters, not already a grade. */
  protected async add(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const code = this.code().trim();
    if (!/^[A-Z]{1,3}$/.test(code)) {
      this.error.set('A grade\'s code must be one to three capital letters.');
      return;
    }
    if (this.choices().includes(code)) {
      this.error.set(`The grade ${code} already exists.`);
      return;
    }
    this.busy.set(true);
    try {
      await this.grades.add(code);
      this.code.set('');
    } catch (err: unknown) {
      this.error.set(refusal(err, 'The grade could not be added.'));
    } finally {
      this.busy.set(false);
    }
  }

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
