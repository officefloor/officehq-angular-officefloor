package net.officefloor.hq.app.period;

/** The body of a generate of a calendar year's quarterly periods: the year (yyyy) and who generates. */
public record QuartersGenerateRequest(String year, String user) {
}
