import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { Session } from '../../core/session';
import { FigurePipe } from '../../core/locale';
import { Claims } from '../claims/claims.service';
import { formatCents } from '../claims/money';
import { People } from '../people/people.service';
import { Person } from '../people/people.service';
import { gradeOn } from '../people/grades';
import { Crew, Crews } from './crews.service';

/** A crew's due-total in cents: the lead's and the members' due-totals added up, as their rows show
 *  them; n/a skipped, as is anyone no longer on the sheet. */
export function crewDueCents(c: Crew, byId: Map<number, Person>, claims: Claims): number {
  let cents = 0;
  for (const id of [c.leadId, ...c.members.map((m) => m.personId)]) {
    const person = id === null ? undefined : byId.get(id);
    if (!person) continue;
    const due = claims.dueCents(person.id, person.grades);
    if (due !== null) cents += due;
  }
  return cents;
}

function refusal(err: unknown, fallback: string): string {
  return err instanceof HttpErrorResponse && (err.status === 400 || err.status === 403 || err.status === 409)
    && typeof err.error === 'string' && err.error
    ? err.error
    : fallback;
}

/** One crew: its lead, its due-total, its members, and adding a member. */
@Component({
  selector: 'app-crew-row',
  imports: [FigurePipe],
  template: `
    @let c = crew();
    <h3>{{ c.name }}</h3>
    <p>
      Lead <strong data-testid="crew-lead">{{ leadName(c) }}</strong>
      — due total <strong data-testid="crew-due-total">{{ dueTotal() | fig }}</strong>
    </p>
    <ul [attr.aria-label]="'Members of ' + c.name">
      @for (m of c.members; track m.personId) {
        <li data-testid="crew-member-line">{{ nameOf(m.personId, m.name) }}</li>
      }
    </ul>
    <form (submit)="submit($event)" [attr.aria-label]="'Add a member to ' + c.name">
      <label [for]="'crew-member-select-' + c.name">Member</label>
      <select
        [id]="'crew-member-select-' + c.name"
        data-testid="crew-member-select"
        [value]="personId()"
        (change)="onPerson($event)"
      >
        <option value="">Choose a person</option>
        @for (person of people.list(); track person.id) {
          <option [value]="'' + person.id">{{ person.name }}</option>
        }
      </select>
      <button type="submit" data-testid="crew-member-add" [disabled]="busy()">Add member</button>
      @if (error(); as err) {
        <p role="alert" data-testid="crew-error">{{ err }}</p>
      }
    </form>
  `,
})
export class CrewRow {
  readonly crew = input.required<Crew>();
  protected readonly people = inject(People);
  private readonly crews = inject(Crews);
  private readonly claims = inject(Claims);
  private readonly session = inject(Session);
  protected readonly personId = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  private readonly byId = computed(() => new Map(this.people.list().map((p) => [p.id, p])));

  /** The lead's and the members' due-totals added up, as their rows show them; n/a skipped. */
  protected readonly dueTotal = computed(() => formatCents(crewDueCents(this.crew(), this.byId(), this.claims)));

  /** The lead as the screen shows a name: "<name> (<grade in force on the sheet's today>)"; the plain
   *  recorded name when they are no longer on the sheet. */
  protected leadName(c: Crew): string {
    const lead = c.leadId === null ? undefined : this.byId().get(c.leadId);
    if (!lead) return c.lead;
    return `${lead.name} (${gradeOn(lead.grades, this.session.sheet()?.today ?? '') ?? lead.grade})`;
  }

  protected nameOf(id: number | null, fallback: string): string {
    return (id === null ? undefined : this.byId().get(id)?.name) ?? fallback;
  }

  protected onPerson(e: Event): void {
    this.personId.set((e.target as HTMLSelectElement).value);
    this.error.set(null);
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const id = Number(this.personId());
    const c = this.crew();
    if (!this.personId() || !Number.isInteger(id)) {
      this.error.set('Choose the person to add to the crew.');
      return;
    }
    if (c.leadId === id) {
      this.error.set(`${this.nameOf(id, 'The person')} leads the crew.`);
      return;
    }
    if (c.members.some((m) => m.personId === id)) {
      this.error.set(`${this.nameOf(id, 'The person')} is already in the crew.`);
      return;
    }
    this.busy.set(true);
    try {
      await this.crews.addMember(c.name, id);
    } catch (err: unknown) {
      this.error.set(refusal(err, 'The member could not be added.'));
    } finally {
      this.busy.set(false);
    }
  }
}

/** The sheet's crews: add one by name with a lead, and each crew's row. */
@Component({
  selector: 'app-crews',
  imports: [CrewRow],
  template: `
    <section aria-labelledby="crews-heading">
      <h2 id="crews-heading">Crews</h2>
      <form (submit)="submit($event)" aria-label="Add a crew">
        <label for="crew-form-name">Name</label>
        <input id="crew-form-name" data-testid="crew-form-name" [value]="name()" (input)="onName($event)" />
        <label for="crew-form-lead">Lead</label>
        <select id="crew-form-lead" data-testid="crew-form-lead" [value]="leadId()" (change)="onLead($event)">
          <option value="">Choose a person</option>
          @for (person of people.list(); track person.id) {
            <option [value]="'' + person.id">{{ person.name }}</option>
          }
        </select>
        <button type="submit" data-testid="crew-form-submit" [disabled]="busy()">Add crew</button>
        @if (error(); as err) {
          <p role="alert" data-testid="crew-form-error">{{ err }}</p>
        }
      </form>
      @for (c of crews.list(); track c.name) {
        <app-crew-row [attr.data-testid]="'crew-row-' + c.name" [crew]="c" />
      }
    </section>
  `,
})
export class CrewsSection {
  protected readonly crews = inject(Crews);
  protected readonly people = inject(People);
  private readonly session = inject(Session);
  protected readonly name = signal('');
  protected readonly leadId = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  constructor() {
    // A newly loaded sheet starts with an empty form.
    effect(() => {
      this.session.loads();
      untracked(() => {
        this.name.set('');
        this.leadId.set('');
        this.error.set(null);
      });
    });
  }

  protected onName(e: Event): void {
    this.name.set((e.target as HTMLInputElement).value);
    this.error.set(null);
  }

  protected onLead(e: Event): void {
    this.leadId.set((e.target as HTMLSelectElement).value);
    this.error.set(null);
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const name = this.name().trim();
    const lead = Number(this.leadId());
    if (!name) {
      this.error.set('Give the crew a name.');
      return;
    }
    if (this.crews.list().some((c) => c.name.toLowerCase() === name.toLowerCase())) {
      this.error.set(`The sheet already has a crew named ${name}.`);
      return;
    }
    if (!this.leadId() || !Number.isInteger(lead)) {
      this.error.set("Choose the crew's lead.");
      return;
    }
    this.busy.set(true);
    try {
      await this.crews.add(name, lead);
      this.name.set('');
    } catch (err: unknown) {
      this.error.set(refusal(err, 'The crew could not be added.'));
    } finally {
      this.busy.set(false);
    }
  }
}
