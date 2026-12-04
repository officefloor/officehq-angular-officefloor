import { Claim, HoldSpan, counts, heldBy, isCorrection, isDeferred, isOpen, toCents } from './claims-api';
import { GradeFrom, Rate, claimRateOn, dueCents, gradeOn, rateOn } from '../rates/rates-api';

/** The floor in cents in force on a claim's date (yyyy-mm-dd). */
export type FloorOn = (date: string) => number;

/** What a late charge follows: the sheet's today and the late percent (two decimals) in force on a date (each 30-day boundary after a claim's due-by); a claim's due-by is its own. */
export interface LateTerms {
  today: string | null;
  pctOn: (date: string) => string;
  /** The sheet's policy date (yyyy-mm-dd); null: the sheet's today. */
  policyDate: string | null;
  /** A grade's grace days in force on a date (0: none); left out: no grace. */
  graceOn?: (grade: string, date: string) => number;
  /** The rounding mode (half-up or half-even) in force on a date; null or left out: none (the policy date decides). */
  roundingOn?: (date: string) => string | null;
}

/**
 * The date (yyyy-mm-dd) a claim's overdue days count from: its due-by plus the grace days, in force on the
 * claim's date, of the grade its person held on that date (`grades`). Its shown due-by is unchanged.
 */
export function overdueFrom(c: Claim, grades: readonly GradeFrom[], late: LateTerms): string {
  if (!late.graceOn || !c.dueBy) return c.dueBy;
  const grade = gradeOn(grades, c.date);
  if (grade === null) return c.dueBy;
  const grace = late.graceOn(grade, c.date);
  return grace > 0 ? addDays(c.dueBy, grace) : c.dueBy;
}

/**
 * Whether a claim's live figures round half up: the date it rounds by (a correction's is that of the
 * claim it corrects, found among `siblings`) is before the policy date (blank: the sheet's today).
 * On or after it they round half to even. A rounding mode in force on that date decides in its place.
 */
export function roundsHalfUp(c: Claim, late: LateTerms, siblings: readonly Claim[]): boolean {
  const policy = late.policyDate ?? late.today;
  let date = c.date;
  if (isCorrection(c) && c.corrects !== null) {
    const corrected = siblings.find((s) => s.personId === c.personId && s.number === c.corrects && s.status === 'SETTLED');
    if (corrected) date = corrected.date;
  }
  const mode = late.roundingOn?.(date) ?? null;
  if (mode === 'half-up') return true;
  if (mode === 'half-even') return false;
  return policy !== null && date < policy;
}

/** Days in one late period. */
const LATE_PERIOD_DAYS = 30;

/**
 * A claim's due in cents: the figure frozen when it was settled (late charge included), otherwise the
 * due the person's last statement bound it to as shown then (late charge included; it no longer follows
 * the sheet's today), otherwise its floored figure — the greater of the floor in force on the claim's date
 * (`floorOn`) and the figure under it — plus the late charge worked out on that floored figure; the figure
 * under it being its amount at the
 * rate of the grade the person held on the claim's date (`grades`), in force on that date (rounded half to
 * even). A correction has no floor and no charge. Null when it has no figure.
 */
export function claimDueCents(
  c: Claim,
  rates: readonly Rate[],
  grades: readonly GradeFrom[],
  floorOn: FloorOn,
  late: LateTerms,
  siblings: readonly Claim[],
): number | null {
  if (c.due !== null) return toCents(c.due);
  if (c.stated) return c.statedDue === null ? null : toCents(c.statedDue); // bound as shown, charge included
  const halfUp = roundsHalfUp(c, late, siblings);
  const figure = figureCents(c, rates, grades, halfUp);
  if (figure === null) return null;
  if (isCorrection(c)) return figure; // a correction has no floor and no charge
  const floored = Math.max(floorOn(c.date), figure); // the floor first
  return floored + lateChargeCents(c, floored, late, halfUp, overdueFrom(c, grades, late)); // the charge on the floored figure
}

/** The figure under an unbound claim's late charge: its rate figure (no floor). */
function figureCents(
  c: Claim,
  rates: readonly Rate[],
  grades: readonly GradeFrom[],
  halfUp: boolean,
): number | null {
  const grade = gradeOn(grades, c.date);
  if (grade === null) return null;
  return dueCents(toCents(c.amount), claimRateOn(rates, grade, c.date, c.addedSeq), halfUp);
}

