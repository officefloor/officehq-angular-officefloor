package net.officefloor.hq.app.period;

/** Request body to generate a fiscal year's monthly periods: who is acting, and the fiscal year (yyyy). */
public record PeriodGenerateFyRequest(String user, String year) {
}
