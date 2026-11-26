package net.officefloor.hq.app.sheet;

/** The body of setting a grade's rate: the grade (A, B or C) and the rate, a percent with up to two decimals. */
public record RateRequest(String grade, String rate) {
}
