import { Component, inject, signal } from '@angular/core';
import { PeopleStore } from '../people/people-store';
import { CrewRow } from './crew-row';
import { CrewsStore } from './crews-store';

// The sheet's crews: a form that adds one with its lead and, for each, its lead, due-total and members.
@Component({
  selector: 'app-crews',
  imports: [CrewRow],
  template: `
    <section aria-labelledby="crews-heading">
      <h2 id="crews-heading">Crews</h2>
      <form (submit)="submit($event)" class="inline" aria-label="Add crew">
        <label for="crew-form-name">Crew name</label>
        <input
          id="crew-form-name"
          data-testid="crew-form-name"
          size="20"
          [value]="name()"
          (input)="name.set($any($event.target).value); error.set(null)"
        />
        <label for="crew-form-lead">Lead</label>
        <select
          id="crew-form-lead"
          data-testid="crew-form-lead"
          (change)="lead.set($any($event.target).value); error.set(null)"
        >
          <option value="" [selected]="lead() === ''">Choose…</option>
          @for (person of people.people(); track person.id) {
            <option [value]="person.id" [selected]="lead() === '' + person.id">{{ person.name }}</option>
          }
        </select>
        <button type="submit" data-testid="crew-form-submit" [disabled]="busy()">Add crew</button>
        @if (error(); as err) {
          <p role="alert" class="error" data-testid="crew-form-error">{{ err }}</p>
        }
      </form>
      @for (c of store.crews(); track c.id) {
        <app-crew-row [crew]="c" />
      }
    </section>
  `,
  styles: `
    .inline { display: flex; gap: 0.5rem; align-items: center; flex-wrap: wrap; }
    .error { color: #b00020; margin: 0; }
  `,
})
export class Crews {
  protected readonly store = inject(CrewsStore);
  protected readonly people = inject(PeopleStore);
  protected readonly name = signal('');
  /** The chosen lead's person id, or blank. */
  protected readonly lead = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const name = this.name().trim();
    if (!name) {
      this.error.set('Enter a crew name.');
      return;
    }
    const leadId = Number(this.lead());
    if (!this.lead() || !Number.isInteger(leadId) || leadId <= 0) {
      this.error.set('Choose a lead.');
      return;
    }
    this.busy.set(true);
    try {
      await this.store.add(name, leadId);
      this.name.set('');
      this.lead.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : 'The crew could not be added.');
    } finally {
      this.busy.set(false);
    }
  }
}
