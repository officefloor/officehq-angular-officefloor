package net.officefloor.hq.app.rate;

/**
 * Who sets a rate, the grade (A, B or C), its percent (at most two decimals) and its from-date
 * (yyyy-mm-dd; blank or null for a rate that applies from the beginning of time), and its optional to-date (yyyy-mm-dd, inclusive; blank or null: open-ended).
 */
public record RateRequest(String by, String grade, String pct, String from, String to) {
}
