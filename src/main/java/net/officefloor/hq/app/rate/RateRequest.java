package net.officefloor.hq.app.rate;

/** Body of a set of a grade's rate: the signed-in user, the percent the from-date and the to-date (blank for none). */
public record RateRequest(String user, String pct, String from, String to) {
}
