package net.officefloor.hq.app.sheet;

/** The response for a loaded sheet: its id and its today (ISO yyyy-MM-dd). */
public record Sheet(String id, String today) {
}
