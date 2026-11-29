import { Component, inject, input, signal } from '@angular/core';
import { PeopleStore } from '../people/people-store';
import { Pool, PoolsStore } from './pools-store';

// One pool: its total share and balance, its members with their shares, and a form adding a member.
@Component({
  selector: 'app-pool-row',
  template: `
    @let p = pool();
    <div [attr.data-testid]="'pool-row-' + p.name" class="pool">
      <h3>{{ p.name }}</h3>
      <p>
        Total share <strong data-testid="pool-total-share">{{ p.totalShare }}</strong>
        · Balanced <strong data-testid="pool-balanced">{{ p.balanced ? 'yes' : 'no' }}</strong>
      </p>
      <ul [attr.aria-label]="'Members of ' + p.name">
        @for (m of p.members; track m.personId) {
          <li [attr.data-testid]="'pool-member-' + p.name + '-' + m.personId">
            {{ m.name }} <span data-testid="pool-share">{{ m.share }}</span>%
            @if (m.retired) { (retired) }
            · Cut <span data-testid="pool-cut">{{ m.cut }}</span>
          </li>
        }
      </ul>
      <form (submit)="submit($event)" class="inline" [attr.aria-label]="'Add member to ' + p.name">
        <label [for]="'pool-member-select-' + p.id">Person</label>
        <select
          [id]="'pool-member-select-' + p.id"
          data-testid="pool-member-select"
          (change)="personId.set($any($event.target).value); error.set(null)"
        >
          <option value="" [selected]="personId() === ''">Choose…</option>
          @for (person of people.people(); track person.id) {
            <option [value]="person.id" [selected]="personId() === '' + person.id">{{ person.name }}</option>
          }
        </select>
        <label [for]="'pool-member-share-' + p.id">Share %</label>
        <input
          [id]="'pool-member-share-' + p.id"
          data-testid="pool-member-share"
          size="8"
          [value]="share()"
          (input)="share.set($any($event.target).value); error.set(null)"
        />
        <button type="submit" data-testid="pool-member-add" [disabled]="busy()">Add member</button>
        @if (error(); as err) {
          <p role="alert" class="error" data-testid="pool-error">{{ err }}</p>
        }
      </form>
    </div>
  `,
  styles: `
    .inline { display: flex; gap: 0.5rem; align-items: center; flex-wrap: wrap; }
    .error { color: #b00020; margin: 0; }
    h3 { margin: 0.5rem 0 0; }
  `,
})
export class PoolRow {
  readonly pool = input.required<Pool>();
  protected readonly people = inject(PeopleStore);
  private readonly store = inject(PoolsStore);
  protected readonly personId = signal('');
  protected readonly share = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const personId = Number(this.personId());
    if (!this.personId() || !Number.isInteger(personId)) {
      this.error.set('Choose a person.');
      return;
    }
    this.busy.set(true);
    try {
      await this.store.addMember(this.pool().id, personId, this.share().trim());
      this.share.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : 'The member could not be added.');
    } finally {
      this.busy.set(false);
    }
  }
}
