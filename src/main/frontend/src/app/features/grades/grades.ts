import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { SheetService } from '../../core/sheet.service';
import { Grade } from '../../core/people.service';
import { GRADE_CODE_PATTERN, GradesService } from '../../core/grades.service';

// The sheet's grades, each with whether it is retired, a form to add one and a form to retire one. A retired grade
// cannot be chosen for a new person or in an edit; people already on it keep it. Re-reads the grades
// from the store whenever the sheet is (re)loaded.
@Component({
  selector: 'app-grades',
  template: `
    <section aria-labelledby="grades-heading">
      <h2 id="grades-heading">Grades</h2>
      <form (submit)="add($event)" aria-label="Add grade">
        <label for="grade-add-code">New grade</label>
        <input
          id="grade-add-code"
          data-testid="grade-add-code"
          maxlength="10"
          autocomplete="off"
          [value]="code()"
          (input)="code.set(text($event)); error.set(null)"
        />
        <button type="submit" data-testid="grade-add" [disabled]="busy()">Add grade</button>
      </form>
      <form (submit)="retire($event)" aria-label="Retire grade">
        <label for="grade-retire-select">Grade to retire</label>
        <select
          id="grade-retire-select"
          data-testid="grade-retire-select"
          [value]="selected()"
          (change)="selected.set(asGrade($event)); error.set(null)"
        >
          @for (g of grades(); track g) {
            <option [value]="g" [selected]="g === selected()">{{ g }}</option>
          }
        </select>
        <button type="submit" data-testid="grade-retire" [disabled]="busy()">Retire grade</button>
      </form>
      <form (submit)="merge($event)" aria-label="Merge grades">
        <label for="grade-merge-from">Grade to merge</label>
        <select
          id="grade-merge-from"
          data-testid="grade-merge-from"
          [value]="mergeFrom()"
          (change)="mergeFrom.set(asGrade($event)); error.set(null)"
        >
          @for (g of grades(); track g) {
            <option [value]="g" [selected]="g === mergeFrom()">{{ g }}</option>
          }
        </select>
        <label for="grade-merge-into">Merge into</label>
        <select
          id="grade-merge-into"
          data-testid="grade-merge-into"
          [value]="mergeInto()"
          (change)="mergeInto.set(asGrade($event)); error.set(null)"
        >
          @for (g of grades(); track g) {
            <option [value]="g" [selected]="g === mergeInto()">{{ g }}</option>
          }
        </select>
        <button type="submit" data-testid="grade-merge" [disabled]="busy()">Merge grade</button>
        <output data-testid="grade-merged" aria-live="polite">{{ merged() ?? '' }}</output>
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
  private readonly gradeList = inject(GradesService);

  protected readonly grades = this.gradeList.codes;
  protected readonly rows = this.gradeList.rows;
  protected readonly code = signal('');
  protected readonly selected = signal<Grade>('A');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly mergeFrom = signal<Grade>('A');
  protected readonly mergeInto = signal<Grade>('B');
  /** How many people the last merge changed (null: none made since the sheet was loaded, or one is running). */
  protected readonly merged = signal<number | null>(null);

  constructor() {
    effect(() => {
      const sheet = this.sheets.current();
      this.error.set(null);
      this.merged.set(null);
      if (sheet) {
        this.gradeList.reload(sheet.id).catch(() => {
          if (this.sheets.current()?.id === sheet.id) this.error.set('The grades could not be loaded.');
        });
      }
    });
  }

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}`;
  }

  protected text(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected asGrade(event: Event): Grade {
    const v = (event.target as HTMLSelectElement).value;
    return this.grades().includes(v) ? v : 'A';
  }

  /** Add a grade: one to three capital letters, not yet a grade; anything else is refused. */
  protected async add(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.error.set('Load a sheet first.');
      return;
    }
    const grade = this.code().trim();
    if (!GRADE_CODE_PATTERN.test(grade)) {
      this.error.set('A grade is one to three capital letters.');
      return;
    }
    if (this.grades().includes(grade)) {
      this.error.set(`The grade ${grade} is already a grade.`);
      return;
    }
    this.busy.set(true);
    try {
      await this.gradeList.add(sheet.id, user, grade);
      this.code.set('');
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.error.set(msg ?? 'The grade could not be added.');
    } finally {
      this.busy.set(false);
    }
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
    try {
      await this.gradeList.retire(sheet.id, user, this.selected());
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.error.set(msg ?? 'The grade could not be retired.');
    } finally {
      this.busy.set(false);
    }
  }

  /** Merge one grade into another (a steward only; two different grades): reports how many people changed. */
  protected async merge(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    this.merged.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.error.set('Load a sheet first.');
      return;
    }
    this.busy.set(true);
    try {
      const res = await firstValueFrom(
        this.http.post<{ changed: number }>(`${this.base(sheet.id)}/grade-merges`, {
          user,
          from: this.mergeFrom(),
          into: this.mergeInto(),
        }),
      );
      this.merged.set(res.changed);
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.error.set(msg ?? 'The grades could not be merged.');
    } finally {
      this.busy.set(false);
    }
  }
}
