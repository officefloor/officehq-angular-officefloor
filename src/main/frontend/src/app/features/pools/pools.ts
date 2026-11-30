import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { Session } from '../../core/session';
import { People } from '../people/people.service';
import { Settings } from '../settings/settings.service';
import { Pool, PoolMember, Pools } from './pools.service';

/** A member's key within its pool: the person's id, or pool-<name> for a pool. */
export function memberKey(m: PoolMember): string {
  return m.pool !== null ? `pool-${m.pool}` : `${m.personId}`;
}

const SHARE_PATTERN = /^\d{1,3}(\.\d{1,2})?$/;

function refusal(err: unknown, fallback: string): string {
  return err instanceof HttpErrorResponse && (err.status === 400 || err.status === 403 || err.status === 409)
    && typeof err.error === 'string' && err.error
    ? err.error
    : fallback;
}

/** A non-negative figure with up to two decimals, in hundredths. */
function toHundredths(text: string): bigint {
  const [whole, frac = ''] = text.trim().split('.');
  return BigInt(whole || '0') * 100n + BigInt((frac + '00').slice(0, 2));
}

/** Hundredths written with two decimals. */
function fromHundredths(v: bigint): string {
  const sign = v < 0n ? '-' : '';
  const a = v < 0n ? -v : v;
  return `${sign}${a / 100n}.${(a % 100n).toString().padStart(2, '0')}`;
}

/** n / d (both non-negative, d > 0) rounded half to even. */
function roundHalfEven(n: bigint, d: bigint): bigint {
  const q = n / d;
  const r = (n % d) * 2n;
  if (r > d || (r === d && q % 2n === 1n)) return q + 1n;
  return q;
}

/** One pool: its total share, whether it is balanced, its members with their shares, and adding a member. */
@Component({
  selector: 'app-pool-row',
  template: `
    @let p = pool();
    <h3>{{ p.name }}</h3>
    <p>
      Total share <strong data-testid="pool-total-share">{{ total() }}</strong>
      — balanced <strong data-testid="pool-balanced">{{ total() === '100.00' ? 'yes' : 'no' }}</strong>
    </p>
    <ul [attr.aria-label]="'Members of ' + p.name">
      @for (m of p.members; track key(m)) {
        <li [attr.data-testid]="'pool-member-' + p.name + '-' + key(m)">
          <span data-testid="pool-member-name">{{ m.pool !== null ? 'pool:' + m.pool : nameOf(m.personId, m.name) }}</span>:
          <span data-testid="pool-share">{{ m.share }}</span>%
          — cut <span data-testid="pool-cut">{{ cuts().get(key(m)) ?? '' }}</span>
          @if (m.pool === null && retired(m.personId, m.retired)) {
            <span>(retired, counts as 0.00)</span>
          }
        </li>
      }
    </ul>
    <form (submit)="submit($event)" [attr.aria-label]="'Add a member to ' + p.name">
      <label [for]="'pool-member-select-' + p.name">Member</label>
      <select
        [id]="'pool-member-select-' + p.name"
        data-testid="pool-member-select"
        [value]="personId()"
        (change)="onPerson($event)"
      >
        <option value="">Choose a person or pool</option>
        @for (person of people.list(); track person.id) {
          <option [value]="'' + person.id">{{ person.name }}</option>
        }
        @for (other of allPools(); track other.name) {
          <option [value]="'pool:' + other.name">pool:{{ other.name }}</option>
        }
      </select>
      <label [for]="'pool-member-share-' + p.name">Share %</label>
      <input
        [id]="'pool-member-share-' + p.name"
        data-testid="pool-member-share"
        inputmode="decimal"
        [value]="share()"
        (input)="onShare($event)"
      />
      <button type="submit" data-testid="pool-member-add" [disabled]="busy()">Add member</button>
      @if (error(); as err) {
        <p role="alert" data-testid="pool-error">{{ err }}</p>
      }
    </form>
  `,
})
export class PoolRow {
  readonly pool = input.required<Pool>();
  protected readonly people = inject(People);
  private readonly pools = inject(Pools);
  protected readonly personId = signal('');
  protected readonly share = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  private readonly byId = computed(() => new Map(this.people.list().map((p) => [p.id, p])));

  /** The total of the members' shares, a retired member's counting as 0.00 (two decimals). */
  protected readonly total = computed(() => {
    let cents = 0;
    for (const m of this.pool().members) {
      if (m.pool === null && this.retired(m.personId, m.retired)) continue;
      cents += Math.round(Number(m.share) * 100);
    }
    return (cents / 100).toFixed(2);
  });

  /** Each member's cut of this pool's pot (two decimals), by member key; empty when it has none. */
  readonly cuts = input<Map<string, string>>(new Map());

  protected readonly allPools = computed(() => this.pools.list());

  protected key(m: PoolMember): string {
    return memberKey(m);
  }

  protected nameOf(id: number | null, fallback: string): string {
    return (id !== null ? this.byId().get(id)?.name : undefined) ?? fallback;
  }

  protected retired(id: number | null, fallback: boolean): boolean {
    const person = id !== null ? this.byId().get(id) : undefined;
    return person ? person.retiredFrom !== null : fallback;
  }

  protected onPerson(e: Event): void {
    this.personId.set((e.target as HTMLSelectElement).value);
    this.error.set(null);
  }

