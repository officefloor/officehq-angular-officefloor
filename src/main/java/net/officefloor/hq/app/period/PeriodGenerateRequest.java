package net.officefloor.hq.app.period;

/** Request body to generate monthly periods: who is acting, and the from- and to-dates (yyyy-mm-dd; blank is the sheet's today). */
public record PeriodGenerateRequest(String user, String from, String to) {
}
