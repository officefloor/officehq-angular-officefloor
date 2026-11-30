import { Component, inject, signal } from '@angular/core';
import { GradesStore } from './grades-store';

// The sheet's grades and which are retired, with a select and a button that retire one. A retired
// grade cannot be chosen for a new person or in an edit; people already on it keep it.
@Component({
  selector: 'app-grades',
  template: `
    <section aria-labelledby="grades-heading">
      <h2 id="grades-heading">Grades</h2>
      <form (submit)="submit($event)" class="inline" aria-label="Retire grade">
        <label for="grade-retire-select">Grade</label>
        <select
          id="grade-retire-select"
          data-testid="grade-retire-select"
          (change)="grade.set($any($event.target).value); error.set(null)"
        >
          @for (g of store.grades(); track g.grade) {
            <option [value]="g.grade" [selected]="g.grade === grade()">{{ g.grade }}</option>
          }
        </select>
        <button type="submit" data-testid="grade-retire" [disabled]="busy()">Retire grade</button>
        @if (error(); as err) {
          <p role="alert" class="error" data-testid="grade-error">{{ err }}</p>
        }
      </form>
      <table aria-label="Grades on the sheet">
        <thead>
          <tr><th scope="col">Grade</th><th scope="col">Retired</th></tr>
        </thead>
        <tbody>
          @for (g of store.grades(); track g.grade) {
            <tr [attr.data-testid]="'grade-row-' + g.grade">
              <td data-testid="grade-code">{{ g.grade }}</td>
              <td data-testid="grade-retired">{{ g.retired ? 'yes' : 'no' }}</td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
  styles: `
    .inline { display: flex; gap: 0.5rem; align-items: center; flex-wrap: wrap; }
    .error { color: #b00020; margin: 0; }
  `,
})
export class Grades {
  protected readonly store = inject(GradesStore);
  protected readonly grade = signal('A');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    this.busy.set(true);
    try {
      await this.store.retire(this.grade());
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : 'The grade could not be retired.');
    } finally {
      this.busy.set(false);
    }
  }
}
