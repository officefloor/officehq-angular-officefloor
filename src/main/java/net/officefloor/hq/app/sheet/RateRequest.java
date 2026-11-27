package net.officefloor.hq.app.sheet;

/**
 * The body of setting a grade's rate: the grade (A, B or C), the rate, a percent with up to two decimals,
 * an optional from-date (yyyy-mm-dd; blank = from the beginning of time) and an optional to-date
 * (yyyy-mm-dd; blank = no end; the rate applies through it).
 */
public record RateRequest(String grade, String rate, String from, String to) {
}
