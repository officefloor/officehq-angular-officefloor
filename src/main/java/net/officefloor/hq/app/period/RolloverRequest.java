package net.officefloor.hq.app.period;

/** Body of a year end rollover: the signed-in user and the fiscal year (yyyy) to roll over. */
public record RolloverRequest(String user, String year) {
}
