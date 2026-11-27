package net.officefloor.hq.app.sheet;

/** A loaded sheet as the screen reads it; {@code today} is the sheet's today as yyyy-mm-dd. */
public record SheetResponse(String id, String today) {
}
