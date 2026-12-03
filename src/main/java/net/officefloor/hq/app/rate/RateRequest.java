package net.officefloor.hq.app.rate;

/** Body of setting a grade's rate: the grade (A, B or C) and the percent. */
public record RateRequest(String grade, String rate) {
}
