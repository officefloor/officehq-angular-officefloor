import { Component, inject, input, signal } from '@angular/core';
import { PeopleStore } from '../people/people-store';
import { MemberChoice, Pool, PoolMember, PoolsStore } from './pools-store';
import { FigurePipe } from '../../core/figure';
import { Session } from '../../core/session';

// One pool: its total share and balance, its members with their shares, and a form adding a member.
@Component({
  selector: 'app-pool-row',
  imports: [FigurePipe],
  template: `
    @let p = pool();
    <div [attr.data-testid]="'pool-row-' + p.name" class="pool">
      <h3>{{ p.name }}</h3>
      <p>
        Total share <strong data-testid="pool-total-share">{{ (p.totalShare) | figure: figLocale() }}</strong>
        · Balanced <strong data-testid="pool-balanced">{{ p.balanced ? 'yes' : 'no' }}</strong>
      </p>
      <ul [attr.aria-label]="'Members of ' + p.name">
        @for (m of p.members; track memberKey(m)) {
          <li [attr.data-testid]="'pool-member-' + p.name + '-' + memberKey(m)">
            @if (m.memberPoolId !== null) { Pool }
            {{ m.name }} <span data-testid="pool-share">{{ (m.share) | figure: figLocale() }}</span>%
            @if (m.retired) { (retired) }
            @if (m.from || m.to) { · {{ m.from || '…' }} to {{ m.to || '…' }} }
            @if (!m.current) { (not current) }
            · Cut <span data-testid="pool-cut">{{ (m.cut) | figure: figLocale() }}</span>
            @for (pc of m.periods; track pc.period) {
              · {{ pc.period }} <span [attr.data-testid]="'pool-cut-' + pc.period">{{ (pc.cut) | figure: figLocale() }}</span>
            }
          </li>
        }
      </ul>
      @if (!p.crew) {
      <form (submit)="submit($event)" class="inline" [attr.aria-label]="'Add member to ' + p.name">
        <label [for]="'pool-member-select-' + p.id">Person or pool</label>
        <select
          [id]="'pool-member-select-' + p.id"
          data-testid="pool-member-select"
          (change)="choice.set($any($event.target).value); error.set(null)"
        >
          <option value="" [selected]="choice() === ''">Choose…</option>
          @for (person of people.people(); track person.id) {
            <option [value]="person.id" [selected]="choice() === '' + person.id">{{ person.name }}</option>
          }
          @for (other of store.pools(); track other.id) {
            @if (!other.crew) {
            <option [value]="'pool:' + other.id" [selected]="choice() === 'pool:' + other.id">pool:{{ other.name }}</option>
            }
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
        <label [for]="'pool-member-from-' + p.id">From</label>
        <input
          [id]="'pool-member-from-' + p.id"
          data-testid="pool-member-from"
          type="text"
          size="10"
          placeholder="yyyy-mm-dd"
          [value]="from()"
          (input)="from.set($any($event.target).value); error.set(null)"
        />
        <label [for]="'pool-member-to-' + p.id">To</label>
        <input
          [id]="'pool-member-to-' + p.id"
          data-testid="pool-member-to"
          type="text"
          size="10"
          placeholder="yyyy-mm-dd"
          [value]="to()"
          (input)="to.set($any($event.target).value); error.set(null)"
        />
        <button type="submit" data-testid="pool-member-add" [disabled]="busy()">Add member</button>
        @if (error(); as err) {
          <p role="alert" class="error" data-testid="pool-error">{{ err }}</p>
        }
      </form>
      }
    </div>
  `,
  styles: `
    .inline { display: flex; gap: 0.5rem; align-items: center; flex-wrap: wrap; }
    .error { color: #b00020; margin: 0; }
    h3 { margin: 0.5rem 0 0; }
  `,
})
export class PoolRow {
  /** The signed-in user\'s locale: how figures are shown. */
  protected readonly figLocale = inject(Session).locale;
  readonly pool = input.required<Pool>();
  protected readonly people = inject(PeopleStore);
  protected readonly store = inject(PoolsStore);
  /** The chosen member: a person's id, or pool:<pool id>. */
  protected readonly choice = signal('');
  protected readonly share = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const choice = this.choice();
    const isPool = choice.startsWith('pool:');
    const id = Number(isPool ? choice.slice(5) : choice);
    if (!choice || !Number.isInteger(id) || id <= 0) {
      this.error.set('Choose a person or a pool.');
      return;
    }
    const member: MemberChoice = isPool ? { memberPoolId: id } : { personId: id };
    this.busy.set(true);
    try {
      await this.store.addMember(this.pool().id, member, this.share().trim(), {
        from: this.from().trim(),
        to: this.to().trim(),
      });
      this.share.set('');
      this.from.set('');
      this.to.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : 'The member could not be added.');
    } finally {
      this.busy.set(false);
    }
  }

  /** A member's key in its data-testid: the person's id, or pool-<name> for a member pool. */
  protected memberKey(m: PoolMember): string {
    return m.memberPoolId !== null ? 'pool-' + m.name : String(m.personId);
  }
}
