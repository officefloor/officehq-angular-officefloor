package net.officefloor.hq.app.period;

/** The body of an add of a period: its name, from and to dates (yyyy-mm-dd) and who adds it. */
public record PeriodRequest(String name, String from, String to, String user, String cap) {
}
