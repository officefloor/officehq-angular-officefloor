import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, input, output, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { dueText } from '../claims/claims';

/** A person as the crews need them. */
export interface CrewPerson {
  id: number;
  name: string;
}

interface Crew {
  id: number;
  name: string;
  leadId: number;
  memberIds: number[];
}

/** A crew's lead and due-total in cents, as the crew's row shows it. */
export interface CrewTotal {
  leadId: number;
  cents: number;
}

interface CrewView {
  crew: Crew;
  lead: string;
  members: { id: number; name: string }[];
  dueTotal: string;
  cents: number;
}

function errorText(err: unknown, fallback: string): string {
  return err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== '' ? err.error : fallback;
}

// The sheet's crews: each has a lead and members (people); its due-total is theirs added up (n/a skipped).
// Each crew is also a pool under its name (the pools show it).
@Component({
  selector: 'app-crews',
  template: `
    <section aria-labelledby="crews-heading">
      <h2 id="crews-heading">Crews</h2>
      <form aria-label="Add a crew" (submit)="submit($event)">
        <label for="crew-form-name">Crew name</label>
        <input id="crew-form-name" data-testid="crew-form-name" [value]="name()"
          (input)="name.set(inputValue($event)); error.set(null)" />
        <label for="crew-form-lead">Lead</label>
        <select id="crew-form-lead" data-testid="crew-form-lead"
          (change)="lead.set(inputValue($event)); error.set(null)">
          <option value="" [selected]="lead() === ''">Choose a lead</option>
          @for (p of people(); track p.id) {
            <option [value]="p.id" [selected]="lead() === '' + p.id">{{ p.name }}</option>
          }
        </select>
        <button type="submit" data-testid="crew-form-submit" [disabled]="busy()">Add crew</button>
        @if (error(); as err) {
          <p role="alert" data-testid="crew-form-error">{{ err }}</p>
        }
      </form>
      <ul aria-label="Crews">
        @for (v of views(); track v.crew.id) {
          <li [attr.data-testid]="'crew-row-' + v.crew.name">
            <strong>{{ v.crew.name }}</strong>
            — lead <span data-testid="crew-lead">{{ v.lead }}</span>
            — due total <span data-testid="crew-due-total">{{ v.dueTotal }}</span>
            <ul [attr.aria-label]="'Members of ' + v.crew.name">
              @for (m of v.members; track m.id) {
                <li data-testid="crew-member-line">{{ m.name }}</li>
              }
            </ul>
            <label [attr.for]="'crew-member-select-' + v.crew.id">Member</label>
            <select [id]="'crew-member-select-' + v.crew.id" data-testid="crew-member-select"
              (change)="setChoice(v.crew.id, inputValue($event))">
              <option value="" [selected]="(choices().get(v.crew.id) ?? '') === ''">Choose a person</option>
              @for (p of people(); track p.id) {
                <option [value]="p.id" [selected]="choices().get(v.crew.id) === '' + p.id">{{ p.name }}</option>
              }
            </select>
            <button type="button" data-testid="crew-member-add" [disabled]="adding() === v.crew.id"
              (click)="addMember(v.crew)">Add member</button>
            @if (memberError(); as err) {
              @if (err.id === v.crew.id) {
                <p role="alert" data-testid="crew-error">{{ err.message }}</p>
              }
            }
          </li>
        }
      </ul>
    </section>
  `,
})
export class Crews {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  /** The people on the sheet. */
  readonly people = input<CrewPerson[]>([]);
  /** Each person's due-total in cents (null: n/a), by person id. */
  readonly dues = input<Map<number, number | null>>(new Map());
  /** Each person's name as the screen shows it ("<name> (<grade today>)"), by person id. */
  readonly labels = input<Map<number, string>>(new Map());

  protected readonly crews = signal<Crew[]>([]);
  protected readonly name = signal('');
  /** The lead chosen in the form (a person id; blank: none). */
  protected readonly lead = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  /** The person chosen on each crew's row, by crew id (blank: none). */
  protected readonly choices = signal<Map<number, string>>(new Map());
  /** The crew a member is being added to. */
  protected readonly adding = signal<number | null>(null);
  /** The refusal of the last member added to a crew, shown on that crew's row. */
  protected readonly memberError = signal<{ id: number; message: string } | null>(null);
  private fetches = 0;
  /** Each crew's lead and due-total, emitted whenever they change. */
  readonly totals = output<CrewTotal[]>();
  /** Emitted once a crew or a crew member is added (a crew is also a pool). */
  readonly changed = output<void>();

