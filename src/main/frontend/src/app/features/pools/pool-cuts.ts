import { Injectable, computed, inject } from '@angular/core';
import { Session } from '../../core/session';
import { HoldFrom, heldOn } from '../people/grades';
import { People } from '../people/people.service';
import { Settings } from '../settings/settings.service';
import { Pool, PoolMember, Pools, inForce } from './pools.service';

/** A member's key within its pool: the person's id, or pool-<name> for a pool. */
export function memberKey(m: PoolMember): string {
  return m.pool !== null ? `pool-${m.pool}` : `${m.personId}`;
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

/** A person as the cuts need them: their retirement date (null when not retired) and their holds. */
export interface CutPerson {
  id: number;
  retiredFrom: string | null;
  holds?: readonly HoldFrom[] | null;
}

/**
 * Each pool's members' cuts (two decimals), by pool name then member key, for the pools, people and pot given,
 * with the day given as the sheet's today (see {@link PoolCuts.byPool}).
 */
export function cutsOf(
  pools: readonly Pool[],
  people: readonly CutPerson[],
  pot: string | null,
  today: string | null,
): Map<string, Map<string, string>> {
  const retiredIds = new Set(people.filter((p) => p.retiredFrom !== null).map((p) => p.id));
  const known = new Set(people.map((p) => p.id));
  const isRetired = (m: PoolMember): boolean =>
    m.pool === null && (m.personId !== null && known.has(m.personId) ? retiredIds.has(m.personId) : m.retired);
  const heldIds = new Set(
    people
      .filter((p) => today !== null && heldOn(p.holds ?? [], today))
      .map((p) => p.id),
  );
  const isHeld = (m: PoolMember): boolean => m.pool === null && m.personId !== null && heldIds.has(m.personId);
  const byName = new Map(pools.map((p) => [p.name, p]));
  const nested = new Set(pools.flatMap((p) => p.members.filter((m) => m.pool !== null).map((m) => m.pool as string)));
  const out = new Map<string, Map<string, string>>();
  const share = (pool: Pool, pot: bigint | null, depth: number): void => {
    const cuts = new Map<string, string>();
    out.set(pool.name, cuts);
    // a member whose dates do not include the sheet's today is left out entirely: no share, no cut
    const members = pool.members.filter((m) => inForce(m, today));
    let total = 0n;
    for (const m of members) total += toHundredths(m.share);
    // a pool whose every member is retired has no cuts
    const allRetired = members.length > 0 && members.every(isRetired);
    const cents = new Map<string, bigint>();
    if (pot !== null && total === 10000n && !allRetired) {
      let sum = 0n;
      let smallest: { key: string; cut: bigint } | null = null;
      let lastWithShare: string | null = null;
      const cutShare = (m: PoolMember): bigint => (isRetired(m) || isHeld(m) ? 0n : toHundredths(m.share));
      let cutTotal = 0n;
      for (const m of members) cutTotal += cutShare(m);
      for (const m of members) {
        const s = cutShare(m);
        const cut = s === 0n ? 0n : roundHalfEven(pot * s, cutTotal);
        cents.set(memberKey(m), cut);
        sum += cut;
        if (s > 0n) lastWithShare = memberKey(m);
        if (cut > 0n && (smallest === null || cut <= smallest.cut)) smallest = { key: memberKey(m), cut };
      }
      const to = smallest?.key ?? lastWithShare;
      if (to !== null) cents.set(to, (cents.get(to) ?? 0n) + pot - sum);
      for (const [k, c] of cents) cuts.set(k, fromHundredths(c));
    }
    if (depth > pools.length) return;
    for (const m of members) {
      const child = m.pool !== null ? byName.get(m.pool) : undefined;
      if (child) share(child, cents.get(memberKey(m)) ?? null, depth + 1);
    }
  };
  for (const p of pools) if (!nested.has(p.name)) share(p, pot === null ? null : toHundredths(pot), 1);
  return out;
}

/** The cuts of the sheet's pools, and each person's and the sheet's cut totals. */
@Injectable({ providedIn: 'root' })
export class PoolCuts {
  private readonly pools = inject(Pools);
  private readonly people = inject(People);
  private readonly settings = inject(Settings);
  private readonly session = inject(Session);

  /**
   * Each pool's members' cuts (two decimals), by pool name then member key. A pool that is a member of none has
   * the sheet's pot; a pool that is a member of another has its cut in that pool as its pot (none when that pool
   * has no cuts). While a pool is balanced and has a pot, each member's cut is the pot times their share over
   * the shares of the members with a cut, rounded half to even to the cent; a retired person, and a person with a
   * hold in force on the sheet's today, cuts 0.00 (their share spread over the others in proportion to theirs,
   * though it still counts towards the pool's total share; a pool whose every member is retired has no cuts), and a member whose dates do not include the sheet's today has no cut at all. The remainder (the pot less the cuts) goes to the member with
   * the smallest non-zero cut, the latest added on a tie (a member with no cut gets none); when no member's cut is
   * non-zero it goes to the last member with a share, so the cuts total exactly the pot (when no member has a
   * share, each shows 0.00).
   */
  readonly byPool = computed(() =>
    cutsOf(this.pools.list(), this.people.list(), this.settings.pot(), this.session.figureToday() ?? null),
  );

  /** Each person's cut total in hundredths, by person id: their cuts across every pool, a pool with no cuts adding nothing. */
  private readonly personCents = computed(() => {
    const out = new Map<number, bigint>();
    for (const cuts of this.byPool().values()) {
      for (const [k, v] of cuts) {
        if (k.startsWith('pool-')) continue;
        const id = Number(k);
        out.set(id, (out.get(id) ?? 0n) + toHundredths(v));
      }
    }
    return out;
  });

  /** A person's cut total (two decimals). */
  personTotal(id: number): string {
    return fromHundredths(this.personCents().get(id) ?? 0n);
  }

  /** The sheet's cut total (two decimals): everyone's cut totals added up, trimmed (the single highest and
   *  lowest left out when three or more people have one). */
  readonly sheetTotal = computed(() => {
    const cuts = this.personCents();
    const figures = this.people.list().map((p) => cuts.get(p.id) ?? 0n);
    let sum = 0n;
    for (const c of figures) sum += c;
    if (figures.length >= 3) {
      let max = figures[0];
      let min = figures[0];
      for (const c of figures) {
        if (c > max) max = c;
        if (c < min) min = c;
      }
      sum -= max + min;
    }
    return fromHundredths(sum);
  });
}
