import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { SheetService } from '../../core/sheet.service';
import { GRADES, Grade } from '../../core/people.service';

/** A grade of the sheet and whether it is retired. */
interface GradeRow {
  grade: Grade;
  retired: boolean;
}

// The sheet's grades, each with whether it is retired, and a form to retire one. A retired grade
// cannot be chosen for a new person or in an edit; people already on it keep it. Re-reads the grades
// from the store whenever the sheet is (re)loaded.
@Component({
  selector: 'app-grades',
  template: `
    <section aria-labelledby="grades-heading">
      <h2 id="grades-heading">Grades</h2>
      <form (submit)="retire($event)" aria-label="Retire grade">
        <label for="grade-retire-select">Grade to retire</label>
        <select
          id="grade-retire-select"
          data-testid="grade-retire-select"
          [value]="selected()"
          (change)="selected.set(asGrade($event)); error.set(null)"
        >
          @for (g of grades; track g) {
            <option [value]="g" [selected]="g === selected()">{{ g }}</option>
          }
        </select>
        <button type="submit" data-testid="grade-retire" [disabled]="busy()">Retire grade</button>
      </form>
      @if (error(); as err) {
        <p role="alert" data-testid="grade-error">{{ err }}</p>
      }
      <table>
        <caption>Grades</caption>
        <thead>
          <tr>
            <th scope="col">Grade</th>
            <th scope="col">Retired</th>
          </tr>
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
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly sheets = inject(SheetService);
  private loadSeq = 0;

  protected readonly grades = GRADES;
  protected readonly selected = signal<Grade>('A');
  protected readonly rows = signal<GradeRow[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  constructor() {
    effect(() => {
      const sheet = this.sheets.current();
      this.error.set(null);
      this.rows.set([]);
      if (sheet) this.reload(sheet.id);
    });
  }

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}`;
  }

  private async reload(sheetId: string): Promise<void> {
    const seq = ++this.loadSeq;
    try {
      const list = await firstValueFrom(this.http.get<GradeRow[]>(`${this.base(sheetId)}/grades`));
      if (seq === this.loadSeq) this.rows.set(list);
    } catch {
      if (seq === this.loadSeq) this.error.set('The grades could not be loaded.');
    }
  }

  protected asGrade(event: Event): Grade {
    const v = (event.target as HTMLSelectElement).value;
    return (GRADES as readonly string[]).includes(v) ? (v as Grade) : 'A';
  }

  /** Retire the selected grade; a grade already retired is refused. */
  protected async retire(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.error.set('Load a sheet first.');
      return;
    }
    this.busy.set(true);
    ++this.loadSeq;
    try {
      const list = await firstValueFrom(
        this.http.post<GradeRow[]>(`${this.base(sheet.id)}/grade-retirements`, { user, grade: this.selected() }),
      );
      this.rows.set(list);
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.error.set(msg ?? 'The grade could not be retired.');
    } finally {
      this.busy.set(false);
    }
  }
}
