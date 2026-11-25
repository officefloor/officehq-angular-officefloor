package net.officefloor.hq.app.period;

/** The body of a generate of a fiscal year's monthly periods: the fiscal year (yyyy) and who generates. */
public record FiscalYearGenerateRequest(String year, String user) {
}
