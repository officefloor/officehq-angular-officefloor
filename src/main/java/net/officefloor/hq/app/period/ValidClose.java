package net.officefloor.hq.app.period;

/** A checked close of a period: who closes it and the period to close, and whether the close is soft. */
public record ValidClose(String user, Period period, boolean soft) {
}
