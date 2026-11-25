package net.officefloor.hq.app.sheet;

/**
 * A period of a sheet, as sent to the screen: its name, from and to dates (yyyy-MM-dd, inclusive) and due-total:
 * the dues of the counting claims dated in it (n/a skipped), two decimals.
 */
public record Period(String name, String from, String to, String dueTotal) {
}
