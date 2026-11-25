package net.officefloor.hq.app.sheet;

/**
 * A period of a sheet, as sent to the screen: its name, from and to dates (yyyy-MM-dd, inclusive), due-total (the
 * dues of the counting claims dated in it, n/a skipped, two decimals; once closed, the figure fixed when it was
 * closed) and whether it is closed.
 */
public record Period(String name, String from, String to, String dueTotal, boolean closed) {
}