/**
 * The late charge in cents on an OPEN or PENDING, overdue claim's figure, worked out per 30-day boundary:
 * for each full 30 days it is overdue (the days from `from` — its due-by plus its grade's grace — to the sheet's
 * today), the late percent in force on that boundary date (from plus 30, 60, 90 ... days) of the figure plus the
 * charges of the boundaries before it (the charge compounds), rounded
 * like a due, and the charges added up; a boundary whose percent is 0.00 adds nothing. None while deferred.
 */
export function lateChargeCents(c: Claim, figure: number, late: LateTerms, halfUp: boolean, from: string = c.dueBy): number {
  if (!isOpen(c) || late.today === null || isCorrection(c) || c.waived) return 0; // a waived claim bears no charge
  if (isDeferred(c, late.today)) return 0; // a deferred claim is not overdue, so carries no charge
  const [y, m, d] = from.split('-').map(Number);
  const [ty, tm, td] = late.today.split('-').map(Number);
  const dueByDay = toDayNumber(y, m, d);
  const days = toDayNumber(ty, tm, td) - dueByDay;
  const periods = days > 0 ? Math.floor(days / LATE_PERIOD_DAYS) : 0;
  let total = 0;
  for (let i = 1; i <= periods; i++) {
    const pct = late.pctOn(fromDayNumber(dueByDay + i * LATE_PERIOD_DAYS));
    if (Number(pct) === 0) continue;
    total += dueCents(figure + total, pct, halfUp) ?? 0; // compounds on the charges before it
  }
  return total;
}

/**
 * A person's due-total in cents: the sum of the already-rounded figures of the claims that count
 * (0 with none). Null (n/a) when the grade in force today has no rate today and no counted claim
 * has a figure.
 * Their OPEN and PENDING claims held by one of their holds (`holds`) do not count.
 */
export function personDueCents(
  claims: readonly Claim[],
  rates: readonly Rate[],
  grades: readonly GradeFrom[],
  today: string | null,
  floorOn: FloorOn,
  late: LateTerms,
  holds: readonly HoldSpan[] = [],
): number | null {
  const counted = claims.filter((c) => counts(c, heldBy(c, holds), isDeferred(c, late.today)));
  const dues = counted.map((c) => claimDueCents(c, rates, grades, floorOn, late, claims));
  const gradeToday = gradeOn(grades, today);
  const rateToday = gradeToday === null ? null : rateOn(rates, gradeToday, today);
  if (rateToday === null && !dues.some((d) => d !== null)) return null;
  return dues.reduce<number>((sum, d) => sum + (d ?? 0), 0);
}

/**
 * The date whose cap a person's due-total is held to: the date of their latest claim that counts, else today.
 */
export function capDate(
  claims: readonly Claim[],
  today: string | null,
  late: LateTerms,
  holds: readonly HoldSpan[] = [],
): string | null {
  let latest: string | null = null;
  for (const c of claims) {
    if (counts(c, heldBy(c, holds), isDeferred(c, late.today)) && (latest === null || c.date > latest)) latest = c.date;
  }
  return latest ?? today;
}

/**
 * A person's due-total before the cap split in two, in cents: settled, the dues of their SETTLED claims
 * that count (frozen figures, corrections included); open, the dues of their OPEN and PENDING claims that
 * count (none held by a hold, none deferred); scored, the settled dues the score counts (SETTLED claims
 * that correct nothing). A claim with no figure adds nothing.
 */
export function personSplitCents(
  claims: readonly Claim[],
  rates: readonly Rate[],
  grades: readonly GradeFrom[],
  floorOn: FloorOn,
  late: LateTerms,
  holds: readonly HoldSpan[] = [],
): { settled: number; open: number; scored: number } {
  let settled = 0;
  let open = 0;
  let scored = 0;
  for (const c of claims) {
    if (!counts(c, heldBy(c, holds), isDeferred(c, late.today))) continue;
    const due = claimDueCents(c, rates, grades, floorOn, late, claims) ?? 0;
    if (c.status === 'SETTLED') {
      settled += due;
      if (!c.corrects) scored += due; // a correction is left out of the score's settled figures
    } else open += due;
  }
  return { settled, open, scored };
}

