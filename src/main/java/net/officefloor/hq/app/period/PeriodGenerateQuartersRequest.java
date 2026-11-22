package net.officefloor.hq.app.period;

/** Request body to generate a calendar year's four quarterly periods: who is acting, and the year (yyyy). */
public record PeriodGenerateQuartersRequest(String user, String year) {
}
