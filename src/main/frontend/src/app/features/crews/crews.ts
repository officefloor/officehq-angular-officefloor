import { Component, computed, inject, input, signal } from '@angular/core';
import { FigurePipe } from '../../shared/figure.pipe';
import { Crew, Session } from '../../core/session';

// One crew: its lead, its due-total, its members, and the entry adding a member.
@Component({
  selector: 'app-crew-row',
  imports: [FigurePipe],
  template: `
    @let c = crew();
    <h3>{{ c.name }}</h3>
    <p>
      Lead: <span data-testid="crew-lead">{{ c.lead ?? '' }}</span>
      · Due-total: <span data-testid="crew-due-total">{{ c.dueTotal | figure }}</span>
    </p>
    <ul [attr.aria-label]="'Members of ' + c.name">
      @for (m of c.members; track m.personId) {
        <li data-testid="crew-member-line">{{ m.name }}</li>
      }
    </ul>
    <form (submit)="add($event)" [attr.aria-label]="'Add member to ' + c.name">
      <label [for]="'crew-member-select-' + c.name">Person</label>
      <select [id]="'crew-member-select-' + c.name" data-testid="crew-member-select"
        (change)="choice.set($any($event.target).value); error.set(null)">
        <option value="" [selected]="choice() === ''">Choose a person</option>
        @for (person of people(); track person.id) {
          <option [value]="'' + person.id" [selected]="choice() === '' + person.id">{{ person.name }}</option>
        }
      </select>
      <button type="submit" data-testid="crew-member-add">Add member</button>
      @if (error(); as err) {
        <p role="alert" data-testid="crew-error">{{ err }}</p>
      }
    </form>
  `,
})
export class CrewRow {
  private readonly session = inject(Session);
  readonly crew = input.required<Crew>();
  protected readonly people = computed(() => this.session.sheet()?.people ?? []);
  /** The chosen person's id, '' for none. */
  protected readonly choice = signal('');
  protected readonly error = signal<string | null>(null);
  /** An add is waiting for its answer; a second submit meanwhile is ignored. */
  private busy = false;

  protected async add(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.busy = true;
    this.error.set(null);
    try {
      const c = this.choice();
      await this.session.addCrewMember(this.crew().name, c === '' ? null : Number(c));
      this.choice.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.busy = false;
    }
  }
}

// The sheet's crews and the form that adds one.
@Component({
  selector: 'app-crews',
  imports: [CrewRow],
  template: `
    <section aria-labelledby="crews-heading">
      <h2 id="crews-heading">Crews</h2>
      <form (submit)="save($event)" aria-label="Add crew">
        <label for="crew-form-name">Name</label>
        <input id="crew-form-name" type="text" data-testid="crew-form-name" [value]="name()"
          (input)="name.set($any($event.target).value); error.set(null)" />
        <label for="crew-form-lead">Lead</label>
        <select id="crew-form-lead" data-testid="crew-form-lead"
          (change)="lead.set($any($event.target).value); error.set(null)">
          <option value="" [selected]="lead() === ''">Choose a lead</option>
          @for (person of people(); track person.id) {
            <option [value]="'' + person.id" [selected]="lead() === '' + person.id">{{ person.name }}</option>
          }
        </select>
        <button type="submit" data-testid="crew-form-submit">Add crew</button>
        @if (error(); as err) {
          <p role="alert" data-testid="crew-form-error">{{ err }}</p>
        }
      </form>
      <ul aria-label="All crews">
        @for (c of crews(); track c.name) {
          <li [attr.data-testid]="'crew-row-' + c.name"><app-crew-row [crew]="c" /></li>
        }
      </ul>
    </section>
  `,
})
export class Crews {
  private readonly session = inject(Session);
  protected readonly crews = computed(() => this.session.sheet()?.crews ?? []);
  protected readonly people = computed(() => this.session.sheet()?.people ?? []);
  protected readonly name = signal('');
  /** The chosen lead's id, '' for none. */
  protected readonly lead = signal('');
  protected readonly error = signal<string | null>(null);
  /** A submit is waiting for its answer; a second submit meanwhile is ignored. */
  private busy = false;

  protected async save(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.busy = true;
    this.error.set(null);
    try {
      const l = this.lead();
      await this.session.addCrew(this.name(), l === '' ? null : Number(l));
      this.name.set('');
      this.lead.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.busy = false;
    }
  }
}