/**
 * A person's score: their settled figures (cents; SETTLED claims that correct nothing) divided by 100 (as money), minus 5 for every overdue
 * claim that counts, rounded half to even to a whole number.
 */
export function personScore(settledCents: number, overdueCount: number): number {
  const n = settledCents - 50_000 * overdueCount; // the score in ten-thousandths
  const q = Math.floor(n / 10_000);
  const r = n - q * 10_000;
  const whole = r > 5_000 || (r === 5_000 && q % 2 !== 0) ? q + 1 : q;
  return whole === 0 ? 0 : whole;
}

/**
 * A due-total in cents held to the cap (cents; null: no cap) less the person's cut total (cents), not below 0;
 * n/a (null) is not capped.
 */
export function cappedCents(total: number | null, capCents: number | null, cutCents = 0): number | null {
  return total === null || capCents === null ? total : Math.min(total, Math.max(0, capCents - cutCents));
}

/**
 * How much of a due-total in cents the cap takes off: the due-total less what the cap leaves of it (the cap
 * less the person's cut total, not below 0; see `cappedCents`). 0 when there is no cap, nothing is taken
 * off, or the due-total is n/a.
 */
export function excessCents(total: number | null, capCents: number | null, cutCents = 0): number {
  return total === null || capCents === null ? 0 : Math.max(0, total - Math.max(0, capCents - cutCents));
}

/**
 * Whether a claim is overdue: OPEN or PENDING, not deferred, and its due-by (plus the grace of its person's
 * grade on its date, `grades`) before the sheet's today.
 */
export function isOverdue(c: Claim, late: LateTerms, grades: readonly GradeFrom[] = []): boolean {
  const today = late.today;
  return isOpen(c) && today !== null && !isDeferred(c, today) && overdueFrom(c, grades, late) < today;
}

/**
 * A person's overdue claims that count (none held by a hold): how many, and the sum of their dues
 * in cents, late charges included (a claim with no figure adds nothing).
 */
