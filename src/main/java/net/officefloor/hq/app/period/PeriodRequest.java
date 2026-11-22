package net.officefloor.hq.app.period;

/** Request body to add a period: who is acting, its name and its from and to dates (yyyy-mm-dd, inclusive), and its cap on each person's open claims (a whole number, blank for none). */
public record PeriodRequest(String user, String name, String from, String to, String cap) {
}
