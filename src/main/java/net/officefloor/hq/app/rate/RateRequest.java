package net.officefloor.hq.app.rate;

/** The body of a set of a rate: the grade, the percent and who makes the change. */
public record RateRequest(String grade, String rate, String user) {
}
