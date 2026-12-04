import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { Session, errorText } from '../../core/session';
import { Person } from '../people/people-api';
import { Pool, PoolMember, PoolsApi, memberKey } from './pools-api';

const SHARE = /^\d{1,3}(\.\d{1,2})?$/;

/** Hundredths of a share percent written with at most two decimals. */
function toHundredths(share: string): number {
  const [whole, frac = ''] = share.split('.');
  return Number(whole) * 100 + Number((frac + '00').slice(0, 2));
}

function formatHundredths(n: number): string {
  return `${Math.floor(n / 100)}.${String(n % 100).padStart(2, '0')}`;
}

/** Cents of an amount written with at most two decimals. */
function toCents(amount: string): bigint {
  const [whole, frac = ''] = amount.split('.');
  return BigInt(whole) * 100n + BigInt((frac + '00').slice(0, 2));
}

function formatCents(n: bigint): string {
  const neg = n < 0n;
  const a = neg ? -n : n;
  return `${neg ? '-' : ''}${a / 100n}.${String(a % 100n).padStart(2, '0')}`;
}

/** num / den rounded half to even (den > 0, num >= 0). */
function divHalfEven(num: bigint, den: bigint): bigint {
  const q = num / den;
  const twice = (num % den) * 2n;
  if (twice > den || (twice === den && q % 2n === 1n)) return q + 1n;
  return q;
}

/** A retired person cuts nothing and counts toward no total; a pool member never retires. */
function isRetiredMember(m: PoolMember, retired: ReadonlySet<number>): boolean {
  return m.personId !== null && retired.has(m.personId);
}

/**
 * Each member's cut of the pot in cents, by member key: the pot times their share / 100, rounded half to even;
 * a retired member cuts 0; the remainder goes to the (non-retired) member with the largest share, the earliest
 * added on a tie, so the cuts total exactly the pot.
 */
function cutsOf(pool: Pool, potCents: bigint, retired: ReadonlySet<number>): Map<string, bigint> {
  const cuts = new Map<string, bigint>();
  let sum = 0n;
  let top: { id: string; share: number } | null = null;
  for (const m of pool.members) {
    const key = memberKey(m);
    if (isRetiredMember(m, retired)) {
      cuts.set(key, 0n);
      continue;
    }
    const share = toHundredths(m.share);
    const cut = divHalfEven(potCents * BigInt(share), 10000n);
    cuts.set(key, cut);
    sum += cut;
    if (top === null || share > top.share) top = { id: key, share };
  }
  if (top !== null) cuts.set(top.id, (cuts.get(top.id) ?? 0n) + potCents - sum);
  return cuts;
}

interface PoolView {
  pool: Pool;
  total: string;
  balanced: boolean;
  /**
   * Each member's cut (two decimals) by member key; empty when the pool is unbalanced or has no pot (a pool that is
   * a member of another has as its pot its cut there; one that is a member of none has the sheet's pot).
   */
  cuts: Map<string, string>;
}

