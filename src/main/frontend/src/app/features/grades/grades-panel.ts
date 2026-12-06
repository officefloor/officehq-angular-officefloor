import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, signal } from '@angular/core';
import { Grades } from '../../core/grades';
import { Claims } from '../../core/claims';
import { People } from '../../core/people';
import { Session } from '../../core/session';

// The sheet's grades: whether each is retired, an entry and button that add one, and a select and button that retire one.
@Component({
  selector: 'app-grades-panel',
  template: `
    <section aria-labelledby="grades-heading">
      <h2 id="grades-heading">Grades</h2>
      <form (submit)="add($event)">
        <label for="grade-add-code">New grade (one to three capital letters)</label>
        <input
          id="grade-add-code"
          data-testid="grade-add-code"
          autocomplete="off"
          maxlength="20"
          [value]="newCode()"
          (input)="newCode.set(text($event)); error.set('')"
        />
        <button type="submit" data-testid="grade-add" [attr.aria-busy]="busy()">Add grade</button>
      </form>
      <form (submit)="submit($event)">
        <label for="grade-retire-select">Grade to retire</label>
        <select
          id="grade-retire-select"
          data-testid="grade-retire-select"
          [value]="choice()"
          (change)="choice.set(value($event)); error.set('')"
        >
          @for (g of grades(); track g) {
            <option [value]="g">{{ g }}</option>
          }
        </select>
        <button type="submit" data-testid="grade-retire">Retire grade</button>
        @if (error()) {
          <p role="alert" data-testid="grade-error">{{ error() }}</p>
        }
      </form>
      <form (submit)="merge($event)">
        <label for="grade-merge-from">Grade to merge</label>
        <select
          id="grade-merge-from"
          data-testid="grade-merge-from"
          [value]="mergeFrom()"
          (change)="mergeFrom.set(value($event)); error.set('')"
        >
          @for (g of grades(); track g) {
            <option [value]="g">{{ g }}</option>
          }
        </select>
        <label for="grade-merge-into">into</label>
        <select
          id="grade-merge-into"
          data-testid="grade-merge-into"
          [value]="mergeInto()"
          (change)="mergeInto.set(value($event)); error.set('')"
        >
          @for (g of grades(); track g) {
            <option [value]="g">{{ g }}</option>
          }
        </select>
        <button type="submit" data-testid="grade-merge" [attr.aria-busy]="busy()">Merge grade</button>
        @if (merged() !== null) {
          <span role="status">changed <strong data-testid="grade-merged">{{ merged() }}</strong></span>
        }
      </form>
      <table>
        <thead>
          <tr><th scope="col">Grade</th><th scope="col">Retired</th></tr>
        </thead>
        <tbody>
          @for (g of store.list(); track g.grade) {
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
export class GradesPanel {
  protected readonly store = inject(Grades);
  private readonly session = inject(Session);
  private readonly people = inject(People);
  private readonly claims = inject(Claims);
  protected readonly grades = this.store.codes;
  /** The code typed for a new grade. */
  protected readonly newCode = signal('');
  protected readonly choice = signal<string>('A');
  protected readonly error = signal('');
  protected readonly mergeFrom = signal<string>('A');
  protected readonly mergeInto = signal<string>('B');
  /** How many people the last merge changed (none shown while one runs). */
  protected readonly merged = signal<number | null>(null);
  private readonly sheetId = computed(() => this.session.sheet()?.id ?? '');

  constructor() {
    // loading a sheet (or re-loading it) clears the last merge's count
    effect(() => {
      this.sheetId();
      this.merged.set(null);
    });
  }
  /** A retire is waiting for its answer; another meanwhile is ignored. */
  protected readonly busy = signal(false);

  protected value(e: Event): string {
    return (e.target as HTMLSelectElement).value;
  }

  protected text(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  /** Adds the typed grade; it then shows in every grade select, the summary and the rates. */
  protected async add(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const code = this.newCode().trim();
    if (!/^[A-Z]{1,3}$/.test(code)) {
      this.error.set('A grade must be one to three capital letters.');
      return;
    }
    if (this.store.codes().includes(code)) {
      this.error.set(`The grade ${code} is already a grade.`);
      return;
    }
    this.busy.set(true);
    try {
      await this.store.add(sheet.id, this.session.user() ?? '', code);
      this.newCode.set('');
    } catch (err) {
      const msg = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.error.set(msg || 'The grade could not be added.');
    } finally {
      this.busy.set(false);
    }
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const grade = this.choice();
    this.busy.set(true);
    try {
      await this.store.retire(sheet.id, this.session.user() ?? '', grade);
    } catch (err) {
      const msg = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.error.set(msg || 'The grade could not be retired.');
    } finally {
      this.busy.set(false);
    }
  }

  /** Merges one grade into another; the people and claims then show as they now are. */
  protected async merge(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    this.merged.set(null);
    const sheet = this.session.sheet();
    if (!sheet) return;
    const user = this.session.user() ?? '';
    this.busy.set(true);
    try {
      const n = await this.store.merge(sheet.id, user, this.mergeFrom(), this.mergeInto());
      try {
        this.people.list.set(await this.people.fetch(sheet.id, user));
        await this.claims.reload(sheet.id, user);
      } catch {
        // the grades were merged; the people show their new grades on the next load
      }
      this.merged.set(n);
    } catch (err) {
      const msg = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.error.set(msg || 'The grades could not be merged.');
    } finally {
      this.busy.set(false);
    }
  }
}