  /** Each crew's lead, members and due-total: the lead's and the members' due-totals added up, n/a skipped. */
  protected readonly views = computed<CrewView[]>(() => {
    const names = new Map(this.people().map((p) => [p.id, p.name]));
    const dues = this.dues();
    return this.crews().map((crew) => {
      let total = 0;
      for (const id of [crew.leadId, ...crew.memberIds]) total += dues.get(id) ?? 0;
      return {
        crew,
        lead: this.labels().get(crew.leadId) ?? names.get(crew.leadId) ?? '',
        members: crew.memberIds.map((id) => ({ id, name: names.get(id) ?? '' })),
        dueTotal: dueText(total),
        cents: total,
      };
    });
  });

  constructor() {
    effect(() => {
      const totals = this.views().map((v) => ({ leadId: v.crew.leadId, cents: v.cents }));
      untracked(() => this.totals.emit(totals));
    });
    effect(() => {
      const sheet = this.session.sheet();
      this.session.loads();
      untracked(() => {
        this.crews.set([]);
        this.memberError.set(null);
        if (sheet !== null) void this.session.track(this.fetch(sheet));
      });
    });
    // Re-read the crews when the people change (a merge moves a person's crews to another).
    effect(() => {
      this.people();
      untracked(() => {
        const sheet = this.session.sheet();
        if (sheet !== null) void this.session.track(this.fetch(sheet));
      });
    });
  }

  private url(sheet: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}/crews`;
  }

  private async fetch(sheet: string): Promise<void> {
    const n = ++this.fetches;
    try {
      const res = await firstValueFrom(this.http.get<Crew[]>(this.url(sheet)));
      if (n === this.fetches && this.session.sheet() === sheet) this.crews.set(res ?? []);
    } catch {
      // stays as it is; the next load re-reads it
    }
  }

  protected inputValue(e: Event): string {
    return (e.target as HTMLInputElement | HTMLSelectElement).value;
  }

  protected setChoice(crewId: number, value: string): void {
    this.choices.update((m) => new Map(m).set(crewId, value));
    if (this.memberError()?.id === crewId) this.memberError.set(null);
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.error.set('Load a sheet first.');
      return;
    }
    const name = this.name().trim();
    if (name === '') {
      this.error.set('Enter a crew name.');
      return;
    }
    if (this.lead() === '') {
      this.error.set('Choose a lead.');
      return;
    }
    this.busy.set(true);
    try {
      const res = await firstValueFrom(
        this.http.post<Crew[]>(this.url(sheet), { by, name, leadId: Number(this.lead()) }),
      );
      this.fetches++;
      if (this.session.sheet() === sheet) this.crews.set(res ?? []);
      this.name.set('');
      this.lead.set('');
      this.changed.emit();
    } catch (err) {
      this.error.set(errorText(err, 'The crew could not be added.'));
    } finally {
      this.busy.set(false);
    }
  }

  protected async addMember(crew: Crew): Promise<void> {
    if (this.adding() !== null) return;
    this.memberError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.memberError.set({ id: crew.id, message: 'Load a sheet first.' });
      return;
    }
    const choice = this.choices().get(crew.id) ?? '';
    if (choice === '') {
      this.memberError.set({ id: crew.id, message: 'Choose a person.' });
      return;
    }
    this.adding.set(crew.id);
    try {
      const res = await firstValueFrom(
        this.http.post<Crew[]>(`${this.url(sheet)}/${crew.id}/members`, { by, personId: Number(choice) }),
      );
      this.fetches++;
      if (this.session.sheet() === sheet) this.crews.set(res ?? []);
      this.choices.update((m) => new Map(m).set(crew.id, ''));
      this.changed.emit();
    } catch (err) {
      this.memberError.set({ id: crew.id, message: errorText(err, 'The member could not be added.') });
    } finally {
      this.adding.set(null);
    }
  }
}
