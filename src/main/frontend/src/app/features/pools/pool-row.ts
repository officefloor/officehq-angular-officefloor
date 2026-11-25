import { FigPipe } from '../../core/locale';
import { Component, computed, inject, input, signal } from '@angular/core';
import { errorMessage } from '../../core/session';
import { People } from '../people/people';
import { Pool, PoolMember, Pools } from './pools';

/** One pool: its total share and whether it is balanced, its members each with their share, and a
 *  form to add a member (a person, or another pool as pool:<name>, a share, and optional from/to dates). */
@Component({
  selector: 'app-pool-row',
  imports: [FigPipe],
  host: { '[attr.data-testid]': "'pool-row-' + pool().name", role: 'listitem' },
  template: `
    <h3 [id]="'pool-heading-' + uid">{{ pool().name }}</h3>
    <p>
      Total share <span data-testid="pool-total-share">{{ (pool().totalShare) | fig }}</span>
      · Balanced <span data-testid="pool-balanced">{{ pool().balanced ? 'yes' : 'no' }}</span>
    </p>
    <ul [attr.aria-labelledby]="'pool-heading-' + uid">
      @for (m of pool().members; track memberKey(m)) {
        <li [attr.data-testid]="'pool-member-' + pool().name + '-' + memberKey(m)">
          @if (m.pool !== null) { Pool }
          {{ m.name }} <span data-testid="pool-share">{{ (m.share) | fig }}</span>%
          @if (m.retired) { (retired, share spread over the others) }
          @if (m.from || m.to) { · {{ m.from ?? '…' }} to {{ m.to ?? '…' }} }
          @if (!m.current) { (not current, left out) }
          · Cut <span data-testid="pool-cut">{{ (m.cut) | fig }}</span>
          @for (pc of m.periodCuts ?? []; track pc.period) {
            · {{ pc.period }} <span [attr.data-testid]="'pool-cut-' + pc.period">{{ (pc.cut) | fig }}</span>
          }
        </li>
      }
    </ul>
    @if (pool().crew) {
      <p>A crew: its lead and members share equally.</p>
    } @else {
    <form (submit)="add($event)" [attr.aria-label]="'Add a member to ' + pool().name">
      <label [for]="'pool-member-select-' + uid">Person or pool</label>
      <select [id]="'pool-member-select-' + uid" data-testid="pool-member-select" [value]="personId()"
        (change)="onPerson($event)">
        <option value="">Choose…</option>
        @for (p of people.list(); track p.id) {
          <option [value]="'' + p.id">{{ p.name }}</option>
        }
        @for (o of otherPools(); track o.name) {
          <option [value]="'pool:' + o.name">{{ 'pool:' + o.name }}</option>
        }
      </select>
      <label [for]="'pool-member-share-' + uid">Share %</label>
      <input [id]="'pool-member-share-' + uid" data-testid="pool-member-share" inputmode="decimal"
        [value]="share()" (input)="onShare($event)" />
      <label [for]="'pool-member-from-' + uid">From</label>
      <input [id]="'pool-member-from-' + uid" data-testid="pool-member-from" type="date"
        [value]="from()" (input)="onFrom($event)" />
      <label [for]="'pool-member-to-' + uid">To</label>
      <input [id]="'pool-member-to-' + uid" data-testid="pool-member-to" type="date"
        [value]="to()" (input)="onTo($event)" />
      <button type="submit" data-testid="pool-member-add" [disabled]="busy()">Add member</button>
      @if (error()) {
        <p role="alert" data-testid="pool-error">{{ error() }}</p>
      }
    </form>
    }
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
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal('');
  protected readonly busy = signal(false);
  protected readonly otherPools = computed(() => this.pools.list().filter((p) => !p.crew && p.name !== this.pool().name));

  /** A member's key in its data-testid: the person's id, or pool-<name> for a member pool. */
  protected memberKey(m: PoolMember): string {
    return m.pool !== null ? 'pool-' + m.pool : '' + m.personId;
  }

  protected onPerson(e: Event): void {
    this.personId.set((e.target as HTMLSelectElement).value);
    this.error.set('');
  }

  protected onShare(e: Event): void {
    this.share.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected onFrom(e: Event): void {
    this.from.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected onTo(e: Event): void {
    this.to.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async add(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const value = this.personId();
    if (!value) {
      this.error.set('Choose a person or a pool.');
      return;
    }
    const member = value.startsWith('pool:') ? { pool: value.slice(5) } : { personId: Number(value) };
    this.busy.set(true);
    try {
      await this.pools.addMember(this.pool().name, member, this.share().trim(), this.from(), this.to());
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not add the member.'));
    } finally {
      this.busy.set(false);
    }
  }
}
