package net.officefloor.hq.app.period;

/** Request body to add a period: who is acting, its name and its from and to dates (yyyy-mm-dd, inclusive). */
public record PeriodRequest(String user, String name, String from, String to) {
}
