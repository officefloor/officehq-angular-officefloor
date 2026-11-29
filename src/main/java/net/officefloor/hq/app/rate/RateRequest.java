package net.officefloor.hq.app.rate;

/** Body of a set of a grade's rate: the signed-in user and the percent. */
public record RateRequest(String user, String pct) {
}
