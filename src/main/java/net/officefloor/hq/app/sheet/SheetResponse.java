package net.officefloor.hq.app.sheet;

/** A loaded sheet as the screen reads it; {@code today} is the sheet's today as yyyy-mm-dd; {@code archived}: every change is refused. */
public record SheetResponse(String id, String today, boolean archived) {
}
