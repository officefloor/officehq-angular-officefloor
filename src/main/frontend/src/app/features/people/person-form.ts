import { Grades } from '../grades/grades';
import { Component, inject, signal } from '@angular/core';
import { Session, errorMessage } from '../../core/session';
import { People, Person, PersonConflict, gradeOn } from './people';

/** Adds a person, or edits the one whose editor was opened (the form is filled with their values). */
@Component({
  selector: 'app-person-form',
  template: `
    <form (submit)="submit($event)" [attr.aria-label]="editing() ? 'Edit person' : 'Add person'">
      <label for="person-form-name">Name</label>
      <input
        id="person-form-name"
        data-testid="person-form-name"
        [value]="name()"
        (input)="onName($event)"
      />
      <label for="person-form-grade">Grade</label>
      <select
        id="person-form-grade"
        data-testid="person-form-grade"
        [value]="grade()"
        (change)="onGrade($event)"
      >
        @for (g of grades(); track g) {
          <option [value]="g" [selected]="g === grade()">{{ g }}</option>
        }
      </select>
      <label for="person-form-grade-from">Grade from</label>
      <input
        id="person-form-grade-from"
        data-testid="person-form-grade-from"
        type="date"
        [value]="gradeFrom()"
        (input)="onGradeFrom($event)"
      />
      <label for="person-form-terms">Terms (days)</label>
      <input
        id="person-form-terms"
        data-testid="person-form-terms"
        inputmode="numeric"
        [value]="terms()"
        (input)="onTerms($event)"
      />
      <label for="person-form-terms-from">Terms from</label>
      <input
        id="person-form-terms-from"
        data-testid="person-form-terms-from"
        type="date"
        [value]="termsFrom()"
        (input)="onTermsFrom($event)"
      />
      <label for="person-form-contact">Contact</label>
      <input
        id="person-form-contact"
        data-testid="person-form-contact"
        [value]="contact()"
        (input)="onContact($event)"
      />
      <label for="person-form-tags">Tags</label>
      <input
        id="person-form-tags"
        data-testid="person-form-tags"
        [value]="tags()"
        (input)="onTags($event)"
      />
      <button type="submit" data-testid="person-form-submit" [disabled]="busy()">
        {{ editing() ? 'Save' : 'Add' }}
      </button>
      @if (editing()) {
        <button type="button" data-testid="person-form-cancel" (click)="reset()">Cancel</button>
      }
      @if (error()) {
        <p role="alert" data-testid="person-form-error">{{ error() }}</p>
      }
    </form>
  `,
})
export class PersonForm {
  private readonly people = inject(People);
  private readonly session = inject(Session);
  protected readonly grades = inject(Grades).codes;
  protected readonly name = signal('');
  protected readonly grade = signal<string>('A');
  /** The date the grade is recorded from; blank for the sheet's today. */
  protected readonly gradeFrom = signal('');
  /** The person's own terms in days; blank for none. */
  protected readonly terms = signal('');
  /** The date the terms are recorded from; blank for the beginning of time. */
  protected readonly termsFrom = signal('');
  /** The person's contact; blank for none. */
  protected readonly contact = signal('');
  /** The person's tags, comma separated; blank for none. */
  protected readonly tags = signal('');
  protected readonly editing = signal<number | null>(null);
  /** The version of the person the editor loaded; a save is refused if it is no longer current. */
  private version = 0;
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  /** Open a person's editor: fill the form with their values. */
  open(p: Person): void {
    this.editing.set(p.id);
    this.version = p.version;
    this.name.set(p.name);
    this.grade.set(gradeOn(p, this.session.today()));
    this.gradeFrom.set('');
    this.terms.set(p.terms == null ? '' : String(p.terms));
    this.termsFrom.set('');
    this.contact.set(p.contact ?? '');
    this.tags.set((p.tags ?? []).join(', '));
    this.error.set('');
  }

  protected reset(): void {
    this.editing.set(null);
    this.name.set('');
    this.grade.set('A');
    this.gradeFrom.set('');
    this.terms.set('');
    this.termsFrom.set('');
    this.contact.set('');
    this.tags.set('');
    this.error.set('');
  }

  /** Show a refusal; a refused edit closes the editor (nothing was saved), so the form is ready
   *  to add a person again while the error stays shown until the form is next changed. */
  private refuse(message: string): void {
    if (this.editing() !== null) this.reset();
    this.error.set(message);
  }

  protected onTerms(e: Event): void {
    this.terms.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected onTermsFrom(e: Event): void {
    this.termsFrom.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected onContact(e: Event): void {
    this.contact.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected onTags(e: Event): void {
    this.tags.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected onGradeFrom(e: Event): void {
    this.gradeFrom.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected onName(e: Event): void {
    this.name.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected onGrade(e: Event): void {
    this.grade.set((e.target as HTMLSelectElement).value);
    this.error.set('');
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const name = this.name().trim();
    if (!name) {
      this.error.set('Enter a name.');
      return;
    }
    const terms = this.terms().trim();
    if (terms && !/^\d{1,5}$/.test(terms)) {
      this.refuse('Enter the terms as a whole number of days.');
      return;
    }
    const id = this.editing();
    this.busy.set(true);
    try {
      const contact = this.contact().trim();
      const tags = this.tags().trim();
      const termsFrom = this.termsFrom().trim();
      if (id === null) await this.people.add(name, this.grade(), terms, contact, tags, termsFrom);
      else await this.people.edit(id, this.version, name, this.grade(), this.gradeFrom().trim(), terms, contact, tags, termsFrom);
      this.reset();
    } catch (err) {
      if (err instanceof PersonConflict && this.editing() === err.current.id) {
        // show the person as now stored; the editor stays open on that version
        this.version = err.current.version;
        this.name.set(err.current.name);
        this.grade.set(gradeOn(err.current, this.session.today()));
        this.terms.set(err.current.terms == null ? '' : String(err.current.terms));
        this.contact.set(err.current.contact ?? '');
        this.tags.set((err.current.tags ?? []).join(', '));
        this.error.set(err.message);
        return;
      }
      this.refuse(errorMessage(err, 'Could not save the person.'));
    } finally {
      this.busy.set(false);
    }
  }
}
