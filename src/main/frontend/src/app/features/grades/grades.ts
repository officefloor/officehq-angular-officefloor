import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { GRADES } from '../rates/rates';

function errorText(err: unknown, fallback: string): string {
  return err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== '' ? err.error : fallback;
}

// The sheet's grades (A, B and C, then any added) and which are retired. A retired grade stays with the people already on it, but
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
      <form aria-label="Add a grade" (submit)="add($event)">
        <label for="grade-add-code">New grade (one to three capital letters)</label>
        <input id="grade-add-code" data-testid="grade-add-code" type="text" autocomplete="off" [value]="code()"
          (input)="code.set(inputValue($event)); error.set(null)" />
        <button type="submit" data-testid="grade-add" [disabled]="busy()">Add grade</button>
      </form>
      <form aria-label="Retire a grade" (submit)="submit($event)">
        <label for="grade-retire-select">Grade to retire</label>
        <select id="grade-retire-select" data-testid="grade-retire-select" [value]="grade()"
          (change)="grade.set(selectValue($event)); error.set(null)">
          @for (g of grades; track g) {
            <option [value]="g">{{ g }}</option>
          }
        </select>
        <button type="submit" data-testid="grade-retire" [disabled]="busy()">Retire grade</button>
      </form>
      <form aria-label="Merge a grade into another" (submit)="merge($event)">
        <label for="grade-merge-from">Merge grade</label>
        <select id="grade-merge-from" data-testid="grade-merge-from" [value]="mergeFrom()"
          (change)="mergeFrom.set(selectValue($event)); error.set(null)">
          @for (g of grades; track g) {
            <option [value]="g">{{ g }}</option>
          }
        </select>
        <label for="grade-merge-into">into</label>
        <select id="grade-merge-into" data-testid="grade-merge-into" [value]="mergeInto()"
          (change)="mergeInto.set(selectValue($event)); error.set(null)">
          @for (g of grades; track g) {
            <option [value]="g">{{ g }}</option>
          }
        </select>
        <button type="submit" data-testid="grade-merge" [disabled]="busy()">Merge grade</button>
        <span aria-live="polite">People moved: <output data-testid="grade-merged">{{ merged() ?? '' }}</output></span>
      </form>
      @if (error(); as err) {
        <p role="alert" data-testid="grade-error">{{ err }}</p>
      }
    </section>
  `,
})
export class Grades {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  protected readonly retired = signal<string[]>([]);
  protected readonly rows = computed(() =>
    this.session.grades().map((grade) => ({ grade, retired: this.retired().includes(grade) })),
  );
  /** The code typed for a new grade. */
  protected readonly code = signal('');
  protected readonly grade = signal<string>(GRADES[0]);
  protected readonly mergeFrom = signal<string>(GRADES[0]);
  protected readonly mergeInto = signal<string>(GRADES[1] ?? GRADES[0]);
  protected readonly merged = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  private fetches = 0;

  constructor() {
    // A merge's count belongs to the sheet it was made on: another sheet starts with none.
    effect(() => {
      this.session.sheet();
      untracked(() => this.merged.set(null));
    });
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

  /** The sheet's grades, for every grade select. */
  protected get grades(): readonly string[] {
    return this.session.grades();
  }

  protected inputValue(e: Event): string {
    return (e.target as HTMLInputElement).value;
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
      const res = await firstValueFrom(this.http.get<{ grades?: string[]; retired: string[] }>(this.url(sheet) + '/grades'));
      if (n === this.fetches && this.session.sheet() === sheet) {
        this.retired.set(res.retired ?? []);
        if (res.grades && res.grades.length > 0) this.session.grades.set(res.grades);
      }
    } catch {
      // stays as it is; the next load re-reads it
    }
  }

  protected async add(e: Event): Promise<void> {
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
        this.http.post<{ grades: string[]; retired: string[] }>(this.url(sheet) + '/grade-add', { by, grade: this.code() }),
      );
      this.fetches++;
      if (this.session.sheet() === sheet) {
        this.retired.set(res.retired ?? []);
        if (res.grades && res.grades.length > 0) this.session.grades.set(res.grades);
      }
    } catch (err) {
      this.error.set(errorText(err, 'The grade could not be added.'));
    } finally {
      this.busy.set(false);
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
        this.http.post<{ grades?: string[]; retired: string[] }>(this.url(sheet) + '/grade-retire', { by, grade: this.grade() }),
      );
      this.fetches++;
      if (this.session.sheet() === sheet) this.retired.set(res.retired ?? []);
    } catch (err) {
      this.error.set(errorText(err, 'The grade could not be retired.'));
    } finally {
      this.busy.set(false);
    }
  }

  protected async merge(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    this.merged.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.error.set('Load a sheet first.');
      return;
    }
    this.busy.set(true);
    try {
      const res = await firstValueFrom(
        this.http.post<{ merged: number }>(this.url(sheet) + '/grade-merge', {
          by,
          from: this.mergeFrom(),
          into: this.mergeInto(),
        }),
      );
      // Re-read the sheet so every view shows the people's new grades and figures.
      if (this.session.sheet() === sheet) await this.session.loadSheet(sheet);
      if (this.session.sheet() === sheet) this.merged.set(res.merged);
    } catch (err) {
      this.error.set(errorText(err, 'The grade could not be merged.'));
    } finally {
      this.busy.set(false);
    }
  }
}
