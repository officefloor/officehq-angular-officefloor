import { HttpClient } from '@angular/common/http';
import { Component, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session, errorMessage } from '../../core/session';

/** A grade of the sheet and whether it is retired. */
interface Grade {
  grade: string;
  retired: boolean;
}

/** The sheet's grades, each shown retired or not, with a select and a button to retire one. A retired
 *  grade cannot be chosen for a new person or in an edit; people already on it keep it. */
@Component({
  selector: 'app-grade-panel',
  template: `
    <section aria-labelledby="grades-heading">
      <h2 id="grades-heading">Grades</h2>
      <form (submit)="retire($event)" aria-label="Retire a grade">
        <label for="grade-retire-select">Grade</label>
        <select id="grade-retire-select" data-testid="grade-retire-select" (change)="onSelect($event)">
          @for (g of grades(); track g.grade) {
            <option [value]="g.grade" [selected]="g.grade === chosen()">{{ g.grade }}</option>
          }
        </select>
        <button type="submit" data-testid="grade-retire" [disabled]="busy()">Retire grade</button>
        @if (error()) {
          <p role="alert" data-testid="grade-error">{{ error() }}</p>
        }
      </form>
      <table aria-labelledby="grades-heading">
        <thead>
          <tr><th scope="col">Grade</th><th scope="col">Retired</th></tr>
        </thead>
        <tbody>
          @for (g of grades(); track g.grade) {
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
export class GradePanel {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private seq = 0;

  protected readonly grades = signal<Grade[]>([]);
  protected readonly chosen = signal('A');
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  constructor() {
    effect(() => {
      const id = this.session.sheetId();
      this.session.loads();
      this.grades.set([]);
      this.error.set('');
      void this.reload(id);
    });
  }

  private url(sheet: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}/grades`;
  }

  private async reload(sheet: string | null): Promise<void> {
    const seq = ++this.seq;
    if (!sheet) return;
    try {
      const list = await firstValueFrom(this.http.get<Grade[]>(this.url(sheet)));
      if (seq === this.seq && this.session.sheetId() === sheet) this.grades.set(list);
    } catch {
      /* stays as it was; the next load tries again */
    }
  }

  protected onSelect(e: Event): void {
    this.chosen.set((e.target as HTMLSelectElement).value);
    this.error.set('');
  }

  protected async retire(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const sheet = this.session.sheetId();
    if (!sheet) return;
    this.busy.set(true);
    const seq = ++this.seq;
    try {
      const list = await firstValueFrom(
        this.http.post<Grade[]>(`${this.url(sheet)}/retire`, { grade: this.chosen(), user: this.session.user() ?? '' }),
      );
      if (seq === this.seq && this.session.sheetId() === sheet) this.grades.set(list);
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not retire the grade.'));
    } finally {
      this.busy.set(false);
    }
  }
}
