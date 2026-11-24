import { Component, inject, input, signal } from '@angular/core';
import { errorMessage } from '../../core/session';
import { People } from '../people/people';
import { Pool, Pools } from './pools';

/** One pool: its total share and whether it is balanced, its members each with their share, and a
 *  form to add a member (a person and a share). */
@Component({
  selector: 'app-pool-row',
  host: { '[attr.data-testid]': "'pool-row-' + pool().name", role: 'listitem' },
  template: `
    <h3 [id]="'pool-heading-' + uid">{{ pool().name }}</h3>
    <p>
      Total share <span data-testid="pool-total-share">{{ pool().totalShare }}</span>
      · Balanced <span data-testid="pool-balanced">{{ pool().balanced ? 'yes' : 'no' }}</span>
    </p>
    <ul [attr.aria-labelledby]="'pool-heading-' + uid">
      @for (m of pool().members; track m.personId) {
        <li [attr.data-testid]="'pool-member-' + pool().name + '-' + m.personId">
          {{ m.name }} <span data-testid="pool-share">{{ m.share }}</span>%
          @if (m.retired) { (retired, counts 0.00) }
          · Cut <span data-testid="pool-cut">{{ m.cut }}</span>
        </li>
      }
    </ul>
    <form (submit)="add($event)" [attr.aria-label]="'Add a member to ' + pool().name">
      <label [for]="'pool-member-select-' + uid">Person</label>
      <select [id]="'pool-member-select-' + uid" data-testid="pool-member-select" [value]="personId()"
        (change)="onPerson($event)">
        <option value="">Choose…</option>
        @for (p of people.list(); track p.id) {
          <option [value]="'' + p.id">{{ p.name }}</option>
        }
      </select>
      <label [for]="'pool-member-share-' + uid">Share %</label>
      <input [id]="'pool-member-share-' + uid" data-testid="pool-member-share" inputmode="decimal"
        [value]="share()" (input)="onShare($event)" />
      <button type="submit" data-testid="pool-member-add" [disabled]="busy()">Add member</button>
      @if (error()) {
        <p role="alert" data-testid="pool-error">{{ error() }}</p>
      }
    </form>
  `,
})
export class PoolRow {
  private static next = 0;
  protected readonly uid = ++PoolRow.next;
  readonly pool = input.required<Pool>();
  protected readonly people = inject(People);
  private readonly pools = inject(Pools);
  protected readonly personId = signal('');
  protected readonly share = signal('');
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  protected onPerson(e: Event): void {
    this.personId.set((e.target as HTMLSelectElement).value);
    this.error.set('');
  }

  protected onShare(e: Event): void {
    this.share.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async add(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const id = this.personId() ? Number(this.personId()) : null;
    if (id === null) {
      this.error.set('Choose a person.');
      return;
    }
    this.busy.set(true);
    try {
      await this.pools.addMember(this.pool().name, id, this.share().trim());
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not add the member.'));
    } finally {
      this.busy.set(false);
    }
  }
}
