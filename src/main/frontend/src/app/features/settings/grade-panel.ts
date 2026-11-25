import { HttpClient } from '@angular/common/http';
import { Component, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session, errorMessage } from '../../core/session';
import { People } from '../people/people';
import { GradeRow as Grade, Grades } from '../grades/grades';

/** The sheet's grades, each shown retired or not, with a select and a button to retire one. A retired
 *  grade cannot be chosen for a new person or in an edit; people already on it keep it. */
@Component({
  selector: 'app-grade-panel',
  template: `
    <section aria-labelledby="grades-heading">
      <h2 id="grades-heading">Grades</h2>
      <form (submit)="add($event)" aria-label="Add a grade">
        <label for="grade-add-code">New grade (one to three capital letters)</label>
        <input id="grade-add-code" data-testid="grade-add-code" [value]="code()" (input)="onCode($event)" />
        <button type="submit" data-testid="grade-add" [disabled]="busy()">Add grade</button>
      </form>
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
      <form (submit)="merge($event)" aria-label="Merge a grade into another">
        <label for="grade-merge-from">Merge grade</label>
        <select id="grade-merge-from" data-testid="grade-merge-from" (change)="onMergeFrom($event)">
          @for (g of grades(); track g.grade) {
            <option [value]="g.grade" [selected]="g.grade === mergeFrom()">{{ g.grade }}</option>
          }
        </select>
        <label for="grade-merge-into">into</label>
        <select id="grade-merge-into" data-testid="grade-merge-into" (change)="onMergeInto($event)">
          @for (g of grades(); track g.grade) {
            <option [value]="g.grade" [selected]="g.grade === mergeInto()">{{ g.grade }}</option>
          }
        </select>
        <button type="submit" data-testid="grade-merge" [disabled]="busy()">Merge grade</button>
        @if (merged() !== null) {
          <p role="status">People changed: <strong data-testid="grade-merged">{{ merged() }}</strong></p>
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
  private readonly store = inject(Grades);

  protected readonly grades = this.store.list;
  protected readonly code = signal('');
  protected readonly chosen = signal('A');
  protected readonly error = signal('');
  protected readonly busy = signal(false);
  protected readonly mergeFrom = signal('A');
  protected readonly mergeInto = signal('B');
  /** How many people the last merge changed; null while none has been done (or one is running). */
  protected readonly merged = signal<number | null>(null);
  private readonly people = inject(People);

  constructor() {
    effect(() => {
      this.session.sheetId();
      this.session.loads();
      this.error.set('');
      this.merged.set(null);
    });
  }

  protected onCode(e: Event): void {
    this.code.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async add(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    this.busy.set(true);
    try {
      await this.store.add(this.code());
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not add the grade.'));
    } finally {
      this.busy.set(false);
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
    try {
      const list = await firstValueFrom(
        this.http.post<Grade[]>(`${this.store.url(sheet)}/retire`, { grade: this.chosen(), user: this.session.user() ?? '' }),
      );
      this.store.set(sheet, list);
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not retire the grade.'));
    } finally {
      this.busy.set(false);
    }
  }

  protected onMergeFrom(e: Event): void {
    this.mergeFrom.set((e.target as HTMLSelectElement).value);
    this.error.set('');
  }

  protected onMergeInto(e: Event): void {
    this.mergeInto.set((e.target as HTMLSelectElement).value);
    this.error.set('');
  }

  protected async merge(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    this.merged.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) return;
    this.busy.set(true);
    try {
      const n = await this.people.mergeGrade(this.mergeFrom(), this.mergeInto());
      if (this.session.sheetId() === sheet) this.merged.set(n);
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not merge the grade.'));
    } finally {
      this.busy.set(false);
    }
  }
}
