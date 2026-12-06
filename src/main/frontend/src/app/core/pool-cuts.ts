import { Injectable, computed, inject } from '@angular/core';
import { Claims } from './claims';
import { People } from './people';
import { Pool, PoolMember, Pools } from './pools';
import { Settings } from './settings';

/** A share percent with at most two decimals, as hundredths; null when it is not one. */
export function shareCents(share: string): number | null {
  const m = /^(\d{1,3})(?:\.(\d{1,2}))?$/.exec(share.trim());
  if (!m) return null;
  return Number(m[1]) * 100 + Number((m[2] ?? '').padEnd(2, '0'));
}

/** Cents as money with two decimals. */
export function bigMoney(c: bigint): string {
  const neg = c < 0n;
  const a = neg ? -c : c;
  return `${neg ? '-' : ''}${a / 100n}.${String(a % 100n).padStart(2, '0')}`;
}

/** The pot (cents) times a share divided by the shares with a cut (both hundredths of a percent), in cents rounded half to even. */
function cutOf(pot: bigint, share: number, of: number): bigint {
  const d = BigInt(of);
  const n = pot * BigInt(share);
  let q = n / d;
  const r2 = (n % d) * 2n;
  if (r2 > d || (r2 === d && q % 2n === 1n)) q += 1n;
  return q;
}

/** The sum of people's figures, leaving out the single highest and the single lowest when there are three or more. */
export function trimmedBigSum(figures: bigint[]): bigint {
  let sum = 0n;
  for (const f of figures) sum += f;
  if (figures.length < 3) return sum;
  let hi = figures[0];
  let lo = figures[0];
  for (const f of figures) {
    if (f > hi) hi = f;
    if (f < lo) lo = f;
  }
  return sum - hi - lo;
}

/** A member's key: the person's id, or "pool:<name>" for a member pool. */
export function memberKey(m: PoolMember): string {
  return m.memberPool !== null ? `pool:${m.memberPool}` : (m.personId ?? '');
}

/** A person member who is retired (a member pool never is). */
export function isRetired(m: PoolMember, retired: Set<string>): boolean {
  return m.personId !== null && retired.has(m.personId);
}

/** Whether a membership's dates include the day (yyyy-mm-dd); an undated end is open. With no day, it is in force. */
export function inForce(m: PoolMember, today: string): boolean {
  if (!today) return true;
  return (!m.from || m.from <= today) && (!m.to || today <= m.to);
}

/** A pool with only the members whose dates include the day: the others are left out entirely. */
function current(pool: Pool, today: string): Pool {
  return { ...pool, members: pool.members.filter((m) => inForce(m, today)) };
}

/**
 * Each member's cut of the pot, by member key: the pot times their share divided by the shares of the members with a
 * cut, rounded half to even (a retired member, and a member on hold on the sheet's today, is left out and cuts 0.00,
 * their share spread over the others in proportion to their shares), with the remainder going to the member with the
 * smallest non-zero cut (the latest added on a tie; a pool with no non-zero cut gives it to the last member with a
 * share) so the cuts total exactly the pot. When every member is
 * retired there are no cuts; when no member has a cut otherwise (all held, or held and retired), each is 0.00.
 */
function cuts(pool: Pool, pot: bigint, retired: Set<string>, held: Set<string>): Record<string, bigint> {
  const out: Record<string, bigint> = {};
  if (pool.members.length > 0 && pool.members.every((m) => isRetired(m, retired))) return out;
  const shareOf = (m: PoolMember): number =>
    isRetired(m, retired) || (m.personId !== null && held.has(m.personId)) ? 0 : (shareCents(m.share) ?? 0);
  const of = pool.members.reduce((s, m) => s + shareOf(m), 0);
  let total = 0n;
  let smallest: { id: string; cut: bigint } | null = null;
  let lastShared: string | null = null;
  for (const m of pool.members) {
    const key = memberKey(m);
    const share = shareOf(m);
    const cut = share === 0 ? 0n : cutOf(pot, share, of);
    out[key] = cut;
    total += cut;
    if (share > 0) lastShared = key;
    if (cut !== 0n && (smallest === null || cut <= smallest.cut)) smallest = { id: key, cut };
  }
  const to = smallest?.id ?? lastShared;
  if (to !== null) out[to] += pot - total;
  return out;
}

/**
 * Each pool's member cuts in cents, by member key, on a day (none when the pool is unbalanced or there is no pot),
 * with only the members whose dates include the day. A pool that is a member of another has no pot of its own: its
 * pot is its cut in the pool above.
 */
