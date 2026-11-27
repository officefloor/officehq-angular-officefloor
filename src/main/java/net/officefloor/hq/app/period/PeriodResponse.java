package net.officefloor.hq.app.period;

/**
 * A period as the screen reads it: its name, its from and to dates (yyyy-mm-dd, inclusive), whether
 * it is closed, and the due-total fixed when it was closed (null while open).
 */
public record PeriodResponse(String name, String from, String to, boolean closed, String closedTotal) {
}