  protected onShare(e: Event): void {
    this.share.set((e.target as HTMLInputElement).value);
    this.error.set(null);
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const chosen = this.personId();
    const memberPool = chosen.startsWith('pool:') ? chosen.slice('pool:'.length) : null;
    const id = Number(chosen);
    const share = this.share().trim();
    if (!chosen || (memberPool === null && !Number.isInteger(id))) {
      this.error.set('Choose the person to add to the pool.');
      return;
    }
    if (!SHARE_PATTERN.test(share)) {
      this.error.set('The share must be a percent with up to two decimals.');
      return;
    }
    const value = Number(share);
    if (value <= 0 || value > 100) {
      this.error.set('The share must be more than 0.00 and at most 100.00.');
      return;
    }
    if (memberPool === null && this.pool().members.some((m) => m.personId === id)) {
      this.error.set(`${this.nameOf(id, 'The person')} is already in the pool.`);
      return;
    }
    this.busy.set(true);
    try {
      await this.pools.addMember(this.pool().name, memberPool !== null ? { memberPool } : { personId: id }, share);
      this.share.set('');
    } catch (err: unknown) {
      this.error.set(refusal(err, 'The member could not be added.'));
    } finally {
      this.busy.set(false);
    }
  }
}

/** The sheet's pools: add one by name, and each pool's row. */
@Component({
  selector: 'app-pools',
  imports: [PoolRow],
  template: `
    <section aria-labelledby="pools-heading">
      <h2 id="pools-heading">Pools</h2>
      <form (submit)="submit($event)" aria-label="Add a pool">
        <label for="pool-form-name">Name</label>
        <input id="pool-form-name" data-testid="pool-form-name" [value]="name()" (input)="onName($event)" />
        <button type="submit" data-testid="pool-form-submit" [disabled]="busy()">Add pool</button>
        @if (error(); as err) {
          <p role="alert" data-testid="pool-form-error">{{ err }}</p>
        }
      </form>
      @for (p of pools.list(); track p.name) {
        <app-pool-row [attr.data-testid]="'pool-row-' + p.name" [pool]="p" [cuts]="cuts().get(p.name) ?? noCuts" />
      }
    </section>
  `,
})
export class PoolsSection {
  protected readonly pools = inject(Pools);
  private readonly people = inject(People);
  private readonly settings = inject(Settings);
  protected readonly noCuts = new Map<string, string>();

  /**
   * Each pool's members' cuts (two decimals), by pool name then member key. A pool that is a member of none has
   * the sheet's pot; a pool that is a member of another has its cut in that pool as its pot (none when that pool
   * has no cuts). While a pool is balanced and has a pot, each member's cut is the pot times their share over
   * 100, rounded half to even to the cent; a retired person cuts 0.00. The remainder (the pot less the cuts) goes
   * to the member with the largest share, the earliest added on a tie, so the cuts total exactly the pot.
   */
  protected readonly cuts = computed(() => {
    const pools = this.pools.list();
    const retiredIds = new Set(this.people.list().filter((p) => p.retiredFrom !== null).map((p) => p.id));
    const known = new Set(this.people.list().map((p) => p.id));
    const isRetired = (m: PoolMember): boolean =>
      m.pool === null && (m.personId !== null && known.has(m.personId) ? retiredIds.has(m.personId) : m.retired);
    const byName = new Map(pools.map((p) => [p.name, p]));
    const nested = new Set(pools.flatMap((p) => p.members.filter((m) => m.pool !== null).map((m) => m.pool as string)));
    const out = new Map<string, Map<string, string>>();
    const share = (pool: Pool, pot: bigint | null, depth: number): void => {
      const cuts = new Map<string, string>();
      out.set(pool.name, cuts);
      let total = 0n;
      for (const m of pool.members) if (!isRetired(m)) total += toHundredths(m.share);
      const cents = new Map<string, bigint>();
      if (pot !== null && total === 10000n) {
        let sum = 0n;
        let largest: { key: string; share: bigint } | null = null;
        for (const m of pool.members) {
          const s = isRetired(m) ? 0n : toHundredths(m.share);
          const cut = s === 0n ? 0n : roundHalfEven(pot * s, 10000n);
          cents.set(memberKey(m), cut);
          sum += cut;
          if (s > 0n && (largest === null || s > largest.share)) largest = { key: memberKey(m), share: s };
        }
        if (largest !== null) cents.set(largest.key, (cents.get(largest.key) ?? 0n) + pot - sum);
        for (const [k, c] of cents) cuts.set(k, fromHundredths(c));
      }
      if (depth > pools.length) return;
      for (const m of pool.members) {
        const child = m.pool !== null ? byName.get(m.pool) : undefined;
        if (child) share(child, cents.get(memberKey(m)) ?? null, depth + 1);
      }
    };
    const pot = this.settings.pot();
    for (const p of pools) if (!nested.has(p.name)) share(p, pot === null ? null : toHundredths(pot), 1);
    return out;
  });
  private readonly session = inject(Session);
  protected readonly name = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  constructor() {
    // A newly loaded sheet starts with an empty form.
    effect(() => {
      this.session.loads();
      untracked(() => {
        this.name.set('');
        this.error.set(null);
      });
    });
  }

  protected onName(e: Event): void {
    this.name.set((e.target as HTMLInputElement).value);
    this.error.set(null);
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const name = this.name().trim();
    if (!name) {
      this.error.set('Give the pool a name.');
      return;
    }
    if (this.pools.list().some((p) => p.name.toLowerCase() === name.toLowerCase())) {
      this.error.set(`The sheet already has a pool named ${name}.`);
      return;
    }
    this.busy.set(true);
    try {
      await this.pools.add(name);
      this.name.set('');
    } catch (err: unknown) {
      this.error.set(refusal(err, 'The pool could not be added.'));
    } finally {
      this.busy.set(false);
    }
  }
}
