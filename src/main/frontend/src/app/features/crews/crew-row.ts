import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, input, signal } from '@angular/core';
import { Session } from '../../core/session';
import { SheetService } from '../../core/sheet.service';
import { Person, gradeOn } from '../../core/people.service';
import { Crew, CrewsService } from '../../core/crews.service';

function messageOf(e: unknown): string | null {
  return e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
}

// One crew: its lead, its due-total, its members and a form to add a member.
@Component({
  selector: 'app-crew-row',
  template: `
    @let c = crew();
    <article [attr.data-testid]="'crew-row-' + c.name" [attr.aria-label]="'Crew ' + c.name">
      <h3>{{ c.name }}</h3>
      <p>
        Lead: <strong data-testid="crew-lead">{{ leadShown() }}</strong>
        · Due-total: <strong data-testid="crew-due-total">{{ dueTotal() }}</strong>
      </p>
      <ul [attr.aria-label]="'Members of ' + c.name">
        @for (m of c.members; track m.personId) {
          <li data-testid="crew-member-line">{{ m.name }}</li>
        }
      </ul>
      <form (submit)="add($event)" [attr.aria-label]="'Add a member to ' + c.name">
        <label [for]="id('member')">Member</label>
        <select [id]="id('member')" data-testid="crew-member-select" [value]="personId()"
          (change)="personId.set(value($event)); error.set(null)">
          <option value="">Choose a person</option>
          @for (p of people(); track p.id) {
            <option [value]="p.id">{{ p.name }}</option>
          }
        </select>
        <button type="submit" data-testid="crew-member-add">Add member</button>
        @if (error(); as err) {
          <p role="alert" data-testid="crew-error">{{ err }}</p>
        }
      </form>
    </article>
  `,
})
export class CrewRow {
  private readonly sheets = inject(SheetService);
  private readonly session = inject(Session);
  private readonly service = inject(CrewsService);

  readonly crew = input.required<Crew>();
  readonly people = input<Person[]>([]);
  /** The crew's due-total as shown. */
  readonly dueTotal = input<string>('0.00');

  /** The lead as <name> (<grade in force on the sheet's today>); the plain name when not among the people. */
  protected readonly leadShown = computed(() => {
    const lead = this.crew().lead;
    if (!lead?.name) return '';
    const p = this.people().find((x) => x.id === lead.personId);
    return p ? `${lead.name} (${gradeOn(p, this.sheets.current()?.today ?? '')})` : lead.name;
  });

  protected readonly personId = signal('');
  protected readonly error = signal<string | null>(null);
  private busy = false;

  protected id(field: string): string {
    return `crew-${field}-${this.crew().name.replace(/[^A-Za-z0-9_-]/g, '_')}`;
  }

  protected value(event: Event): string {
    return (event.target as HTMLSelectElement).value;
  }

  protected async add(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.error.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    const crew = this.crew();
    if (!sheet || !user) {
      this.error.set('Load a sheet first.');
      return;
    }
    const personId = this.personId();
    if (!personId) {
      this.error.set('Choose a person.');
      return;
    }
    if (crew.lead.personId === personId) {
      this.error.set('That person is the crew’s lead.');
      return;
    }
    if (crew.members.some((m) => m.personId === personId)) {
      this.error.set('That person is already in the crew.');
      return;
    }
    this.busy = true;
    try {
      await this.service.addMember(sheet.id, user, crew.name, personId);
    } catch (e) {
      this.error.set(messageOf(e) ?? 'The member could not be added.');
    } finally {
      this.busy = false;
    }
  }
}
