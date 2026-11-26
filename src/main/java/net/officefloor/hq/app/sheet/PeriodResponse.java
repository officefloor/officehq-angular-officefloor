package net.officefloor.hq.app.sheet;

/**
 * A period of a sheet: its name, its from and to dates (yyyy-mm-dd, inclusive) and its due-total: the sum of
 * the dues of the claims that count (OPEN or SETTLED) whose date falls in it, with two decimals (for a closed
 * period, the due-total it had when it was closed), and whether it is closed.
 */
public record PeriodResponse(String name, String from, String to, String dueTotal, boolean closed) {
}
