import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, input, signal } from '@angular/core';
import { Session } from '../../core/session';
import { SheetService } from '../../core/sheet.service';
import { Person } from '../../core/people.service';
import { toCents } from '../../core/claims.service';
import { POOL_OPTION, PoolsService, SHARE_PATTERN, memberKey } from '../../core/pools.service';
import type { PoolView } from './pools';

function messageOf(e: unknown): string | null {
  return e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
}

// One pool: its total share, whether it is balanced, its members with their shares, and a form to add a member.
@Component({
  selector: 'app-pool-row',
  template: `
    @let v = view();
    <article [attr.data-testid]="'pool-row-' + v.pool.name" [attr.aria-label]="'Pool ' + v.pool.name">
      <h3>{{ v.pool.name }}</h3>
      <p>
        Total share: <strong data-testid="pool-total-share">{{ v.total }}</strong>
        · Balanced: <strong data-testid="pool-balanced">{{ v.balanced ? 'yes' : 'no' }}</strong>
      </p>
      <ul [attr.aria-label]="'Members of ' + v.pool.name">
        @for (m of v.pool.members; track key(m)) {
          <li [attr.data-testid]="'pool-member-' + v.pool.name + '-' + key(m)">
            <span data-testid="pool-member-name">{{ m.pool ? 'Pool ' + m.name : m.name }}</span>:
            <span data-testid="pool-share">{{ m.share }}</span>%
            · Cut: <span data-testid="pool-cut">{{ v.cuts[key(m)] ?? '' }}</span>
            @for (pc of v.periodCuts ?? []; track pc.period) {
              · {{ pc.period }}: <span [attr.data-testid]="'pool-cut-' + pc.period">{{ pc.cuts[key(m)] ?? '' }}</span>
            }
          </li>
        }
      </ul>
      @if (v.pool.crew) {
        <p>A crew: its lead and members share it equally. Change its members on the crew.</p>
      } @else {
      <form (submit)="add($event)" [attr.aria-label]="'Add a member to ' + v.pool.name">
        <label [for]="id('member')">Member</label>
        <select [id]="id('member')" data-testid="pool-member-select" [value]="personId()"
          (change)="personId.set(value($event)); error.set(null)">
          <option value="">Choose a person or pool</option>
          @for (p of people(); track p.id) {
            <option [value]="p.id">{{ p.name }}</option>
          }
          @for (name of poolNames(); track name) {
            <option [value]="'pool:' + name">pool:{{ name }}</option>
          }
        </select>
        <label [for]="id('share')">Share %</label>
        <input [id]="id('share')" data-testid="pool-member-share" inputmode="decimal" [value]="share()"
          (input)="share.set(value($event)); error.set(null)" />
        <label [for]="id('from')">From</label>
        <input [id]="id('from')" type="date" data-testid="pool-member-from" [value]="from()"
          (input)="from.set(value($event)); error.set(null)" />
        <label [for]="id('to')">To</label>
        <input [id]="id('to')" type="date" data-testid="pool-member-to" [value]="to()"
          (input)="to.set(value($event)); error.set(null)" />
        <button type="submit" data-testid="pool-member-add">Add member</button>
        @if (error(); as err) {
          <p role="alert" data-testid="pool-error">{{ err }}</p>
        }
      </form>
      }
    </article>
  `,
})
export class PoolRow {
  private readonly sheets = inject(SheetService);
  private readonly session = inject(Session);
  private readonly service = inject(PoolsService);

  readonly view = input.required<PoolView>();
  readonly people = input<Person[]>([]);
  /** The sheet's pool names, to choose a pool as a member. */
  readonly poolNames = input<string[]>([]);

  protected readonly key = memberKey;

  protected readonly personId = signal('');
  protected readonly share = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal<string | null>(null);
  private busy = false;

  protected id(field: string): string {
    return `pool-${field}-${this.view().pool.name.replace(/[^A-Za-z0-9_-]/g, '_')}`;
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
    const pool = this.view().pool;
    if (!sheet || !user) {
      this.error.set('Load a sheet first.');
      return;
    }
    const chosen = this.personId();
    if (!chosen) {
      this.error.set('Choose a person or pool.');
      return;
    }
    const memberPool = chosen.startsWith(POOL_OPTION) ? chosen.slice(POOL_OPTION.length) : '';
    const personId = memberPool ? '' : chosen;
    if (memberPool ? pool.members.some((m) => m.pool === memberPool) : pool.members.some((m) => !m.pool && m.personId === personId)) {
      this.error.set(memberPool ? 'That pool is already in the pool.' : 'That person is already in the pool.');
      return;
    }
    const share = this.share().trim();
    if (!SHARE_PATTERN.test(share)) {
      this.error.set('The share must be a percent with at most two decimals.');
      return;
    }
    const cents = toCents(share);
    if (cents <= 0 || cents > 10000) {
      this.error.set('The share must be more than 0.00 and at most 100.00.');
      return;
    }
    const from = this.from().trim();
    const to = this.to().trim();
    if (from && to && to < from) {
      this.error.set('The to-date cannot be before the from-date.');
      return;
    }
    this.busy = true;
    try {
      await this.service.addMember(sheet.id, user, pool.name, personId, share, memberPool, from, to);
      this.share.set('');
      this.from.set('');
      this.to.set('');
    } catch (e) {
      this.error.set(messageOf(e) ?? 'The member could not be added.');
    } finally {
      this.busy = false;
    }
  }
}