export function cutsByPool(
  all: Pool[],
  today: string,
  sheetPot: number | null,
  retired: Set<string>,
  held: Set<string>,
): Map<string, Record<string, bigint>> {
  const list = all.map((pool) => current(pool, today));
  const totals = new Map(list.map((pool) => [pool.name, pool.members.reduce((s, m) => s + (shareCents(m.share) ?? 0), 0)]));
  const byName = new Map(list.map((p) => [p.name, p]));
  const cutsOf = new Map<string, Record<string, bigint>>();
  const walk = (pool: Pool, pot: bigint | null, seen: Set<string>): void => {
    if (seen.has(pool.name)) return;
    seen.add(pool.name);
    const c = totals.get(pool.name) === 10000 && pot !== null ? cuts(pool, pot, retired, held) : {};
    cutsOf.set(pool.name, c);
    for (const m of pool.members) {
      const sub = m.memberPool !== null ? byName.get(m.memberPool) : undefined;
      if (sub) walk(sub, c[memberKey(m)] ?? null, seen);
    }
  };
  // a pool that is a member of another (whether or not in force today) never takes the sheet's pot
  const inner = new Set(all.flatMap((p) => p.members.filter((m) => m.memberPool !== null).map((m) => m.memberPool)));
  const seen = new Set<string>();
  for (const pool of list) {
    if (!inner.has(pool.name)) walk(pool, sheetPot === null ? null : BigInt(sheetPot), seen);
  }
  return cutsOf;
}

/** The sheet's pools' total shares and each member's cut of the pot, and each person's and the sheet's cut total. */
@Injectable({ providedIn: 'root' })
export class PoolCuts {
  private readonly pools = inject(Pools);
  private readonly people = inject(People);
  private readonly settings = inject(Settings);
  private readonly claims = inject(Claims);

  private readonly retired = computed(
    () => new Set(this.people.list().filter((p) => p.retired).map((p) => p.id)),
  );

  /** The people with a hold in force on the sheet's today (a hold whose dates include today): they get no cut. */
  private readonly held = computed(() => {
    const today = this.claims.today();
    return new Set(
      this.people
        .list()
        .filter((p) => !!today && p.holds.some((h) => h.from <= today && (!h.to || today <= h.to)))
        .map((p) => p.id),
    );
  });

  /** The sheet's pools with only the members whose dates include the sheet's today. */
  private readonly current = computed(() => {
    const today = this.claims.today();
    return this.pools.list().map((pool) => current(pool, today));
  });

  /**
   * Each pool's total share in hundredths of a percent (a retired member's share counts as given; a member whose
   * dates do not include the sheet's today is left out).
   */
  readonly totals = computed(
    () =>
      new Map(this.current().map((pool) => [pool.name, pool.members.reduce((s, m) => s + (shareCents(m.share) ?? 0), 0)])),
  );

  /**
   * Each pool's member cuts in cents, by member key (none when the pool is unbalanced or there is no pot). A pool
   * that is a member of another has no pot of its own: its pot is its cut in the pool above.
   */
  readonly byPool = computed(() =>
    cutsByPool(this.pools.list(), this.claims.today(), this.settings.potCents(), this.retired(), this.held()),
  );

  /** Each person's cut total in cents: their cuts across every pool they are a member of (a pool showing none adds nothing). */
  readonly byPerson = computed(() => {
    const out = new Map<string, bigint>();
    for (const pool of this.current()) {
      const c = this.byPool().get(pool.name) ?? {};
      for (const m of pool.members) {
        if (m.personId === null) continue;
        const cut = c[memberKey(m)];
        if (cut !== undefined) out.set(m.personId, (out.get(m.personId) ?? 0n) + cut);
      }
    }
    return out;
  });

  /** Each person's cut total in cents, by person id: 0 for a person with no cut. */
  readonly everyPerson = computed(() => {
    const cuts = this.byPerson();
    return this.people.list().map((p) => cuts.get(p.id) ?? 0n);
  });

  /**
   * The sheet's cut total in cents: everyone's cut total added up, leaving out the single highest and lowest
   * person's when three or more people (see trimmedSum).
   */
  readonly sheetTotal = computed(() => trimmedBigSum(this.everyPerson()));

  /** The sheet's cut total as money. */
  readonly sheetTotalMoney = computed(() => bigMoney(this.sheetTotal()));

  /** A person's cut total as money. */
  personTotal(id: string): string {
    return bigMoney(this.byPerson().get(id) ?? 0n);
  }
}
