import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { BASE_GRADES, Grade, SheetStore } from '../../core/sheet-store';

/** The reason a 400 gave, or `fallback`. */
function reasonOf(err: unknown, fallback: string): string {
  const reason =
    err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' ? err.error : '';
  return reason || fallback;
}

// The sheet's grades (A, B, C and any added), each shown retired or not, a form to add one, a form to retire one and a form to merge one into another. A retired grade cannot be
// chosen for a person; the people already on it keep it.
@Component({
  selector: 'app-grades',
  template: `
    <section aria-label="Grades">
      <h2>Grades</h2>
      <table>
        <thead>
          <tr><th scope="col">Grade</th><th scope="col">Retired</th></tr>
        </thead>
        <tbody>
          @for (g of grades(); track g) {
            <tr [attr.data-testid]="'grade-row-' + g">
              <th scope="row">{{ g }}</th>
              <td data-testid="grade-retired">{{ retired().includes(g) ? 'yes' : 'no' }}</td>
            </tr>
          }
        </tbody>
      </table>
      <form (submit)="add($event)" aria-label="Add grade">
        <label for="grade-add-code">New grade (one to three capital letters)</label>
        <input id="grade-add-code" data-testid="grade-add-code" [value]="newGrade()" (input)="onNewGrade($event)" />
        <button type="submit" data-testid="grade-add">Add grade</button>
      </form>
      <form (submit)="retire($event)" aria-label="Retire grade">
        <label for="grade-retire-select">Grade to retire</label>
        <select id="grade-retire-select" data-testid="grade-retire-select" (change)="onGrade($event)">
          @for (g of grades(); track g) {
            <option [value]="g" [selected]="g === grade()">{{ g }}</option>
          }
        </select>
        <button type="submit" data-testid="grade-retire">Retire grade</button>
      </form>
      <form (submit)="merge($event)" aria-label="Merge grade">
        <label for="grade-merge-from">Grade to merge</label>
        <select id="grade-merge-from" data-testid="grade-merge-from" (change)="onMergeFrom($event)">
          @for (g of grades(); track g) {
            <option [value]="g" [selected]="g === mergeFrom()">{{ g }}</option>
          }
        </select>
        <label for="grade-merge-into">Into grade</label>
        <select id="grade-merge-into" data-testid="grade-merge-into" (change)="onMergeInto($event)">
          @for (g of grades(); track g) {
            <option [value]="g" [selected]="g === mergeInto()">{{ g }}</option>
          }
        </select>
        <button type="submit" data-testid="grade-merge">Merge grade</button>
        @if (merged() !== null) {
          <p role="status">Changed <span data-testid="grade-merged">{{ merged() }}</span></p>
        }
      </form>
      @if (error()) {
        <p role="alert" data-testid="grade-error">{{ error() }}</p>
      }
    </section>
  `,
})
export class Grades {
  private readonly sheets = inject(SheetStore);
  protected readonly grades = computed(() => this.sheets.current()?.grades ?? [...BASE_GRADES]);
  protected readonly retired = computed(() => this.sheets.current()?.retiredGrades ?? []);
  protected readonly grade = signal<Grade>('A');
  protected readonly error = signal('');
  /** The code typed for a new grade. */
  protected readonly newGrade = signal('');
  protected readonly mergeFrom = signal<Grade>('A');
  protected readonly mergeInto = signal<Grade>('B');
  /** How many people the last merge changed; null before one, or while one runs. */
  protected readonly merged = signal<number | null>(null);
  private readonly sheetId = computed(() => this.sheets.current()?.id ?? '');
  private busy = false;

  constructor() {
    // A different sheet empties the form.
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.grade.set('A');
        this.newGrade.set('');
        this.mergeFrom.set('A');
        this.mergeInto.set('B');
        this.merged.set(null);
        this.error.set('');
      });
    });
  }

  protected onNewGrade(e: Event): void {
    this.newGrade.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async add(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy) return;
    this.busy = true;
    try {
      this.error.set('');
      try {
        await this.sheets.addGrade(this.newGrade());
        this.newGrade.set('');
      } catch (err) {
        this.error.set(reasonOf(err, 'The grade could not be added.'));
      }
    } finally {
      this.busy = false;
    }
  }

  protected onGrade(e: Event): void {
    this.grade.set((e.target as HTMLSelectElement).value as Grade);
    this.error.set('');
  }

  protected onMergeFrom(e: Event): void {
    this.mergeFrom.set((e.target as HTMLSelectElement).value as Grade);
    this.error.set('');
  }

  protected onMergeInto(e: Event): void {
    this.mergeInto.set((e.target as HTMLSelectElement).value as Grade);
    this.error.set('');
  }

  protected async merge(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy) return;
    this.busy = true;
    // the old count goes as soon as the button is pressed, so two equal results are told apart
    this.merged.set(null);
    this.error.set('');
    try {
      this.merged.set(await this.sheets.mergeGrade(this.mergeFrom(), this.mergeInto()));
    } catch (err) {
      const fallback = err instanceof Error && !(err instanceof HttpErrorResponse) ? err.message : '';
      this.error.set(reasonOf(err, fallback || 'The grade could not be merged.'));
    } finally {
      this.busy = false;
    }
  }

  protected async retire(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy) return;
    this.busy = true;
    try {
      this.error.set('');
      try {
        await this.sheets.retireGrade(this.grade());
      } catch (err) {
        this.error.set(reasonOf(err, 'The grade could not be retired.'));
      }
    } finally {
      this.busy = false;
    }
  }
}