// The sheet's pools: a form to add one; each pool's members, total share and whether it is balanced,
// and an entry on its row to add a member.
@Component({
  selector: 'app-pools',
  template: `
    <section aria-labelledby="pools-heading">
      <h2 id="pools-heading">Pools</h2>
      <form data-testid="pool-form" (submit)="submit($event)">
        <label for="pool-form-name">Pool name</label>
        <input
          id="pool-form-name"
          data-testid="pool-form-name"
          [value]="name()"
          (input)="name.set(asValue($event)); error.set(null)"
        />
        <button type="submit" data-testid="pool-form-submit">Add pool</button>
        @if (error(); as err) {
          <p role="alert" data-testid="pool-form-error">{{ err }}</p>
        }
      </form>
      <ul data-testid="pool-list">
        @for (v of views(); track v.pool.name) {
          <li [attr.data-testid]="'pool-row-' + v.pool.name">
            <strong>{{ v.pool.name }}</strong>
            — total share <span data-testid="pool-total-share">{{ v.total }}</span>,
            balanced <span data-testid="pool-balanced">{{ v.balanced ? 'yes' : 'no' }}</span>
            <ul>
              @for (m of v.pool.members; track key(m)) {
                <li [attr.data-testid]="'pool-member-' + v.pool.name + '-' + key(m)">
                  {{ m.pool !== null ? 'pool ' + m.pool : nameOf(m.personId, m.name) }}:
                  <span data-testid="pool-share">{{ m.share }}</span>%,
                  cut <span data-testid="pool-cut">{{ v.cuts.get(key(m)) ?? '' }}</span>
                  @if (isRetired(m.personId)) {
                    (retired)
                  }
                </li>
              }
            </ul>
            <form (submit)="addMember($event, v.pool.name)">
              <label [attr.for]="'pool-member-select-' + $index">Member</label>
              <select
                [id]="'pool-member-select-' + $index"
                data-testid="pool-member-select"
                (change)="setDraft(v.pool.name, { member: asValue($event) })"
              >
                <option value="" [selected]="draft(v.pool.name).member === ''">Choose a person or pool</option>
                @for (p of people(); track p.id) {
                  <option [value]="'' + p.id" [selected]="draft(v.pool.name).member === '' + p.id">{{ p.name }}</option>
                }
                @for (o of pools.list(); track o.name) {
                  <option [value]="'pool:' + o.name" [selected]="draft(v.pool.name).member === 'pool:' + o.name">{{ 'pool:' + o.name }}</option>
                }
              </select>
              <label [attr.for]="'pool-member-share-' + $index">Share %</label>
              <input
                [id]="'pool-member-share-' + $index"
                data-testid="pool-member-share"
                inputmode="decimal"
                [value]="draft(v.pool.name).share"
                (input)="setDraft(v.pool.name, { share: asValue($event) })"
              />
              <button type="submit" data-testid="pool-member-add">Add member</button>
              @if (rowError()?.pool === v.pool.name) {
                <p role="alert" data-testid="pool-error">{{ rowError()?.text }}</p>
              }
            </form>
          </li>
        }
      </ul>
    </section>
  `,
})
export class Pools {
  private readonly session = inject(Session);
  protected readonly pools = inject(PoolsApi);
  readonly people = input<readonly Person[]>([]);

  protected readonly name = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly rowError = signal<{ pool: string; text: string } | null>(null);
  private readonly drafts = signal<Record<string, { member: string; share: string }>>({});
  private busy = false;
  private memberBusy = false;

  private readonly retiredIds = computed(
    () => new Set(this.people().filter((p) => p.retiredFrom !== null).map((p) => p.id)),
  );

  protected readonly views = computed<PoolView[]>(() => {
    const retired = this.retiredIds();
    const pot = this.session.pot();
    const list = this.pools.list();
    const parent = new Map<string, Pool>();
    for (const p of list) for (const m of p.members) if (m.pool !== null) parent.set(m.pool, p);
    const totalOf = (pool: Pool) =>
      pool.members.reduce((s, m) => s + (isRetiredMember(m, retired) ? 0 : toHundredths(m.share)), 0);
    const cutsMemo = new Map<string, Map<string, bigint> | null>();
    // a pool's cuts in cents; null when it is unbalanced or has no pot
    const cutsFor = (pool: Pool, depth: number): Map<string, bigint> | null => {
      if (cutsMemo.has(pool.name)) return cutsMemo.get(pool.name) ?? null;
      let potCents: bigint | null = null;
      const above = parent.get(pool.name);
      if (above === undefined) potCents = pot === null ? null : toCents(pot);
      else if (depth < 10) potCents = cutsFor(above, depth + 1)?.get(`pool-${pool.name}`) ?? null;
      const cuts = totalOf(pool) === 10000 && potCents !== null ? cutsOf(pool, potCents, retired) : null;
      cutsMemo.set(pool.name, cuts);
      return cuts;
    };
    return list.map((pool) => {
      const total = totalOf(pool);
      const cuts = new Map<string, string>();
      for (const [key, c] of cutsFor(pool, 0) ?? []) cuts.set(key, formatCents(c));
      return { pool, total: formatHundredths(total), balanced: total === 10000, cuts };
    });
  });

  constructor() {
    effect(() => {
      this.session.loads();
      this.session.sheetId();
      this.error.set(null);
      this.rowError.set(null);
      this.drafts.set({});
    });
  }

  protected asValue(event: Event): string {
    return (event.target as HTMLInputElement | HTMLSelectElement).value;
  }

  protected draft(pool: string): { member: string; share: string } {
    return this.drafts()[pool] ?? { member: '', share: '' };
  }

