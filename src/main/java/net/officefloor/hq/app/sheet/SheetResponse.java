package net.officefloor.hq.app.sheet;

/** A sheet as the screen sees it: its id, its today (yyyy-mm-dd) and whether it is archived. */
public record SheetResponse(String id, String today, boolean archived) {
}
