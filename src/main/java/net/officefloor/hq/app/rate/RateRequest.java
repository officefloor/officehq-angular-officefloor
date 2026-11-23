package net.officefloor.hq.app.rate;

/** Body of setting a grade's rate: the grade (A, B or C) and the percent (up to two decimals). */
public record RateRequest(String grade, String pct) {
}
