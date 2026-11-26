package net.officefloor.hq.app.sheet;

/**
 * The body of setting a grade's rate: the grade (A, B or C), the rate, a percent with up to two decimals,
 * and an optional from-date (yyyy-mm-dd; blank = from the beginning of time).
 */
public record RateRequest(String grade, String rate, String from) {
}
