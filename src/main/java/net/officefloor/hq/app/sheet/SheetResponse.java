package net.officefloor.hq.app.sheet;

/** A sheet as the screen sees it: its id and its today (yyyy-mm-dd). */
public record SheetResponse(String id, String today) {
}
