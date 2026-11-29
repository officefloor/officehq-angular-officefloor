package net.officefloor.hq.app.period;

/** Body of a generate of monthly periods: the signed-in user and the from and to dates (yyyy-mm-dd). */
public record GenerateRequest(String user, String from, String to) {
}
