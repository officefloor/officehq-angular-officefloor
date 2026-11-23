package net.officefloor.hq.app.rate;

/** Body of setting a grade's rate: the grade (A, B or C), the percent (up to two decimals) and an
 *  optional from-date (yyyy-MM-dd; blank: from the beginning of time). */
public record RateRequest(String grade, String pct, String from) {
}
