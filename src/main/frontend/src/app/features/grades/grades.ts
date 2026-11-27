import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { FigurePipe } from '../../core/figure.pipe';
import { Session } from '../../core/session';

const GRADES = ['A', 'B', 'C'] as const;

// The sheet's grades and whether each is retired. A retired grade cannot be chosen for a new person or in an
// edit (people already on it keep it); retiring a grade already retired is refused.
@Component({
  imports: [FigurePipe],
  selector: 'app-grades',
  template: `
    <section aria-labelledby="grades-heading">
      <h2 id="grades-heading">Grades</h2>
      <form aria-label="Retire a grade" (submit)="retire($event)">
        <label for="grade-retire-select">Grade to retire</label>
        <select id="grade-retire-select" data-testid="grade-retire-select" [value]="grade()"
          (change)="grade.set(value($event)); error.set(null)">
          @for (g of grades; track g) {
            <option [value]="g" [selected]="g === grade()">{{ g | figure }}</option>
          }
        </select>
        <button type="submit" data-testid="grade-retire" [disabled]="saving()">Retire grade</button>
        @if (error(); as err) {
          <p role="alert" data-testid="grade-error">{{ err | figure }}</p>
        }
      </form>
      <form aria-label="Merge a grade into another" (submit)="merge($event)">
        <label for="grade-merge-from">Grade to merge</label>
        <select id="grade-merge-from" data-testid="grade-merge-from" [value]="mergeFrom()"
          (change)="mergeFrom.set(value($event)); error.set(null)">
          @for (g of grades; track g) {
            <option [value]="g" [selected]="g === mergeFrom()">{{ g | figure }}</option>
          }
        </select>
        <label for="grade-merge-into">Into grade</label>
        <select id="grade-merge-into" data-testid="grade-merge-into" [value]="mergeInto()"
          (change)="mergeInto.set(value($event)); error.set(null)">
          @for (g of grades; track g) {
            <option [value]="g" [selected]="g === mergeInto()">{{ g | figure }}</option>
          }
        </select>
        <button type="submit" data-testid="grade-merge" [disabled]="saving()">Merge grade</button>
        @if (merged() !== null) {
          <span aria-live="polite">Moved <span data-testid="grade-merged">{{ merged() | figure }}</span></span>
        }
      </form>
      <table>
        <caption>Grades</caption>
        <thead>
          <tr>
            <th scope="col">Grade</th>
            <th scope="col">Retired</th>
          </tr>
        </thead>
        <tbody>
          @for (g of grades; track g) {
            <tr [attr.data-testid]="'grade-row-' + g">
              <th scope="row">{{ g | figure }}</th>
              <td data-testid="grade-retired">{{ retired().includes(g) ? 'yes' : 'no' }}</td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
})
export class Grades {
  private readonly session = inject(Session);
  readonly sheetId = input.required<string>();
  readonly retired = input.required<string[]>();

  protected readonly grades = GRADES;
  protected readonly grade = signal<string>('A');
  protected readonly error = signal<string | null>(null);
  protected readonly saving = signal(false);
  protected readonly mergeFrom = signal<string>('A');
  protected readonly mergeInto = signal<string>('B');
  protected readonly merged = signal<number | null>(null);

  constructor() {
    // a different sheet clears the form
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.grade.set('A');
        this.error.set(null);
        this.mergeFrom.set('A');
        this.mergeInto.set('B');
        this.merged.set(null);
      });
    });
  }

  protected value(e: Event): string {
    return (e.target as HTMLSelectElement).value;
  }

  protected async retire(e: Event): Promise<void> {
    e.preventDefault();
    if (this.saving()) return;
    this.error.set(null);
    this.saving.set(true);
    try {
      this.error.set(await this.session.retireGrade(this.grade()));
    } finally {
      this.saving.set(false);
    }
  }

  protected async merge(e: Event): Promise<void> {
    e.preventDefault();
    if (this.saving()) return;
    this.error.set(null);
    this.merged.set(null);
    this.saving.set(true);
    try {
      const result = await this.session.mergeGrade(this.mergeFrom(), this.mergeInto());
      if (typeof result === 'string') this.error.set(result);
      else this.merged.set(result);
    } finally {
      this.saving.set(false);
    }
  }
}
