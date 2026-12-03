import { Claim, counts, toCents } from './claims-api';
import { Rate, dueCents, rateOn } from '../rates/rates-api';

/**
 * A claim's due in cents: the figure frozen when it was settled, otherwise its amount at the grade's
 * rate in force on the claim's date (rounded half to even). Null when it has no figure.
 */
export function claimDueCents(c: Claim, rates: readonly Rate[], grade: string): number | null {
  if (c.due !== null) return toCents(c.due);
  return dueCents(toCents(c.amount), rateOn(rates, grade, c.date));
}

/**
 * A person's due-total in cents: the sum of the already-rounded figures of the claims that count
 * (0 with none). Null (n/a) when the grade has no rate today, unless a counted settled claim keeps a
 * frozen figure: then it is the sum of the figures there are.
 */
export function personDueCents(
  claims: readonly Claim[],
  rates: readonly Rate[],
  grade: string,
  today: string | null,
): number | null {
  const counted = claims.filter(counts);
  const rateToday = rateOn(rates, grade, today);
  if (rateToday === null && !counted.some((c) => c.due !== null)) return null;
  return counted.reduce((sum, c) => sum + (claimDueCents(c, rates, grade) ?? 0), 0);
}
