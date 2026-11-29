package net.officefloor.hq.app.period;

/** Body of an add of a period: the signed-in user, the name and the from and to dates (yyyy-mm-dd)
 * and the cap on open claims per person (a whole number, blank for none). */
public record PeriodRequest(String user, String name, String from, String to, String cap) {
}
