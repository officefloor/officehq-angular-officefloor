import { Component, computed, inject, input, signal } from '@angular/core';
import { PeopleStore, nameWithGrade } from '../people/people-store';
import { DueTotals } from '../summary/due-totals';
import { fixed2 } from '../rates/rates-store';
import { FigurePipe } from '../../core/figure';
import { Session } from '../../core/session';
import { Crew, CrewsStore } from './crews-store';

// One crew: its lead, its due-total, its members and a form adding a member.
@Component({
  selector: 'app-crew-row',
  imports: [FigurePipe],
  template: `
    @let c = crew();
    <div [attr.data-testid]="'crew-row-' + c.name" class="crew">
      <h3>{{ c.name }}</h3>
      <p>
        Lead <strong data-testid="crew-lead">{{ leadShown() }}</strong>
        · Due total <strong data-testid="crew-due-total">{{ dueTotal() | figure: figLocale() }}</strong>
      </p>
      <ul [attr.aria-label]="'Members of ' + c.name">
        @for (m of c.members; track m.personId) {
          <li data-testid="crew-member-line">{{ m.name }}</li>
        }
      </ul>
      <form (submit)="submit($event)" class="inline" [attr.aria-label]="'Add member to ' + c.name">
        <label [for]="'crew-member-select-' + c.id">Person</label>
        <select
          [id]="'crew-member-select-' + c.id"
          data-testid="crew-member-select"
          (change)="choice.set($any($event.target).value); error.set(null)"
        >
          <option value="" [selected]="choice() === ''">Choose…</option>
          @for (person of people.people(); track person.id) {
            <option [value]="person.id" [selected]="choice() === '' + person.id">{{ person.name }}</option>
          }
        </select>
        <button type="submit" data-testid="crew-member-add" [disabled]="busy()">Add member</button>
        @if (error(); as err) {
          <p role="alert" class="error" data-testid="crew-error">{{ err }}</p>
        }
      </form>
    </div>
  `,
  styles: `
    .inline { display: flex; gap: 0.5rem; align-items: center; flex-wrap: wrap; }
    .error { color: #b00020; margin: 0; }
    h3 { margin: 0.5rem 0 0; }
  `,
})
export class CrewRow {
  /** The signed-in user's locale: how figures are shown. */
  protected readonly figLocale = inject(Session).locale;
  readonly crew = input.required<Crew>();
  protected readonly people = inject(PeopleStore);
  private readonly store = inject(CrewsStore);
  private readonly totals = inject(DueTotals);
  private readonly session = inject(Session);
  protected readonly choice = signal('');

  /** The lead's name with their grade in force on the sheet's today; the stored name when not listed. */
  protected readonly leadShown = computed(() => {
    const c = this.crew();
    const lead = c.leadId === null ? undefined : this.people.people().find((p) => p.id === c.leadId);
    return lead ? nameWithGrade(lead, this.session.today() ?? '') : c.leadName;
  });
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  /** The lead's and the members' due-totals added up, skipping those that are n/a. */
  protected readonly dueTotal = computed(() => fixed2(this.totals.crewDueCents(this.crew())));

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const id = Number(this.choice());
    if (!this.choice() || !Number.isInteger(id) || id <= 0) {
      this.error.set('Choose a person.');
      return;
    }
    this.busy.set(true);
    try {
      await this.store.addMember(this.crew().id, id);
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : 'The member could not be added.');
    } finally {
      this.busy.set(false);
    }
  }
}
