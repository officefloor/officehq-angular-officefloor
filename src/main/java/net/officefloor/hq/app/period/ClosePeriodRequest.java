package net.officefloor.hq.app.period;

/** Who closes a period, and its name. */
public record ClosePeriodRequest(String by, String name) {
}
