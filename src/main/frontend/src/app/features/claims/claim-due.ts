import { Claim, counts, toCents } from './claims-api';
import { Rate, dueCents, rateOn } from '../rates/rates-api';

/**
 * A claim's due in cents: the figure frozen when it was settled, otherwise the figure the person's
 * last statement bound it to, otherwise its amount at the grade's
 * rate in force on the claim's date (rounded half to even), raised to the sheet's floor (`floorCents`)
 * when below it. Null when it has no figure. A settled or stated figure is kept as it was fixed.
 */
export function claimDueCents(c: Claim, rates: readonly Rate[], grade: string, floorCents: number): number | null {
  if (c.due !== null) return toCents(c.due);
  if (c.stated) return c.statedDue === null ? null : toCents(c.statedDue);
  const live = dueCents(toCents(c.amount), rateOn(rates, grade, c.date));
  return live === null ? null : Math.max(live, floorCents);
}

/**
 * A person's due-total in cents: the sum of the already-rounded figures of the claims that count
 * (0 with none). Null (n/a) when the grade has no rate today, unless a counted claim keeps a
 * figure fixed by settling or by a statement: then it is the sum of the figures there are.
 * While the person is on hold (`held`), their OPEN claims do not count.
 */
export function personDueCents(
  claims: readonly Claim[],
  rates: readonly Rate[],
  grade: string,
  today: string | null,
  floorCents: number,
  held = false,
): number | null {
  const counted = claims.filter((c) => counts(c, held));
  const rateToday = rateOn(rates, grade, today);
  if (rateToday === null && !counted.some(hasFixedFigure)) return null;
  return counted.reduce((sum, c) => sum + (claimDueCents(c, rates, grade, floorCents) ?? 0), 0);
}

/** Whether a claim keeps a figure that no longer follows the rates: settled, or bound by a statement to a figure (not n/a). */
function hasFixedFigure(c: Claim): boolean {
  return c.due !== null || (c.stated && c.statedDue !== null);
}