export function personOverdue(
  claims: readonly Claim[],
  rates: readonly Rate[],
  grades: readonly GradeFrom[],
  floorOn: FloorOn,
  late: LateTerms,
  holds: readonly HoldSpan[] = [],
): { count: number; cents: number } {
  let count = 0;
  let cents = 0;
  for (const c of claims) {
    if (!counts(c, heldBy(c, holds), isDeferred(c, late.today)) || !isOverdue(c, late, grades)) continue;
    count++;
    cents += claimDueCents(c, rates, grades, floorOn, late, claims) ?? 0;
  }
  return { count, cents };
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

/** The civil date (yyyy-mm-dd) of a day number since 1970-01-01. */
function fromDayNumber(n: number): string {
  return new Date(n * 86_400_000).toISOString().slice(0, 10);
}

/** The date (yyyy-mm-dd) the given number of days after (negative: before) a date. */
export function addDays(date: string, days: number): string {
  const [y, m, d] = date.split('-').map(Number);
  return fromDayNumber(toDayNumber(y, m, d) + days);
}

/** A person's dues in cents by age on the sheet's today: aged 0 to 30 days, 31 to 60, and 61 or more. */
export interface AgedCents {
  upTo30: number;
  upTo60: number;
  over60: number;
}

/**
 * A person's OPEN and PENDING claims that count (none held by a hold, none deferred), their dues in
 * cents split by the claim's age on the sheet's today (the days from the claim's date): 0 to 30, 31 to
 * 60, and 61 or more. A claim dated after today is 0 to 30; a claim with no figure adds nothing.
 */
export function personAgedCents(
  claims: readonly Claim[],
  rates: readonly Rate[],
  grades: readonly GradeFrom[],
  floorOn: FloorOn,
  late: LateTerms,
  holds: readonly HoldSpan[] = [],
): AgedCents {
  const aged: AgedCents = { upTo30: 0, upTo60: 0, over60: 0 };
  if (late.today === null) return aged;
  const [ty, tm, td] = late.today.split('-').map(Number);
  const todayDay = toDayNumber(ty, tm, td);
  for (const c of claims) {
    if (!isOpen(c) || !counts(c, heldBy(c, holds), isDeferred(c, late.today))) continue;
    const due = claimDueCents(c, rates, grades, floorOn, late, claims) ?? 0;
    const [y, m, d] = c.date.split('-').map(Number);
    const age = todayDay - toDayNumber(y, m, d);
    if (age <= 30) aged.upTo30 += due;
    else if (age <= 60) aged.upTo60 += due;
    else aged.over60 += due;
  }
  return aged;
}

/** A person's net part of shared claims, in cents: what they gain as a holder less what their own claims give away. */
export interface SharePart {
  settled: number;
  open: number;
}

/** A holder's part of a claim's due (cents): the due times the share percent (two decimals) divided by 100, rounded half to even. */
export function sharePartCents(dueCents: number, share: string): number {
  const bp = Math.round(Number(share) * 100); // the share in hundredths of a percent
  const n = Math.abs(dueCents) * bp;
  let q = Math.floor(n / 10_000);
  const r = n - q * 10_000;
  if (r > 5_000 || (r === 5_000 && q % 2 !== 0)) q++;
  return dueCents < 0 ? -q : q;
}

/**
 * A holder's part of an unsettled claim (cents): the amount times the share percent divided by 100 times
 * the holder's rate percent divided by 100, rounded like the claim (half up or half to even).
 */
export function holderPartCents(amountCents: number, share: string, rate: string, halfUp: boolean): number {
  const hundredths = (v: string) => {
    const [whole, frac = ''] = v.trim().split('.');
    const sign = whole.startsWith('-') ? -1n : 1n;
    return sign * (BigInt(whole.replace('-', '')) * 100n + BigInt((frac + '00').slice(0, 2)));
  };
  const signed = BigInt(amountCents) * hundredths(share) * hundredths(rate);
  const negative = signed < 0n;
  const product = negative ? -signed : signed;
  let q = product / 100_000_000n;
  const r = product % 100_000_000n;
  if (r > 50_000_000n || (r === 50_000_000n && (halfUp || q % 2n === 1n))) q += 1n;
  return Number(negative ? -q : q);
}

/** The share parts of the shared claims that count for their own person, by person id. */
export function sharePartsByPerson(
  owners: readonly { id: number; grades: readonly GradeFrom[]; holds: readonly HoldSpan[]; claims: readonly Claim[] }[],
  rates: readonly Rate[],
  floorOn: FloorOn,
  late: LateTerms,
): Map<number, SharePart> {
  const byId = new Map(owners.map((o) => [o.id, o]));
  const parts = new Map<number, SharePart>();
  const add = (id: number, settled: boolean, cents: number) => {
    const p = parts.get(id) ?? { settled: 0, open: 0 };
    if (settled) p.settled += cents;
    else p.open += cents;
    parts.set(id, p);
  };
  for (const o of owners) {
    for (const c of o.claims) {
      if (!c.shares?.length || !counts(c, heldBy(c, o.holds), isDeferred(c, late.today))) continue;
      const due = claimDueCents(c, rates, o.grades, floorOn, late, o.claims);
      if (due === null) continue;
      const settled = c.status === 'SETTLED';
      const halfUp = roundsHalfUp(c, late, o.claims);
      let given = 0;
      for (const s of c.shares) {
        const holder = byId.get(s.personId);
        if (!holder) continue;
        let part: number;
        if (settled) {
          part = sharePartCents(due, s.share); // a settled claim keeps its parts as frozen
        } else {
          // the holder's own grade's rate in force on the claim's date; nothing when none
          const grade = gradeOn(holder.grades, c.date);
          const rate = grade === null ? null : claimRateOn(rates, grade, c.date, c.addedSeq);
          if (rate === null) continue;
          part = holderPartCents(toCents(c.amount), s.share, rate, halfUp);
        }
        add(s.personId, settled, part);
        given += part;
      }
      add(o.id, settled, -given);
    }
  }
  return parts;
}

/** A due-total in cents (null: n/a) with a person's share part added; a part makes it a figure. */
export function withSharePart(total: number | null, part: SharePart | undefined): number | null {
  if (!part) return total;
  return (total ?? 0) + part.settled + part.open;
}
