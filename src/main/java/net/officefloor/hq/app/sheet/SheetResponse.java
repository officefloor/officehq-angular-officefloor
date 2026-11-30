package net.officefloor.hq.app.sheet;

/** The loaded sheet as the screen shows it: its id and its today (yyyy-mm-dd). */
public record SheetResponse(String id, String today) {
}
