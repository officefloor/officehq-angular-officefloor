import { Component, computed, inject, signal } from '@angular/core';
import { GRADES, Session } from '../../core/session';

// The sheet's grades, whether each is retired, and the controls that add, retire and merge them.
@Component({
  selector: 'app-grades',
  template: `
    <section aria-labelledby="grades-heading">
      <h2 id="grades-heading">Grades</h2>
      <form (submit)="add($event)" aria-label="Add grade">
        <label for="grade-add-code">New grade (one to three capital letters)</label>
        <input
          id="grade-add-code"
          data-testid="grade-add-code"
          autocomplete="off"
          [value]="code()"
          (input)="code.set($any($event.target).value); error.set(null)"
        />
        <button type="submit" data-testid="grade-add">Add grade</button>
      </form>
      <form (submit)="retire($event)" aria-label="Retire grade">
        <label for="grade-retire-select">Grade</label>
        <select
          id="grade-retire-select"
          data-testid="grade-retire-select"
          [value]="grade()"
          (change)="grade.set($any($event.target).value); error.set(null)"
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
      <form (submit)="merge($event)" aria-label="Merge grade">
        <label for="grade-merge-from">Merge grade</label>
        <select
          id="grade-merge-from"
          data-testid="grade-merge-from"
          [value]="mergeFrom()"
          (change)="mergeFrom.set($any($event.target).value); error.set(null)"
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
          (change)="mergeInto.set($any($event.target).value); error.set(null)"
        >
          @for (g of grades(); track g) {
            <option [value]="g" [selected]="g === mergeInto()">{{ g }}</option>
          }
        </select>
        <button type="submit" data-testid="grade-merge">Merge grade</button>
        <output data-testid="grade-merged" aria-live="polite">{{ merged() }}</output>
      </form>
      <table aria-label="All grades">
        <thead>
          <tr><th scope="col">Grade</th><th scope="col">Retired</th></tr>
        </thead>
        <tbody>
          @for (r of rows(); track r.grade) {
            <tr [attr.data-testid]="'grade-row-' + r.grade">
              <td data-testid="grade-code">{{ r.grade }}</td>
              <td data-testid="grade-retired">{{ r.retired ? 'yes' : 'no' }}</td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
})
export class Grades {
  private readonly session = inject(Session);
  protected readonly grades = this.session.grades;
  protected readonly rows = computed(() => {
    const retired = this.session.sheet()?.retiredGrades ?? [];
    return this.grades().map((grade) => ({ grade, retired: retired.includes(grade) }));
  });
  /** The code typed for a new grade. */
  protected readonly code = signal('');
  protected readonly grade = signal<string>(GRADES[0]);
  protected readonly error = signal<string | null>(null);
  protected readonly mergeFrom = signal<string>(GRADES[0]);
  protected readonly mergeInto = signal<string>(GRADES[1] ?? GRADES[0]);
  /** The last merge done: its grades and how many people were given the other grade. */
  protected readonly merged = signal<string>('');
  /** A submit is waiting for its answer; a second submit meanwhile is ignored. */
  private busy = false;

  protected async add(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.busy = true;
    this.error.set(null);
    try {
      await this.session.addGrade(this.code());
      this.code.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.busy = false;
    }
  }

  protected async retire(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.busy = true;
    this.error.set(null);
    try {
      await this.session.retireGrade(this.grade());
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.busy = false;
    }
  }

  protected async merge(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.busy = true;
    this.error.set(null);
    this.merged.set('');
    const from = this.mergeFrom();
    const into = this.mergeInto();
    try {
      const count = await this.session.mergeGrade(from, into);
      this.merged.set(`${from} into ${into}: ${count}`);
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.busy = false;
    }
  }
}
