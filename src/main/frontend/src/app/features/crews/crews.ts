import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { CrewDto, PersonDto, SheetStore } from '../../core/sheet-store';

/** The reason a 400 gave, or `fallback`. */
function reasonOf(err: unknown, fallback: string): string {
  const reason =
    err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' ? err.error : '';
  return reason || fallback;
}

// One crew's row: its lead, due-total and members, and a form that adds a person to it.
@Component({
  selector: 'app-crew-row',
  template: `
    <h3 data-testid="crew-name">{{ crew().name }}</h3>
    <p>
      Lead: <span data-testid="crew-lead">{{ crew().lead }}</span>
      · Due-total: <span data-testid="crew-due-total">{{ crew().dueTotal }}</span>
    </p>
    <ul [attr.aria-label]="'Members of ' + crew().name">
      @for (m of crew().members; track m.personId) {
        <li data-testid="crew-member-line">{{ m.name }}</li>
      } @empty {
        <li>No members.</li>
      }
    </ul>
    <form (submit)="add($event)" [attr.aria-label]="'Add member to ' + crew().name">
      <label [for]="selectId">Person</label>
      <select [id]="selectId" data-testid="crew-member-select" [value]="personId()" (change)="onPerson($event)">
        <option value="">Choose a person</option>
        @for (p of people(); track p.id) {
          <option [value]="'' + p.id" [selected]="'' + p.id === personId()">{{ p.name }}</option>
        }
      </select>
      <button type="submit" data-testid="crew-member-add">Add member</button>
      @if (error()) {
        <p role="alert" data-testid="crew-error">{{ error() }}</p>
      }
    </form>
  `,
})
export class CrewRow {
  private readonly sheets = inject(SheetStore);
  readonly crew = input.required<CrewDto>();
  readonly people = input.required<PersonDto[]>();
  protected readonly personId = signal('');
  protected readonly error = signal('');
  private static next = 0;
  protected readonly selectId = `crew-member-select-${++CrewRow.next}`;
  private busy = false;

  protected onPerson(e: Event): void {
    this.personId.set((e.target as HTMLSelectElement).value);
    this.error.set('');
  }

  protected async add(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy) return;
    this.busy = true;
    try {
      this.error.set('');
      const crew = this.crew();
      const id = Number(this.personId());
      if (!this.personId() || !Number.isFinite(id)) {
        this.error.set('Choose the person to add to the crew.');
        return;
      }
      if (crew.leadId === id) {
        this.error.set(`That person leads crew "${crew.name}".`);
        return;
      }
      if (crew.members.some((m) => m.personId === id)) {
        this.error.set(`That person is already in crew "${crew.name}".`);
        return;
      }
      try {
        await this.sheets.addCrewMember(crew.name, id);
        this.personId.set('');
      } catch (err) {
        this.error.set(reasonOf(err, 'The member could not be added to the crew.'));
      }
    } finally {
      this.busy = false;
    }
  }
}

// The sheet's crews, each in its own row, and a form that adds a crew with a lead.
@Component({
  selector: 'app-crews',
  imports: [CrewRow],
  template: `
    <section aria-label="Crews">
      <h2>Crews</h2>
      @for (c of crews(); track c.name) {
        <app-crew-row [attr.data-testid]="'crew-row-' + c.name" [crew]="c" [people]="people()" />
      } @empty {
        <p>No crews.</p>
      }
      <form (submit)="add($event)" aria-label="Add crew">
        <label for="crew-form-name">Crew name</label>
        <input id="crew-form-name" data-testid="crew-form-name" [value]="name()" (input)="onName($event)" />
        <label for="crew-form-lead">Lead</label>
        <select id="crew-form-lead" data-testid="crew-form-lead" [value]="leadId()" (change)="onLead($event)">
          <option value="">Choose the lead</option>
          @for (p of people(); track p.id) {
            <option [value]="'' + p.id" [selected]="'' + p.id === leadId()">{{ p.name }}</option>
          }
        </select>
        <button type="submit" data-testid="crew-form-submit">Add crew</button>
        @if (error()) {
          <p role="alert" data-testid="crew-form-error">{{ error() }}</p>
        }
      </form>
    </section>
  `,
})
export class Crews {
  private readonly sheets = inject(SheetStore);
  protected readonly crews = computed(() => this.sheets.current()?.crews ?? []);
  protected readonly people = computed(() => this.sheets.current()?.people ?? []);
  protected readonly name = signal('');
  protected readonly leadId = signal('');
  protected readonly error = signal('');
  private readonly sheetId = computed(() => this.sheets.current()?.id ?? '');
  private busy = false;

  constructor() {
    // A different sheet empties the form.
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.name.set('');
        this.leadId.set('');
        this.error.set('');
      });
    });
  }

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
    if (this.busy) return;
    this.busy = true;
    try {
      this.error.set('');
      const name = this.name().trim();
      const id = Number(this.leadId());
      if (!name) {
        this.error.set('Give the crew a name.');
        return;
      }
      if (this.crews().some((c) => c.name === name)) {
        this.error.set(`There is already a crew named "${name}".`);
        return;
      }
      if ((this.sheets.current()?.pools ?? []).some((p) => p.name === name)) {
        this.error.set(`There is already a pool named "${name}".`);
        return;
      }
      if (!this.leadId() || !Number.isFinite(id)) {
        this.error.set("Choose the crew's lead.");
        return;
      }
      try {
        await this.sheets.addCrew(name, id);
        this.name.set('');
        this.leadId.set('');
      } catch (err) {
        this.error.set(reasonOf(err, 'The crew could not be added.'));
      }
    } finally {
      this.busy = false;
    }
  }
}
