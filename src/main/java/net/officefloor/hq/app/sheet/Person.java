package net.officefloor.hq.app.sheet;

/** A person kept on a sheet, as sent to the screen. {@code grade} is A, B or C. */
public record Person(long id, String name, String grade) {
}
