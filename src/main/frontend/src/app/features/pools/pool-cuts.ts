import { Pool, PoolMember, memberKey } from './pools-api';

/** Hundredths of a share percent written with at most two decimals. */
export function toHundredths(share: string): number {
  const [whole, frac = ''] = share.split('.');
  return Number(whole) * 100 + Number((frac + '00').slice(0, 2));
}

/** Cents of an amount written with at most two decimals. */
function toCents(amount: string): bigint {
  const [whole, frac = ''] = amount.split('.');
  return BigInt(whole) * 100n + BigInt((frac + '00').slice(0, 2));
}

export function formatCents(n: bigint): string {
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
export function isRetiredMember(m: PoolMember, retired: ReadonlySet<number>): boolean {
  return m.personId !== null && retired.has(m.personId);
}

/** A pool's total share in hundredths of a percent, retired members left out. */
export function totalShareOf(pool: Pool, retired: ReadonlySet<number>): number {
  return pool.members.reduce((s, m) => s + (isRetiredMember(m, retired) ? 0 : toHundredths(m.share)), 0);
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

/**
 * Each pool's cuts in cents by member key, by pool name; null when the pool is unbalanced or has no pot (a pool
 * that is a member of another has as its pot its cut there; one that is a member of none has the sheet's pot).
 */
export function poolCuts(
  list: readonly Pool[],
  pot: string | null,
  retired: ReadonlySet<number>,
): Map<string, Map<string, bigint> | null> {
  const parent = new Map<string, Pool>();
  for (const p of list) for (const m of p.members) if (m.pool !== null) parent.set(m.pool, p);
  const memo = new Map<string, Map<string, bigint> | null>();
  const cutsFor = (pool: Pool, depth: number): Map<string, bigint> | null => {
    if (memo.has(pool.name)) return memo.get(pool.name) ?? null;
    let potCents: bigint | null = null;
    const above = parent.get(pool.name);
    if (above === undefined) potCents = pot === null ? null : toCents(pot);
    else if (depth < 10) potCents = cutsFor(above, depth + 1)?.get(`pool-${pool.name}`) ?? null;
    const cuts = totalShareOf(pool, retired) === 10000 && potCents !== null ? cutsOf(pool, potCents, retired) : null;
    memo.set(pool.name, cuts);
    return cuts;
  };
  for (const p of list) cutsFor(p, 0);
  return memo;
}

/** Each person's cut total in cents, by person id: their cuts across every pool they are in (no cuts adds nothing). */
export function personCutCents(list: readonly Pool[], cuts: ReadonlyMap<string, Map<string, bigint> | null>): Map<number, bigint> {
  const out = new Map<number, bigint>();
  for (const pool of list) {
    const c = cuts.get(pool.name);
    if (!c) continue;
    for (const m of pool.members) {
      if (m.personId === null) continue;
      out.set(m.personId, (out.get(m.personId) ?? 0n) + (c.get(memberKey(m)) ?? 0n));
    }
  }
  return out;
}
