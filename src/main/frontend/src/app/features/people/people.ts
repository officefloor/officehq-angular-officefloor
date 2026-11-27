import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

interface Person {
  id: number;
  name: string;
  grade: string;
}

const GRADES = ['A', 'B', 'C'] as const;

// The people on the active sheet: a form to add (or edit) a person, and the list in the order added.
@Component({
  selector: 'app-people',
  template: `
    <section aria-labelledby="people-heading">
      <h2 id="people-heading">People</h2>
      <form aria-label="Person" (submit)="submit($event)">
        <label for="person-form-name">Name</label>
        <input
          id="person-form-name"
          data-testid="person-form-name"
          [value]="name()"
          (input)="name.set(inputValue($event)); error.set(null)"
        />
        <label for="person-form-grade">Grade</label>
        <select
          id="person-form-grade"
          data-testid="person-form-grade"
          [value]="grade()"
          (change)="grade.set(inputValue($event)); error.set(null)"
        >
          @for (g of grades; track g) {
            <option [value]="g" [selected]="g === grade()">{{ g }}</option>
          }
        </select>
        <button type="submit" data-testid="person-form-submit" [disabled]="busy()">
          {{ editingId() === null ? 'Add person' : 'Save person' }}
        </button>
        @if (editingId() !== null) {
          <button type="button" data-testid="person-form-cancel" (click)="cancel()">Cancel</button>
        }
        @if (error(); as err) {
          <p role="alert" data-testid="person-form-error">{{ err }}</p>
        }
      </form>
      <ul data-testid="people-list">
        @for (p of people(); track p.id) {
          <li [attr.data-testid]="'person-row-' + p.id">
            <span data-testid="person-name">{{ p.name }}</span>
            — grade <span data-testid="person-grade">{{ p.grade }}</span>
            <button
              type="button"
              [attr.data-testid]="'person-edit-' + p.id"
              [attr.aria-label]="'Edit ' + p.name"
              (click)="edit(p)"
            >
              Edit
            </button>
          </li>
        }
      </ul>
    </section>
  `,
})
export class People {
  private readonly http = inject(HttpClient);
  protected readonly session = inject(Session);
  protected readonly grades = GRADES;
  protected readonly people = signal<Person[]>([]);
  protected readonly name = signal('');
  protected readonly grade = signal<string>('A');
  protected readonly editingId = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  private fetches = 0;

  constructor() {
    // Re-read the people whenever a sheet is (re-)loaded.
    effect(() => {
      const sheet = this.session.sheet();
      this.session.loads();
      untracked(() => {
        this.people.set([]);
        this.reset();
        if (sheet !== null) void this.fetch(sheet);
      });
    });
  }

  protected inputValue(e: Event): string {
    return (e.target as HTMLInputElement | HTMLSelectElement).value;
  }

  protected edit(p: Person): void {
    this.error.set(null);
    this.editingId.set(p.id);
    this.name.set(p.name);
    this.grade.set(p.grade);
  }

  protected cancel(): void {
    this.reset();
  }

  private reset(): void {
    this.editingId.set(null);
    this.name.set('');
    this.grade.set('A');
    this.error.set(null);
  }

  private url(sheet: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}/people`;
  }

  private async fetch(sheet: string): Promise<void> {
    const n = ++this.fetches;
    try {
      const list = await firstValueFrom(this.http.get<Person[]>(this.url(sheet)));
      if (n === this.fetches && this.session.sheet() === sheet) this.people.set(list);
    } catch {
      // the list stays as it is; the next load re-reads it
    }
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    this.error.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.error.set('Load a sheet first.');
      return;
    }
    const name = this.name();
    if (name.trim() === '') {
      this.error.set('Enter a name.');
      return;
    }
    const body = { by, name: name.trim(), grade: this.grade() };
    const id = this.editingId();
    this.busy.set(true);
    try {
      if (id === null) {
        const p = await firstValueFrom(this.http.post<Person>(this.url(sheet), body));
        this.people.update((list) => [...list.filter((x) => x.id !== p.id), p]);
      } else {
        const p = await firstValueFrom(this.http.put<Person>(`${this.url(sheet)}/${id}`, body));
        this.people.update((list) => list.map((x) => (x.id === p.id ? p : x)));
      }
      this.reset();
    } catch (err) {
      this.error.set(
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
          ? err.error
          : 'The person could not be saved.',
      );
    } finally {
      this.busy.set(false);
    }
  }
}
