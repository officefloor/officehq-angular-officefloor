package net.officefloor.hq.app.sheet;

/** The loaded sheet as the screen shows it: its id, its today (yyyy-mm-dd) and whether it is archived. */
public record SheetResponse(String id, String today, boolean archived, Integer lastBatch) {
}
