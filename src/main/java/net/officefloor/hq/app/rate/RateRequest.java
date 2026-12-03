package net.officefloor.hq.app.rate;

/** Body of setting a grade's rate: the grade (A, B or C), the percent and an optional from-date and to-date. */
public record RateRequest(String grade, String rate, String from, String to) {
}
