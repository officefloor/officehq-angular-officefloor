package net.officefloor.hq.app.period;

/** A period as the screen reads it: its name and its from and to dates (yyyy-mm-dd, inclusive). */
public record PeriodResponse(String name, String from, String to) {
}
