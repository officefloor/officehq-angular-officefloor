package net.officefloor.hq.app.sheet;

/** Body of setting a grade's rate: the grade (A, B or C) and the rate, a percent with at most two decimals. */
public record RateRequest(String grade, String rate) {
}