  protected setDraft(pool: string, change: Partial<{ member: string; share: string }>): void {
    this.drafts.update((d) => ({ ...d, [pool]: { ...this.draft(pool), ...change } }));
    if (this.rowError()?.pool === pool) this.rowError.set(null);
  }

  protected nameOf(id: number | null, fallback: string): string {
    return this.people().find((p) => p.id === id)?.name ?? fallback;
  }

  protected isRetired(id: number | null): boolean {
    return id !== null && this.retiredIds().has(id);
  }

  protected key(m: PoolMember): string {
    return memberKey(m);
  }

  /** The pools above (and including) the given one, nearest first. */
  private chainUp(pool: string): string[] {
    const list = this.pools.list();
    const out: string[] = [];
    for (let p: string | undefined = pool; p !== undefined && out.length <= 10; ) {
      out.push(p);
      const name: string = p;
      p = list.find((o) => o.members.some((m) => m.pool === name))?.name;
    }
    return out;
  }

  /** How many pools deep the chain below the given one runs, itself counted. */
  private height(pool: string, guard = 0): number {
    const p = this.pools.list().find((o) => o.name === pool);
    if (!p || guard > 10) return 1;
    return 1 + Math.max(0, ...p.members.filter((m) => m.pool !== null).map((m) => this.height(m.pool as string, guard + 1)));
  }

  /** Why a pool may not become a member of another; null: it may. */
  private poolRefusal(pool: string, member: string): string | null {
    const list = this.pools.list();
    if (!list.some((p) => p.name === member)) return `There is no pool "${member}".`;
    if (member === pool) return 'A pool cannot be a member of itself.';
    const parent = list.find((p) => p.members.some((m) => m.pool === member));
    if (parent) return `Pool "${member}" is already a member of pool "${parent.name}".`;
    const up = this.chainUp(pool);
    if (up.includes(member)) return `Pool "${pool}" cannot contain itself through pool "${member}".`;
    if (up.length + this.height(member) > 3) return 'A chain of pools is at most 3 deep.';
    return null;
  }

  protected submit(event: Event): void {
    event.preventDefault();
    if (this.busy) return;
    this.error.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.error.set('Load a sheet first.');
      return;
    }
    const name = this.name().trim();
    if (!name) {
      this.error.set('Enter a pool name.');
      return;
    }
    if (this.pools.list().some((p) => p.name === name)) {
      this.error.set(`"${name}" is already a pool.`);
      return;
    }
    this.busy = true;
    this.pools.add(sheet, name).subscribe({
      next: () => (this.busy = false),
      error: (e: unknown) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        this.error.set(errorText(e));
      },
    });
  }

  protected addMember(event: Event, pool: string): void {
    event.preventDefault();
    if (this.memberBusy) return;
    this.rowError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) return;
    const d = this.draft(pool);
    const fail = (text: string) => this.rowError.set({ pool, text });
    const memberPool = d.member.startsWith('pool:') ? d.member.slice('pool:'.length) : null;
    const personId = Number(d.member);
    if (memberPool === null && (!d.member || !this.people().some((p) => p.id === personId))) {
      fail('Choose a person or a pool.');
      return;
    }
    const share = d.share.trim();
    if (!SHARE.test(share)) {
      fail('Enter the share as a percent with at most two decimals.');
      return;
    }
    const h = toHundredths(share);
    if (h <= 0 || h > 10000) {
      fail('A share is more than 0.00 and at most 100.00.');
      return;
    }
    if (memberPool !== null) {
      const refusal = this.poolRefusal(pool, memberPool);
      if (refusal !== null) {
        fail(refusal);
        return;
      }
    } else {
      const current = this.pools.list().find((p) => p.name === pool);
      if (current?.members.some((m) => m.personId === personId)) {
        fail(`${this.nameOf(personId, '')} is already in pool "${pool}".`);
        return;
      }
    }
    this.memberBusy = true;
    const member = memberPool !== null ? { memberPool } : { personId };
    this.pools.addMember(sheet, pool, member, share).subscribe({
      next: () => (this.memberBusy = false),
      error: (e: unknown) => {
        this.memberBusy = false;
        if (this.session.sheetId() !== sheet) return;
        fail(errorText(e));
      },
    });
  }
}
