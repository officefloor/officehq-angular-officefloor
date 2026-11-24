package net.officefloor.hq.app.period;

/** The body of a generate of monthly periods: from and to dates (yyyy-mm-dd) and who generates. */
public record PeriodGenerateRequest(String from, String to, String user) {
}
