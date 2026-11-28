package net.officefloor.hq.app.period;

/**
 * Who adds a period, its name, its from and to dates (yyyy-mm-dd, both inclusive) and its cap on open
 * claims per person (a whole number of at least 1; blank or null for none).
 */
public record PeriodRequest(String by, String name, String from, String to, String cap) {
}
