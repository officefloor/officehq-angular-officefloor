package net.officefloor.hq.app.rate;

/** The body of setting a grade's rate: a percent with up to two decimals, and a from-date (blank: from the start), and a to-date (blank: no end). */
public record RateRequest(String pct, String from, String to) {
}
