package net.officefloor.hq.app.period;

/**
 * A period of a sheet as the screen sees it: its name and its from and to dates (yyyy-mm-dd), inclusive;
 * closed, and closedTotal: its due-total fixed when it was closed (two decimals; null while open).
 */
public record Period(String name, String from, String to, boolean closed, String closedTotal) {
}
