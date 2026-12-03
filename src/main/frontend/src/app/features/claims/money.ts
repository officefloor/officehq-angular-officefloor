/** Amounts travel as strings with two decimals; sums are taken in whole cents so they stay exact. */
export function toCents(amount: string): number {
  const t = amount.trim();
  const neg = t.startsWith('-');
  const [whole, frac = ''] = (neg ? t.slice(1) : t).split('.');
  const cents = Number(whole) * 100 + Number((frac + '00').slice(0, 2));
  return neg ? -cents : cents;
}

/** Whole cents shown with two decimals, a dot and no grouping. */
export function formatCents(cents: number): string {
  const sign = cents < 0 ? '-' : '';
  const abs = Math.abs(cents);
  return `${sign}${Math.floor(abs / 100)}.${String(abs % 100).padStart(2, '0')}`;
}

/** An amount the store accepts: 0.00 or more with up to two decimals. */
export const AMOUNT_PATTERN = /^\d{1,13}(\.\d{1,2})?$/;

/** A claim's amount the store accepts: as AMOUNT_PATTERN, or below zero (a correction's). */
export const CLAIM_AMOUNT_PATTERN = /^-?\d{1,13}(\.\d{1,2})?$/;

/** A rate the store accepts: a percent from 0.00 to 100.00 with up to two decimals. */
export const RATE_PATTERN = /^\d{1,3}(\.\d{1,2})?$/;

/**
 * What is due on an amount (whole cents) at a rate (a percent with two decimals): the amount times
 * the rate divided by 100, in whole cents, rounded half to even (a half rounds to the even cent: 1.025 to 1.02, 1.035 to 1.04),
 * or half up (away from zero: 1.025 to 1.03) when `halfUp` is set. Worked
 * in integers, so it is exact: cents × hundredths-of-a-percent gives ten-thousandths of a cent.
 */
export function dueCents(cents: number, rate: string, halfUp = false): number {
  const n = BigInt(cents) * BigInt(toCents(rate));
  const neg = n < 0n;
  const abs = neg ? -n : n;
  let q = abs / 10000n;
  const r = abs % 10000n;
  if (r > 5000n || (r === 5000n && (halfUp || q % 2n === 1n))) q += 1n;
  return Number(neg ? -q : q);
}

/** A grade's rate the store accepts: a percent from 0.00 to 99999.99 with up to two decimals (it may be above 100). */
export const GRADE_RATE_PATTERN = /^\d{1,5}(\.\d{1,2})?$/;

/**
 * A holder's part of a shared claim, in cents: the amount (cents) times the share percent divided by 100, times
 * the rate percent divided by 100, rounded once to the cent (half up, or half to even).
 */
export function partCents(cents: number, share: string, rate: string, halfUp = false): number {
  const n = BigInt(cents) * BigInt(toCents(share)) * BigInt(toCents(rate));
  const neg = n < 0n;
  const abs = neg ? -n : n;
  let q = abs / 100000000n;
  const r = abs % 100000000n;
  if (r > 50000000n || (r === 50000000n && (halfUp || q % 2n === 1n))) q += 1n;
  return Number(neg ? -q : q);
}
