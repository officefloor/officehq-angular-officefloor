package net.officefloor.hq.app.sheet;

/** A loaded sheet, as sent to the screen. {@code today} is the sheet's own date (yyyy-MM-dd). */
public record Sheet(String id, String today) {
}
