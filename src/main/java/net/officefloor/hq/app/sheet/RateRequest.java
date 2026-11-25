package net.officefloor.hq.app.sheet;

/**
 * Body of setting a grade's rate: the grade (A, B or C), the rate, a percent with at most two decimals, and
 * the from-date (yyyy-MM-dd), blank for a rate that applies from the beginning of time.
 */
public record RateRequest(String grade, String rate, String from) {
}
