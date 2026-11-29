package net.officefloor.hq.app.period;

/** Body of an add of a period: the signed-in user, the name and the from and to dates (yyyy-mm-dd). */
public record PeriodRequest(String user, String name, String from, String to) {
}
