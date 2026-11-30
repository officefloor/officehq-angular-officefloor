import { Component, effect, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { GradesStore } from './grades-store';
import { PeopleStore } from '../people/people-store';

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
      <form (submit)="merge($event)" class="inline" aria-label="Merge grade">
        <label for="grade-merge-from">Merge grade</label>
        <select id="grade-merge-from" data-testid="grade-merge-from"
          (change)="mergeFrom.set($any($event.target).value); error.set(null)">
          @for (g of store.grades(); track g.grade) {
            <option [value]="g.grade" [selected]="g.grade === mergeFrom()">{{ g.grade }}</option>
          }
        </select>
        <label for="grade-merge-into">into</label>
        <select id="grade-merge-into" data-testid="grade-merge-into"
          (change)="mergeInto.set($any($event.target).value); error.set(null)">
          @for (g of store.grades(); track g.grade) {
            <option [value]="g.grade" [selected]="g.grade === mergeInto()">{{ g.grade }}</option>
          }
        </select>
        <button type="submit" data-testid="grade-merge" [disabled]="busy()">Merge grade</button>
        <span role="status">@if (merged(); as m) {Merged {{ m.from }} into {{ m.into }}, people changed: }<strong data-testid="grade-merged">{{ merged()?.changed ?? '' }}</strong></span>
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
  private readonly people = inject(PeopleStore);
  protected readonly mergeFrom = signal('A');
  protected readonly mergeInto = signal('A');
  /** The last merge: its grades and how many people it changed; cleared while the next one runs. */
  protected readonly merged = signal<{ from: string; into: string; changed: number; seq: number } | null>(null);
  private merges = 0;
  private readonly session = inject(Session);

  constructor() {
    // a merge's count belongs to the sheet it was made on: loading a sheet clears it
    effect(() => {
      this.session.sheetId();
      this.merged.set(null);
    });
  }

  protected async merge(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    this.merged.set(null);
    this.busy.set(true);
    const from = this.mergeFrom();
    const into = this.mergeInto();
    try {
      const changed = await this.people.mergeGrade(from, into);
      this.merged.set({ from, into, changed, seq: ++this.merges });
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : 'The grade could not be merged.');
    } finally {
      this.busy.set(false);
    }
  }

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
