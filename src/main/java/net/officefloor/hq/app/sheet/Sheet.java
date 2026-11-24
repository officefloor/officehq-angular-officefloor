package net.officefloor.hq.app.sheet;

/** The response for a loaded sheet: its id, its today (ISO yyyy-MM-dd) and whether it is archived. */
public record Sheet(String id, String today, boolean archived) {
}
