import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { money } from '../../core/claims';
import { Crew, Crews } from '../../core/crews';
import { Figures } from '../../core/figures';
import { People, nameWithGrade } from '../../core/people';
import { Pools } from '../../core/pools';
import { Session } from '../../core/session';

// The sheet's crews: a form that adds one with its lead, and each crew's lead, members and due-total — the lead's
// and the members' due-totals added up, skipping the ones that are n/a.
@Component({
  selector: 'app-crews-panel',
  template: `
    <section aria-labelledby="crews-heading">
      <h2 id="crews-heading">Crews</h2>
      <form (submit)="submit($event)">
        <label for="crew-form-name">Crew name</label>
        <input
          id="crew-form-name"
          data-testid="crew-form-name"
          [value]="name()"
          (input)="name.set(value($event)); error.set('')"
        />
        <label for="crew-form-lead">Lead</label>
        <select
          id="crew-form-lead"
          data-testid="crew-form-lead"
          (change)="lead.set(value($event)); error.set('')"
        >
          <option value="" [selected]="!lead()">Choose a lead</option>
          @for (o of people.list(); track o.id) {
            <option [value]="o.id" [selected]="lead() === o.id">{{ o.name }}</option>
          }
        </select>
        <button type="submit" data-testid="crew-form-submit">Add crew</button>
        @if (error()) {
          <p role="alert" data-testid="crew-form-error">{{ error() }}</p>
        }
      </form>
      <ul>
        @for (r of rows(); track r.crew.name) {
          <li [attr.data-testid]="'crew-row-' + r.crew.name">
            <strong>{{ r.crew.name }}</strong>
            — lead <span data-testid="crew-lead">{{ r.lead }}</span>
            — due-total <span data-testid="crew-due-total">{{ r.due }}</span>
            <ul aria-label="Members">
              @for (m of r.crew.members; track m.personId) {
                <li data-testid="crew-member-line">{{ m.name }}</li>
              }
            </ul>
            <label [for]="'crew-member-select-' + $index">Member</label>
            <select
              [id]="'crew-member-select-' + $index"
              data-testid="crew-member-select"
              (change)="setChoice(r.crew.name, value($event))"
            >
              <option value="" [selected]="!choices()[r.crew.name]">Choose a person</option>
              @for (o of people.list(); track o.id) {
                <option [value]="o.id" [selected]="choices()[r.crew.name] === o.id">{{ o.name }}</option>
              }
            </select>
            <button type="button" data-testid="crew-member-add" (click)="addMember(r.crew)">Add member</button>
            @if (rowErrors()[r.crew.name]; as err) {
              <p role="alert" data-testid="crew-error">{{ err }}</p>
            }
          </li>
        }
      </ul>
    </section>
  `,
})
export class CrewsPanel {
  protected readonly crews = inject(Crews);
  protected readonly people = inject(People);
  private readonly figures = inject(Figures);
  private readonly session = inject(Session);
  private readonly pools = inject(Pools);
  protected readonly name = signal('');
  protected readonly lead = signal('');
  protected readonly error = signal('');
  protected readonly rowErrors = signal<Record<string, string>>({});
  protected readonly choices = signal<Record<string, string>>({});
  private readonly busy = signal(false);

  /** Each crew with its due-total: the lead's and the members' due-totals added up, n/a skipped. */
  protected readonly rows = computed(() => {
    const dues = this.figures.crewDues();
    const today = this.session.sheet()?.today ?? '';
    const byId = new Map(this.people.list().map((p) => [p.id, p]));
    return this.crews.list().map((crew) => {
      const person = crew.lead ? byId.get(crew.lead.personId) : undefined;
      const lead = person ? nameWithGrade(person, today) : (crew.lead?.name ?? '');
      return { crew, lead, due: money(dues.get(crew.name) ?? 0) };
    });
  });

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected setChoice(crew: string, personId: string): void {
    this.choices.update((c) => ({ ...c, [crew]: personId }));
    this.setRowError(crew, '');
  }

  private setRowError(crew: string, msg: string): void {
    this.rowErrors.update((e) => ({ ...e, [crew]: msg }));
  }

  /** A crew is also a pool: after a crew changes, the sheet's pools are read again (a failed read changes nothing). */
  private async reloadPools(sheetId: string): Promise<void> {
    try {
      const pools = await this.pools.fetch(sheetId, this.session.user() ?? '');
      if (this.session.sheet()?.id === sheetId) this.pools.list.set(pools);
    } catch {
      // the pools stay as they were shown
    }
  }

  private reason(err: unknown): string {
    return err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const name = this.name().trim();
    if (!name) {
      this.error.set('A crew name cannot be blank.');
      return;
    }
    if (!this.lead()) {
      this.error.set('Choose a lead for the crew.');
      return;
    }
    if (this.crews.list().some((c) => c.name === name)) {
      this.error.set(`"${name}" is already a crew on the sheet.`);
      return;
    }
    if (this.pools.list().some((p) => p.name === name)) {
      this.error.set(`"${name}" is already a pool on the sheet.`);
      return;
    }
    this.busy.set(true);
    try {
      await this.crews.add(sheet.id, this.session.user() ?? '', name, this.lead());
      this.name.set('');
      this.lead.set('');
      await this.reloadPools(sheet.id);
    } catch (err) {
      this.error.set(this.reason(err) || 'The crew could not be added.');
    } finally {
      this.busy.set(false);
    }
  }

  protected async addMember(crew: Crew): Promise<void> {
    if (this.busy()) return;
    this.setRowError(crew.name, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const person = this.choices()[crew.name] ?? '';
    if (!person) {
      this.setRowError(crew.name, 'Choose a person.');
      return;
    }
    if (crew.lead && crew.lead.personId === person) {
      this.setRowError(crew.name, `${crew.lead.name} is the lead of the crew "${crew.name}".`);
      return;
    }
    const already = crew.members.find((m) => m.personId === person);
    if (already) {
      this.setRowError(crew.name, `${already.name} is already in the crew "${crew.name}".`);
      return;
    }
    this.busy.set(true);
    try {
      await this.crews.addMember(sheet.id, this.session.user() ?? '', crew.name, person);
      this.choices.update((c) => ({ ...c, [crew.name]: '' }));
      await this.reloadPools(sheet.id);
    } catch (err) {
      this.setRowError(crew.name, this.reason(err) || 'The member could not be added.');
    } finally {
      this.busy.set(false);
    }
  }
}
