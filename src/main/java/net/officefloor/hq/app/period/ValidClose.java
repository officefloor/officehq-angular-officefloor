package net.officefloor.hq.app.period;

/** A checked close of a period: who closes it and the open period to close. */
public record ValidClose(String user, Period period) {
}
