package net.officefloor.hq.app.sheet;

/** A grade's rate on a sheet: a percent with two decimals, and its from-date (yyyy-mm-dd; null = from the start), and its
 * to-date (yyyy-mm-dd, inclusive; null = no end). */
public record RateResponse(String grade, String rate, String from, String to) {
}
