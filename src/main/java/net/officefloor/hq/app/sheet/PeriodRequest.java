package net.officefloor.hq.app.sheet;

/** The body of adding a period: a name (required, unique on the sheet) and a from and to date (yyyy-mm-dd, inclusive), and
 * an optional cap on open claims per person (a whole number, 1 or more; blank for none). */
public record PeriodRequest(String name, String from, String to, String cap) {
}
