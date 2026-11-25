import { FigPipe } from '../../core/locale';
import { Component, computed, inject, input, signal } from '@angular/core';
import { errorMessage, Session } from '../../core/session';
import { money } from '../claims/claims';
import { People, gradeOn } from '../people/people';
import { DueTotals } from '../summary/due-totals';
import { Crew, Crews, crewDueCents } from './crews';

/** One crew: its lead, its due-total (the lead's and the members' due-totals added up, n/a skipped),
 *  its members, and a form to add a member. */
@Component({
  selector: 'app-crew-row',
  imports: [FigPipe],
  host: { '[attr.data-testid]': "'crew-row-' + crew().name", role: 'listitem' },
  template: `
    <h3 [id]="'crew-heading-' + uid">{{ crew().name }}</h3>
    <p>
      Lead <span data-testid="crew-lead">{{ leadName() }}</span>
      · Due total <span data-testid="crew-due-total">{{ dueTotal() | fig }}</span>
    </p>
    <ul [attr.aria-labelledby]="'crew-heading-' + uid">
      @for (m of crew().members; track m.personId) {
        <li data-testid="crew-member-line">{{ m.name }}</li>
      }
    </ul>
    <form (submit)="add($event)" [attr.aria-label]="'Add a member to ' + crew().name">
      <label [for]="'crew-member-select-' + uid">Person</label>
      <select [id]="'crew-member-select-' + uid" data-testid="crew-member-select" [value]="personId()"
        (change)="onPerson($event)">
        <option value="">Choose…</option>
        @for (p of people.list(); track p.id) {
          <option [value]="'' + p.id">{{ p.name }}</option>
        }
      </select>
      <button type="submit" data-testid="crew-member-add" [disabled]="busy()">Add member</button>
      @if (error()) {
        <p role="alert" data-testid="crew-error">{{ error() }}</p>
      }
    </form>
  `,
})
export class CrewRow {
  private static next = 0;
  protected readonly uid = ++CrewRow.next;
  readonly crew = input.required<Crew>();
  protected readonly people = inject(People);
  private readonly crews = inject(Crews);
  private readonly dueTotals = inject(DueTotals).byPerson;
  protected readonly personId = signal('');
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  private readonly session = inject(Session);

  /** The lead as "<name> (<grade in force today>)"; the plain name when the lead is not on the sheet. */
  protected readonly leadName = computed(() => {
    const lead = this.crew().lead;
    if (!lead) return '';
    const p = this.people.list().find((x) => x.id === lead.personId);
    return p ? `${lead.name} (${gradeOn(p, this.session.today())})` : lead.name;
  });

  /** The lead's and the members' due-totals added up, those shown as n/a skipped. */
  protected readonly dueTotal = computed(() => {
    return money(crewDueCents(this.crew(), this.dueTotals()));
  });

  protected onPerson(e: Event): void {
    this.personId.set((e.target as HTMLSelectElement).value);
    this.error.set('');
  }

  protected async add(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const value = this.personId();
    if (!value) {
      this.error.set('Choose a person.');
      return;
    }
    this.busy.set(true);
    try {
      await this.crews.addMember(this.crew().name, Number(value));
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not add the member.'));
    } finally {
      this.busy.set(false);
    }
  }
}
