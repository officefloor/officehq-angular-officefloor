import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { FigurePipe } from '../../core/figure.pipe';
import { Crew, Person, Session } from '../../core/session';

// The sheet's crews: a name (unique, not blank) and a lead chosen from the people; members are added from the
// crew's row (the lead, or a person already in the crew, is refused). Each crew shows its lead and its due-total:
// the lead's and the members' due-totals added up, n/a skipped (worked out by the server).
@Component({
  imports: [FigurePipe],
  selector: 'app-crews',
  template: `
    <section aria-labelledby="crews-heading">
      <h2 id="crews-heading">Crews</h2>
      <form aria-label="Add a crew" (submit)="add($event)">
        <label for="crew-form-name">Name</label>
        <input id="crew-form-name" data-testid="crew-form-name" [value]="name()"
          (input)="name.set(value($event)); error.set(null)" />
        <label for="crew-form-lead">Lead</label>
        <select id="crew-form-lead" data-testid="crew-form-lead"
          (change)="lead.set(value($event)); error.set(null)">
          <option value="" [selected]="!lead()">Choose…</option>
          @for (person of people(); track person.id) {
            <option [value]="person.id" [selected]="lead() === '' + person.id">{{ person.name }}</option>
          }
        </select>
        <button type="submit" data-testid="crew-form-submit" [disabled]="saving()">Add crew</button>
        @if (error(); as err) {
          <p role="alert" data-testid="crew-form-error">{{ err | figure }}</p>
        }
      </form>
      <ul aria-label="Crews">
        @for (c of crews(); track c.name) {
          <li [attr.data-testid]="'crew-row-' + c.name">
            <span data-testid="crew-name">{{ c.name | figure }}</span>
            — lead <span data-testid="crew-lead">{{ c.lead | figure }}</span>
            — due-total <span data-testid="crew-due-total">{{ c.dueTotal | figure }}</span>
            <ul [attr.aria-label]="'Members of ' + c.name">
              @for (m of c.members; track m.personId) {
                <li data-testid="crew-member-line">{{ m.name | figure }}</li>
              }
            </ul>
            <form [attr.aria-label]="'Add a member to ' + c.name" (submit)="addMember($event, c.name)">
              <label [for]="'crew-member-select-' + $index">Member</label>
              <select [id]="'crew-member-select-' + $index" data-testid="crew-member-select"
                (change)="setMember(c.name, value($event))">
                <option value="" [selected]="!memberOf(c.name)">Choose…</option>
                @for (person of people(); track person.id) {
                  <option [value]="person.id" [selected]="memberOf(c.name) === '' + person.id">{{ person.name }}</option>
                }
              </select>
              <button type="submit" data-testid="crew-member-add" [disabled]="saving()">Add member</button>
              @if (rowErrors()[c.name]; as err) {
                <p role="alert" data-testid="crew-error">{{ err | figure }}</p>
              }
            </form>
          </li>
        } @empty {
          <li>No crews.</li>
        }
      </ul>
    </section>
  `,
})
export class Crews {
  private readonly session = inject(Session);
  readonly sheetId = input.required<string>();
  readonly crews = input.required<Crew[]>();
  readonly people = input.required<Person[]>();

  protected readonly name = signal('');
  protected readonly lead = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly saving = signal(false);
  protected readonly members = signal<Record<string, string>>({});
  protected readonly rowErrors = signal<Record<string, string | null>>({});

  constructor() {
    // a different sheet clears the forms
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.name.set('');
        this.lead.set('');
        this.error.set(null);
        this.members.set({});
        this.rowErrors.set({});
      });
    });
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement | HTMLSelectElement).value;
  }

  protected memberOf(crew: string): string {
    return this.members()[crew] ?? '';
  }

  protected setMember(crew: string, v: string): void {
    this.members.update((m) => ({ ...m, [crew]: v }));
    this.rowErrors.update((r) => ({ ...r, [crew]: null }));
  }

  protected async add(e: Event): Promise<void> {
    e.preventDefault();
    if (this.saving()) return;
    this.error.set(null);
    this.saving.set(true);
    try {
      this.error.set(await this.session.addCrew(this.name(), this.lead()));
    } finally {
      this.saving.set(false);
    }
  }

  protected async addMember(e: Event, crew: string): Promise<void> {
    e.preventDefault();
    if (this.saving()) return;
    this.rowErrors.update((r) => ({ ...r, [crew]: null }));
    this.saving.set(true);
    try {
      const err = await this.session.addCrewMember(crew, this.memberOf(crew));
      this.rowErrors.update((r) => ({ ...r, [crew]: err }));
    } finally {
      this.saving.set(false);
    }
  }
}
