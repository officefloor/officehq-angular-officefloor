import { Claim, counts, isCorrection, isOpen, toCents } from './claims-api';
import { GradeFrom, Rate, dueCents, gradeOn, rateOn } from '../rates/rates-api';

/** What a late charge follows: the sheet's today, its terms (whole days) and its late percent (two decimals). */
export interface LateTerms {
  today: string | null;
  terms: number;
  pct: string;
  /** The sheet's policy date (yyyy-mm-dd); null: the sheet's today. */
  policyDate: string | null;
}

/**
 * Whether a claim's live figures round half up: the date it rounds by (a correction's is that of the
 * claim it corrects, found among `siblings`) is before the policy date (blank: the sheet's today).
 * On or after it they round half to even.
 */
export function roundsHalfUp(c: Claim, late: LateTerms, siblings: readonly Claim[]): boolean {
  const policy = late.policyDate ?? late.today;
  if (policy === null) return false;
  let date = c.date;
  if (isCorrection(c) && c.corrects !== null) {
    const corrected = siblings.find((s) => s.personId === c.personId && s.number === c.corrects && s.status === 'SETTLED');
    if (corrected) date = corrected.date;
  }
  return date < policy;
}

/** Days in one late period. */
const LATE_PERIOD_DAYS = 30;

/**
 * A claim's due in cents: the figure frozen when it was settled (late charge included), otherwise
 * the figure under it — the one the person's last statement bound it to, otherwise its amount at the
 * rate of the grade the person held on the claim's date (`grades`), in force on that date (rounded half to even), raised to the sheet's floor
 * (`floorCents`) when below it — with the late charge on top. Null when it has no figure.
 */
export function claimDueCents(
  c: Claim,
  rates: readonly Rate[],
  grades: readonly GradeFrom[],
  floorCents: number,
  late: LateTerms,
  siblings: readonly Claim[],
): number | null {
  if (c.due !== null) return toCents(c.due);
  const halfUp = roundsHalfUp(c, late, siblings);
  const figure = figureCents(c, rates, grades, floorCents, halfUp);
  return figure === null ? null : figure + lateChargeCents(c, figure, late, halfUp);
}

/** The figure under a claim's late charge: bound by a statement (not while PENDING), else live (at least the floor). */
function figureCents(
  c: Claim,
  rates: readonly Rate[],
  grades: readonly GradeFrom[],
  floorCents: number,
  halfUp: boolean,
): number | null {
  if (c.stated && c.status !== 'PENDING') return c.statedDue === null ? null : toCents(c.statedDue);
  const grade = gradeOn(grades, c.date);
  if (grade === null) return null;
  const live = dueCents(toCents(c.amount), rateOn(rates, grade, c.date), halfUp);
  if (live === null) return null;
  return isCorrection(c) ? live : Math.max(live, floorCents); // a correction's due has no floor
}

/**
 * The late charge in cents on an OPEN or PENDING, overdue claim's figure: the late percent of it for every full
 * 30 days it is overdue (the days from its due-by date to the sheet's today), rounded like a due.
 */
export function lateChargeCents(c: Claim, figure: number, late: LateTerms, halfUp: boolean): number {
  if (!isOpen(c) || late.today === null || isCorrection(c)) return 0;
  const [y, m, d] = c.date.split('-').map(Number);
  const [ty, tm, td] = late.today.split('-').map(Number);
  const days = toDayNumber(ty, tm, td) - (toDayNumber(y, m, d) + late.terms);
  const periods = days > 0 ? Math.floor(days / LATE_PERIOD_DAYS) : 0;
  return periods === 0 ? 0 : (dueCents(figure * periods, late.pct, halfUp) ?? 0);
}

/**
 * A person's due-total in cents: the sum of the already-rounded figures of the claims that count
 * (0 with none). Null (n/a) when the grade in force today has no rate today and no counted claim
 * has a figure.
 * While the person is on hold (`held`), their OPEN and PENDING claims do not count.
 */
export function personDueCents(
  claims: readonly Claim[],
  rates: readonly Rate[],
  grades: readonly GradeFrom[],
  today: string | null,
  floorCents: number,
  late: LateTerms,
  held = false,
): number | null {
  const counted = claims.filter((c) => counts(c, held));
  const dues = counted.map((c) => claimDueCents(c, rates, grades, floorCents, late, claims));
  const gradeToday = gradeOn(grades, today);
  const rateToday = gradeToday === null ? null : rateOn(rates, gradeToday, today);
  if (rateToday === null && !dues.some((d) => d !== null)) return null;
  return dues.reduce<number>((sum, d) => sum + (d ?? 0), 0);
}

/** The date (yyyy-mm-dd) a claim is due by: its date plus the terms (whole days). */
export function dueBy(c: Claim, terms: number): string {
  return addDays(c.date, terms);
}

/** Whether a claim is overdue: OPEN or PENDING and due by a date before the sheet's today. */
export function isOverdue(c: Claim, terms: number, today: string | null): boolean {
  return isOpen(c) && today !== null && dueBy(c, terms) < today;
}

/**
 * A person's overdue claims that count (none while on hold): how many, and the sum of their dues
 * in cents, late charges included (a claim with no figure adds nothing).
 */
export function personOverdue(
  claims: readonly Claim[],
  rates: readonly Rate[],
  grades: readonly GradeFrom[],
  floorCents: number,
  late: LateTerms,
  held = false,
): { count: number; cents: number } {
  let count = 0;
  let cents = 0;
  for (const c of claims) {
    if (!counts(c, held) || !isOverdue(c, late.terms, late.today)) continue;
    count++;
    cents += claimDueCents(c, rates, grades, floorCents, late, claims) ?? 0;
  }
  return { count, cents };
}

/** A yyyy-mm-dd date moved on by whole days, in plain calendar arithmetic. */
function addDays(date: string, days: number): string {
  const [y, m, d] = date.split('-').map(Number);
  return fromDayNumber(toDayNumber(y, m, d) + days);
}

/** Days since 1970-01-01 of a civil date. */
function toDayNumber(y: number, m: number, d: number): number {
  const yy = m <= 2 ? y - 1 : y;
  const era = Math.floor(yy / 400);
  const yoe = yy - era * 400;
  const doy = Math.floor((153 * (m + (m > 2 ? -3 : 9)) + 2) / 5) + d - 1;
  const doe = yoe * 365 + Math.floor(yoe / 4) - Math.floor(yoe / 100) + doy;
  return era * 146097 + doe - 719468;
}

/** The civil date (yyyy-mm-dd) of days since 1970-01-01. */
function fromDayNumber(n: number): string {
  const z = n + 719468;
  const era = Math.floor(z / 146097);
  const doe = z - era * 146097;
  const yoe = Math.floor((doe - Math.floor(doe / 1460) + Math.floor(doe / 36524) - Math.floor(doe / 146096)) / 365);
  const doy = doe - (365 * yoe + Math.floor(yoe / 4) - Math.floor(yoe / 100));
  const mp = Math.floor((5 * doy + 2) / 153);
  const d = doy - Math.floor((153 * mp + 2) / 5) + 1;
  const m = mp < 10 ? mp + 3 : mp - 9;
  const y = yoe + era * 400 + (m <= 2 ? 1 : 0);
  return `${String(y).padStart(4, '0')}-${String(m).padStart(2, '0')}-${String(d).padStart(2, '0')}`;
}
