import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { Session, errorText } from '../../core/session';
import { formatCents } from '../claims/claims-api';
import { Person } from '../people/people-api';
import { Crew, CrewsApi, crewDueCents } from './crews-api';
import { PoolsApi } from '../pools/pools-api';
import { gradeOn } from '../rates/rates-api';

interface CrewView {
  crew: Crew;
  lead: string;
  dueTotal: string;
}

// The sheet's crews: a form to add one (name and lead); each crew's lead, members and due-total (the lead's and
// the members' due-totals added up, n/a skipped), and an entry on its row to add a member.
@Component({
  selector: 'app-crews',
  template: `
    <section aria-labelledby="crews-heading">
      <h2 id="crews-heading">Crews</h2>
      <form data-testid="crew-form" (submit)="submit($event)">
        <label for="crew-form-name">Crew name</label>
        <input
          id="crew-form-name"
          data-testid="crew-form-name"
          [value]="name()"
          (input)="name.set(asValue($event)); error.set(null)"
        />
        <label for="crew-form-lead">Lead</label>
        <select id="crew-form-lead" data-testid="crew-form-lead" (change)="lead.set(asValue($event)); error.set(null)">
          <option value="" [selected]="lead() === ''">Choose a lead</option>
          @for (p of people(); track p.id) {
            <option [value]="'' + p.id" [selected]="lead() === '' + p.id">{{ p.name }}</option>
          }
        </select>
        <button type="submit" data-testid="crew-form-submit">Add crew</button>
        @if (error(); as err) {
          <p role="alert" data-testid="crew-form-error">{{ err }}</p>
        }
      </form>
      <ul data-testid="crew-list">
        @for (v of views(); track v.crew.name) {
          <li [attr.data-testid]="'crew-row-' + v.crew.name">
            <strong>{{ v.crew.name }}</strong>
            — lead <span data-testid="crew-lead">{{ v.lead }}</span>,
            due-total <span data-testid="crew-due-total">{{ v.dueTotal }}</span>
            <ul>
              @for (m of v.crew.members; track m.personId) {
                <li data-testid="crew-member-line">{{ nameOf(m.personId, m.name) }}</li>
              }
            </ul>
            <form (submit)="addMember($event, v.crew.name)">
              <label [attr.for]="'crew-member-select-' + $index">Member</label>
              <select
                [id]="'crew-member-select-' + $index"
                data-testid="crew-member-select"
                (change)="setDraft(v.crew.name, asValue($event))"
              >
                <option value="" [selected]="draft(v.crew.name) === ''">Choose a person</option>
                @for (p of people(); track p.id) {
                  <option [value]="'' + p.id" [selected]="draft(v.crew.name) === '' + p.id">{{ p.name }}</option>
                }
              </select>
              <button type="submit" data-testid="crew-member-add">Add member</button>
              @if (rowError()?.crew === v.crew.name) {
                <p role="alert" data-testid="crew-error">{{ rowError()?.text }}</p>
              }
            </form>
          </li>
        }
      </ul>
    </section>
  `,
})
export class Crews {
  private readonly session = inject(Session);
  protected readonly crews = inject(CrewsApi);
  private readonly pools = inject(PoolsApi);
  readonly people = input<readonly Person[]>([]);
  /** Each person's due-total in cents (held to the cap); null when n/a. */
  readonly dueCents = input<ReadonlyMap<number, number | null>>(new Map());

  protected readonly name = signal('');
  protected readonly lead = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly rowError = signal<{ crew: string; text: string } | null>(null);
  private readonly drafts = signal<Record<string, string>>({});
  private busy = false;
  private memberBusy = false;

  protected readonly views = computed<CrewView[]>(() => {
    const due = this.dueCents();
    return this.crews.list().map((crew) => ({
      crew,
      lead: crew.leadId === null ? '' : this.leadOf(crew.leadId, crew.lead),
      dueTotal: formatCents(crewDueCents(crew, due)),
    }));
  });

  constructor() {
    effect(() => {
      this.session.loads();
      this.session.sheetId();
      this.error.set(null);
      this.rowError.set(null);
      this.drafts.set({});
    });
  }

  protected asValue(event: Event): string {
    return (event.target as HTMLInputElement | HTMLSelectElement).value;
  }

  protected draft(crew: string): string {
    return this.drafts()[crew] ?? '';
  }

  protected setDraft(crew: string, member: string): void {
    this.drafts.update((d) => ({ ...d, [crew]: member }));
    if (this.rowError()?.crew === crew) this.rowError.set(null);
  }

  /** The lead as the screen shows a person: their name and the grade in force on the sheet's today. */
  private leadOf(id: number, fallback: string): string {
    const p = this.people().find((x) => x.id === id);
    if (!p) return fallback;
    const grade = gradeOn(p.grades ?? [], this.session.today()) ?? p.grade;
    return `${p.name} (${grade})`;
  }

  protected nameOf(id: number, fallback: string): string {
    return this.people().find((p) => p.id === id)?.name ?? fallback;
  }

  protected submit(event: Event): void {
    event.preventDefault();
    if (this.busy) return;
    this.error.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.error.set('Load a sheet first.');
      return;
    }
    const name = this.name().trim();
    if (!name) {
      this.error.set('Enter a crew name.');
      return;
    }
    if (this.crews.list().some((c) => c.name === name)) {
      this.error.set(`"${name}" is already a crew.`);
      return;
    }
    if (this.pools.list().some((p) => p.name === name && !p.crew)) {
      this.error.set(`"${name}" is already a pool.`);
      return;
    }
    const leadId = Number(this.lead());
    if (!this.lead() || !this.people().some((p) => p.id === leadId)) {
      this.error.set('Choose a lead.');
      return;
    }
    this.busy = true;
    this.crews.add(sheet, name, leadId).subscribe({
      next: () => (this.busy = false),
      error: (e: unknown) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        this.error.set(errorText(e));
      },
    });
  }

  protected addMember(event: Event, crew: string): void {
    event.preventDefault();
    if (this.memberBusy) return;
    this.rowError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) return;
    const fail = (text: string) => this.rowError.set({ crew, text });
    const d = this.draft(crew);
    const personId = Number(d);
    if (!d || !this.people().some((p) => p.id === personId)) {
      fail('Choose a person.');
      return;
    }
    const current = this.crews.list().find((c) => c.name === crew);
    if (current?.leadId === personId) {
      fail(`${this.nameOf(personId, '')} leads crew "${crew}".`);
      return;
    }
    if (current?.members.some((m) => m.personId === personId)) {
      fail(`${this.nameOf(personId, '')} is already in crew "${crew}".`);
      return;
    }
    this.memberBusy = true;
    this.crews.addMember(sheet, crew, personId).subscribe({
      next: () => (this.memberBusy = false),
      error: (e: unknown) => {
        this.memberBusy = false;
        if (this.session.sheetId() !== sheet) return;
        fail(errorText(e));
      },
    });
  }
}
