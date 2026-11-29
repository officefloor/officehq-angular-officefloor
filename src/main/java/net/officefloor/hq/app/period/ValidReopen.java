package net.officefloor.hq.app.period;

/** A checked reopen of a period: the steward who reopens it and the closed period to reopen. */
public record ValidReopen(String user, Period period) {
}
