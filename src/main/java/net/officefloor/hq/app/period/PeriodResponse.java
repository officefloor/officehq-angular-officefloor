package net.officefloor.hq.app.period;

/**
 * A period as the screen shows it: its name and its from and to dates (yyyy-mm-dd), both inclusive,
 * whether it is closed, and the due-total fixed when it was closed (null while open).
 */
public record PeriodResponse(String name, String from, String to, boolean closed, String closedTotal) {
}
