/** Amounts travel as strings with two decimals; sums are taken in whole cents so they stay exact. */
export function toCents(amount: string): number {
  const [whole, frac = ''] = amount.trim().split('.');
  return Number(whole) * 100 + Number((frac + '00').slice(0, 2));
}

/** Whole cents shown with two decimals, a dot and no grouping. */
export function formatCents(cents: number): string {
  const sign = cents < 0 ? '-' : '';
  const abs = Math.abs(cents);
  return `${sign}${Math.floor(abs / 100)}.${String(abs % 100).padStart(2, '0')}`;
}

/** An amount the store accepts: 0.00 or more with up to two decimals. */
export const AMOUNT_PATTERN = /^\d{1,13}(\.\d{1,2})?$/;

/** A rate the store accepts: a percent from 0.00 to 100.00 with up to two decimals. */
export const RATE_PATTERN = /^\d{1,3}(\.\d{1,2})?$/;

/**
 * What is due on an amount (whole cents) at a rate (a percent with two decimals): the amount times
 * the rate divided by 100, in whole cents, rounded half up (a half rounds away from zero). Worked
 * in integers, so it is exact: cents × hundredths-of-a-percent gives ten-thousandths of a cent.
 */
export function dueCents(cents: number, rate: string): number {
  const n = BigInt(cents) * BigInt(toCents(rate));
  const neg = n < 0n;
  const abs = neg ? -n : n;
  const q = (abs + 5000n) / 10000n;
  return Number(neg ? -q : q);
}
