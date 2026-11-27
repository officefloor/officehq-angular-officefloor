package net.officefloor.hq.app.rate;

/** Who sets a rate, the grade (A, B or C) and its percent (at most two decimals). */
public record RateRequest(String by, String grade, String pct) {
}
