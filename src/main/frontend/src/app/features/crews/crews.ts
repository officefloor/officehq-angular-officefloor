import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { Session } from '../../core/session';
import { SheetService } from '../../core/sheet.service';
import { Person } from '../../core/people.service';
import { formatCents, toCents } from '../../core/claims.service';
import { Crew, CrewsService } from '../../core/crews.service';
import { CrewRow } from './crew-row';
import { PoolsService } from '../../core/pools.service';

function messageOf(e: unknown): string | null {
  return e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
}

/** A crew's due-total: its lead's and members' due-totals added up, a person with none (n/a) skipped. */
export function crewDueTotal(crew: Crew, due: ReadonlyMap<string, string>): string {
  let cents = 0;
  for (const p of [crew.lead, ...crew.members]) {
    const d = due.get(p.personId);
    if (d !== undefined && d !== 'n/a') cents += toCents(d);
  }
  return formatCents(cents);
}

// The sheet's crews: a form to add one (a name and a lead), and each crew with its lead, due-total and members.
@Component({
  selector: 'app-crews',
  imports: [CrewRow],
  template: `
    <section aria-labelledby="crew-heading">
      <h2 id="crew-heading">Crews</h2>
      <form (submit)="add($event)" aria-labelledby="crew-heading">
        <label for="crew-form-name">Crew name</label>
        <input id="crew-form-name" data-testid="crew-form-name" [value]="name()"
          (input)="name.set(value($event)); error.set(null)" />
        <label for="crew-form-lead">Lead</label>
        <select id="crew-form-lead" data-testid="crew-form-lead" [value]="leadId()"
          (change)="leadId.set(value($event)); error.set(null)">
          <option value="">Choose a person</option>
          @for (p of people(); track p.id) {
            <option [value]="p.id">{{ p.name }}</option>
          }
        </select>
        <button type="submit" data-testid="crew-form-submit">Add crew</button>
        @if (error(); as err) {
          <p role="alert" data-testid="crew-form-error">{{ err }}</p>
        }
      </form>
      @for (c of service.crews(); track c.name) {
        <app-crew-row [crew]="c" [people]="people()" [dueTotal]="totals().get(c.name) ?? '0.00'" />
      }
    </section>
  `,
})
export class Crews {
  private readonly sheets = inject(SheetService);
  protected readonly service = inject(CrewsService);
  private readonly pools = inject(PoolsService);
  private readonly session = inject(Session);

  /** The sheet's people, to choose leads and members from. */
  readonly people = input<Person[]>([]);
  /** Each person's due-total as shown, by person id; a person without one is n/a. */
  readonly due = input<ReadonlyMap<string, string>>(new Map());

  protected readonly name = signal('');
  protected readonly leadId = signal('');
  protected readonly error = signal<string | null>(null);
  private busy = false;

  protected readonly totals = computed(() => {
    const out = new Map<string, string>();
    for (const c of this.service.crews()) out.set(c.name, crewDueTotal(c, this.due()));
    return out;
  });

  constructor() {
    effect(() => {
      const sheet = this.sheets.current();
      this.error.set(null);
      if (sheet) {
        this.service.reload(sheet.id).catch(() => this.error.set('The crews could not be loaded.'));
      }
    });
  }

  protected value(event: Event): string {
    return (event.target as HTMLInputElement | HTMLSelectElement).value;
  }

  protected async add(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.error.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.error.set('Load a sheet first.');
      return;
    }
    const name = this.name().trim();
    if (!name) {
      this.error.set('A crew needs a name.');
      return;
    }
    if (this.service.crews().some((c) => c.name === name)) {
      this.error.set(`There is already a crew ${name}.`);
      return;
    }
    if (this.pools.pools().some((p) => !p.crew && p.name === name)) {
      this.error.set(`There is already a pool ${name}.`);
      return;
    }
    const leadId = this.leadId();
    if (!leadId) {
      this.error.set('Choose a lead.');
      return;
    }
    this.busy = true;
    try {
      await this.service.add(sheet.id, user, name, leadId);
      this.name.set('');
    } catch (e) {
      this.error.set(messageOf(e) ?? 'The crew could not be added.');
    } finally {
      this.busy = false;
    }
  }
}
