import { Component, inject, signal } from '@angular/core';
import { errorMessage } from '../../core/session';
import { People } from '../people/people';
import { CrewRow } from './crew-row';
import { Crews } from './crews';

/** The sheet's crews: a form to add one by name with a lead, and each crew's row. */
@Component({
  selector: 'app-crew-panel',
  imports: [CrewRow],
  template: `
    <section aria-labelledby="crews-heading">
      <h2 id="crews-heading">Crews</h2>
      <form (submit)="add($event)" aria-label="Add a crew">
        <label for="crew-form-name">Name</label>
        <input id="crew-form-name" data-testid="crew-form-name" [value]="name()" (input)="onName($event)" />
        <label for="crew-form-lead">Lead</label>
        <select id="crew-form-lead" data-testid="crew-form-lead" [value]="leadId()" (change)="onLead($event)">
          <option value="">Choose…</option>
          @for (p of people.list(); track p.id) {
            <option [value]="'' + p.id">{{ p.name }}</option>
          }
        </select>
        <button type="submit" data-testid="crew-form-submit" [disabled]="busy()">Add crew</button>
        @if (error()) {
          <p role="alert" data-testid="crew-form-error">{{ error() }}</p>
        }
      </form>
      <div role="list" aria-labelledby="crews-heading">
        @for (c of crews.list(); track c.name) {
          <app-crew-row [crew]="c" />
        }
      </div>
    </section>
  `,
})
export class CrewPanel {
  protected readonly crews = inject(Crews);
  protected readonly people = inject(People);
  protected readonly name = signal('');
  protected readonly leadId = signal('');
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  protected onName(e: Event): void {
    this.name.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected onLead(e: Event): void {
    this.leadId.set((e.target as HTMLSelectElement).value);
    this.error.set('');
  }

  protected async add(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const name = this.name().trim();
    if (!name) {
      this.error.set('Enter a crew name.');
      return;
    }
    if (!this.leadId()) {
      this.error.set('Choose a lead.');
      return;
    }
    this.busy.set(true);
    try {
      await this.crews.add(name, Number(this.leadId()));
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not add the crew.'));
    } finally {
      this.busy.set(false);
    }
  }
}
