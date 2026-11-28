import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { GRADES } from '../rates/rates';

function errorText(err: unknown, fallback: string): string {
  return err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== '' ? err.error : fallback;
}

// The sheet's grades and which are retired. A retired grade stays with the people already on it, but
// cannot be chosen for a new person or in an edit.
@Component({
  selector: 'app-grades',
  template: `
    <section aria-labelledby="grades-heading">
      <h2 id="grades-heading">Grades</h2>
      <table aria-label="Grades">
        <thead>
          <tr><th scope="col">Grade</th><th scope="col">Retired</th></tr>
        </thead>
        <tbody>
          @for (g of rows(); track g.grade) {
            <tr [attr.data-testid]="'grade-row-' + g.grade">
              <td>{{ g.grade }}</td>
              <td data-testid="grade-retired">{{ g.retired ? 'yes' : 'no' }}</td>
            </tr>
          }
        </tbody>
      </table>
      <form aria-label="Retire a grade" (submit)="submit($event)">
        <label for="grade-retire-select">Grade to retire</label>
        <select id="grade-retire-select" data-testid="grade-retire-select" [value]="grade()"
          (change)="grade.set(selectValue($event)); error.set(null)">
          @for (g of grades; track g) {
            <option [value]="g">{{ g }}</option>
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
export class Grades {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  protected readonly grades = GRADES;
  protected readonly retired = signal<string[]>([]);
  protected readonly rows = computed(() =>
    GRADES.map((grade) => ({ grade, retired: this.retired().includes(grade) })),
  );
  protected readonly grade = signal<string>(GRADES[0]);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  private fetches = 0;

  constructor() {
    // Re-read the retired grades whenever a sheet is (re-)loaded.
    effect(() => {
      const sheet = this.session.sheet();
      this.session.loads();
      untracked(() => {
        this.retired.set([]);
        this.error.set(null);
        if (sheet !== null) void this.fetch(sheet);
      });
    });
  }

  protected selectValue(e: Event): string {
    return (e.target as HTMLSelectElement).value;
  }

  private url(sheet: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}`;
  }

  private async fetch(sheet: string): Promise<void> {
    const n = ++this.fetches;
    try {
      const res = await firstValueFrom(this.http.get<{ retired: string[] }>(this.url(sheet) + '/grades'));
      if (n === this.fetches && this.session.sheet() === sheet) this.retired.set(res.retired ?? []);
    } catch {
      // stays as it is; the next load re-reads it
    }
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.error.set('Load a sheet first.');
      return;
    }
    this.busy.set(true);
    try {
      const res = await firstValueFrom(
        this.http.post<{ retired: string[] }>(this.url(sheet) + '/grade-retire', { by, grade: this.grade() }),
      );
      this.fetches++;
      if (this.session.sheet() === sheet) this.retired.set(res.retired ?? []);
    } catch (err) {
      this.error.set(errorText(err, 'The grade could not be retired.'));
    } finally {
      this.busy.set(false);
    }
  }
}
