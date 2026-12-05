package net.officefloor.hq.app.period;

/** The body of adding a period: its name and its from and to dates (yyyy-mm-dd, inclusive), and its cap on
 * each person's open claims in it (a whole number from 1; blank for none). */
public record PeriodRequest(String name, String from, String to, String cap) {
}
