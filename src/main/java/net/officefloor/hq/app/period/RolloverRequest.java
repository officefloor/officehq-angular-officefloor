package net.officefloor.hq.app.period;

/** The body of a year-end rollover: the fiscal year to roll over (yyyy) and who rolls it over. */
public record RolloverRequest(String year, String user) {
}
