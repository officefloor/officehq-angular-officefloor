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

/** A retired person cuts nothing (their share goes to the others); a pool member never retires. */
export function isRetiredMember(m: PoolMember, retired: ReadonlySet<number>): boolean {
  return m.personId !== null && retired.has(m.personId);
}

/** Whether a membership's dates include the date (yyyy-mm-dd); with no date known, every membership counts. */
export function inDates(m: PoolMember, today: string | null): boolean {
  if (today === null) return true;
  return (m.from === null || m.from <= today) && (m.to === null || today <= m.to);
}

/** Whether a member counts at all: not retired and their dates include the sheet's today. */
function counts(m: PoolMember, retired: ReadonlySet<number>, today: string | null): boolean {
  return !isRetiredMember(m, retired) && inDates(m, today);
}

/**
 * A pool's total share in hundredths of a percent, those out of their dates left out; a retired member's share counts
 * as given (it is spread over the other members' cuts).
 */
export function totalShareOf(pool: Pool, _retired: ReadonlySet<number>, today: string | null = null): number {
  return pool.members.reduce((s, m) => s + (inDates(m, today) ? toHundredths(m.share) : 0), 0);
}

/** The ids of the people with a hold in force on the date (yyyy-mm-dd): a hold whose dates include it. */
export function heldOnIds(
  people: readonly { id: number; holds: readonly { from: string | null; to: string | null }[] }[],
  today: string | null,
): Set<number> {
  const out = new Set<number>();
  if (today === null) return out;
  for (const p of people) {
    if (p.holds.some((h) => (h.from === null || h.from <= today) && (h.to === null || today <= h.to))) out.add(p.id);
  }
  return out;
}

/** Whether a member gets a cut: not retired, within their dates, and no hold in force on the sheet's today. */
function hasCut(m: PoolMember, retired: ReadonlySet<number>, held: ReadonlySet<number>, today: string | null): boolean {
  return counts(m, retired, today) && !(m.personId !== null && held.has(m.personId));
}

/**
 * Each member's cut of the pot in cents, by member key: the pot times their share divided by the shares of the
 * members with a cut added up, rounded half to even, so a retired or held member's share is spread over the others in
 * proportion to their shares; a retired or held member cuts 0, an out-of-dates member has no cut; the remainder goes
 * to the member with the smallest non-zero cut, the latest added on a tie (a member whose cut is 0 gets none; when no
 * cut is non-zero it goes to the last added member with a share), so the cuts total exactly the pot (when no member
 * has a cut, each cuts 0). Null when every member within their dates is retired: no cuts at all.
 */
function cutsOf(
  pool: Pool,
  potCents: bigint,
  retired: ReadonlySet<number>,
  held: ReadonlySet<number>,
  today: string | null,
): Map<string, bigint> | null {
  const inForce = pool.members.filter((m) => inDates(m, today));
  if (inForce.length > 0 && inForce.every((m) => isRetiredMember(m, retired))) return null;
  const cuts = new Map<string, bigint>();
  let base = 0n;
  for (const m of pool.members) if (hasCut(m, retired, held, today)) base += BigInt(toHundredths(m.share));
  let sum = 0n;
  let smallest: { id: string; cut: bigint } | null = null;
  let lastWithShare: string | null = null;
  for (const m of pool.members) {
    const key = memberKey(m);
    if (!inDates(m, today)) continue; // left out entirely: no cut, not even 0
    if (!hasCut(m, retired, held, today) || base === 0n) {
      cuts.set(key, 0n);
      continue;
    }
    const share = toHundredths(m.share);
    const cut = divHalfEven(potCents * BigInt(share), base);
    cuts.set(key, cut);
    sum += cut;
    if (share > 0) lastWithShare = key;
    if (cut !== 0n && (smallest === null || cut <= smallest.cut)) smallest = { id: key, cut };
  }
  const to = smallest?.id ?? lastWithShare;
  if (to !== null) cuts.set(to, (cuts.get(to) ?? 0n) + potCents - sum);
  return cuts;
}

/**
 * Each pool's cuts in cents by member key, by pool name; null when the pool is unbalanced or has no pot (a pool
 * that is a member of another has as its pot its cut there, none when out of its dates there; one that is a member
 * of none has the sheet's pot).
 */
export function poolCuts(
  list: readonly Pool[],
  pot: string | null,
  retired: ReadonlySet<number>,
  held: ReadonlySet<number> = new Set(),
  today: string | null = null,
): Map<string, Map<string, bigint> | null> {
  const parent = new Map<string, Pool>();
  for (const p of list) for (const m of p.members) if (m.pool !== null) parent.set(m.pool, p);
  const memo = new Map<string, Map<string, bigint> | null>();
  const cutsFor = (pool: Pool, depth: number): Map<string, bigint> | null => {
    if (memo.has(pool.name)) return memo.get(pool.name) ?? null;
    let potCents: bigint | null = null;
    const above = parent.get(pool.name);
    if (above === undefined) potCents = pot === null ? null : toCents(pot);
    else if (depth < 10 && above.members.some((m) => m.pool === pool.name && inDates(m, today)))
      potCents = cutsFor(above, depth + 1)?.get(`pool-${pool.name}`) ?? null;
    const cuts = totalShareOf(pool, retired, today) === 10000 && potCents !== null
        ? cutsOf(pool, potCents, retired, held, today)
        : null;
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
