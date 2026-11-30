package net.officefloor.hq.app.period;

/** Body of a generate of a calendar year's quarterly periods: the signed-in user and the year (yyyy). */
public record QuarterGenerateRequest(String user, String year) {
}
