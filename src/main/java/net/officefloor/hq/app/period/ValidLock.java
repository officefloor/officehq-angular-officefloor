package net.officefloor.hq.app.period;

/** A checked lock or unlock of a period: the steward who does it, the period, and whether to lock it. */
public record ValidLock(String user, Period period, boolean lock) {
}
